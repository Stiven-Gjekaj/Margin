package io.github.stivengjekaj.margin.core.data

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.stivengjekaj.margin.extraction.BlockSplitter
import io.github.stivengjekaj.margin.extraction.ExtractionContext
import io.github.stivengjekaj.margin.extraction.ExtractionOptions
import io.github.stivengjekaj.margin.extraction.rules.RuleDateExtractor
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs the parser on a device. Android uses the ICU regex engine, which refuses some patterns that the JVM accepts.
 * This test runs the full case table there, and measures the speed on a note of 5,000 words.
 */
@RunWith(AndroidJUnit4::class)
class ParserOnDeviceTest {
    private val parser = RuleDateExtractor()
    private val zone = ZoneId.of("Europe/Tirane")
    private val minute = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

    @Test
    fun caseTablePassesOnDevice() {
        val ctx = InstrumentationRegistry.getInstrumentation().context
        val lines = ctx.assets.open("margin/cases.tsv").bufferedReader(Charsets.UTF_8).readLines()
        var checked = 0
        val failures = ArrayList<String>()
        for (raw in lines) {
            if (raw.isBlank() || raw.startsWith("#")) continue
            val c = raw.split('\t')
            val dayFirst = c[2] == "DMY"
            val ec = ExtractionContext(
                LocalDateTime.parse(c[1]).atZone(zone),
                if (dayFirst) Locale.UK else Locale.US,
                c[0],
                ExtractionOptions(dayFirst = dayFirst)
            )
            val found = parser.extractSync(c[3], ec)
            val got = if (found.isEmpty()) {
                "none"
            } else {
                found.joinToString(" ;; ") { f ->
                    val start = f.start.toLocalDateTime().format(minute)
                    "${f.text}|$start|${f.end?.toLocalDateTime()?.format(minute) ?: "-"}|${f.granularity}"
                }
            }
            val want = c[4].split(" ;; ").joinToString(" ;; ") { e ->
                if (e == "none") e else e.split('|').let { (m, s, en, g) -> "$m|${if (s.length == 10) s + "T00:00" else s}|$en|$g" }
            }
            if (got != want) failures += "${c[3]} -> $got (want $want)"
            checked++
        }
        assertTrue("Too few cases: $checked", checked >= 300)
        assertEquals(failures.joinToString("\n"), 0, failures.size)
    }

    @Test
    fun fiveThousandWordsUnderBudget() {
        val prose = "the project needs more time and some of the team will review the plan before we decide projekti ka nevojë për kohë".split(' ')
        val dated = listOf("- [ ] Call the dentist next Friday at 3pm", "Meet Ana tomorrow at noon.", "Takim nesër në orën 3.", "Workshop 3-5pm on Monday.")
        val r = Random(42)
        val sb = StringBuilder()
        var words = 0
        while (words < 5000) {
            val n = 40 + r.nextInt(60)
            repeat(n) { sb.append(prose[r.nextInt(prose.size)]).append(' ') }
            sb.append(dated[r.nextInt(dated.size)]).append("\n\n")
            words += n + 6
        }
        val blocks = BlockSplitter.split(sb.toString())
        val ctx = ExtractionContext(ZonedDateTime.of(2027, 3, 10, 9, 0, 0, 0, zone), Locale.UK, null)
        repeat(3) { blocks.forEach { parser.extractSync(it.text, ctx) } }
        // The fastest of five runs. Other work on the device slows some runs, not the parser.
        val ms = (1..5).minOf {
            val t0 = System.nanoTime()
            blocks.forEach { parser.extractSync(it.text, ctx) }
            (System.nanoTime() - t0) / 1_000_000.0
        }
        Log.i("MarginBenchmark", "Rule path on device: $ms ms for 5,000 words")
        assertTrue("Took $ms ms", ms < 150)
    }
}
