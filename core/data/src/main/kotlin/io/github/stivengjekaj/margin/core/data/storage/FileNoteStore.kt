package io.github.stivengjekaj.margin.core.data.storage

import io.github.stivengjekaj.margin.core.data.storage.NoteStore.Companion.BAK_SUFFIX
import io.github.stivengjekaj.margin.core.data.storage.NoteStore.Companion.TMP_SUFFIX
import io.github.stivengjekaj.margin.core.data.storage.NoteStore.Companion.checkPath
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A [NoteStore] on a normal folder. Tests use it, and it works for any folder that the app can read. */
class FileNoteStore(private val root: File) : NoteStore {
    private fun file(path: String) = File(root, path)

    override suspend fun scan(includeHidden: Set<String>): List<StoredFile> = withContext(Dispatchers.IO) {
        val out = ArrayList<StoredFile>()
        fun walk(dir: File, rel: String) {
            val children = dir.listFiles() ?: return
            for (f in children) {
                val p = NoteStore.join(rel, f.name)
                if (f.isDirectory) {
                    if (f.name.startsWith(".") && f.name !in includeHidden) continue
                    out += StoredFile(p, true, f.lastModified(), 0)
                    walk(f, p)
                } else if (NoteStore.isNoteFile(f.name)) {
                    out += StoredFile(p, false, f.lastModified(), f.length())
                }
            }
        }
        walk(root, "")
        out
    }

    override suspend fun stat(path: String): StoredFile? = withContext(Dispatchers.IO) {
        val f = file(path)
        if (!f.exists()) null else StoredFile(path, f.isDirectory, f.lastModified(), if (f.isFile) f.length() else 0)
    }

    override suspend fun read(path: String): String = withContext(Dispatchers.IO) {
        checkPath(path)
        val f = file(path)
        if (!f.isFile) throw StoreException("The note does not exist: $path")
        f.readText(Charsets.UTF_8)
    }

    override suspend fun write(path: String, text: String): StoredFile = withContext(Dispatchers.IO) {
        checkPath(path)
        val target = file(path)
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + TMP_SUFFIX)
        FileOutputStream(tmp).use {
            it.write(text.toByteArray(Charsets.UTF_8))
            it.fd.sync()
        }
        val bak = File(target.parentFile, target.name + BAK_SUFFIX)
        if (target.exists() && !target.renameTo(bak)) throw StoreException("Cannot replace $path")
        if (!tmp.renameTo(target)) {
            bak.renameTo(target)
            throw StoreException("Cannot write $path")
        }
        bak.delete()
        StoredFile(path, false, target.lastModified(), target.length())
    }

    override suspend fun createFolder(path: String): Unit = withContext(Dispatchers.IO) {
        checkPath(path)
        file(path).mkdirs()
    }

    override suspend fun move(from: String, to: String): Unit = withContext(Dispatchers.IO) {
        checkPath(from)
        checkPath(to)
        val src = file(from)
        val dst = file(to)
        if (!src.exists()) throw StoreException("It does not exist: $from")
        if (dst.exists()) throw StoreException("It exists already: $to")
        dst.parentFile?.mkdirs()
        if (!src.renameTo(dst)) throw StoreException("Cannot move $from")
    }

    override suspend fun delete(path: String): Unit = withContext(Dispatchers.IO) {
        checkPath(path)
        file(path).deleteRecursively()
    }

    override suspend fun recover(): Unit = withContext(Dispatchers.IO) {
        root.walkTopDown().filter { it.isFile }.toList().forEach { f ->
            when {
                f.name.endsWith(BAK_SUFFIX) -> {
                    val target = File(f.parentFile, f.name.removeSuffix(BAK_SUFFIX))
                    val tmp = File(f.parentFile, target.name + TMP_SUFFIX)
                    if (!target.exists()) {
                        // The crash came after the backup and before the new file. Keep the complete new file if there is one.
                        if (tmp.exists() && tmp.length() > 0) tmp.renameTo(target) else f.renameTo(target)
                    }
                    if (f.exists()) f.delete()
                }

                f.name.endsWith(TMP_SUFFIX) -> {
                    val target = File(f.parentFile, f.name.removeSuffix(TMP_SUFFIX))
                    if (target.exists()) f.delete() else f.renameTo(target)
                }
            }
        }
    }
}
