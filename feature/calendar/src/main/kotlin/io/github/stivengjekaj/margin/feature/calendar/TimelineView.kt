package io.github.stivengjekaj.margin.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.formatTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

private val HourHeight = 56.dp

/** A timeline for one or more days, with an all-day section on top. */
@Composable
internal fun TimelineView(
    days: List<LocalDate>,
    items: List<CalItem>,
    use24Hour: Boolean,
    onOpen: (CalItem) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    LaunchedEffect(days.first()) { scroll.scrollTo(with(density) { (HourHeight * 7).roundToPx() }) }
    Column(modifier.fillMaxSize()) {
        if (days.size > 1) {
            Row(Modifier.fillMaxWidth().padding(start = 48.dp)) {
                days.forEach { d ->
                    Column(Modifier.weight(1f).clickable { onOpenDay(d) }.padding(vertical = 4.dp)) {
                        Text(
                            d.dayOfWeek.getDisplayName(TextStyle.SHORT, io.github.stivengjekaj.margin.core.ui.currentLocale()),
                            style = Margin.type.caption,
                            color = Margin.colors.textTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "${d.dayOfMonth}",
                            style = Margin.type.label,
                            fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal,
                            color = if (d == today) Margin.colors.primary else Margin.colors.textPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        // All-day section.
        val allDay = days.map { d -> items.on(d).filter { it.allDay } }
        if (allDay.any { it.isNotEmpty() }) {
            Row(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.cal_all_day),
                    style = Margin.type.caption,
                    color = Margin.colors.textTertiary,
                    modifier = Modifier.width(48.dp).padding(4.dp)
                )
                allDay.forEach { list ->
                    Column(Modifier.weight(1f).padding(1.dp)) {
                        list.take(3).forEach { item -> Chip(item, onOpen) }
                    }
                }
            }
            HorizontalDivider(color = Margin.colors.border)
        }
        Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Column {
                (0 until 24).forEach { h ->
                    Row(Modifier.height(HourHeight)) {
                        Text(
                            if (use24Hour) "%02d:00".format(h) else "${if (h % 12 == 0) 12 else h % 12} ${if (h < 12) "AM" else "PM"}",
                            style = Margin.type.caption,
                            color = Margin.colors.textTertiary,
                            modifier = Modifier.width(48.dp).padding(start = 4.dp)
                        )
                        HorizontalDivider(color = Margin.colors.border.copy(alpha = 0.6f), modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
            BoxWithConstraints(Modifier.padding(start = 48.dp).fillMaxWidth().height(HourHeight * 24)) {
                val colWidth = maxWidth / days.size
                days.forEachIndexed { col, d ->
                    val timed = items.on(d).filter { !it.allDay }
                    val lanes = assignLanes(timed, d, zone)
                    timed.forEach { item ->
                        val (startMin, endMin) = minutesOn(item, d, zone)
                        val lane = lanes[item] ?: (0 to 1)
                        val w = colWidth / lane.second
                        Box(
                            Modifier
                                .offset(x = colWidth * col + w * lane.first, y = HourHeight * (startMin / 60f) + 8.dp)
                                .width(w - 2.dp)
                                .height((HourHeight * ((endMin - startMin) / 60f)).coerceAtLeast(24.dp))
                                .clip(Margin.shapes.small)
                                .background(item.color().copy(alpha = 0.9f))
                                .clickable { onOpen(item) }
                                .padding(4.dp)
                                .semantics(mergeDescendants = true) { contentDescription = "${formatTime(item.start, use24Hour)}, ${item.title}" }
                        ) {
                            Text(
                                item.title,
                                style = Margin.type.caption,
                                color = Margin.colors.onPrimary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (today in days) {
                    val now = java.time.LocalTime.now()
                    val col = days.indexOf(today)
                    Box(
                        Modifier
                            .offset(x = colWidth * col, y = HourHeight * ((now.hour * 60 + now.minute) / 60f) + 8.dp)
                            .width(colWidth)
                            .height(2.dp)
                            .background(Margin.colors.accent)
                    )
                }
            }
        }
    }
}

@Composable
private fun Chip(item: CalItem, onOpen: (CalItem) -> Unit) {
    Text(
        item.title,
        style = Margin.type.caption,
        color = Margin.colors.onPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
            .clip(Margin.shapes.small)
            .background(item.color())
            .clickable { onOpen(item) }
            .padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

/** The start and end of an item on [day], in minutes from midnight. One hour when there is no end. */
private fun minutesOn(item: CalItem, day: LocalDate, zone: ZoneId): Pair<Int, Int> {
    val s = Instant.ofEpochMilli(item.start).atZone(zone)
    val e = item.end?.let { Instant.ofEpochMilli(it).atZone(zone) } ?: s.plusHours(1)
    val startMin = if (s.toLocalDate().isBefore(day)) 0 else s.hour * 60 + s.minute
    val endMin = if (e.toLocalDate().isAfter(day)) 24 * 60 else (e.hour * 60 + e.minute).coerceAtLeast(startMin + 30)
    return startMin to endMin.coerceAtMost(24 * 60)
}

/** Puts items that overlap side by side. The value is (lane, number of lanes). */
private fun assignLanes(items: List<CalItem>, day: LocalDate, zone: ZoneId): Map<CalItem, Pair<Int, Int>> {
    val sorted = items.sortedBy { minutesOn(it, day, zone).first }
    val laneEnds = ArrayList<Int>()
    val lane = HashMap<CalItem, Int>()
    for (i in sorted) {
        val (s, e) = minutesOn(i, day, zone)
        val idx = laneEnds.indexOfFirst { it <= s }.let { if (it < 0) laneEnds.size.also { laneEnds += 0 } else it }
        laneEnds[idx] = e
        lane[i] = idx
    }
    val total = laneEnds.size.coerceAtLeast(1)
    return lane.mapValues { it.value to total }
}
