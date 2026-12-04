package io.github.stivengjekaj.margin.core.data.mentions

import io.github.stivengjekaj.margin.core.data.db.MentionEntity
import io.github.stivengjekaj.margin.core.data.markdown.NoteParser
import io.github.stivengjekaj.margin.core.model.MentionStatus
import kotlin.math.abs

/** A date found in a changed block. Offsets are relative to the block. */
data class Finding(
    val blockId: String,
    val relStart: Int,
    val relEnd: Int,
    val text: String,
    val normalized: String,
    val sentence: String,
    val start: Long,
    val end: Long?,
    val granularity: String,
    val confidence: Float,
    val isPlan: Boolean,
    val source: String,
    val zoneId: String
)

/** The start of each block in the new text. */
data class BlockPosition(val id: String, val start: Int)

/** What to write to the mention table. */
data class ReconcilePlan(
    val inserts: List<MentionEntity>,
    val updates: List<MentionEntity>,
    val deletes: List<Long>
)

/**
 * Joins new findings with the mentions of a note.
 *
 * Rules:
 * - A finding matches an old mention in the same block by its normalized text, then by its place.
 * - A DISMISSED mention never comes back for the same text. It stays as a tombstone.
 * - CONFIRMED and EDITED mentions keep the values of the user. Only the parsed values and the place change.
 * - An AUTO mention whose text is gone is deleted. A mention that the user changed becomes "not present", so its
 *   values come back if the text comes back, also in a different block.
 */
object MentionReconciler {
    private const val NEAR = 40

    fun reconcile(
        path: String,
        existing: List<MentionEntity>,
        blocks: List<BlockPosition>,
        changedBlocks: Set<String>,
        findings: List<Finding>,
        now: Long
    ): ReconcilePlan {
        val blockStart = blocks.associate { it.id to it.start }
        val inserts = ArrayList<MentionEntity>()
        val updates = LinkedHashMap<Long, MentionEntity>()
        val deletes = ArrayList<Long>()
        val claimed = HashSet<Long>()

        fun place(e: MentionEntity, blockId: String, rel: Int, len: Int): MentionEntity {
            val bs = blockStart[blockId] ?: 0
            return e.copy(blockId = blockId, blockOffset = rel, spanStart = bs + rel, spanEnd = bs + rel + len, present = true)
        }

        fun refresh(e: MentionEntity, f: Finding): MentionEntity {
            val base = place(e, f.blockId, f.relStart, f.relEnd - f.relStart)
            val changedValues = base.resolvedStart != f.start || base.resolvedEnd != f.end || base.originalText != f.text ||
                base.confidence != f.confidence || base.isPlan != f.isPlan || base.sentence != f.sentence || e.blockId != f.blockId ||
                e.spanStart != base.spanStart || !e.present
            if (!changedValues) return e
            return base.copy(
                originalText = f.text,
                normalizedText = f.normalized,
                spanTextHash = NoteParser.hash(f.normalized),
                sentence = f.sentence,
                resolvedStart = f.start,
                resolvedEnd = f.end,
                granularity = f.granularity,
                confidence = f.confidence,
                isPlan = f.isPlan,
                source = f.source,
                zoneId = f.zoneId,
                // A user date always wins over a parsed date.
                effectiveStart = e.userStart ?: f.start,
                updatedAt = now
            )
        }

        // 1. Changed blocks: match findings to old mentions in the same block.
        val byBlock = existing.groupBy { it.blockId }
        val unmatched = ArrayList<Finding>()
        for (blockId in changedBlocks) {
            val old = byBlock[blockId].orEmpty().toMutableList()
            val news = findings.filter { it.blockId == blockId }.sortedBy { it.relStart }
            for (f in news) {
                val sameText = old.filter { it.id !in claimed && it.normalizedText == f.normalized }
                    .minByOrNull { abs(it.blockOffset - f.relStart) }
                // "tomorrow" that grows into "tomorrow at noon" is the same mention.
                val grown = sameText ?: old.filter {
                    it.id !in claimed && (f.normalized.contains(it.normalizedText) || it.normalizedText.contains(f.normalized)) &&
                        abs(it.blockOffset - f.relStart) <= NEAR
                }.minByOrNull { abs(it.blockOffset - f.relStart) }
                val nearby = grown ?: old.filter { it.id !in claimed && abs(it.blockOffset - f.relStart) <= 3 }
                    .minByOrNull { abs(it.blockOffset - f.relStart) }
                if (nearby != null) {
                    claimed += nearby.id
                    updates[nearby.id] = refresh(nearby, f)
                } else {
                    unmatched += f
                }
            }
        }
        // 2. A finding with no match in its block can revive a tombstone of the same text in this note.
        for (f in unmatched) {
            val tomb = existing.filter { it.id !in claimed && it.status != MentionStatus.AUTO.name && it.normalizedText == f.normalized }
                .sortedWith(compareBy<MentionEntity> { it.present }.thenBy { abs(it.blockOffset - f.relStart) })
                .firstOrNull { !it.present || it.blockId !in blockStart || it.blockId in changedBlocks }
            if (tomb != null) {
                claimed += tomb.id
                updates[tomb.id] = refresh(tomb, f)
            } else {
                inserts += MentionEntity(
                    notePath = path,
                    blockId = f.blockId,
                    blockOffset = f.relStart,
                    spanStart = (blockStart[f.blockId] ?: 0) + f.relStart,
                    spanEnd = (blockStart[f.blockId] ?: 0) + f.relEnd,
                    spanTextHash = NoteParser.hash(f.normalized),
                    originalText = f.text,
                    normalizedText = f.normalized,
                    sentence = f.sentence,
                    resolvedStart = f.start,
                    resolvedEnd = f.end,
                    granularity = f.granularity,
                    confidence = f.confidence,
                    isPlan = f.isPlan,
                    status = MentionStatus.AUTO.name,
                    userTitle = null,
                    userStart = null,
                    userEnd = null,
                    effectiveStart = f.start,
                    zoneId = f.zoneId,
                    source = f.source,
                    present = true,
                    createdAt = now,
                    updatedAt = now
                )
            }
        }
        // 3. Old mentions that no finding claimed.
        for (e in existing) {
            if (e.id in claimed) continue
            val gone = e.blockId !in blockStart || e.blockId in changedBlocks
            if (gone) {
                if (e.status == MentionStatus.AUTO.name) {
                    deletes += e.id
                } else if (e.present) {
                    updates[e.id] = e.copy(present = false, updatedAt = now)
                }
            } else if (e.present) {
                // The block did not change. Only its place in the note can move.
                val moved = place(e, e.blockId, e.blockOffset, e.spanEnd - e.spanStart)
                if (moved.spanStart != e.spanStart) updates[e.id] = moved
            }
        }
        return ReconcilePlan(inserts, updates.values.toList(), deletes)
    }
}
