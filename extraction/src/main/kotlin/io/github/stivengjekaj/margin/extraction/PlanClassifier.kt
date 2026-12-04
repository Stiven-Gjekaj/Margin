package io.github.stivengjekaj.margin.extraction

import io.github.stivengjekaj.margin.core.model.Granularity
import io.github.stivengjekaj.margin.extraction.rules.LanguageData
import io.github.stivengjekaj.margin.extraction.rules.LanguagePacks
import java.time.ZonedDateTime

/** What the user did in the past with a similar phrase. */
data class PhraseFeedback(val confirms: Int, val dismisses: Int)

/** The score and the reasons, so that tests and the UI can explain a result. */
data class PlanScore(val score: Float, val reasons: List<String>)

/**
 * Scores whether a date is a plan, such as "dentist next Friday",
 * or an incidental date, such as "born in 1999". Version 1 uses simple signals.
 */
class PlanClassifier(languages: List<LanguageData> = LanguagePacks.all) {
    private fun words(list: List<String>) = list.map { it.lowercase() }.distinct().sortedByDescending { it.length }

    private val planVerbs = words(languages.flatMap { it.planVerbs })
    private val incidental = words(languages.flatMap { it.incidentalWords })
    private val imperative = words(languages.flatMap { it.imperativeVerbs })
    private val uncheckedTask = Regex("""^\s*([-*+]|\d+[.)])\s+\[ ]\s""")
    private val checkedTask = Regex("""^\s*([-*+]|\d+[.)])\s+\[[xX]]\s""")
    private val listMarker = Regex("""^\s*(?:[-*+]|\d+[.)])\s+(?:\[[ xX]]\s+)?""")

    private fun containsWord(text: String, word: String): Boolean {
        var i = text.indexOf(word)
        while (i >= 0) {
            val before = i == 0 || !text[i - 1].isLetterOrDigit()
            val after = i + word.length >= text.length || !text[i + word.length].isLetterOrDigit()
            if (before && after) return true
            i = text.indexOf(word, i + 1)
        }
        return false
    }

    fun score(blockText: String, candidate: Candidate, reference: ZonedDateTime, feedback: PhraseFeedback? = null): PlanScore {
        val reasons = ArrayList<String>()
        var s = 0.45f
        val lower = blockText.lowercase()
        // The words of the date itself do not count as verbs or as incidental words.
        val context = lower.removeRange(candidate.span.first.coerceIn(0, lower.length), (candidate.span.last + 1).coerceIn(0, lower.length))

        val dayStart = reference.toLocalDate().atStartOfDay(reference.zone)
        val last = candidate.end ?: candidate.start
        when {
            last.isBefore(dayStart.minusDays(1)) -> {
                s -= 0.3f
                reasons += "past"
            }

            !candidate.start.isBefore(dayStart) -> {
                s += 0.15f
                reasons += "future"
            }
        }
        if (candidate.granularity == Granularity.TIME ||
            (candidate.granularity == Granularity.RANGE && candidate.start.toLocalTime().let { it.hour != 0 || it.minute != 0 })
        ) {
            s += 0.1f
            reasons += "time"
        }
        if (planVerbs.any { containsWord(context, it) }) {
            s += 0.15f
            reasons += "verb"
        }
        if (uncheckedTask.containsMatchIn(lower)) {
            s += 0.2f
            reasons += "task"
        } else if (checkedTask.containsMatchIn(lower)) {
            s -= 0.1f
            reasons += "done"
        }
        val firstWords = listMarker.replace(context, "").trimStart()
        if (imperative.any { firstWords.startsWith(it) && (firstWords.length == it.length || !firstWords[it.length].isLetter()) }) {
            s += 0.1f
            reasons += "imperative"
        }
        if (incidental.any { containsWord(context, it) }) {
            s -= 0.25f
            reasons += "incidental"
        }
        if (feedback != null && feedback.confirms + feedback.dismisses > 0) {
            val n = feedback.confirms + feedback.dismisses
            val weight = minOf(1f, n / 3f)
            s += 0.3f * weight * (feedback.confirms - feedback.dismisses) / n
            reasons += "history"
        }
        val final = (s * 0.75f + candidate.confidence * 0.25f).coerceIn(0f, 1f)
        return PlanScore(final, reasons)
    }
}
