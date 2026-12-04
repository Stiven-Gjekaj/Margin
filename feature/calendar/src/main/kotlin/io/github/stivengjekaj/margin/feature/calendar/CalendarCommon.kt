package io.github.stivengjekaj.margin.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.stivengjekaj.margin.core.model.MentionStatus
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.ConfidenceDot
import io.github.stivengjekaj.margin.core.ui.formatTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal fun CalItem.days(zone: ZoneId = ZoneId.systemDefault()): ClosedRange<LocalDate> {
    val s = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
    val e = end?.let { Instant.ofEpochMilli(it - 1).atZone(zone).toLocalDate() }?.takeIf { !it.isBefore(s) } ?: s
    return s..e
}

internal fun List<CalItem>.on(date: LocalDate) = filter { date in it.days() }

/** The color of an item: the accent for notes, the calendar color for device events. */
@Composable
internal fun CalItem.color(): Color = when (this) {
    is CalItem.Note -> if (entry.mention.status == MentionStatus.AUTO) Margin.colors.secondary else Margin.colors.primary
    is CalItem.Device -> Color(event.color) // theme-guard: allow (the device calendar gives this color)
}

/** One row in a list of entries: time, title, note name, and a confidence dot for AUTO items. */
@Composable
internal fun EntryRow(item: CalItem, use24Hour: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val time = if (item.allDay) stringResource(R.string.cal_all_day) else formatTime(item.start, use24Hour)
    val subtitle = when (item) {
        is CalItem.Note -> stringResource(R.string.cal_from_note, item.entry.noteName)
        is CalItem.Device -> stringResource(R.string.cal_device_event, item.event.calendarName)
    }
    val desc = "$time, ${item.title}, $subtitle"
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = item is CalItem.Note, onClick = onClick)
            .padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.sm)
            .semantics(mergeDescendants = true) { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Margin.spacing.md)
    ) {
        Box(Modifier.width(4.dp).heightIn(min = 36.dp).fillMaxHeight().clip(Margin.shapes.pill).background(item.color()))
        Text(time, style = Margin.type.caption, color = Margin.colors.textSecondary, modifier = Modifier.width(64.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = Margin.type.body, color = Margin.colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = Margin.type.caption, color = Margin.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (item is CalItem.Note && item.entry.mention.status == MentionStatus.AUTO) {
            ConfidenceDot(item.entry.mention.confidence, Modifier.semantics { contentDescription = "" })
        }
    }
}
