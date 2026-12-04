package io.github.stivengjekaj.margin.extraction

import io.github.stivengjekaj.margin.core.model.Source
import java.time.Duration

/**
 * Runs the rule parser and, when it can, a second extractor such as ML Kit.
 * Overlapping results join into one. Agreement raises the confidence.
 * On disagreement the rule result wins, because the rules know the explicit patterns.
 */
class MergingExtractor(
    private val rules: DateExtractor,
    private val secondary: DateExtractor?,
) : DateExtractor {
    override suspend fun extract(text: String, context: ExtractionContext): List<Candidate> {
        val r = rules.extract(text, context)
        val m = secondary?.let { runCatching { it.extract(text, context) }.getOrDefault(emptyList()) }.orEmpty()
        return merge(r, m)
    }

    companion object {
        fun overlaps(a: IntRange, b: IntRange) = a.first <= b.last && b.first <= a.last

        fun merge(rules: List<Candidate>, other: List<Candidate>): List<Candidate> {
            val out = ArrayList<Candidate>()
            val usedOther = BooleanArray(other.size)
            for (r in rules) {
                val idx = other.indices.firstOrNull { !usedOther[it] && overlaps(r.span, other[it].span) }
                if (idx == null) {
                    out += r
                    continue
                }
                usedOther[idx] = true
                val o = other[idx]
                val agree = Duration.between(r.start, o.start).abs() <= Duration.ofMinutes(1) ||
                    (r.start.toLocalDate() == o.start.toLocalDate() && (r.granularity != o.granularity))
                out += if (agree) {
                    r.copy(confidence = minOf(0.99f, maxOf(r.confidence, o.confidence) + 0.1f), source = Source.BOTH)
                } else {
                    r.copy(confidence = (r.confidence - 0.05f).coerceAtLeast(0.05f))
                }
            }
            other.forEachIndexed { i, o -> if (!usedOther[i] && out.none { overlaps(it.span, o.span) }) out += o }
            return out.sortedBy { it.span.first }
        }
    }
}
