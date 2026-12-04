package io.github.stivengjekaj.margin.core.data.reminders

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** The kinds of reminder that a user can set on an entry. */
sealed interface ReminderKind {
    /** [minutes] before the start. 0 is at the start. */
    data class Before(val minutes: Int) : ReminderKind

    /** On the morning of the day, at the digest hour. */
    data object MorningOf : ReminderKind
}

/** Pure time math for reminders, so that tests can check it. */
object ReminderMath {
    /**
     * The trigger time of a reminder. An entry with no time of day starts at [allDayHour] for a "before" reminder,
     * because a reminder at midnight helps nobody.
     */
    fun trigger(startMs: Long, hasTime: Boolean, kind: ReminderKind, zone: ZoneId, allDayHour: Int, morningHour: Int): Long {
        val start = Instant.ofEpochMilli(startMs).atZone(zone)
        return when (kind) {
            is ReminderKind.Before -> {
                val base = if (hasTime) start else start.toLocalDate().atTime(LocalTime.of(allDayHour, 0)).atZone(zone)
                base.minusMinutes(kind.minutes.toLong()).toInstant().toEpochMilli()
            }

            ReminderKind.MorningOf -> start.toLocalDate().atTime(LocalTime.of(morningHour, 0)).atZone(zone).toInstant().toEpochMilli()
        }
    }

    /** The next time of the morning digest after [nowMs]. */
    fun nextDigest(nowMs: Long, hour: Int, zone: ZoneId): Long {
        val now = Instant.ofEpochMilli(nowMs).atZone(zone)
        var t = now.toLocalDate().atTime(LocalTime.of(hour, 0)).atZone(zone)
        if (!t.isAfter(now)) t = t.plusDays(1)
        return t.toInstant().toEpochMilli()
    }
}
