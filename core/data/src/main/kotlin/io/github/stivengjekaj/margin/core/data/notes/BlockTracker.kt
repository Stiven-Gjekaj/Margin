package io.github.stivengjekaj.margin.core.data.notes

import io.github.stivengjekaj.margin.core.data.markdown.NoteParser
import io.github.stivengjekaj.margin.extraction.BlockKind
import io.github.stivengjekaj.margin.extraction.TextBlock

/** A block with a stable id and the time of its last edit. */
data class TrackedBlock(
    val id: String,
    val index: Int,
    val hash: String,
    val start: Int,
    val end: Int,
    val kind: BlockKind,
    val text: String,
    val editedAt: Long,
    /** True when the text is new or changed in this pass. */
    val changed: Boolean
)

/** The part of an old block that the tracker needs. */
data class PreviousBlock(val id: String, val index: Int, val hash: String, val editedAt: Long)

/**
 * Gives each block a stable id across edits, and keeps the time of its last edit.
 * Relative dates such as "tomorrow" resolve against that time.
 *
 * 1. A new block with the same text as an old block keeps its id and its time.
 * 2. A changed block between two kept blocks takes the id of an old block in the same gap. Its time becomes [now].
 * 3. Other new blocks get new ids.
 */
object BlockTracker {
    fun track(
        old: List<PreviousBlock>,
        new: List<TextBlock>,
        now: Long,
        newId: () -> String
    ): List<TrackedBlock> {
        val hashes = new.map { NoteParser.hash(it.text) }
        val oldSorted = old.sortedBy { it.index }
        val byHash = HashMap<String, ArrayDeque<Int>>()
        oldSorted.forEachIndexed { i, b -> byHash.getOrPut(b.hash) { ArrayDeque() }.addLast(i) }
        val used = BooleanArray(oldSorted.size)
        val match = IntArray(new.size) { -1 }

        // Step 1: the longest common sequence of equal blocks keeps its ids and times.
        lcs(oldSorted.map { it.hash }, hashes).forEach { (j, i) ->
            match[i] = j
            used[j] = true
        }
        // Step 1b: a block that moved without a change also keeps its id and time.
        for (i in new.indices) {
            if (match[i] >= 0) continue
            val q = byHash[hashes[i]] ?: continue
            while (q.isNotEmpty() && used[q.first()]) q.removeFirst()
            val j = q.removeFirstOrNull() ?: continue
            match[i] = j
            used[j] = true
        }
        // Step 2: pair changed blocks with old blocks in the same gap.
        var prevOld = -1
        for (i in new.indices) {
            if (match[i] >= 0) {
                if (match[i] > prevOld) prevOld = match[i]
                continue
            }
            val nextOld = (i + 1 until new.size).firstOrNull { match[it] > prevOld }?.let { match[it] } ?: oldSorted.size
            val j = (prevOld + 1 until nextOld).firstOrNull { !used[it] }
            if (j != null) {
                match[i] = -2 - j
                used[j] = true
                prevOld = j
            }
        }
        return new.mapIndexed { i, b ->
            val m = match[i]
            when {
                m >= 0 -> TrackedBlock(oldSorted[m].id, i, hashes[i], b.start, b.end, b.kind, b.text, oldSorted[m].editedAt, changed = false)
                m <= -2 -> TrackedBlock(oldSorted[-2 - m].id, i, hashes[i], b.start, b.end, b.kind, b.text, now, changed = true)
                else -> TrackedBlock(newId(), i, hashes[i], b.start, b.end, b.kind, b.text, now, changed = true)
            }
        }
    }

    /** Pairs (old index, new index) of a longest common subsequence. Large inputs use a greedy pass to stay fast. */
    private fun lcs(a: List<String>, b: List<String>): List<Pair<Int, Int>> {
        val n = a.size
        val m = b.size
        if (n == 0 || m == 0) return emptyList()
        if (n.toLong() * m > 4_000_000L) {
            val out = ArrayList<Pair<Int, Int>>()
            var j = 0
            for (i in 0 until m) {
                var k = j
                while (k < n && a[k] != b[i]) k++
                if (k < n) {
                    out += k to i
                    j = k + 1
                }
            }
            return out
        }
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (x in n - 1 downTo 0) {
            for (y in m - 1 downTo 0) {
                dp[x][y] = if (a[x] == b[y]) dp[x + 1][y + 1] + 1 else maxOf(dp[x + 1][y], dp[x][y + 1])
            }
        }
        val out = ArrayList<Pair<Int, Int>>()
        var x = 0
        var y = 0
        while (x < n && y < m) {
            when {
                a[x] == b[y] -> {
                    out += x to y
                    x++
                    y++
                }

                dp[x + 1][y] >= dp[x][y + 1] -> x++

                else -> y++
            }
        }
        return out
    }
}
