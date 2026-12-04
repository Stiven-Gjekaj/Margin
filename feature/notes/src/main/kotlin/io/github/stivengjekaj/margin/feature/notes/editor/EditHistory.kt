package io.github.stivengjekaj.margin.feature.notes.editor

/** A snapshot of the editor text and cursor. */
data class EditState(val text: String, val selectionStart: Int, val selectionEnd: Int)

/**
 * Undo and redo for the editor.
 * Fast typing joins into one step. A pause, a new line, or a big change starts a new step.
 */
class EditHistory(initial: EditState, private val maxSteps: Int = 200, private val joinWindowMs: Long = 1000) {
    private val undo = ArrayDeque<EditState>()
    private val redo = ArrayDeque<EditState>()
    private var current = initial
    private var lastChangeAt = 0L

    val canUndo get() = undo.isNotEmpty()
    val canRedo get() = redo.isNotEmpty()

    fun record(next: EditState, now: Long) {
        if (next.text == current.text) {
            current = next
            return
        }
        val delta = kotlin.math.abs(next.text.length - current.text.length)
        val newLine = next.text.count { it == '\n' } != current.text.count { it == '\n' }
        val join = undo.isNotEmpty() && now - lastChangeAt < joinWindowMs && delta <= 2 && !newLine
        if (!join) {
            undo.addLast(current)
            if (undo.size > maxSteps) undo.removeFirst()
        }
        redo.clear()
        current = next
        lastChangeAt = now
    }

    fun undo(): EditState? {
        val prev = undo.removeLastOrNull() ?: return null
        redo.addLast(current)
        current = prev
        lastChangeAt = 0
        return prev
    }

    fun redo(): EditState? {
        val next = redo.removeLastOrNull() ?: return null
        undo.addLast(current)
        current = next
        lastChangeAt = 0
        return next
    }

    /** Starts again from [state], for example after a reload from disk. */
    fun reset(state: EditState) {
        undo.clear()
        redo.clear()
        current = state
        lastChangeAt = 0
    }
}
