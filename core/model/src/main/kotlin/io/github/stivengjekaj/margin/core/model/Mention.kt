package io.github.stivengjekaj.margin.core.model

import kotlinx.serialization.Serializable

/** How exact a resolved date is. */
@Serializable
enum class Granularity { DAY, TIME, RANGE, WEEK, MONTH }

/** The part of the pipeline that found a candidate. */
@Serializable
enum class Source { RULES, MLKIT, BOTH }

/** The review state of a mention. User values always win over parsed values. */
@Serializable
enum class MentionStatus { AUTO, CONFIRMED, DISMISSED, EDITED }

/**
 * A date mention that the app found in a note.
 * Times are epoch milliseconds. Zone is the zone that the parser used.
 */
data class Mention(
    val id: Long,
    val notePath: String,
    val blockId: String,
    val spanStart: Int,
    val spanEnd: Int,
    val spanTextHash: String,
    val originalText: String,
    val sentence: String,
    val resolvedStart: Long,
    val resolvedEnd: Long?,
    val granularity: Granularity,
    val confidence: Float,
    val isPlan: Boolean,
    val status: MentionStatus,
    val userTitle: String?,
    val userStart: Long?,
    val userEnd: Long?,
    val zoneId: String,
    val createdAt: Long,
    val updatedAt: Long
) {
    /** The start that the calendar shows. A user date wins over the parsed date. */
    val effectiveStart: Long get() = userStart ?: resolvedStart

    /** The end that the calendar shows, if any. */
    val effectiveEnd: Long? get() = if (userStart != null) userEnd else resolvedEnd

    /** True when the time of day is significant. A range of whole days, which starts at midnight, has no time. */
    val hasTime: Boolean
        get() = granularity == Granularity.TIME || (granularity == Granularity.RANGE && startsAfterMidnight())

    private fun startsAfterMidnight(): Boolean {
        val zone = runCatching { java.time.ZoneId.of(zoneId) }.getOrDefault(java.time.ZoneId.systemDefault())
        val t = java.time.Instant.ofEpochMilli(effectiveStart).atZone(zone).toLocalTime()
        return t.hour != 0 || t.minute != 0
    }
}
