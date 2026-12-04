package io.github.stivengjekaj.margin.core.model

/** One note file in the index. The path is relative to the notes folder and uses "/". */
data class NoteMeta(
    val path: String,
    val title: String,
    val modifiedAt: Long,
    val sizeBytes: Long,
    val contentHash: String,
    val pinned: Boolean,
    val tags: List<String> = emptyList()
) {
    val name: String get() = path.substringAfterLast('/')
    val folder: String get() = path.substringBeforeLast('/', missingDelimiterValue = "")
}

/** One folder in the notes tree. */
data class FolderNode(
    val path: String,
    val name: String,
    val folders: List<FolderNode>,
    val notes: List<NoteMeta>
)

/** One full-text search hit. Ranges are offsets into [snippet] that match the query. */
data class SearchHit(
    val note: NoteMeta,
    val snippet: String,
    val matches: List<IntRange>
)

/** A link between two notes. */
data class NoteLink(val fromPath: String, val target: String, val resolvedPath: String?)

/** The order of notes in the file browser. */
@kotlinx.serialization.Serializable
enum class NoteSort { NAME, MODIFIED_NEWEST, MODIFIED_OLDEST, CREATED_NEWEST }

/** The progress of a scan of the notes folder. */
data class IndexProgress(val running: Boolean, val done: Int, val total: Int) {
    companion object {
        val Idle = IndexProgress(running = false, done = 0, total = 0)
    }
}
