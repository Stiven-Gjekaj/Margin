package io.github.stivengjekaj.margin.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.stivengjekaj.margin.core.data.calendar.DailyNotes
import io.github.stivengjekaj.margin.core.data.calendar.SystemCalendarRepository
import io.github.stivengjekaj.margin.core.data.calendar.SystemEvent
import io.github.stivengjekaj.margin.core.data.mentions.CalendarEntry
import io.github.stivengjekaj.margin.core.data.mentions.MentionRepository
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.data.notes.SaveResult
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.model.Granularity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CalendarMode { MONTH, WEEK, DAY, AGENDA }

/** One thing to show: a mention from a note, or an event from a device calendar. */
sealed interface CalItem {
    val start: Long
    val end: Long?
    val allDay: Boolean
    val title: String

    data class Note(val entry: CalendarEntry) : CalItem {
        override val start get() = entry.mention.effectiveStart
        override val end get() = entry.mention.effectiveEnd
        override val allDay get() = !entry.mention.hasTime
        override val title get() = entry.title
    }

    data class Device(val event: SystemEvent) : CalItem {
        override val start get() = event.start
        override val end get() = event.end
        override val allDay get() = event.allDay
        override val title get() = event.title
    }
}

data class CalendarUiState(
    val mode: CalendarMode = CalendarMode.MONTH,
    val anchor: LocalDate = LocalDate.now(),
    val items: List<CalItem> = emptyList(),
    val weekStartsMonday: Boolean = true,
    val use24Hour: Boolean = true,
    val showSystem: Boolean = false,
    val inboxCount: Int = 0
)

sealed interface CalendarEvent {
    data class Message(val text: Int, val arg: String? = null) : CalendarEvent

