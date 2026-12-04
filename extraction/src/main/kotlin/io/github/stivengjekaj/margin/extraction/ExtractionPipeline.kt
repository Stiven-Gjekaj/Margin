package io.github.stivengjekaj.margin.extraction

import java.time.ZonedDateTime
import java.util.Locale

/** One block to scan, with the time it was last written. */
data class BlockInput(val id: String, val text: String, val kind: BlockKind, val editedAt: ZonedDateTime)

/** A date found in a block. The span is relative to the block text. */
data class BlockFinding(
    val blockId: String,
    val candidate: Candidate,
    val plan: PlanScore,
    val isPlan: Boolean,
    val language: String?
)

/**
 * The full pipeline for blocks: language, extraction, merge, plan score.
 * Code blocks and front matter are not scanned. A date inside inline code, such as `next Friday`, is literal text, so it is skipped too.
 */
class ExtractionPipeline(
    private val extractor: DateExtractor,
    private val classifier: PlanClassifier = PlanClassifier(),
    private val languageId: LanguageIdentifier? = null
) {
    suspend fun run(
        blocks: List<BlockInput>,
        locale: Locale,
        options: ExtractionOptions,
        threshold: Float,
        feedback: suspend (String) -> PhraseFeedback? = { null }
    ): List<BlockFinding> {
        val out = ArrayList<BlockFinding>()
        for (b in blocks) {
            if (b.kind == BlockKind.CODE || b.kind == BlockKind.FRONT_MATTER || b.text.isBlank()) continue
            val lang = languageId?.let { runCatching { it.identify(b.text) }.getOrNull() }
            val ctx = ExtractionContext(b.editedAt, locale, lang, options)
            val code = inlineCode.findAll(b.text).map { it.range }.toList()
            for (c in extractor.extract(b.text, ctx)) {
                if (code.any { c.span.first <= it.last && it.first <= c.span.last }) continue
                val score = classifier.score(b.text, c, b.editedAt, feedback(phraseKey(c.text)))
                out += BlockFinding(b.id, c, score, score.score >= threshold, lang)
            }
        }
        return out
    }

    companion object {
        private val inlineCode = Regex("`[^`\\n]*`")

        /** The key for the feedback table: the normalized words of the date. */
        fun phraseKey(text: String): String = normalize(text)

        /** Lower case, single spaces, no punctuation at the ends. */
        fun normalize(text: String): String = text.lowercase().replace(Regex("\\s+"), " ").trim().trim('.', ',', ';', ':', '!', '?')
    }
}
