package io.github.stivengjekaj.margin.feature.notes.editor

/** Pure text edits for the toolbar. Each returns the new text and the new selection. */
object MarkdownEdits {
    /** Puts [marker] around the selection. If the selection is already wrapped, it removes the markers. */
    fun wrap(s: EditState, marker: String): EditState {
        val a = minOf(s.selectionStart, s.selectionEnd)
        val b = maxOf(s.selectionStart, s.selectionEnd)
        val t = s.text
        val ml = marker.length
        if (a >= ml && b + ml <= t.length && t.substring(a - ml, a) == marker && t.substring(b, b + ml) == marker) {
            val nt = t.removeRange(b, b + ml).removeRange(a - ml, a)
            return EditState(nt, a - ml, b - ml)
        }
        val nt = t.substring(0, a) + marker + t.substring(a, b) + marker + t.substring(b)
        return EditState(nt, a + ml, b + ml)
    }

    private fun lineStart(t: String, i: Int) = t.lastIndexOf('\n', (i - 1).coerceAtLeast(-1)).let {
        if (it <
            0
        ) {
            0
        } else {
            it + 1
        }
    }.let { if (i == 0) 0 else it }

    /** Sets or removes [prefix] at the start of each selected line. */
    fun togglePrefix(s: EditState, prefix: String, matcher: Regex = Regex("^" + Regex.escape(prefix))): EditState {
        val a = minOf(s.selectionStart, s.selectionEnd)
        val b = maxOf(s.selectionStart, s.selectionEnd)
        val t = s.text
        val start = lineStart(t, a)
        val end = t.indexOf('\n', b).let { if (it < 0) t.length else it }
        val lines = t.substring(start, end).split('\n')
        val allHave = lines.all { matcher.containsMatchIn(it) }
        var shift = 0
        var shiftFirst = 0
        val out = lines.mapIndexed { i, line ->
            val nl = if (allHave) matcher.replaceFirst(line, "") else prefix + line
            if (i == 0) shiftFirst = nl.length - line.length
            shift += nl.length - line.length
            nl
        }.joinToString("\n")
        val nt = t.substring(0, start) + out + t.substring(end)
        return EditState(nt, (a + shiftFirst).coerceIn(start, nt.length), (b + shift).coerceIn(0, nt.length))
    }

    /** Sets a heading of [level] on the line, or removes it when the line already has that level. */
    fun heading(s: EditState, level: Int): EditState {
        val t = s.text
        val start = lineStart(t, minOf(s.selectionStart, s.selectionEnd))
        val end = t.indexOf('\n', start).let { if (it < 0) t.length else it }
        val line = t.substring(start, end)
        val m = Regex("^(#{1,6})\\s").find(line)
        val bare = if (m != null) line.substring(m.range.last + 1) else line
        val nl = if (m != null && m.groupValues[1].length == level) bare else "#".repeat(level) + " " + bare
        val nt = t.substring(0, start) + nl + t.substring(end)
        val d = nl.length - line.length
        return EditState(nt, (s.selectionStart + d).coerceIn(start, nt.length), (s.selectionEnd + d).coerceIn(start, nt.length))
    }

    /** Turns the line into a task, or flips the check mark of a task line. */
    fun toggleTask(s: EditState): EditState {
        val t = s.text
        val start = lineStart(t, minOf(s.selectionStart, s.selectionEnd))
        val end = t.indexOf('\n', start).let { if (it < 0) t.length else it }
        val line = t.substring(start, end)
        val m = Regex("""^(\s*[-*+]\s)\[([ xX])]\s""").find(line)
        val nl = when {
            m != null -> {
                val mark = if (m.groupValues[2] == " ") "x" else " "
                line.substring(0, m.groups[2]!!.range.first) + mark + line.substring(m.groups[2]!!.range.last + 1)
            }

            Regex("""^\s*[-*+]\s""").containsMatchIn(line) -> line.replaceFirst(Regex("""^(\s*[-*+]\s)"""), "$1[ ] ")

            else -> "- [ ] $line"
        }
        val nt = t.substring(0, start) + nl + t.substring(end)
        val d = nl.length - line.length
        return EditState(nt, (s.selectionStart + d).coerceIn(start, nt.length), (s.selectionEnd + d).coerceIn(start, nt.length))
    }

    /** Wraps the selection as a link. With no selection it puts a link template. */
    fun link(s: EditState): EditState {
        val a = minOf(s.selectionStart, s.selectionEnd)
        val b = maxOf(s.selectionStart, s.selectionEnd)
        val t = s.text
        val label = t.substring(a, b)
        val ins = "[$label]()"
        val nt = t.substring(0, a) + ins + t.substring(b)
        val cursor = a + label.length + 3
        return EditState(nt, cursor, cursor)
    }

    /** Inserts [text] at the cursor, in place of the selection. */
    fun insert(s: EditState, text: String): EditState {
        val a = minOf(s.selectionStart, s.selectionEnd)
        val b = maxOf(s.selectionStart, s.selectionEnd)
        val nt = s.text.substring(0, a) + text + s.text.substring(b)
        return EditState(nt, a + text.length, a + text.length)
    }

    /**
     * After the user types Enter at the end of a list line, continues the list.
     * An empty item ends the list. Returns null when nothing changes.
     */
    fun continueList(before: EditState, after: EditState): EditState? {
        if (after.text.length != before.text.length + 1) return null
        val c = after.selectionStart
        if (c <= 0 || after.text[c - 1] != '\n' || after.selectionStart != after.selectionEnd) return null
        val t = after.text
        val prevStart = lineStart(t, c - 1)
        val prev = t.substring(prevStart, c - 1)
        val m = Regex("""^(\s*)([-*+]|(\d{1,3})([.)]))\s(\[[ xX]]\s)?""").find(prev) ?: return null
        if (prev.length == m.value.length) {
            // An empty item: remove it and end the list.
            val nt = t.substring(0, prevStart) + t.substring(c)
            return EditState(nt, prevStart, prevStart)
        }
        val marker = if (m.groups[3] != null) {
            "${m.groupValues[1]}${m.groupValues[3].toInt() + 1}${m.groupValues[4]} "
        } else {
            "${m.groupValues[1]}${m.groupValues[2]} "
        } + if (m.groups[5] != null) "[ ] " else ""
        val nt = t.substring(0, c) + marker + t.substring(c)
        return EditState(nt, c + marker.length, c + marker.length)
    }

    /** Counts words. A word is a run of letters or digits. */
    fun wordCount(text: String): Int = Regex("""[\p{L}\p{N}'’]+""").findAll(text).count()

    /** The text after "[[" before the cursor, if the cursor is in an open wikilink. */
    fun openWikilinkQuery(s: EditState): String? {
        val c = s.selectionStart
        if (c != s.selectionEnd) return null
        val lineStartIdx = lineStart(s.text, c)
        val before = s.text.substring(lineStartIdx, c)
        val open = before.lastIndexOf("[[")
        if (open < 0) return null
        val q = before.substring(open + 2)
        if ("]]" in q || q.length > 60) return null
        return q
    }

    /** Completes an open wikilink with [target]. */
    fun completeWikilink(s: EditState, target: String): EditState {
        val c = s.selectionStart
        val q = openWikilinkQuery(s) ?: return s
        val start = c - q.length
        val rest = s.text.substring(c)
        val close = if (rest.startsWith("]]")) "" else "]]"
        val nt = s.text.substring(0, start) + target + close + rest
        val cursor = start + target.length + 2
        return EditState(nt, cursor, cursor)
    }
}
