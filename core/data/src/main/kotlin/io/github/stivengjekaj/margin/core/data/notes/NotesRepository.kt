package io.github.stivengjekaj.margin.core.data.notes

import io.github.stivengjekaj.margin.core.data.db.LinkEntity
import io.github.stivengjekaj.margin.core.data.db.MentionDao
import io.github.stivengjekaj.margin.core.data.db.NoteDao
import io.github.stivengjekaj.margin.core.data.db.NoteEntity
import io.github.stivengjekaj.margin.core.data.db.TagCount
import io.github.stivengjekaj.margin.core.data.markdown.NoteParser
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.data.storage.NoteStore
import io.github.stivengjekaj.margin.core.data.storage.StoreException
import io.github.stivengjekaj.margin.core.data.storage.StoredFile
import io.github.stivengjekaj.margin.core.model.FolderNode
import io.github.stivengjekaj.margin.core.model.IndexProgress
import io.github.stivengjekaj.margin.core.model.NoteMeta
import io.github.stivengjekaj.margin.core.model.NoteSort
import io.github.stivengjekaj.margin.core.model.SearchHit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** The text of a note and the facts that the editor needs to detect a conflict. */
data class NoteContent(val path: String, val text: String, val hash: String, val modifiedAt: Long)

sealed interface SaveResult {
    data class Saved(val content: NoteContent) : SaveResult

    /** The file changed outside the app after the editor loaded it. */
    data class Conflict(val theirs: NoteContent) : SaveResult
}

/** One item in the trash. */
data class TrashItem(val trashPath: String, val originalPath: String, val modifiedAt: Long)

