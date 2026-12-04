package io.github.stivengjekaj.margin.core.ui

import android.text.format.DateUtils

/** A short relative time, such as "5 minutes ago", in the language of the device. */
fun relativeTime(epochMs: Long, now: Long = System.currentTimeMillis(), justNow: String? = null): String =
    if (justNow != null && kotlin.math.abs(now - epochMs) < DateUtils.MINUTE_IN_MILLIS) {
        justNow
    } else {
        DateUtils.getRelativeTimeSpanString(epochMs, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
    }

/** A short date and time, such as "Fri 19 Mar, 15:00", in the language of the device. */
fun formatMoment(epochMs: Long, withTime: Boolean, use24Hour: Boolean, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String {
    val t = java.time.Instant.ofEpochMilli(epochMs).atZone(zone)
    val pattern = if (t.year == java.time.LocalDate.now(zone).year) "EEE d MMM" else "EEE d MMM yyyy"
    val date = java.time.format.DateTimeFormatter.ofPattern(pattern, java.util.Locale.getDefault()).format(t)
    if (!withTime) return date
    val time = java.time.format.DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", java.util.Locale.getDefault()).format(t)
    return "$date, $time"
}

/** A time of day, such as "15:00" or "3:00 PM". */
fun formatTime(epochMs: Long, use24Hour: Boolean, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String =
    java.time.format.DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", java.util.Locale.getDefault())
        .format(java.time.Instant.ofEpochMilli(epochMs).atZone(zone))

/**
 * The locale of the current configuration. A composable that formats a date reads it here, not with Locale.getDefault(),
 * so that it composes again when the user changes the app language.
 */
@androidx.compose.runtime.Composable
@androidx.compose.runtime.ReadOnlyComposable
fun currentLocale(): java.util.Locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
