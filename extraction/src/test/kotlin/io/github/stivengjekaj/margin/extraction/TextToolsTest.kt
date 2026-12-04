package io.github.stivengjekaj.margin.extraction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TextToolsTest {
    private val t = TextTools()

    @Test
    fun sentenceAroundTheDate() {
        val block = "First thing. Send the report by the 12th. Then rest."
        val i = block.indexOf("by the 12th")
        assertEquals("Send the report by the 12th.", t.sentence(block, i until i + 11))
    }

    @Test
    fun sentenceDropsMarkdown() {
        val block = "- [ ] Call the **dentist** next Friday at 3pm"
        val i = block.indexOf("next")
        assertEquals("Call the dentist next Friday at 3pm", t.sentence(block, i until block.length))
    }

    @Test
    fun abbreviationsDoNotEndASentence() {
        val block = "Lunch at 1 p.m. on Mar. 12 with Ana"
        val i = block.indexOf("Mar.")
        assertEquals(block, t.sentence(block, i until i + 7))
    }

    @Test
    fun titlesDropTheDateAndSmallWords() {
        assertEquals("Call the dentist", t.title("Call the dentist next Friday at 3pm", "next Friday at 3pm"))
        assertEquals("Send the report", t.title("Send the report by the 12th.", "by the 12th"))
        assertEquals("Takim me Anën", t.title("Takim me Anën nesër në orën 3", "nesër në orën 3"))
        assertEquals("Tomorrow", t.title("tomorrow", "tomorrow"))
    }
}
