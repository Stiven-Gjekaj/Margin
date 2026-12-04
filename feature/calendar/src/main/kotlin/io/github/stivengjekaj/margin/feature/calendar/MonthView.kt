package io.github.stivengjekaj.margin.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.stivengjekaj.margin.core.theme.Margin
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

/** The density level of a day, from 0 to 4, for the color ramp of the theme. */
internal fun densityLevel(count: Int): Int = when {
    count <= 0 -> -1
    count == 1 -> 0
    count == 2 -> 1
    count <= 4 -> 2
    count <= 6 -> 3
    else -> 4
}

/**
 * A month grid. Each day shows chips, and its color shows how full it is.
 * A long press on a chip starts a drag. A drop on another day moves the entry there.
 */
@Composable
internal fun MonthView(
    anchor: LocalDate,
    items: List<CalItem>,
    mondayFirst: Boolean,
    onSelect: (LocalDate) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onMove: (Long, LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val first = if (mondayFirst) DayOfWeek.MONDAY else DayOfWeek.SUNDAY
    val ym = YearMonth.from(anchor)
    val start = ym.atDay(1).with(TemporalAdjusters.previousOrSame(first))
    val today = LocalDate.now()
    val cells = remember { mutableStateMapOf<LocalDate, Rect>() }
    var drag by remember { mutableStateOf<DragState?>(null) }
    val haptics = LocalHapticFeedback.current
    var boxOrigin by remember { mutableStateOf(Offset.Zero) }

    // The cells have a fixed size, so the font scale has a limit here.
    io.github.stivengjekaj.margin.core.ui.CappedFontScale {
        Box(modifier.onGloballyPositioned { boxOrigin = it.boundsInRoot().topLeft }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Margin.spacing.sm)) {
                Row(Modifier.fillMaxWidth()) {
                    (0 until 7).forEach { i ->
                        val d = first.plus(i.toLong())
                        Text(
                            d.getDisplayName(TextStyle.SHORT, io.github.stivengjekaj.margin.core.ui.currentLocale()),
                            style = Margin.type.caption,
                            color = Margin.colors.textTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                for (w in 0 until 6) {
                    Row(Modifier.fillMaxWidth()) {
                        for (d in 0 until 7) {
                            val date = start.plusDays((w * 7 + d).toLong())
                            val dayItems = items.on(date)
                            DayCell(
                                date = date,
                                inMonth = YearMonth.from(date) == ym,
                                isToday = date == today,
                                selected = date == anchor,
                                dropTarget = drag?.let { ds -> cells[date]?.contains(ds.pointer) } == true,
                                items = dayItems,
                                onClick = { if (date == anchor) onOpenDay(date) else onSelect(date) },
                                onPositioned = { cells[date] = it },
                                onStartDrag = { item, at ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    drag = DragState(item, at, at)
                                },
                                onDrag = { delta -> drag = drag?.let { it.copy(pointer = it.pointer + delta) } },
                                onEndDrag = {
                                    val ds = drag
                                    drag = null
                                    val target = ds?.let { s -> cells.entries.firstOrNull { it.value.contains(s.pointer) }?.key }
                                    if (ds != null && target != null) onMove(ds.item.entry.mention.id, target)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            drag?.let { ds ->
                // The chip follows the finger while the user drags it.
                Text(
                    ds.item.title,
                    style = Margin.type.caption,
                    color = Margin.colors.onPrimary,
                    maxLines = 1,
                    modifier = Modifier
                        .offset { IntOffset((ds.pointer.x - boxOrigin.x).roundToInt() - 40, (ds.pointer.y - boxOrigin.y).roundToInt() - 80) }
                        .clip(Margin.shapes.small)
                        .background(Margin.colors.primary)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

private data class DragState(val item: CalItem.Note, val origin: Offset, val pointer: Offset)

@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    selected: Boolean,
    dropTarget: Boolean,
    items: List<CalItem>,
    onClick: () -> Unit,
    onPositioned: (Rect) -> Unit,
    onStartDrag: (CalItem.Note, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val level = densityLevel(items.size)
    val c = Margin.colors
    val bg = when {
        dropTarget -> c.accent.copy(alpha = 0.35f)
        level >= 0 -> c.density(level).copy(alpha = 0.55f)
        else -> c.surface.copy(alpha = 0f)
    }
    val label = buildString {
        append(date.dayOfMonth)
        append(' ')
        append(date.month.getDisplayName(TextStyle.FULL, io.github.stivengjekaj.margin.core.ui.currentLocale()))
        if (items.isNotEmpty()) append(", ").append(items.size)
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Column(
        modifier
            .aspectRatio(0.72f)
            .padding(1.dp)
            .clip(Margin.shapes.small)
            .background(bg)
            .then(if (selected) Modifier.border(2.dp, c.primary, Margin.shapes.small) else Modifier)
            .onGloballyPositioned {
                origin = it.boundsInRoot().topLeft
                onPositioned(it.boundsInRoot())
            }
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                this.selected = selected
            }
            .padding(3.dp)
    ) {
        Box(
            Modifier.size(22.dp).clip(Margin.shapes.pill).background(if (isToday) c.primary else c.surface.copy(alpha = 0f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "${date.dayOfMonth}",
                style = Margin.type.caption,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isToday -> c.onPrimary
                    inMonth -> c.textPrimary
                    else -> c.textTertiary
                }
            )
        }
        Spacer(Modifier.height(2.dp))
        items.take(3).forEach { item ->
            var chipOrigin by remember { mutableStateOf(Offset.Zero) }
            val dragMod = if (item is CalItem.Note) {
                Modifier.pointerInput(item.entry.mention.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { onStartDrag(item, chipOrigin + it) },
                        onDrag = { change, amount ->
                            change.consume()
                            onDrag(amount)
                        },
                        onDragEnd = onEndDrag,
                        onDragCancel = onEndDrag
                    )
                }
            } else {
                Modifier
            }
            Text(
                item.title,
                style = Margin.type.caption.copy(fontSize = Margin.type.caption.fontSize * 0.85f),
                color = c.onPrimary,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.dp)
                    .clip(Margin.shapes.small)
                    .background(item.color())
                    .onGloballyPositioned { chipOrigin = it.boundsInRoot().topLeft }
                    .then(dragMod)
                    .padding(horizontal = 3.dp)
            )
        }
        if (items.size > 3) {
            Text("+${items.size - 3}", style = Margin.type.caption, color = c.textSecondary)
        }
    }
}
