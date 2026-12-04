package io.github.stivengjekaj.margin.feature.calendar

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.EmptyState
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import io.github.stivengjekaj.margin.core.ui.MarginIconButton
import io.github.stivengjekaj.margin.core.ui.MarginTopBar
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    onOpenNote: (String, Int) -> Unit,
    onOpenInbox: () -> Unit,
    modifier: Modifier = Modifier,
    startAt: Long? = null,
    detailExtras: DetailExtras? = ReminderExtras,
    viewModel: CalendarViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val detail by viewModel.detail.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setShowSystem(granted)
    }
    LaunchedEffect(startAt) { startAt?.let { viewModel.select(viewModel.dayOf(it)) } }
    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { e ->
            when (e) {
                is CalendarEvent.Message -> snackbar.showSnackbar(if (e.arg != null) resources.getString(e.text, e.arg) else resources.getString(e.text))

                is CalendarEvent.Moved -> {
                    val r = snackbar.showSnackbar(
                        message = resources.getString(R.string.cal_moved, e.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))),
                        actionLabel = resources.getString(R.string.cal_rewrite),
                        duration = SnackbarDuration.Long
                    )
                    if (r == SnackbarResult.ActionPerformed) viewModel.rewriteInNote(e.entryId)
                }
            }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            MarginTopBar(
                title = headerTitle(state),
                actions = {
                    MarginIconButton(AppIcon.Today, stringResource(R.string.cal_today), viewModel::today)
                    BadgedBox(badge = { if (state.inboxCount > 0) Badge { Text("${state.inboxCount}") } }) {
                        MarginIconButton(AppIcon.Inbox, stringResource(R.string.cal_inbox), onOpenInbox)
                    }
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        MarginIconButton(AppIcon.More, stringResource(R.string.cal_more), { menu = true })
                        DropdownMenu(menu, { menu = false }, containerColor = Margin.colors.surfaceHigh) {
                            DropdownMenuItem(
                                text = { Text(stringResource(if (state.showSystem) R.string.cal_hide_system else R.string.cal_show_system)) },
                                leadingIcon = { MarginIcon(AppIcon.Event, null) },
                                onClick = {
                                    menu = false
                                    when {
                                        state.showSystem -> viewModel.setShowSystem(false)
                                        viewModel.systemPermissionGranted() -> viewModel.setShowSystem(true)
                                        else -> permission.launch(Manifest.permission.READ_CALENDAR)
                                    }
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            ModeBar(state, viewModel)
            when (state.mode) {
                CalendarMode.MONTH -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    MonthView(
                        anchor = state.anchor,
                        items = state.items,
                        mondayFirst = state.weekStartsMonday,
                        onSelect = viewModel::select,
                        onOpenDay = viewModel::openDay,
                        onMove = viewModel::moveTo
                    )
                    DayList(state.anchor, state.items.on(state.anchor), state.use24Hour, viewModel, onOpen = { viewModel.selectedEntry.value = it })
                }

                CalendarMode.WEEK -> {
                    val first = state.anchor.with(TemporalAdjusters.previousOrSame(if (state.weekStartsMonday) DayOfWeek.MONDAY else DayOfWeek.SUNDAY))
                    TimelineView(
                        (0 until 7).map {
                            first.plusDays(it.toLong())
                        },
                        state.items,
                        state.use24Hour,
                        onOpen = { open(it, viewModel) },
                        onOpenDay = viewModel::openDay
                    )
                }

                CalendarMode.DAY -> Column {
                    QuickAdd(state.anchor, viewModel)
                    TimelineView(listOf(state.anchor), state.items, state.use24Hour, onOpen = { open(it, viewModel) }, onOpenDay = {})
                }

                CalendarMode.AGENDA -> AgendaView(state, viewModel)
            }
        }
    }
    detail?.let { entry ->
        DetailSheet(
            entry = entry,
            use24Hour = state.use24Hour,
            onDismissSheet = { viewModel.selectedEntry.value = null },
            onOpenNote = { path, offset ->
                viewModel.selectedEntry.value = null
                onOpenNote(path, offset)
            },
            vm = viewModel,
            extras = detailExtras
        )
    }
}

private fun open(item: CalItem, vm: CalendarViewModel) {
    if (item is CalItem.Note) vm.selectedEntry.value = item.entry.mention.id
}

@Composable
private fun headerTitle(s: CalendarUiState): String {
    val locale = io.github.stivengjekaj.margin.core.ui.currentLocale()
    return when (s.mode) {
        CalendarMode.DAY -> s.anchor.format(DateTimeFormatter.ofPattern("EEE d MMMM", locale))
        else -> YearMonth.from(s.anchor).format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)).replaceFirstChar { it.uppercase() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeBar(state: CalendarUiState, vm: CalendarViewModel) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Margin.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        MarginIconButton(AppIcon.ChevronLeft, stringResource(R.string.cal_previous), { vm.step(false) })
        val modes = listOf(
            CalendarMode.MONTH to R.string.cal_month,
            CalendarMode.WEEK to R.string.cal_week,
            CalendarMode.DAY to R.string.cal_day,
            CalendarMode.AGENDA to R.string.cal_agenda
        )
        Box(Modifier.weight(1f)) {
            io.github.stivengjekaj.margin.core.ui.CappedFontScale {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { i, (mode, label) ->
                        SegmentedButton(
                            selected = state.mode == mode,
                            onClick = { vm.setMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                            icon = {},
                            label = { Text(stringResource(label), style = Margin.type.caption, maxLines = 1) }
                        )
                    }
                }
            }
        }
        MarginIconButton(AppIcon.ChevronRight, stringResource(R.string.cal_next), { vm.step(true) })
    }
}

