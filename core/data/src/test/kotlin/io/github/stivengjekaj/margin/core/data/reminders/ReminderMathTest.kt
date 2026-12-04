package io.github.stivengjekaj.margin.core.data.reminders

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderMathTest {
    private val z = ZoneId.of("Europe/Tirane")
    private fun ms(s: String) = LocalDateTime.parse(s).atZone(z).toInstant().toEpochMilli()

    @Test
    fun beforeATimedEntry() {
        assertEquals(ms("2027-03-12T14:45"), ReminderMath.trigger(ms("2027-03-12T15:00"), true, ReminderKind.Before(15), z, 9, 8))
        assertEquals(ms("2027-03-12T15:00"), ReminderMath.trigger(ms("2027-03-12T15:00"), true, ReminderKind.Before(0), z, 9, 8))
    }

    @Test
    fun allDayEntryUsesTheAllDayHour() {
        assertEquals(ms("2027-03-12T08:00"), ReminderMath.trigger(ms("2027-03-12T00:00"), false, ReminderKind.Before(60), z, 9, 8))
    }

    @Test
    fun morningOfUsesTheMorningHour() {
        assertEquals(ms("2027-03-12T08:00"), ReminderMath.trigger(ms("2027-03-12T15:00"), true, ReminderKind.MorningOf, z, 9, 8))
    }

    @Test
    fun reminderAcrossTheSummerTimeChange() {
        // 28 March 2027: clocks go from 02:00 to 03:00. One hour before 03:30 is 01:30 local.
        assertEquals(ms("2027-03-28T01:30"), ReminderMath.trigger(ms("2027-03-28T03:30"), true, ReminderKind.Before(60), z, 9, 8))
    }

    @Test
    fun nextDigestIsTodayOrTomorrow() {
        assertEquals(ms("2027-03-12T08:00"), ReminderMath.nextDigest(ms("2027-03-12T07:00"), 8, z))
        assertEquals(ms("2027-03-13T08:00"), ReminderMath.nextDigest(ms("2027-03-12T08:00"), 8, z))
    }
}
