package io.github.stivengjekaj.margin.extraction

import io.github.stivengjekaj.margin.extraction.rules.RuleDateExtractor
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ExtractionPipelineTest {
    private val edited = ZonedDateTime.of(2027, 3, 10, 9, 0, 0, 0, ZoneId.of("Europe/Tirane"))
    private val pipeline = ExtractionPipeline(RuleDateExtractor())

    private fun dates(text: String, kind: BlockKind = BlockKind.PARAGRAPH) = runBlocking {
        pipeline.run(listOf(BlockInput("b", text, kind, edited)), Locale.UK, ExtractionOptions(), 0.5f).map { it.candidate.text }
    }

    @Test
    fun aDateInInlineCodeIsSkipped() {
        assertEquals(emptyList<String>(), dates("Margin finds words such as `tomorrow at 10` and `next Friday`."))
    }

    @Test
    fun aDateNextToInlineCodeIsFound() {
        assertEquals(listOf("tomorrow at 10:00"), dates("Run `make build` tomorrow at 10:00."))
    }

    @Test
    fun aCodeBlockIsSkipped() {
        assertEquals(emptyList<String>(), dates("deploy tomorrow at 10", BlockKind.CODE))
    }
}
