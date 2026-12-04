package io.github.stivengjekaj.margin.core.theme

import androidx.compose.ui.text.font.FontFamily

/** The open-licensed fonts that the app ships. */
object BundledFonts {
    data class Entry(val id: String, val displayName: String, val family: FontFamily, val license: String)

    val entries: List<Entry> = emptyList()

    fun family(id: String): FontFamily? = entries.firstOrNull { it.id == id }?.family
}
