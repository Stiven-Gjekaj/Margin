package io.github.stivengjekaj.margin.extraction

import io.github.stivengjekaj.margin.extraction.rules.RuleDateExtractor
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The rule path must scan a note of 5,000 words in less than 150 ms.
 * A shared CI machine is slower and has other work, so there the test checks the dates and skips the time limit.
 * The device test ParserOnDeviceTest measures the budget on a phone or an emulator.
 */
class RuleBenchmarkTest {
    @Test
    fun fiveThousandWordsUnderBudget() {
        val note = BenchmarkNote.build(5000)
        val parser = RuleDateExtractor()
        val ctx = ExtractionContext(ZonedDateTime.of(2027, 3, 10, 9, 0, 0, 0, ZoneId.of("Europe/Tirane")), Locale.UK, null)
        val blocks = BlockSplitter.split(note)
        repeat(3) { blocks.forEach { parser.extractSync(it.text, ctx) } }
        // The fastest of five runs. Other work on the machine slows some runs, not the parser.
        var found = 0
        val ms = (1..5).minOf {
            val t0 = System.nanoTime()
            found = blocks.sumOf { parser.extractSync(it.text, ctx).size }
            (System.nanoTime() - t0) / 1_000_000.0
        }
        println("Rule path: ${"%.1f".format(ms)} ms for 5,000 words, $found dates, ${blocks.size} blocks")
        assertTrue(found > 50, "The note must hold dates")
        if (System.getenv("CI") == null) assertTrue(ms < 150, "Took $ms ms")
    }
}

/** A long note with prose and dates in both languages. */
object BenchmarkNote {
    private val prose = (
        "the project needs more time and some of the team will review the plan before we decide what to ship " +
            "projekti ka nevojë për më shumë kohë dhe ekipi do ta shohë planin para se të vendosim"
        ).split(' ')
    private val dated = listOf(
        "- [ ] Call the dentist next Friday at 3pm",
        "Meet Ana tomorrow at noon.",
        "Send the report by the 12th.",
        "Takim nesër në orën 3.",
        "Workshop 3-5pm on Monday.",
        "Pushim nga e hëna deri të mërkurën.",
        "Review on March 12 at 14:00.",
        "Kontroll pas 3 ditësh."
    )

    fun build(words: Int): String {
        val r = Random(42)
        val sb = StringBuilder()
        var count = 0
        while (count < words) {
            val len = 40 + r.nextInt(60)
            repeat(len) { sb.append(prose[r.nextInt(prose.size)]).append(' ') }
            count += len
            val d = dated[r.nextInt(dated.size)]
            sb.append(d).append("\n\n")
            count += d.split(' ').size
        }
        return sb.toString()
    }
}
