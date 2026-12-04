package io.github.stivengjekaj.margin.core.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import java.io.File

/** Turns a [FontRef] into a Compose font family. */
@Immutable
class FontResolver(private val importedFontDir: File?) {
    fun resolve(ref: FontRef): FontFamily = when (ref) {
        is FontRef.System -> when (ref.family) {
            "serif" -> FontFamily.Serif
            "mono" -> FontFamily.Monospace
            "cursive" -> FontFamily.Cursive
            else -> FontFamily.SansSerif
        }

        is FontRef.Bundled -> BundledFonts.family(ref.id) ?: FontFamily.SansSerif

        is FontRef.Imported -> {
            val file = importedFontDir?.let { File(it, ref.fileName) }
            if (file != null && file.isFile) {
                runCatching { FontFamily(Font(file, FontWeight.Normal)) }.getOrDefault(FontFamily.SansSerif)
            } else {
                FontFamily.SansSerif
            }
        }
    }

    override fun equals(other: Any?): Boolean = other is FontResolver && other.importedFontDir == importedFontDir

    override fun hashCode(): Int = importedFontDir?.hashCode() ?: 0

    companion object {
        val Default = FontResolver(null)
    }
}
