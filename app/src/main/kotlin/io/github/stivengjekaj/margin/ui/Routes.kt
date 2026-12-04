package io.github.stivengjekaj.margin.ui

import kotlinx.serialization.Serializable

/** The destinations of the app. Each one is a type-safe route. */
object Routes {
    @Serializable data object Dashboard

    @Serializable data object Notes

    @Serializable data object Calendar

    @Serializable data object Settings

    /** [offset] is a character offset to open at, or -1. */
    @Serializable data class Editor(val path: String, val offset: Int = -1)

    /** [query] fills the search field, for example with a tag. */
    @Serializable data class Search(val query: String = "")

    @Serializable data object Trash

    @Serializable data object Inbox

    @Serializable data object BatteryGuide

    /** The empty detail pane of the notes on a wide screen. */
    @Serializable data object NoNoteOpen
}
