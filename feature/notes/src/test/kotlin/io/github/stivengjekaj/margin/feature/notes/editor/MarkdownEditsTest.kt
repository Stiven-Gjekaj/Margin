package io.github.stivengjekaj.margin.feature.notes.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownEditsTest {
    private fun st(text: String, a: Int, b: Int = a) = EditState(text, a, b)

    @Test
    fun wrapAndUnwrap() {
        val w = MarkdownEdits.wrap(st("say hi now", 4, 6), "**")
        assertEquals("say **hi** now", w.text)
        assertEquals(6, w.selectionStart)
        assertEquals("say hi now", MarkdownEdits.wrap(w, "**").text)
    }

    @Test
    fun togglePrefixOnManyLines() {
        val s = st("a\nb\nc", 0, 3)
        val q = MarkdownEdits.togglePrefix(s, "> ")
        assertEquals("> a\n> b\nc", q.text)
        assertEquals("a\nb\nc", MarkdownEdits.togglePrefix(q.copy(selectionStart = 0, selectionEnd = 5), "> ").text)
    }

    @Test
    fun headingLevels() {
        assertEquals("## Title", MarkdownEdits.heading(st("Title", 2), 2).text)
        assertEquals("# Title", MarkdownEdits.heading(st("## Title", 4), 1).text)
        assertEquals("Title", MarkdownEdits.heading(st("## Title", 4), 2).text)
    }

    @Test
    fun taskToggle() {
        assertEquals("- [ ] buy milk", MarkdownEdits.toggleTask(st("buy milk", 0)).text)
        assertEquals("- [ ] buy milk", MarkdownEdits.toggleTask(st("- buy milk", 0)).text)
        assertEquals("- [x] buy milk", MarkdownEdits.toggleTask(st("- [ ] buy milk", 0)).text)
        assertEquals("- [ ] buy milk", MarkdownEdits.toggleTask(st("- [x] buy milk", 0)).text)
    }

    @Test
    fun listContinues() {
        val before = st("- one", 5)
        val after = st("- one\n", 6)
        val r = MarkdownEdits.continueList(before, after)!!
        assertEquals("- one\n- ", r.text)
        assertEquals(8, r.selectionStart)
        val num = MarkdownEdits.continueList(st("9. x", 4), st("9. x\n", 5))!!
        assertEquals("9. x\n10. ", num.text)
        val task = MarkdownEdits.continueList(st("- [x] a", 7), st("- [x] a\n", 8))!!
        assertEquals("- [x] a\n- [ ] ", task.text)
    }

    @Test
    fun emptyItemEndsList() {
        val r = MarkdownEdits.continueList(st("- one\n- ", 8), st("- one\n- \n", 9))!!
        assertEquals("- one\n", r.text)
        assertNull(MarkdownEdits.continueList(st("plain", 5), st("plain\n", 6)))
    }

    @Test
    fun wikilinkQueryAndComplete() {
        val s = st("see [[Alp", 9)
        assertEquals("Alp", MarkdownEdits.openWikilinkQuery(s))
        val done = MarkdownEdits.completeWikilink(s, "Alpha")
        assertEquals("see [[Alpha]]", done.text)
        assertEquals(13, done.selectionStart)
        assertNull(MarkdownEdits.openWikilinkQuery(st("see [[Alpha]] x", 15)))
    }

    @Test
    fun wordCountCountsLettersInAllLanguages() {
        assertEquals(5, MarkdownEdits.wordCount("Nesër në orën 3, # ok"))
        assertEquals(0, MarkdownEdits.wordCount("  -- ** "))
    }

    @Test
    fun historyJoinsFastTypingAndSplitsOnPause() {
        val h = EditHistory(EditState("", 0, 0))
        h.record(EditState("a", 1, 1), 0)
        h.record(EditState("ab", 2, 2), 100)
        h.record(EditState("abc", 3, 3), 5000)
        assertTrue(h.canUndo)
        assertEquals("ab", h.undo()!!.text)
        assertEquals("", h.undo()!!.text)
        assertFalse(h.canUndo)
        assertEquals("ab", h.redo()!!.text)
    }
}
