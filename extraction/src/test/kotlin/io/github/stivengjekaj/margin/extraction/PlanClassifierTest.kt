package io.github.stivengjekaj.margin.extraction

import io.github.stivengjekaj.margin.extraction.rules.RuleDateExtractor
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class PlanClassifierTest {
    private val parser = RuleDateExtractor()
    private val classifier = PlanClassifier()
    private val ref = ZonedDateTime.of(2027, 3, 10, 9, 0, 0, 0, ZoneId.of("Europe/Tirane"))

    private fun score(text: String, feedback: PhraseFeedback? = null): Float {
        val c = parser.extractSync(text, ExtractionContext(ref, Locale.UK, null)).first()
        return classifier.score(text, c, ref, feedback).score
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = [
            "- [ ] Call the dentist next Friday at 3pm",
            "Meeting with Ana tomorrow at noon",
            "Send the report by the 12th",
            "Flight on March 20 at 7:45",
            "Takim me Anën nesër në orën 3",
            "- [ ] Paguaj faturën deri të premten",
            "Dorëzo detyrën më 15 mars"
        ]
    )
    fun plansScoreHigh(text: String) {
        assertTrue(score(text) >= 0.5f, "\"$text\" should be a plan, score ${score(text)}")
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = [
            "She was born on 3 March 1990",
            "We met last Friday and it was fun",
            "The film was released on 12 May 1984",
            "Ai lindi më 5 maj 1990",
            "It happened 3 days ago"
        ]
    )
    fun incidentalScoresLow(text: String) {
        assertFalse(score(text) >= 0.5f, "\"$text\" should not be a plan, score ${score(text)}")
    }

    @org.junit.jupiter.api.Test
    fun onlyTheLineOfTheDateCounts() {
        val text = "- [ ] Call the dentist on Monday\nShe was born on 3 March 1990."
        val all = parser.extractSync(text, ExtractionContext(ref, Locale.UK, null))
        val born = all.first { it.text.contains("1990") }
        assertFalse(classifier.score(text, born, ref).score >= 0.5f)
        val call = all.first { it.text.contains("Monday") }
        assertTrue(classifier.score(text, call, ref).score >= 0.5f)
    }

    @org.junit.jupiter.api.Test
    fun historyMovesTheScore() {
        val text = "Lunch tomorrow"
        val base = score(text)
        assertTrue(score(text, PhraseFeedback(confirms = 0, dismisses = 5)) < base)
        assertTrue(score(text, PhraseFeedback(confirms = 5, dismisses = 0)) > base)
    }
}
