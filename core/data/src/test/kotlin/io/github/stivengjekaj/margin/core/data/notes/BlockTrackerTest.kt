package io.github.stivengjekaj.margin.core.data.notes

import io.github.stivengjekaj.margin.extraction.BlockSplitter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockTrackerTest {
    private var n = 0
    private fun gen() = "id${n++}"

    private fun first(text: String, t: Long) = BlockTracker.track(emptyList(), BlockSplitter.split(text), t, ::gen)

    private fun next(prev: List<TrackedBlock>, text: String, t: Long) =
        BlockTracker.track(prev.map { PreviousBlock(it.id, it.index, it.hash, it.editedAt) }, BlockSplitter.split(text), t, ::gen)

    @Test
    fun unchangedBlocksKeepIdAndTime() {
        val a = first("one\n\ntwo\n\nthree", 100)
        val b = next(a, "one\n\ntwo\n\nthree", 200)
        assertEquals(a.map { it.id }, b.map { it.id })
        assertTrue(b.all { it.editedAt == 100L && !it.changed })
    }

    @Test
    fun editedBlockKeepsIdAndGetsNewTime() {
        val a = first("one\n\ntwo\n\nthree", 100)
        val b = next(a, "one\n\ntwo tomorrow\n\nthree", 200)
        assertEquals(a.map { it.id }, b.map { it.id })
        assertEquals(listOf(100L, 200L, 100L), b.map { it.editedAt })
        assertEquals(listOf(false, true, false), b.map { it.changed })
    }

    @Test
    fun insertedBlockGetsNewIdAndOthersStay() {
        val a = first("one\n\nthree", 100)
        val b = next(a, "one\n\ntwo\n\nthree", 200)
        assertEquals(a[0].id, b[0].id)
        assertEquals(a[1].id, b[2].id)
        assertFalse(b[1].id in a.map { it.id })
        assertTrue(b[1].changed)
    }

    @Test
    fun movedBlockKeepsItsTime() {
        val a = first("alpha\n\nbeta\n\ngamma", 100)
        val b = next(a, "gamma\n\nalpha\n\nbeta", 200)
        // "alpha" and "beta" stay in order. "gamma" moved before them.
        assertEquals(a[0].id, b[1].id)
        assertEquals(a[1].id, b[2].id)
        assertEquals(100L, b[1].editedAt)
        assertNotEquals(a[0].id, b[0].id)
    }

    @Test
    fun deletedBlockLeaves() {
        val a = first("one\n\ntwo\n\nthree", 100)
        val b = next(a, "one\n\nthree", 200)
        assertEquals(listOf(a[0].id, a[2].id), b.map { it.id })
    }
}
