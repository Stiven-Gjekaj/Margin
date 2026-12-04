package io.github.stivengjekaj.margin.extraction

import io.github.stivengjekaj.margin.extraction.rules.LanguageData
import io.github.stivengjekaj.margin.extraction.rules.LanguagePacks

/** Turns block text and a date into short text for the calendar. */
class TextTools(languages: List<LanguageData> = LanguagePacks.all) {
    private val joinWords = languages.flatMap { it.prefixes + it.dateTimeGlue + it.rangeStart }
        .map { it.lowercase().trim() }.filter { it.isNotEmpty() && it.any(Char::isLetter) }.distinct().sortedByDescending { it.length }
    private val marker = Regex("""^\s*(?:[-*+]|\d{1,3}[.)])\s+(?:\[[ xX]]\s+)?|^\s*#{1,6}\s+|^\s*>\s*""")
    private val emphasis = Regex("""\*\*|__|~~|`|\[\[|]]""")

    /** The sentence around [span] in [block], without Markdown marks. */
    fun sentence(block: String, span: IntRange, maxLength: Int = 140): String {
        val s = span.first.coerceIn(0, block.length)
        val e = (span.last + 1).coerceIn(s, block.length)
        var from = s
        while (from > 0 && !isEnd(block, from - 1)) from--
        var to = e
        while (to < block.length && !isEnd(block, to)) to++
        if (to < block.length && block[to] in ".!?") to++
        var text = block.substring(from, to).replace('\n', ' ')
        text = marker.replace(text, "")
        text = emphasis.replace(text, "").replace(Regex("\\s+"), " ").trim()
        return if (text.length > maxLength) text.take(maxLength - 1).trimEnd() + "…" else text
    }

    private val abbreviations = setOf(
        "mr", "mrs", "ms", "dr", "st", "vs", "etc", "jan", "feb", "mar", "apr", "jun", "jul", "aug", "sep", "sept", "oct", "nov", "dec",
        "mon", "tue", "tues", "wed", "thu", "thur", "thurs", "fri", "sat", "sun", "z", "zj", "znj", "nr"
    )

    private fun isEnd(t: String, i: Int): Boolean {
        val c = t[i]
        if (c == '\n') return true
        if (c in ".!?" && (i + 1 >= t.length || t[i + 1].isWhitespace())) {
            // "Mar." or "p.m." is not the end of a sentence.
            val word = t.substring(0, i).takeLastWhile { it.isLetter() }.lowercase()
            return !(word.length == 1 || word in abbreviations)
        }
        return false
    }

    /** A title: the sentence without the date words and the small words next to them. */
    fun title(sentence: String, dateText: String): String {
        val idx = sentence.indexOf(dateText, ignoreCase = true)
        var t = if (idx >= 0 && dateText.isNotBlank()) sentence.removeRange(idx, idx + dateText.length) else sentence
        t = t.replace(Regex("\\s+"), " ").trim()
        var changed = true
        while (changed) {
            changed = false
            val trimmed = t.trim().trimEnd(',', ';', ':', '-', '–', '.').trim()
            for (w in joinWords) {
                if (trimmed.lowercase().endsWith(" $w")) {
                    t = trimmed.dropLast(w.length).trim()
                    changed = true
                    break
                }
            }
            if (!changed) t = trimmed
        }
        t = t.trim(' ', ',', ';', ':', '-', '–').replace(Regex("\\s+([,.;:])"), "$1").trim()
        return t.ifEmpty { sentence }.replaceFirstChar { it.uppercase() }
    }
}
