package io.github.stivengjekaj.margin.core.data.storage

/**
 * A [NoteStore] on a subfolder of another store.
 * The app uses it when the user picks a place and asks for a new folder in it.
 */
class SubfolderNoteStore(private val parent: NoteStore, private val prefix: String) : NoteStore {
    init {
        NoteStore.checkPath(prefix)
    }

    private fun full(path: String) = if (path.isEmpty()) prefix else "$prefix/$path"

    private fun rel(path: String) = path.removePrefix("$prefix/")

    override suspend fun scan(includeHidden: Set<String>): List<StoredFile> =
        parent.scan(includeHidden).filter { it.path.startsWith("$prefix/") }.map { it.copy(path = rel(it.path)) }

    override suspend fun stat(path: String) = parent.stat(full(path))?.let { it.copy(path = path) }

    override suspend fun read(path: String) = parent.read(full(path))

    override suspend fun write(path: String, text: String) = parent.write(full(path), text).copy(path = path)

    override suspend fun createFolder(path: String) = parent.createFolder(full(path))

    override suspend fun move(from: String, to: String) = parent.move(full(from), full(to))

    override suspend fun delete(path: String) = parent.delete(full(path))

    override suspend fun recover() = parent.recover()
}
