package io.github.stivengjekaj.margin.extraction

import io.github.stivengjekaj.margin.core.model.Granularity
import io.github.stivengjekaj.margin.core.model.Source
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MergingExtractorTest {
    private val z = ZoneId.of("UTC")
    private fun c(a: Int, b: Int, day: Int, src: Source, conf: Float = 0.7f) =
        Candidate(a..b, ZonedDateTime.of(2027, 3, day, 15, 0, 0, 0, z), null, Granularity.TIME, conf, src)

    @Test
    fun agreementRaisesConfidence() {
        val m = MergingExtractor.merge(listOf(c(0, 5, 12, Source.RULES)), listOf(c(2, 8, 12, Source.MLKIT)))
        assertEquals(1, m.size)
        assertEquals(Source.BOTH, m[0].source)
        assertEquals(0.8f, m[0].confidence, 0.001f)
    }

    @Test
    fun disagreementKeepsTheRule() {
        val m = MergingExtractor.merge(listOf(c(0, 5, 12, Source.RULES)), listOf(c(0, 5, 20, Source.MLKIT)))
        assertEquals(1, m.size)
        assertEquals(Source.RULES, m[0].source)
        assertEquals(12, m[0].start.dayOfMonth)
    }

    @Test
    fun separateResultsBothStay() {
        val m = MergingExtractor.merge(listOf(c(0, 5, 12, Source.RULES)), listOf(c(10, 15, 20, Source.MLKIT)))
        assertEquals(listOf(Source.RULES, Source.MLKIT), m.map { it.source })
    }
}
