package io.github.stivengjekaj.margin.core.ui

import android.text.format.DateUtils

/** A short relative time, such as "5 minutes ago", in the language of the device. */
fun relativeTime(epochMs: Long, now: Long = System.currentTimeMillis()): String =
    DateUtils.getRelativeTimeSpanString(epochMs, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
