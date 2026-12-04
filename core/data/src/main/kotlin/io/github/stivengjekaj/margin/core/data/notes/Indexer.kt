package io.github.stivengjekaj.margin.core.data.notes

import io.github.stivengjekaj.margin.core.data.db.BlockEntity
import io.github.stivengjekaj.margin.core.data.db.MentionDao
import io.github.stivengjekaj.margin.core.data.db.NoteDao
import io.github.stivengjekaj.margin.core.data.db.NoteEntity
import io.github.stivengjekaj.margin.core.data.markdown.NoteParser
import io.github.stivengjekaj.margin.core.data.storage.NoteStore
import io.github.stivengjekaj.margin.core.data.storage.StoredFile
import io.github.stivengjekaj.margin.core.model.IndexProgress
import io.github.stivengjekaj.margin.extraction.BlockSplitter
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The result of one scan. */
data class ScanReport(val added: Int, val changed: Int, val removed: Int, val moved: Int, val unchanged: Int)

/**
 * Keeps the Room index in step with the files.
 * The files are the source of truth. The index can always be built again from them.
 */
class Indexer(
    private val notes: NoteDao,
    private val mentions: MentionDao,
    private val listeners: Set<IndexListener>,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val lock = Mutex()
    private val _progress = MutableStateFlow(IndexProgress.Idle)
    val progress: StateFlow<IndexProgress> = _progress.asStateFlow()

    private val _folders = MutableStateFlow<List<String>>(emptyList())

    /** All folders from the last scan, also the empty ones. */
    val folders: StateFlow<List<String>> = _folders.asStateFlow()

    fun addFolder(path: String) {
        _folders.value = (_folders.value + path).distinct().sorted()
    }

    fun setFolders(paths: List<String>) {
        _folders.value = paths.distinct().sorted()
    }

    /** Scans all files. It reads only the files whose time or size changed. */
    suspend fun scan(store: NoteStore): ScanReport = lock.withLock {
        _progress.value = IndexProgress(running = true, done = 0, total = 0)
        try {
            store.recover()
            val files = store.scan()
            _folders.value = files.filter { it.isFolder }.map { it.path }.sorted()
            val notesOnDisk = files.filter { !it.isFolder }
            val known = notes.all().associateBy { it.path }
            val onDiskPaths = notesOnDisk.mapTo(HashSet()) { it.path }
            val gone = known.values.filter { it.path !in onDiskPaths }.toMutableList()
            val todo = notesOnDisk.filter { f ->
                val e = known[f.path]
                e == null || e.modifiedAt != f.modifiedAt || e.sizeBytes != f.size
            }
            var added = 0
            var changed = 0
            var moved = 0
            _progress.value = IndexProgress(running = true, done = 0, total = todo.size)
            todo.forEachIndexed { i, f ->
                val text = runCatching { store.read(f.path) }.getOrNull()
                if (text != null) {
                    val hash = NoteParser.hash(text)
                    val e = known[f.path]
                    when {
                        e != null && e.contentHash == hash -> notes.upsert(
                            e.copy(modifiedAt = f.modifiedAt, sizeBytes = f.size, indexedAt = clock())
                        )

                        e == null -> {
                            // A new path with the content of a missing path is a rename or a move.
                            val origin = gone.firstOrNull { it.contentHash == hash }
                            if (origin != null) {
                                gone.remove(origin)
                                moveInIndex(origin.path, f.path)
                                moved++
                                index(f, text, editedAt = f.modifiedAt)
                            } else {
                                added++
                                index(f, text, editedAt = f.modifiedAt)
                            }
                        }

                        else -> {
                            changed++
                            index(f, text, editedAt = f.modifiedAt)
                        }
                    }
                }
                _progress.value = IndexProgress(running = true, done = i + 1, total = todo.size)
            }
            gone.forEach { remove(it.path) }
            ScanReport(added, changed, gone.size, moved, notesOnDisk.size - todo.size)
        } finally {
            _progress.value = IndexProgress.Idle
        }
    }

    /** Indexes one note after the app wrote it. Changed blocks get the time [editedAt]. */
    suspend fun indexAfterWrite(file: StoredFile, text: String) = lock.withLock { index(file, text, clock()) }

    /**
     * Reads every note again and gives all blocks to the listeners as changed.
     * The app uses it when the date finder changes, for example a new version or a new date order.
     */
    suspend fun reextractAll(store: NoteStore) = lock.withLock {
        val files = store.scan().filter { !it.isFolder }
        _progress.value = IndexProgress(running = true, done = 0, total = files.size)
        try {
            files.forEachIndexed { i, f ->
                runCatching { store.read(f.path) }.getOrNull()?.let { index(f, it, f.modifiedAt, allChanged = true) }
                _progress.value = IndexProgress(running = true, done = i + 1, total = files.size)
            }
        } finally {
            _progress.value = IndexProgress.Idle
        }
    }

    private suspend fun index(file: StoredFile, text: String, editedAt: Long, allChanged: Boolean = false) {
        val parsed = NoteParser.parse(text, file.name)
        val old = notes.blocks(file.path).map { PreviousBlock(it.blockId, it.idx, it.hash, it.editedAt) }
        val tracked = BlockTracker.track(old, BlockSplitter.split(text), editedAt) { UUID.randomUUID().toString().take(12) }
        val existing = notes.get(file.path)
        val entity = NoteEntity(
            path = file.path,
            title = parsed.title,
            modifiedAt = file.modifiedAt,
            sizeBytes = file.size,
            contentHash = NoteParser.hash(text),
            pinned = existing?.pinned ?: false,
            createdAt = existing?.createdAt ?: file.modifiedAt,
            indexedAt = clock()
        )
        notes.replaceIndex(
            note = entity,
            body = parsed.body,
            tags = parsed.tags,
            links = parsed.links.map { it.lowercase() },
            blocks = tracked.map { BlockEntity(file.path, it.id, it.index, it.hash, it.start, it.end, it.kind.name, it.editedAt) }
        )
        val forListeners = if (allChanged) tracked.map { it.copy(changed = true) } else tracked
        listeners.forEach { it.onNoteIndexed(file.path, text, forListeners) }
    }

    suspend fun remove(path: String) {
        notes.removeAll(path)
        listeners.forEach { it.onNoteRemoved(path) }
    }

    /** Moves the index rows of a note to a new path. Pins and mentions go with it. */
    suspend fun moveInIndex(from: String, to: String) {
        val e = notes.get(from) ?: return
        notes.moveBlocks(from, to)
        notes.delete(from)
        notes.deleteFts(from)
        notes.deleteTags(from)
        notes.deleteLinks(from)
        notes.upsert(e.copy(path = to))
        mentions.moveNote(from, to)
        listeners.forEach { it.onNoteMoved(from, to) }
    }

    /** Moves every note under a folder. */
    suspend fun moveFolderInIndex(from: String, to: String) {
        notes.all().filter { it.path.startsWith("$from/") }.forEach { e ->
            moveInIndex(e.path, to + e.path.removePrefix(from))
        }
        _folders.value = _folders.value.map { if (it == from || it.startsWith("$from/")) to + it.removePrefix(from) else it }.sorted()
    }
}