@Composable
private fun DayList(date: LocalDate, items: List<CalItem>, use24Hour: Boolean, vm: CalendarViewModel, onOpen: (Long) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = Margin.spacing.md)) {
        Text(
            date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", io.github.stivengjekaj.margin.core.ui.currentLocale())).replaceFirstChar {
                it.titlecase(io.github.stivengjekaj.margin.core.ui.currentLocale())
            },
            style = Margin.type.label,
            color = Margin.colors.primary,
            modifier = Modifier.padding(horizontal = Margin.spacing.lg).semantics { heading() }
        )
        QuickAdd(date, vm)
        if (items.isEmpty()) {
            Text(
                stringResource(R.string.cal_nothing),
                style = Margin.type.bodySmall,
                color = Margin.colors.textTertiary,
                modifier = Modifier.padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.sm)
            )
        }
        items.forEach { item -> EntryRow(item, use24Hour, onClick = { if (item is CalItem.Note) onOpen(item.entry.mention.id) }) }
        Text(
            stringResource(R.string.cal_drag_hint),
            style = Margin.type.caption,
            color = Margin.colors.textTertiary,
            modifier = Modifier.padding(Margin.spacing.lg)
        )
    }
}

@Composable
private fun QuickAdd(date: LocalDate, vm: CalendarViewModel) {
    var text by rememberSaveable(date) { mutableStateOf("") }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = { Text(stringResource(R.string.cal_quick_add_hint)) },
        singleLine = true,
        shape = Margin.shapes.medium,
        trailingIcon = {
            MarginIconButton(AppIcon.Add, stringResource(R.string.cal_quick_add), {
                vm.quickAdd(date, text)
                text = ""
            }, enabled = text.isNotBlank())
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            vm.quickAdd(date, text)
            text = ""
        }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.sm)
    )
}

@Composable
private fun AgendaView(state: CalendarUiState, vm: CalendarViewModel) {
    val groups = state.items.groupBy { vm.dayOf(it.start) }.toSortedMap()
    if (groups.isEmpty()) {
        EmptyState(AppIcon.ViewAgenda, stringResource(R.string.cal_nothing_agenda), stringResource(R.string.cal_nothing_agenda_message))
        return
    }
    val today = LocalDate.now()
    val todayLabel = stringResource(R.string.cal_today)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        groups.forEach { (day, list) ->
            item(key = "h$day") {
                Text(
                    day.format(DateTimeFormatter.ofPattern("EEEE d MMMM", io.github.stivengjekaj.margin.core.ui.currentLocale())).replaceFirstChar {
                        it.titlecase(io.github.stivengjekaj.margin.core.ui.currentLocale())
                    } +
                        if (day == today) " · $todayLabel" else "",
                    style = Margin.type.label,
                    color = if (day == today) Margin.colors.accent else Margin.colors.primary,
                    modifier = Modifier.padding(start = Margin.spacing.lg, top = Margin.spacing.lg, bottom = Margin.spacing.xs).semantics { heading() }
                )
            }
            items(list, key = { (it as? CalItem.Note)?.entry?.mention?.id?.let { id -> "n$id" } ?: "d${(it as CalItem.Device).event.id}${it.start}" }) { item ->
                EntryRow(item, state.use24Hour, onClick = { open(item, vm) })
            }
        }
    }
}
