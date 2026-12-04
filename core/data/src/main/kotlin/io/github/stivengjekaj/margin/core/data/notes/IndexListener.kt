package io.github.stivengjekaj.margin.core.data.notes

/** Other parts of the app listen to the index through this interface. The mention finder is one listener. */
interface IndexListener {
    /** [blocks] holds all blocks of the note. The changed ones have [TrackedBlock.changed] true. */
    suspend fun onNoteIndexed(path: String, text: String, blocks: List<TrackedBlock>)

    suspend fun onNoteRemoved(path: String)

    suspend fun onNoteMoved(from: String, to: String)
}
