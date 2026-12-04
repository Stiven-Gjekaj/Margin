package io.github.stivengjekaj.margin.extraction

import io.github.stivengjekaj.margin.extraction.rules.RuleDateExtractor
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory

/**
 * The table of parser cases in `resources/margin/cases.tsv`.
 * `scripts/gen_extraction_cases.py` writes the table. Each case is one dynamic test.
 */
class RuleTableTest {
    private val parser = RuleDateExtractor()
    private val zone = ZoneId.of("Europe/Tirane")
    private val minute = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

    data class Row(val line: Int, val lang: String, val ref: LocalDateTime, val dayFirst: Boolean, val text: String, val expected: String)

    private fun rows(): List<Row> {
        val stream = javaClass.getResourceAsStream("/margin/cases.tsv") ?: error("cases.tsv is missing")
        return stream.bufferedReader(Charsets.UTF_8).readLines().mapIndexedNotNull { i, raw ->
            if (raw.isBlank() || raw.startsWith("#")) return@mapIndexedNotNull null
            val c = raw.split('\t')
            require(c.size == 5) { "Line ${i + 1} has ${c.size} columns" }
            Row(i + 1, c[0], LocalDateTime.parse(c[1]), c[2] == "DMY", c[3], c[4])
        }
    }

    @TestFactory
    fun table(): List<DynamicTest> {
        val all = rows()
        assertTrue(all.size >= 300, "The table must hold at least 300 cases, it has ${all.size}")
        return all.map { r ->
            DynamicTest.dynamicTest("${r.line} [${r.lang}] ${r.text}") { check(r) }
        }
    }

    private fun check(r: Row) {
        val ctx = ExtractionContext(
            referenceTime = r.ref.atZone(zone),
            locale = if (r.dayFirst) Locale.UK else Locale.US,
            languageTag = r.lang,
            options = ExtractionOptions(dayFirst = r.dayFirst),
        )
        val found = parser.extractSync(r.text, ctx)
        val describe = found.joinToString { "[${it.text}] ${it.start.toLocalDateTime()} ${it.end?.toLocalDateTime() ?: "-"} ${it.granularity}" }
        if (r.expected == "none") {
            assertEquals(0, found.size, "Expected no date in \"${r.text}\", found: $describe")
            return
        }
        val expected = r.expected.split(" ;; ")
        assertEquals(expected.size, found.size, "Wrong number of dates in \"${r.text}\": $describe")
        expected.zip(found).forEach { (e, c) ->
            val (match, start, end, gran) = e.split('|')
            if (match != "*") assertEquals(match, c.text, "Span of \"${r.text}\": $describe")
            assertEquals(gran, c.granularity.name, "Granularity of \"${r.text}\": $describe")
            val gotStart = if (start.length == 10) c.start.toLocalDate().toString() else c.start.toLocalDateTime().format(minute)
            assertEquals(start, gotStart, "Start of \"${r.text}\": $describe")
            if (end == "-") {
                assertEquals(null, c.end, "End of \"${r.text}\": $describe")
            } else {
                assertEquals(end, c.end?.toLocalDateTime()?.format(minute), "End of \"${r.text}\": $describe")
            }
            assertEquals(c.text, r.text.substring(c.span.first, c.span.last + 1), "The span must point at the text")
        }
    }
}