/** The notes: files on disk, and the index in Room. */
@Singleton
class NotesRepository @Inject constructor(
    private val provider: NoteStoreProvider,
    private val noteDao: NoteDao,
    mentionDao: MentionDao,
    listeners: Set<@JvmSuppressWildcards IndexListener>,
    private val settings: SettingsRepository
) {
    val indexer = Indexer(noteDao, mentionDao, listeners)

    val hasFolder: Flow<Boolean> = provider.store.map { it != null }

    val progress: StateFlow<IndexProgress> get() = indexer.progress

    private fun store(): NoteStore = provider.store.value ?: throw StoreException("No notes folder is chosen.")

    val notes: Flow<List<NoteMeta>> = combine(noteDao.observeAll(), noteDao.observeTags()) { list, tags ->
        val byPath = tags.groupBy({ it.path }, { it.tag })
        list.map { it.toMeta(byPath[it.path].orEmpty()) }
    }

    val pinned: Flow<List<NoteMeta>> = noteDao.observePinned().map { l -> l.map { it.toMeta() } }

    fun recent(limit: Int): Flow<List<NoteMeta>> = noteDao.observeRecent(limit).map { l -> l.map { it.toMeta() } }

    val tagCounts: Flow<List<TagCount>> = noteDao.observeTagCounts()

    val noteCount: Flow<Int> = noteDao.observeCount()

    fun observeNote(path: String): Flow<NoteMeta?> = noteDao.observe(path).map { it?.toMeta() }

    /** The notes as a tree, sorted. Empty folders show too. */
    fun tree(sort: NoteSort): Flow<FolderNode> = combine(notes, indexer.folders) { all, folders -> buildTree(all, folders, sort) }

    fun sorted(list: List<NoteMeta>, sort: NoteSort): List<NoteMeta> = when (sort) {
        NoteSort.NAME -> list.sortedWith(compareByDescending<NoteMeta> { it.pinned }.thenBy { it.title.lowercase() })
        NoteSort.MODIFIED_NEWEST -> list.sortedWith(compareByDescending<NoteMeta> { it.pinned }.thenByDescending { it.modifiedAt })
        NoteSort.MODIFIED_OLDEST -> list.sortedWith(compareByDescending<NoteMeta> { it.pinned }.thenBy { it.modifiedAt })
        NoteSort.CREATED_NEWEST -> list.sortedWith(compareByDescending<NoteMeta> { it.pinned }.thenByDescending { it.modifiedAt })
    }

    private fun buildTree(all: List<NoteMeta>, folders: List<String>, sort: NoteSort): FolderNode {
        val allFolders = (folders + all.map { it.folder }.filter { it.isNotEmpty() }.flatMap { ancestors(it) }).toSortedSet()
        fun node(path: String): FolderNode {
            val childFolders = allFolders.filter { NoteStore.parentOf(it) == path && it != path }
            return FolderNode(
                path = path,
                name = path.substringAfterLast('/'),
                folders = childFolders.map(::node).sortedBy { it.name.lowercase() },
                notes = sorted(all.filter { it.folder == path }, sort)
            )
        }
        return node("")
    }

    private fun ancestors(path: String): List<String> {
        val parts = path.split('/')
        return parts.indices.map { parts.subList(0, it + 1).joinToString("/") }
    }

    /** Notes that link to [path] by its file name or its title. */
    fun backlinks(path: String): Flow<List<NoteMeta>> = noteDao.observe(path).flatMapLatest { note ->
        if (note == null) {
            flowOf(emptyList())
        } else {
            val keys = listOf(path.substringAfterLast('/').substringBeforeLast('.'), note.title, path.substringBeforeLast('.')).map {
                it.lowercase()
            }.distinct()
            combine(noteDao.observeLinksTo(keys), notes) { links: List<LinkEntity>, all ->
                val from = links.map { it.fromPath }.toSet() - path
                all.filter { it.path in from }
            }
        }
    }

    /** Finds the note that a wikilink names. It matches the file name first, then the title. */
    suspend fun resolveLink(target: String): String? {
        val t = target.trim().lowercase()
        val all = noteDao.all()
        return all.firstOrNull { it.path.substringBeforeLast('.').lowercase() == t }?.path
            ?: all.firstOrNull { it.path.substringAfterLast('/').substringBeforeLast('.').lowercase() == t }?.path
            ?: all.firstOrNull { it.title.lowercase() == t }?.path
    }

    suspend fun scan(): ScanReport? {
        val store = provider.store.value ?: return null
        val report = indexer.scan(store)
        if (settings.current().extractionVersion < EXTRACTION_VERSION) {
            indexer.reextractAll(store)
            settings.update { it.copy(extractionVersion = EXTRACTION_VERSION) }
        }
        return report
    }

    /** Scans all notes for dates again, for example after the user changed the date order. */
    suspend fun reextractAll() {
        provider.store.value?.let { indexer.reextractAll(it) }
    }

    suspend fun read(path: String): NoteContent {
        val s = store()
        val text = s.read(path)
        val stat = s.stat(path)
        return NoteContent(path, text, NoteParser.hash(text), stat?.modifiedAt ?: 0)
    }

    /**
     * Saves the note. [baseHash] is the hash of the text that the editor loaded.
     * If the file on disk has a different hash, the result is a conflict and nothing is written.
     */
    suspend fun save(path: String, text: String, baseHash: String?, force: Boolean = false): SaveResult {
        val s = store()
        if (!force && baseHash != null) {
            val current = runCatching { s.read(path) }.getOrNull()
            if (current != null) {
                val h = NoteParser.hash(current)
                if (h != baseHash && h != NoteParser.hash(text)) {
                    return SaveResult.Conflict(NoteContent(path, current, h, s.stat(path)?.modifiedAt ?: 0))
                }
            }
        }
        val file = s.write(path, text)
        indexer.indexAfterWrite(file, text)
        return SaveResult.Saved(NoteContent(path, text, NoteParser.hash(text), file.modifiedAt))
    }

    /** Creates a note and returns its path. It adds " 2", " 3" to the name when the name is taken. */
    suspend fun create(folder: String, name: String, text: String = ""): String {
        val s = store()
        val base = sanitize(name).ifEmpty { "Untitled" }.removeSuffix(".md")
        val path = unique(s, folder, base, ".md")
        val body = text.ifEmpty { "# $base\n\n" }
        val file = s.write(path, body)
        indexer.indexAfterWrite(file, body)
        return path
    }

    suspend fun createFolder(parent: String, name: String): String {
        val s = store()
        val path = unique(s, parent, sanitize(name).ifEmpty { "Folder" }, "")
        s.createFolder(path)
        indexer.addFolder(path)
        return path
    }

    suspend fun rename(path: String, newName: String): String {
        val isNote = NoteStore.isNoteFile(path)
        val clean = sanitize(newName).removeSuffix(".md")
        val target = NoteStore.join(NoteStore.parentOf(path), if (isNote) "$clean.md" else clean)
        return move(path, target)
    }

    /** Moves a note or a folder. Pins, block times and mentions go with it. */
    suspend fun move(from: String, to: String): String {
        if (from == to) return to
        val s = store()
        val stat = s.stat(from) ?: throw StoreException("It does not exist: $from")
        s.move(from, to)
        if (stat.isFolder) {
            indexer.moveFolderInIndex(from, to)
        } else {
            indexer.moveInIndex(from, to)
            val text = s.read(to)
            indexer.indexAfterWrite(s.stat(to) ?: StoredFile(to, false, stat.modifiedAt, stat.size), text)
        }
        return to
    }

    /** Moves a note or folder to the trash folder in the notes folder. */
    suspend fun trash(path: String) {
        val s = store()
        val stat = s.stat(path) ?: return
        val target = uniquePath(s, NoteStore.join(NoteStore.TRASH, path))
        s.move(path, target)
        if (stat.isFolder) {
            noteDao.all().filter { it.path.startsWith("$path/") }.forEach { indexer.remove(it.path) }
            indexer.setFolders(indexer.folders.value.filterNot { it == path || it.startsWith("$path/") })
        } else {
            indexer.remove(path)
        }
    }

    suspend fun trashItems(): List<TrashItem> {
        val s = store()
        val all = s.scan(includeHidden = setOf(NoteStore.TRASH)).filter { it.path.startsWith(NoteStore.TRASH + "/") }
        // A top-level item in the trash is one that the user deleted.
        return all.filter {
            NoteStore.parentOf(it.path) == NoteStore.TRASH ||
                (!it.isFolder && all.none { f -> f.isFolder && it.path.startsWith(f.path + "/") })
        }
            .map { TrashItem(it.path, it.path.removePrefix(NoteStore.TRASH + "/"), it.modifiedAt) }
            .sortedByDescending { it.modifiedAt }
    }

    suspend fun restore(item: TrashItem): String {
        val s = store()
        val target = uniquePath(s, item.originalPath)
        s.move(item.trashPath, target)
        scan()
        return target
    }

    suspend fun deleteForever(item: TrashItem) = store().delete(item.trashPath)

    suspend fun emptyTrash() {
        val s = store()
        if (s.stat(NoteStore.TRASH) != null) s.delete(NoteStore.TRASH)
    }

    suspend fun setPinned(path: String, pinned: Boolean) = noteDao.setPinned(path, pinned)

    suspend fun allTags(): List<String> = noteDao.allTags()

    /** Searches titles and text. Each word is a prefix match. */
    suspend fun search(query: String, limit: Int = 100): List<SearchHit> {
        val words = query.trim().split(Regex("\\s+")).map { w -> w.filter { it.isLetterOrDigit() } }.filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val fts = words.joinToString(" ") { "$it*" }
        val rows = runCatching { noteDao.search(fts, limit) }.getOrDefault(emptyList())
        val metas = noteDao.all().associateBy { it.path }
        return rows.mapNotNull { r ->
            val meta = metas[r.path]?.toMeta() ?: return@mapNotNull null
            val (snippet, ranges) = parseSnippet(r.snippet)
            SearchHit(meta, snippet, ranges)
        }.sortedByDescending { hit -> words.count { hit.note.title.contains(it, ignoreCase = true) } }
    }

    private fun parseSnippet(raw: String): Pair<String, List<IntRange>> {
        val sb = StringBuilder()
        val ranges = ArrayList<IntRange>()
        var i = 0
        var open = -1
        while (i < raw.length) {
            when {
                raw.startsWith("[[[", i) -> {
                    open = sb.length
                    i += 3
                }

                raw.startsWith("]]]", i) -> {
                    if (open >= 0 && sb.length > open) ranges += open until sb.length
                    open = -1
                    i += 3
                }

                else -> {
                    sb.append(if (raw[i] == '\n') ' ' else raw[i])
                    i++
                }
            }
        }
        return sb.toString() to ranges
    }

    /** Adds [line] to the end of the note at [path]. It creates the note when it does not exist. */
    suspend fun append(path: String, line: String, header: String? = null): String {
        val s = store()
        val existing = runCatching { s.read(path) }.getOrNull()
        val text = when {
            existing == null -> (header?.let { "$it\n\n" } ?: "") + line + "\n"
            existing.isEmpty() || existing.endsWith("\n") -> existing + line + "\n"
            else -> existing + "\n" + line + "\n"
        }
        val file = s.write(path, text)
        indexer.indexAfterWrite(file, text)
        return path
    }

    /**
     * Uses the folder that the user picked. With [newFolderName], it creates that folder inside the picked one first.
     * The caller must take the persistable permission before it calls this function.
     */
    suspend fun setRoot(treeUri: String, newFolderName: String? = null) {
        var uri = treeUri
        if (!newFolderName.isNullOrBlank()) {
            val base = provider.open(treeUri) ?: throw StoreException("The app cannot use this folder.")
            val name = sanitize(newFolderName)
            base.createFolder(name)
            uri = treeUri + "#sub=" + android.net.Uri.encode(name)
        }
        if (provider.open(uri) == null) throw StoreException("The app cannot use this folder.")
        settings.update { it.copy(notesRootUri = uri) }
    }

    suspend fun folderName(): String? = provider.displayName(settings.current().notesRootUri)

    private fun sanitize(name: String) = name.trim().replace(
        Regex("""[\\/:*?"<>|\n\r\t]"""),
        " "
    ).replace(Regex("\\s+"), " ").trim().trimStart('.')

    private suspend fun unique(s: NoteStore, folder: String, base: String, ext: String): String {
        var n = 1
        while (true) {
            val name = if (n == 1) "$base$ext" else "$base $n$ext"
            val p = NoteStore.join(folder, name)
            if (s.stat(p) == null) return p
            n++
        }
    }

    private suspend fun uniquePath(s: NoteStore, path: String): String {
        if (s.stat(path) == null) return path
        val folder = NoteStore.parentOf(path)
        val name = path.substringAfterLast('/')
        val ext = if (NoteStore.isNoteFile(name)) "." + name.substringAfterLast('.') else ""
        return unique(s, folder, name.removeSuffix(ext), ext)
    }
}

/** Raise this number when the date finder changes in a way that needs a new scan of all notes. */
const val EXTRACTION_VERSION = 1

internal fun NoteEntity.toMeta(tags: List<String> = emptyList()) = NoteMeta(
    path = path,
    title = title,
    modifiedAt = modifiedAt,
    sizeBytes = sizeBytes,
    contentHash = contentHash,
    pinned = pinned,
    tags = tags
)