    data class Moved(val entryId: Long, val date: LocalDate) : CalendarEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val mentions: MentionRepository,
    private val notes: NotesRepository,
    private val daily: DailyNotes,
    private val system: SystemCalendarRepository,
    private val settings: SettingsRepository
) : ViewModel() {
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val mode = MutableStateFlow(CalendarMode.MONTH)
    private val anchor = MutableStateFlow(LocalDate.now())
    private val events = Channel<CalendarEvent>(Channel.BUFFERED)
    val eventFlow: Flow<CalendarEvent> = events.receiveAsFlow()

    /** The id of the entry whose detail sheet is open. */
    val selectedEntry = MutableStateFlow<Long?>(null)

    fun range(m: CalendarMode, a: LocalDate, mondayFirst: Boolean): Pair<LocalDate, LocalDate> {
        val first = if (mondayFirst) DayOfWeek.MONDAY else DayOfWeek.SUNDAY
        return when (m) {
            CalendarMode.MONTH -> {
                val start = YearMonth.from(a).atDay(1).with(TemporalAdjusters.previousOrSame(first))
                start to start.plusDays(42)
            }

            CalendarMode.WEEK -> {
                val start = a.with(TemporalAdjusters.previousOrSame(first))
                start to start.plusDays(7)
            }

            CalendarMode.DAY -> a to a.plusDays(1)

            CalendarMode.AGENDA -> a to a.plusDays(60)
        }
    }

    private val window = combine(mode, anchor, settings.settings) { m, a, s -> Triple(m, a, s) }

    private val items: Flow<List<CalItem>> = window.flatMapLatest { (m, a, s) ->
        val (from, to) = range(m, a, s.layout.weekStartsOnMonday)
        val fromMs = from.atStartOfDay(zone).toInstant().toEpochMilli()
        val toMs = to.atStartOfDay(zone).toInstant().toEpochMilli()
        mentions.range(fromMs, toMs).flatMapLatest { list ->
            flow {
                val device = if (s.showSystemCalendars) system.events(fromMs, toMs, s.hiddenSystemCalendarIds) else emptyList()
                emit(list.map { CalItem.Note(it) } + device.map { CalItem.Device(it) })
            }
        }
    }

    val state: StateFlow<CalendarUiState> = combine(window, items, mentions.inboxCount) { (m, a, s), list, inbox ->
        CalendarUiState(m, a, list.sortedBy { it.start }, s.layout.weekStartsOnMonday, s.layout.use24Hour, s.showSystemCalendars, inbox)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CalendarUiState())

    val detail: StateFlow<CalendarEntry?> = selectedEntry.flatMapLatest { id -> if (id == null) flow { emit(null) } else mentions.observe(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun setMode(m: CalendarMode) {
        mode.value = m
    }

    fun select(date: LocalDate) {
        anchor.value = date
    }

    fun today() {
        anchor.value = LocalDate.now()
    }

    fun step(forward: Boolean) {
        val n = if (forward) 1L else -1L
        anchor.value = when (mode.value) {
            CalendarMode.MONTH -> anchor.value.plusMonths(n)
            CalendarMode.WEEK -> anchor.value.plusWeeks(n)
            CalendarMode.DAY -> anchor.value.plusDays(n)
            CalendarMode.AGENDA -> anchor.value.plusDays(30 * n)
        }
    }

    fun openDay(date: LocalDate) {
        anchor.value = date
        mode.value = CalendarMode.DAY
    }

    fun setShowSystem(show: Boolean) = viewModelScope.launch { settings.update { it.copy(showSystemCalendars = show) } }

    fun quickAdd(date: LocalDate, text: String) = viewModelScope.launch {
        if (text.isBlank()) return@launch
        runCatching { daily.add(date, text) }
            .onSuccess { events.send(CalendarEvent.Message(R.string.cal_added, it.substringAfterLast('/').removeSuffix(".md"))) }
            .onFailure { events.send(CalendarEvent.Message(R.string.cal_rewrite_failed)) }
    }

    fun confirm(id: Long) = viewModelScope.launch { mentions.confirm(id) }

    fun dismiss(id: Long) = viewModelScope.launch {
        mentions.dismiss(id)
        if (selectedEntry.value == id) selectedEntry.value = null
    }

    fun editDate(id: Long, date: LocalDate, time: LocalTime?) = viewModelScope.launch {
        val start = (if (time != null) date.atTime(time) else date.atStartOfDay()).atZone(zone).toInstant().toEpochMilli()
        mentions.edit(id, start, null, null, if (time != null) Granularity.TIME else Granularity.DAY)
    }

    fun editTitle(id: Long, title: String) = viewModelScope.launch { mentions.edit(id, null, null, title) }

    fun resetDate(id: Long) = viewModelScope.launch { mentions.resetDate(id) }

    /** Moves an entry to [date]. It keeps the time of day. The note text does not change. */
    fun moveTo(id: Long, date: LocalDate) = viewModelScope.launch {
        val e = mentions.get(id) ?: return@launch
        val m = e.mention
        val old = java.time.Instant.ofEpochMilli(m.effectiveStart).atZone(zone)
        if (old.toLocalDate() == date) return@launch
        val start = date.atTime(old.toLocalTime()).atZone(zone).toInstant().toEpochMilli()
        val end = m.effectiveEnd?.let { it + (start - m.effectiveStart) }
        mentions.edit(id, start, end, null, m.granularity)
        events.send(CalendarEvent.Moved(id, date))
    }

    /** Writes the new date into the note, in place of the old date words. */
    fun rewriteInNote(id: Long) = viewModelScope.launch {
        val e = mentions.get(id) ?: return@launch
        val m = e.mention
        val ok = runCatching {
            val content = notes.read(m.notePath)
            if (m.spanEnd > content.text.length || content.text.substring(m.spanStart, m.spanEnd) != m.originalText) return@runCatching false
            val t = java.time.Instant.ofEpochMilli(m.effectiveStart).atZone(zone)
            val phrase = if (m.hasTime) "${t.toLocalDate()} ${"%02d:%02d".format(t.hour, t.minute)}" else t.toLocalDate().toString()
            val newText = content.text.replaceRange(m.spanStart, m.spanEnd, phrase)
            notes.save(m.notePath, newText, content.hash) is SaveResult.Saved
        }.getOrDefault(false)
        events.send(CalendarEvent.Message(if (ok) R.string.cal_rewritten else R.string.cal_rewrite_failed))
    }

    fun use24(): Boolean = state.value.use24Hour

    fun dayOf(ms: Long): LocalDate = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    fun systemPermissionGranted() = system.hasPermission()

    val inbox: StateFlow<List<CalendarEntry>> = mentions.inbox.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val daysWithCount: Flow<Map<LocalDate, Int>> = state.map { s -> s.items.groupingBy { dayOf(it.start) }.eachCount() }
}
