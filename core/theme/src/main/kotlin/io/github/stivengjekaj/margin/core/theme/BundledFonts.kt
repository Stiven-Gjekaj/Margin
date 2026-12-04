package io.github.stivengjekaj.margin.core.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/** The open-licensed fonts that the app ships. The licenses are in `assets/licenses/`. */
@OptIn(ExperimentalTextApi::class)
object BundledFonts {
    data class Entry(val id: String, val displayName: String, val family: FontFamily, val license: String, val mono: Boolean = false)

    /** A variable font file gives each weight through a variation setting. */
    private fun variable(res: Int): FontFamily = FontFamily(
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { w ->
            Font(res, w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
        }
    )

    val entries: List<Entry> = listOf(
        Entry("inter", "Inter", variable(R.font.inter), "inter-OFL.txt"),
        Entry("lora", "Lora", variable(R.font.lora), "lora-OFL.txt"),
        Entry("nunito", "Nunito", variable(R.font.nunito), "nunito-OFL.txt"),
        Entry("fraunces", "Fraunces", variable(R.font.fraunces), "fraunces-OFL.txt"),
        Entry("space_grotesk", "Space Grotesk", variable(R.font.space_grotesk), "spacegrotesk-OFL.txt"),
        Entry(
            "atkinson",
            "Atkinson Hyperlegible",
            FontFamily(Font(R.font.atkinson_regular, FontWeight.Normal), Font(R.font.atkinson_bold, FontWeight.Bold)),
            "atkinsonhyperlegible-OFL.txt"
        ),
        Entry("jetbrains_mono", "JetBrains Mono", variable(R.font.jetbrains_mono), "jetbrainsmono-OFL.txt", mono = true),
        Entry(
            "plex_mono",
            "IBM Plex Mono",
            FontFamily(Font(R.font.plex_mono_regular, FontWeight.Normal), Font(R.font.plex_mono_bold, FontWeight.Bold)),
            "ibmplexmono-OFL.txt",
            mono = true
        )
    )

    fun family(id: String): FontFamily? = entries.firstOrNull { it.id == id }?.family
}
