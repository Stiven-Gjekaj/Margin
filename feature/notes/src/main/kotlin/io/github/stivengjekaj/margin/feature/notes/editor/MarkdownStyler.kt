package io.github.stivengjekaj.margin.feature.notes.editor

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em

/** The colors and fonts that the live Markdown styling uses. They come from the theme. */
@Immutable
data class MarkdownColors(
    val text: Color,
    val muted: Color,
    val faint: Color,
    val accent: Color,
    val link: Color,
    val codeBackground: Color,
    val mention: Color,
    val headingFamily: FontFamily,
    val monoFamily: FontFamily,
    val baseSize: TextUnit
)

/** A highlighted range, such as a date mention. */
data class Highlight(val range: IntRange, val id: Long)

/**
 * Adds styles to Markdown text without changing a character, so offsets stay the same.
 * The editor uses it as a visual transformation.
 */
object MarkdownStyler {
    private val heading = Regex("""^(#{1,6})\s.*$""", RegexOption.MULTILINE)
    private val bold = Regex("""(\*\*|__)(?=\S)(.+?)(?<=\S)\1""")
    private val italic = Regex("""(?<![*_\w])([*_])(?=\S)(.+?)(?<=\S)\1(?![*_\w])""")
    private val strike = Regex("""~~(?=\S)(.+?)(?<=\S)~~""")
    private val inlineCode = Regex("""`[^`\n]+`""")
    private val link = Regex("""\[([^\]\n]+)]\(([^)\n]+)\)""")
    private val wikilink = Regex("""\[\[[^\[\]\n]+]]""")
    private val tag = Regex("""(?<![\p{L}\p{N}_#&/])#[\p{L}_][\p{L}\p{N}_\-/]*""")
    private val listMarker = Regex("""^\s*([-*+]|\d{1,3}[.)])\s""", RegexOption.MULTILINE)
    private val task = Regex("""^\s*[-*+]\s\[([ xX])]\s(.*)$""", RegexOption.MULTILINE)
    private val quote = Regex("""^\s*>.*$""", RegexOption.MULTILINE)
    private val fence =
        Regex("""^\s{0,3}(```|~~~)[^\n]*\n.*?(^\s{0,3}\1[^\n]*$|\z)""", setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL))
    private val frontMatter = Regex("""\A---\r?\n.*?\r?\n---[ \t]*(?=\r?\n|\z)""", RegexOption.DOT_MATCHES_ALL)
    private val hr = Regex("""^\s{0,3}([-*_])(\s*\1){2,}\s*$""", RegexOption.MULTILINE)

    private val headingScale = floatArrayOf(1.6f, 1.4f, 1.25f, 1.12f, 1.05f, 1f)

    fun style(text: String, c: MarkdownColors, highlights: List<Highlight> = emptyList()): AnnotatedString {
        val b = AnnotatedString.Builder(text)
        // Code ranges are styled once and skipped by the inline rules.
        val code = ArrayList<IntRange>()
        frontMatter.find(text)?.let { m ->
            b.addStyle(SpanStyle(color = c.faint, fontFamily = c.monoFamily), m.range.first, m.range.last + 1)
            code += m.range
        }
        fence.findAll(text).forEach { m ->
            b.addStyle(SpanStyle(fontFamily = c.monoFamily, background = c.codeBackground, color = c.text), m.range.first, m.range.last + 1)
            code += m.range
        }
        inlineCode.findAll(text).forEach { m ->
            if (code.none { m.range.first in it }) {
                b.addStyle(SpanStyle(fontFamily = c.monoFamily, background = c.codeBackground), m.range.first, m.range.last + 1)
                b.addStyle(SpanStyle(color = c.faint), m.range.first, m.range.first + 1)
                b.addStyle(SpanStyle(color = c.faint), m.range.last, m.range.last + 1)
                code += m.range
            }
        }
        fun free(r: IntRange) = code.none { it.first <= r.last && r.first <= it.last }

        heading.findAll(text).forEach { m ->
            if (!free(m.range)) return@forEach
            val level = m.groupValues[1].length
            val markerEnd = m.range.first + level + 1
            b.addStyle(
                SpanStyle(
                    fontWeight = FontWeight.Bold,
                    fontFamily = c.headingFamily,
                    fontSize = c.baseSize * headingScale[level - 1],
                    color = c.text
                ),
                m.range.first,
                m.range.last + 1
            )
            b.addStyle(SpanStyle(color = c.faint), m.range.first, markerEnd)
        }
        quote.findAll(text).forEach { m ->
            if (free(m.range)) b.addStyle(SpanStyle(color = c.muted, fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
        hr.findAll(text).forEach { m -> if (free(m.range)) b.addStyle(SpanStyle(color = c.faint), m.range.first, m.range.last + 1) }
        listMarker.findAll(text).forEach { m ->
            val g = m.groups[1]!!.range
            if (free(g)) b.addStyle(SpanStyle(color = c.accent, fontWeight = FontWeight.Bold), g.first, g.last + 1)
        }
        task.findAll(text).forEach { m ->
            if (!free(m.range)) return@forEach
            val box = m.groups[1]!!.range
            b.addStyle(SpanStyle(color = c.accent, fontFamily = c.monoFamily), box.first - 1, box.last + 2)
            if (m.groupValues[1].lowercase() == "x") {
                val body = m.groups[2]!!.range
                if (!body.isEmpty()) {
                    b.addStyle(
                        SpanStyle(color = c.muted, textDecoration = TextDecoration.LineThrough),
                        body.first,
                        body.last + 1
                    )
                }
            }
        }
        bold.findAll(text).forEach { m ->
            if (!free(m.range)) return@forEach
            b.addStyle(SpanStyle(fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
            val ml = m.groupValues[1].length
            b.addStyle(SpanStyle(color = c.faint), m.range.first, m.range.first + ml)
            b.addStyle(SpanStyle(color = c.faint), m.range.last + 1 - ml, m.range.last + 1)
        }
        italic.findAll(text).forEach { m ->
            if (!free(m.range)) return@forEach
            b.addStyle(SpanStyle(fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
            b.addStyle(SpanStyle(color = c.faint), m.range.first, m.range.first + 1)
            b.addStyle(SpanStyle(color = c.faint), m.range.last, m.range.last + 1)
        }
        strike.findAll(text).forEach { m ->
            if (free(m.range)) {
                b.addStyle(
                    SpanStyle(textDecoration = TextDecoration.LineThrough, color = c.muted),
                    m.range.first,
                    m.range.last + 1
                )
            }
        }
        link.findAll(text).forEach { m ->
            if (!free(m.range)) return@forEach
            val label = m.groups[1]!!.range
            b.addStyle(SpanStyle(color = c.faint), m.range.first, m.range.last + 1)
            b.addStyle(SpanStyle(color = c.link, textDecoration = TextDecoration.Underline), label.first, label.last + 1)
        }
        wikilink.findAll(text).forEach { m ->
            if (!free(m.range)) return@forEach
            b.addStyle(SpanStyle(color = c.link), m.range.first, m.range.last + 1)
            b.addStyle(SpanStyle(color = c.faint), m.range.first, m.range.first + 2)
            b.addStyle(SpanStyle(color = c.faint), m.range.last - 1, m.range.last + 1)
        }
        tag.findAll(text).forEach { m ->
            if (free(m.range) && !m.value.drop(1).all { it.isDigit() }) {
                b.addStyle(SpanStyle(color = c.accent, letterSpacing = 0.01.em), m.range.first, m.range.last + 1)
            }
        }
        highlights.forEach { h ->
            val s = h.range.first.coerceIn(0, text.length)
            val e = (h.range.last + 1).coerceIn(s, text.length)
            if (e > s) {
                b.addStyle(SpanStyle(textDecoration = TextDecoration.Underline, color = c.mention), s, e)
                b.addStringAnnotation(MENTION_TAG, h.id.toString(), s, e)
            }
        }
        return b.toAnnotatedString()
    }

    const val MENTION_TAG = "mention"
}
