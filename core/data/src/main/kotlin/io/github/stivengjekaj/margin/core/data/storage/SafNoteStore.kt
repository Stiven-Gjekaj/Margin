package io.github.stivengjekaj.margin.core.data.storage

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import io.github.stivengjekaj.margin.core.data.storage.NoteStore.Companion.BAK_SUFFIX
import io.github.stivengjekaj.margin.core.data.storage.NoteStore.Companion.TMP_SUFFIX
import io.github.stivengjekaj.margin.core.data.storage.NoteStore.Companion.checkPath
import java.io.FileNotFoundException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * A [NoteStore] on a folder from the Storage Access Framework.
 * It uses DocumentsContract queries directly, because DocumentFile is slow for large trees.
 */
class SafNoteStore(
    private val resolver: ContentResolver,
    private val treeUri: Uri
) : NoteStore {
    private val rootId: String = DocumentsContract.getTreeDocumentId(treeUri)
    private val ids = ConcurrentHashMap<String, String>()
    private val writeLock = Mutex()

    private data class Child(val id: String, val name: String, val mime: String, val modified: Long, val size: Long) {
        val isFolder get() = mime == Document.MIME_TYPE_DIR
    }

    private fun docUri(id: String): Uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)

    private fun children(parentId: String): List<Child> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val cols = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_SIZE
        )
        val out = ArrayList<Child>()
        resolver.query(uri, cols, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                out += Child(
                    id = c.getString(0),
                    name = c.getString(1) ?: continue,
                    mime = c.getString(2) ?: "",
                    modified = if (c.isNull(3)) 0 else c.getLong(3),
                    size = if (c.isNull(4)) 0 else c.getLong(4)
                )
            }
        }
        return out
    }

    /** Finds the document id of [path]. Returns null when it does not exist. */
    private fun resolve(path: String): String? {
        if (path.isEmpty()) return rootId
        ids[path]?.let { id ->
            // The cache can be old after an external change. Check that the id is still there.
            if (runCatching { exists(id) }.getOrDefault(false)) return id
            ids.remove(path)
        }
        var parentId = rootId
        var rel = ""
        for (part in path.split('/')) {
            rel = NoteStore.join(rel, part)
            val child = children(parentId).firstOrNull { it.name == part } ?: return null
            ids[rel] = child.id
            parentId = child.id
        }
        return parentId
    }

    private fun exists(id: String): Boolean =
        resolver.query(docUri(id), arrayOf(Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { it.count > 0 } ?: false

    private fun ensureFolder(path: String): String {
        if (path.isEmpty()) return rootId
        resolve(path)?.let { return it }
        val parentId = ensureFolder(NoteStore.parentOf(path))
        val name = path.substringAfterLast('/')
        val uri = DocumentsContract.createDocument(resolver, docUri(parentId), Document.MIME_TYPE_DIR, name)
            ?: throw StoreException("Cannot create the folder $path")
        val id = DocumentsContract.getDocumentId(uri)
        ids[path] = id
        return id
    }

    override suspend fun scan(includeHidden: Set<String>): List<StoredFile> = withContext(Dispatchers.IO) {
        val out = ArrayList<StoredFile>()
        fun walk(parentId: String, rel: String) {
            for (c in children(parentId)) {
                val p = NoteStore.join(rel, c.name)
                if (c.isFolder) {
                    if (c.name.startsWith(".") && c.name !in includeHidden) continue
                    ids[p] = c.id
                    out += StoredFile(p, true, c.modified, 0)
                    walk(c.id, p)
                } else if (NoteStore.isNoteFile(c.name)) {
                    ids[p] = c.id
                    out += StoredFile(p, false, c.modified, c.size)
                }
            }
        }
        walk(rootId, "")
        out
    }

    override suspend fun stat(path: String): StoredFile? = withContext(Dispatchers.IO) {
        val id = resolve(path) ?: return@withContext null
        val cols = arrayOf(Document.COLUMN_MIME_TYPE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_SIZE)
        resolver.query(docUri(id), cols, null, null, null)?.use { c ->
            if (!c.moveToFirst()) return@use null
            StoredFile(
                path = path,
                isFolder = c.getString(0) == Document.MIME_TYPE_DIR,
                modifiedAt = if (c.isNull(1)) 0 else c.getLong(1),
                size = if (c.isNull(2)) 0 else c.getLong(2)
            )
        }
    }

    override suspend fun read(path: String): String = withContext(Dispatchers.IO) {
        checkPath(path)
        val id = resolve(path) ?: throw StoreException("The note does not exist: $path")
        try {
            resolver.openInputStream(docUri(id))?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: throw StoreException("Cannot open $path")
        } catch (e: FileNotFoundException) {
            ids.remove(path)
            throw StoreException("The note does not exist: $path", e)
        }
    }

    /**
     * Writes in three steps, so that a crash never leaves a half-written note:
     * 1. Write the new text to "name.margin-tmp".
     * 2. Rename the old file to "name.margin-bak".
     * 3. Rename the temporary file to the real name, then delete the backup.
     * [recover] completes or rolls back these steps after a crash.
     */
    override suspend fun write(path: String, text: String): StoredFile = withContext(Dispatchers.IO) {
        checkPath(path)
        writeLock.withLock {
            val parent = NoteStore.parentOf(path)
            val name = path.substringAfterLast('/')
            val parentId = ensureFolder(parent)
            val tmpName = name + TMP_SUFFIX
            val bakName = name + BAK_SUFFIX
            // A file from an old crash can block the names.
            children(parentId).filter { it.name == tmpName || it.name == bakName }.forEach {
                DocumentsContract.deleteDocument(resolver, docUri(it.id))
            }
            val tmpUri = DocumentsContract.createDocument(resolver, docUri(parentId), "application/octet-stream", tmpName)
                ?: throw StoreException("Cannot write $path")
            resolver.openOutputStream(tmpUri, "wt")?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw StoreException("Cannot write $path")

            val oldId = resolve(path)
            if (oldId != null) {
                DocumentsContract.renameDocument(resolver, docUri(oldId), bakName) ?: throw StoreException("Cannot replace $path")
            }
            val finalUri = DocumentsContract.renameDocument(resolver, tmpUri, name)
            if (finalUri == null) {
                // Put the old file back.
                children(parentId).firstOrNull {
                    it.name == bakName
                }?.let { DocumentsContract.renameDocument(resolver, docUri(it.id), name) }
                throw StoreException("Cannot write $path")
            }
            ids[path] = DocumentsContract.getDocumentId(finalUri)
            children(parentId).firstOrNull { it.name == bakName }?.let { DocumentsContract.deleteDocument(resolver, docUri(it.id)) }
            stat(path) ?: StoredFile(path, false, System.currentTimeMillis(), text.length.toLong())
        }
    }

    override suspend fun createFolder(path: String): Unit = withContext(Dispatchers.IO) {
        checkPath(path)
        ensureFolder(path)
    }

    override suspend fun move(from: String, to: String): Unit = withContext(Dispatchers.IO) {
        checkPath(from)
        checkPath(to)
        writeLock.withLock {
            val id = resolve(from) ?: throw StoreException("It does not exist: $from")
            if (resolve(to) != null) throw StoreException("It exists already: $to")
            val fromParent = NoteStore.parentOf(from)
            val toParent = NoteStore.parentOf(to)
            var uri = docUri(id)
            if (fromParent != toParent) {
                val srcParentId = resolve(fromParent) ?: rootId
                val dstParentId = ensureFolder(toParent)
                uri = DocumentsContract.moveDocument(resolver, uri, docUri(srcParentId), docUri(dstParentId))
                    ?: throw StoreException("Cannot move $from")
            }
            val newName = to.substringAfterLast('/')
            if (newName != from.substringAfterLast('/')) {
                uri = DocumentsContract.renameDocument(resolver, uri, newName) ?: throw StoreException("Cannot rename $from")
            }
            ids.keys.filter { it == from || it.startsWith("$from/") }.forEach { ids.remove(it) }
            ids[to] = DocumentsContract.getDocumentId(uri)
        }
    }

    override suspend fun delete(path: String): Unit = withContext(Dispatchers.IO) {
        checkPath(path)
        val id = resolve(path) ?: return@withContext
        DocumentsContract.deleteDocument(resolver, docUri(id))
        ids.keys.filter { it == path || it.startsWith("$path/") }.forEach { ids.remove(it) }
    }

    override suspend fun recover(): Unit = withContext(Dispatchers.IO) {
        fun walk(parentId: String) {
            val kids = children(parentId)
            for (c in kids) {
                if (c.isFolder) {
                    if (!c.name.startsWith(".")) walk(c.id)
                    continue
                }
                if (c.name.endsWith(BAK_SUFFIX)) {
                    val real = c.name.removeSuffix(BAK_SUFFIX)
                    val target = kids.firstOrNull { it.name == real }
                    val tmp = kids.firstOrNull { it.name == real + TMP_SUFFIX }
                    if (target == null) {
                        if (tmp != null && tmp.size > 0) {
                            DocumentsContract.renameDocument(resolver, docUri(tmp.id), real)
                            DocumentsContract.deleteDocument(resolver, docUri(c.id))
                        } else {
                            DocumentsContract.renameDocument(resolver, docUri(c.id), real)
                        }
                    } else {
                        DocumentsContract.deleteDocument(resolver, docUri(c.id))
                    }
                } else if (c.name.endsWith(TMP_SUFFIX)) {
                    val real = c.name.removeSuffix(TMP_SUFFIX)
                    val hasBak = kids.any { it.name == real + BAK_SUFFIX }
                    if (hasBak) continue
                    if (kids.any { it.name == real }) {
                        DocumentsContract.deleteDocument(resolver, docUri(c.id))
                    } else {
                        DocumentsContract.renameDocument(resolver, docUri(c.id), real)
                    }
                }
            }
        }
        runCatching { walk(rootId) }
    }
}
