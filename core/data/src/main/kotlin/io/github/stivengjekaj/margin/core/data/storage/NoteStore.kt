package io.github.stivengjekaj.margin.core.data.storage

/** One file or folder in the notes folder. The path is relative and uses "/". */
data class StoredFile(
    val path: String,
    val isFolder: Boolean,
    val modifiedAt: Long,
    val size: Long,
) {
    val name: String get() = path.substringAfterLast('/')
}

/**
 * The files are the source of truth. This interface reads and writes them.
 * All paths are relative to the root of the notes folder.
 */
interface NoteStore {
    /** Lists all Markdown files and folders. It skips folders whose name starts with a dot, except [includeHidden]. */
    suspend fun scan(includeHidden: Set<String> = emptySet()): List<StoredFile>

    suspend fun stat(path: String): StoredFile?

    suspend fun read(path: String): String

    /** Writes the file in a crash-safe way. It creates the parent folders. */
    suspend fun write(path: String, text: String): StoredFile

    suspend fun createFolder(path: String)

    /** Moves or renames a file or a folder. It fails if [to] exists. */
    suspend fun move(from: String, to: String)

    /** Deletes a file or a folder permanently. */
    suspend fun delete(path: String)

    /** Finishes or rolls back a write that a crash stopped. */
    suspend fun recover()

    companion object {
        const val TRASH = ".trash"
        const val TMP_SUFFIX = ".margin-tmp"
        const val BAK_SUFFIX = ".margin-bak"

        fun isNoteFile(name: String) = name.endsWith(".md", ignoreCase = true) || name.endsWith(".markdown", ignoreCase = true)

        fun parentOf(path: String) = path.substringBeforeLast('/', missingDelimiterValue = "")

        fun join(parent: String, name: String) = if (parent.isEmpty()) name else "$parent/$name"

        /** Refuses paths that try to leave the root, and empty names. */
        fun checkPath(path: String) {
            require(path.isNotBlank()) { "The path is empty." }
            require(path.split('/').none { it == ".." || it == "." || it.isEmpty() }) { "The path is not valid: $path" }
        }
    }
}

class StoreException(message: String, cause: Throwable? = null) : Exception(message, cause)
