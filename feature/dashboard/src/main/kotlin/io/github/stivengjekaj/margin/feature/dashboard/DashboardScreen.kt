package io.github.stivengjekaj.margin.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stivengjekaj.margin.core.data.mentions.CalendarEntry
import io.github.stivengjekaj.margin.core.model.CardConfig
import io.github.stivengjekaj.margin.core.model.CardType
import io.github.stivengjekaj.margin.core.model.NoteMeta
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.MarginCard
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import io.github.stivengjekaj.margin.core.ui.MarginIconButton
import io.github.stivengjekaj.margin.core.ui.MarginTopBar
import io.github.stivengjekaj.margin.core.ui.formatMoment
import io.github.stivengjekaj.margin.core.ui.formatTime
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@Composable
fun DashboardScreen(
    onOpenNote: (String, Int) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenInbox: () -> Unit,
    onSearchTag: (String) -> Unit,
    modifier: Modifier = Modifier,
    vm: DashboardViewModel = hiltViewModel()
) {
    val data by vm.data.collectAsStateWithLifecycle()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val settings by vm.settingsState.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(resources.getString(it)) } }

    val bounds = remember { mutableStateMapOf<Int, Rect>() }
    var drag by remember { mutableStateOf<Pair<Int, Offset>?>(null) }
    val haptics = LocalHapticFeedback.current

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            MarginTopBar(greeting(), actions = {
                if (editing) {
                    AddCardMenu(layout.missing) { t -> vm.updateLayout { it.add(t) } }
                    TextButton(onClick = { editing = false }) { Text(stringResource(R.string.dash_done)) }
                } else {
                    MarginIconButton(AppIcon.Edit, stringResource(R.string.dash_edit), { editing = true })
                }
            })
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (editing) {
                Text(
                    stringResource(R.string.dash_drag_hint),
                    style = Margin.type.caption,
                    color = Margin.colors.textSecondary,
                    modifier = Modifier.padding(horizontal = Margin.spacing.lg)
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(Margin.spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Margin.spacing.md),
                verticalArrangement = Arrangement.spacedBy(Margin.spacing.md),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(layout.cards, key = { _, c -> c.type.name }, span = { _, c -> GridItemSpan(if (c.wide) 2 else 1) }) { index, card ->
                    // Read the offset now. The layer block runs later, when the drag can be over.
                    val dragOffset = drag?.takeIf { it.first == index }?.second
                    Box(
                        Modifier
                            .onGloballyPositioned { bounds[index] = it.boundsInRoot() }
                            .graphicsLayer {
                                if (dragOffset != null) {
                                    translationX = dragOffset.x
                                    translationY = dragOffset.y
                                    scaleX = 1.03f
                                    scaleY = 1.03f
                                    alpha = 0.9f
                                }
                            }
                            .then(
                                if (editing) {
                                    Modifier.pointerInput(index, layout) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                drag = index to Offset.Zero
                                            },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                drag = drag?.let { it.first to (it.second + amount) }
                                            },
                                            onDragEnd = {
                                                val d = drag
                                                drag = null
                                                if (d != null) {
                                                    val origin = bounds[d.first] ?: return@detectDragGesturesAfterLongPress
                                                    val center = origin.center + d.second
                                                    val target = bounds.entries.firstOrNull { it.key != d.first && it.value.contains(center) }?.key
                                                    if (target != null) vm.updateLayout { it.move(d.first, target) }
                                                }
                                            },
                                            onDragCancel = { drag = null }
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Card(
                            card = card,
                            data = data,
                            use24Hour = settings.layout.use24Hour,
                            mondayFirst = settings.layout.weekStartsOnMonday,
                            editing = editing,
                            onOpenNote = onOpenNote,
                            onOpenCalendar = onOpenCalendar,
                            onOpenInbox = onOpenInbox,
                            onSearchTag = onSearchTag,
                            onCapture = vm::capture,
                            onRemove = { vm.updateLayout { it.remove(index) } },
                            onResize = { vm.updateLayout { it.toggleWide(index) } },
                            onUp = { vm.updateLayout { it.move(index, index - 1) } },
                            onDown = { vm.updateLayout { it.move(index, index + 1) } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun greeting(): String {
    val h = LocalTime.now().hour
    return stringResource(
        when {
            h < 12 -> R.string.dash_greeting_morning
            h < 18 -> R.string.dash_greeting_day
            else -> R.string.dash_greeting_evening
        }
    )
}

@Composable
private fun AddCardMenu(missing: List<CardType>, onAdd: (CardType) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        MarginIconButton(AppIcon.Add, stringResource(R.string.dash_add), { open = true }, enabled = missing.isNotEmpty())
        DropdownMenu(open, { open = false }, containerColor = Margin.colors.surfaceHigh) {
            missing.forEach { t ->
                DropdownMenuItem(text = { Text(cardTitle(t)) }, onClick = {
                    open = false
                    onAdd(t)
                })
            }
        }
    }
}

@Composable
private fun cardTitle(t: CardType) = stringResource(
    when (t) {
        CardType.TODAY -> R.string.card_today
        CardType.UPCOMING -> R.string.card_upcoming
        CardType.INBOX -> R.string.card_inbox
        CardType.RECENT_NOTES -> R.string.card_recent
        CardType.PINNED_NOTES -> R.string.card_pinned
        CardType.QUICK_CAPTURE -> R.string.card_capture
        CardType.MINI_MONTH -> R.string.card_month
        CardType.TAG_CLOUD -> R.string.card_tags
        CardType.LAST_YEAR -> R.string.card_last_year
    }
)

@Composable
private fun Card(
    card: CardConfig,
    data: DashboardData,
    use24Hour: Boolean,
    mondayFirst: Boolean,
    editing: Boolean,
    onOpenNote: (String, Int) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenInbox: () -> Unit,
    onSearchTag: (String) -> Unit,
    onCapture: (String) -> Unit,
    onRemove: () -> Unit,
    onResize: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit
) {
    MarginCard(modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp), contentPadding = Margin.spacing.md) {
        Text(cardTitle(card.type), style = Margin.type.label, color = Margin.colors.primary, modifier = Modifier.semantics { heading() })
        if (editing) {
            // The buttons also let TalkBack users move cards without a drag.
            Row(verticalAlignment = Alignment.CenterVertically) {
                MarginIconButton(AppIcon.ExpandLess, stringResource(R.string.dash_move_up), onUp)
                MarginIconButton(AppIcon.ExpandMore, stringResource(R.string.dash_move_down), onDown)
                MarginIconButton(AppIcon.Swap, stringResource(R.string.dash_resize), onResize)
                MarginIconButton(AppIcon.Close, stringResource(R.string.dash_remove), onRemove)
            }
        }
        when (card.type) {
            CardType.TODAY -> EntryList(data.today, use24Hour, stringResource(R.string.dash_nothing_today), onOpenNote, showDay = false)

            CardType.UPCOMING -> EntryList(data.upcoming.take(6), use24Hour, stringResource(R.string.dash_nothing_upcoming), onOpenNote, showDay = true)

            CardType.INBOX -> Column(Modifier.fillMaxWidth().clickable(onClick = onOpenInbox).padding(vertical = Margin.spacing.sm)) {
                Text(if (data.inboxCount > 0) "${data.inboxCount}" else "✓", style = Margin.type.display, color = Margin.colors.textPrimary)
                Text(
                    if (data.inboxCount > 0) stringResource(R.string.dash_inbox_items, data.inboxCount) else stringResource(R.string.dash_inbox_none),
                    style = Margin.type.caption,
                    color = Margin.colors.textSecondary
                )
            }

            CardType.RECENT_NOTES -> NoteList(data.recent, stringResource(R.string.dash_no_recent), onOpenNote)

            CardType.PINNED_NOTES -> NoteList(data.pinned, stringResource(R.string.dash_no_pinned), onOpenNote)

            CardType.QUICK_CAPTURE -> Capture(onCapture)

            CardType.MINI_MONTH -> MiniMonth(data.monthCounts, mondayFirst, onOpenCalendar)

            CardType.TAG_CLOUD -> TagCloud(data, onSearchTag)

            CardType.LAST_YEAR -> {
                if (data.lastYear.isEmpty() && data.lastYearNotes.isEmpty()) {
                    Text(stringResource(R.string.dash_no_last_year), style = Margin.type.bodySmall, color = Margin.colors.textTertiary)
                }
                EntryList(data.lastYear, use24Hour, null, onOpenNote, showDay = false)
                NoteList(data.lastYearNotes, null, onOpenNote)
            }
        }
    }
}

@Composable
private fun EntryList(list: List<CalendarEntry>, use24Hour: Boolean, empty: String?, onOpenNote: (String, Int) -> Unit, showDay: Boolean) {
    if (list.isEmpty() && empty != null) {
        Text(empty, style = Margin.type.bodySmall, color = Margin.colors.textTertiary, modifier = Modifier.padding(vertical = Margin.spacing.xs))
    }
    list.forEach { e ->
        val m = e.mention
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onOpenNote(m.notePath, m.spanStart) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (showDay) {
                    formatMoment(m.effectiveStart, m.hasTime, use24Hour)
                } else if (m.hasTime) {
                    formatTime(m.effectiveStart, use24Hour)
                } else {
                    "•"
                },
                style = Margin.type.caption,
                color = Margin.colors.textSecondary,
                modifier = Modifier.padding(end = Margin.spacing.sm).let { if (showDay) it else it.padding(end = 0.dp) }
            )
            Text(
                e.title,
                style = Margin.type.bodySmall,
                color = Margin.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NoteList(list: List<NoteMeta>, empty: String?, onOpenNote: (String, Int) -> Unit) {
    if (list.isEmpty() && empty != null) Text(empty, style = Margin.type.bodySmall, color = Margin.colors.textTertiary)
    list.take(5).forEach { n ->
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onOpenNote(n.path, -1) }, verticalAlignment = Alignment.CenterVertically) {
            MarginIcon(AppIcon.Note, null, size = 16.dp, tint = Margin.colors.textTertiary)
            Text(
                n.title,
                style = Margin.type.bodySmall,
                color = Margin.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = Margin.spacing.sm)
            )
        }
    }
}

@Composable
private fun Capture(onCapture: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = { Text(stringResource(R.string.dash_capture_hint)) },
        singleLine = true,
        shape = Margin.shapes.medium,
        trailingIcon = {
            MarginIconButton(AppIcon.Add, stringResource(R.string.dash_capture_save), {
                onCapture(text)
                text = ""
            }, enabled = text.isNotBlank())
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            onCapture(text)
            text = ""
        }),
        modifier = Modifier.fillMaxWidth().padding(top = Margin.spacing.xs)
    )
}

@Composable
private fun MiniMonth(counts: Map<LocalDate, Int>, mondayFirst: Boolean, onOpen: () -> Unit) {
    val ym = YearMonth.now()
    val start = ym.atDay(1).with(TemporalAdjusters.previousOrSame(if (mondayFirst) DayOfWeek.MONDAY else DayOfWeek.SUNDAY))
    val today = LocalDate.now()
    Column(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Text(
            ym.format(DateTimeFormatter.ofPattern("LLLL", io.github.stivengjekaj.margin.core.ui.currentLocale())).replaceFirstChar {
                it.uppercase()
            },
            style = Margin.type.caption,
            color = Margin.colors.textSecondary
        )
        for (w in 0 until 6) {
            val weekStart = start.plusDays((w * 7).toLong())
            if (w > 0 && YearMonth.from(weekStart) != ym) break
            Row {
                for (d in 0 until 7) {
                    val date = weekStart.plusDays(d.toLong())
                    val n = counts[date] ?: 0
                    val level = when {
                        n <= 0 -> -1
                        n == 1 -> 0
                        n == 2 -> 1
                        n <= 4 -> 2
                        else -> 4
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(1.dp)
                            .clip(Margin.shapes.small)
                            .background(
                                if (level >=
                                    0
                                ) {
                                    Margin.colors.density(level)
                                } else {
                                    Margin.colors.surfaceHigh.copy(alpha = if (YearMonth.from(date) == ym) 1f else 0.3f)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${date.dayOfMonth}",
                            style = Margin.type.caption.copy(fontSize = Margin.type.caption.fontSize * 0.75f),
                            color = if (date == today) Margin.colors.accent else Margin.colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagCloud(data: DashboardData, onSearchTag: (String) -> Unit) {
    if (data.tags.isEmpty()) {
        Text(stringResource(R.string.dash_no_tags), style = Margin.type.bodySmall, color = Margin.colors.textTertiary)
        return
    }
    val max = data.tags.maxOf { it.count }.coerceAtLeast(1)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Margin.spacing.sm)) {
        data.tags.forEach { t ->
            val scale = 0.85f + 0.5f * t.count / max
            Text(
                "#${t.tag}",
                style = Margin.type.body.copy(fontSize = Margin.type.body.fontSize * scale),
                color = Margin.colors.accent,
                modifier = Modifier.minimumInteractiveComponentSize().clip(Margin.shapes.small).clickable { onSearchTag(t.tag) }.padding(4.dp)
            )
        }
    }
}
