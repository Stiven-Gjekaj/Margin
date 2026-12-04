package io.github.stivengjekaj.margin.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.stivengjekaj.margin.core.data.calendar.DailyNotes
import io.github.stivengjekaj.margin.core.data.db.TagCount
import io.github.stivengjekaj.margin.core.data.mentions.CalendarEntry
import io.github.stivengjekaj.margin.core.data.mentions.MentionRepository
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.model.AppSettings
import io.github.stivengjekaj.margin.core.model.DashboardLayout
import io.github.stivengjekaj.margin.core.model.NoteMeta
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The data of all cards. Each card reads the part it needs. */
data class DashboardData(
    val today: List<CalendarEntry> = emptyList(),
    val upcoming: List<CalendarEntry> = emptyList(),
    val inboxCount: Int = 0,
    val recent: List<NoteMeta> = emptyList(),
    val pinned: List<NoteMeta> = emptyList(),
    val tags: List<TagCount> = emptyList(),
    val monthCounts: Map<LocalDate, Int> = emptyMap(),
    val lastYear: List<CalendarEntry> = emptyList(),
    val lastYearNotes: List<NoteMeta> = emptyList()
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    mentions: MentionRepository,
    notes: NotesRepository,
    private val daily: DailyNotes,
    private val settings: SettingsRepository
) : ViewModel() {
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now()
    private fun ms(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()

    private val events = Channel<Int>(Channel.BUFFERED)
    val messages: Flow<Int> = events.receiveAsFlow()

    val settingsState: StateFlow<AppSettings> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val month = YearMonth.from(today)
    private val lastYearDay = today.minusYears(1)

    private val calendarPart = combine(
        mentions.range(ms(today), ms(today.plusDays(1))),
        mentions.range(ms(today.plusDays(1)), ms(today.plusDays(8))),
        mentions.range(ms(month.atDay(1)), ms(month.atEndOfMonth().plusDays(1))),
        mentions.range(ms(lastYearDay), ms(lastYearDay.plusDays(1))),
        mentions.inboxCount
    ) { t, up, m, ly, inbox ->
        val counts = m.groupingBy { java.time.Instant.ofEpochMilli(it.mention.effectiveStart).atZone(zone).toLocalDate() }.eachCount()
        DashboardData(today = t, upcoming = up, monthCounts = counts, lastYear = ly, inboxCount = inbox)
    }

    val data: StateFlow<DashboardData> = combine(calendarPart, notes.recent(5), notes.pinned, notes.tagCounts, notes.notes) { c, recent, pinned, tags, all ->
        val lyNotes = all.filter { n ->
            n.path.contains(lastYearDay.toString()) ||
                java.time.Instant.ofEpochMilli(n.modifiedAt).atZone(zone).toLocalDate() == lastYearDay
        }
        c.copy(recent = recent, pinned = pinned, tags = tags.take(30), lastYearNotes = lyNotes)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardData())

    val layout: StateFlow<DashboardLayout> = settings.settings.map { it.dashboard }.stateIn(viewModelScope, SharingStarted.Eagerly, DashboardLayout())

    fun updateLayout(f: (DashboardLayout) -> DashboardLayout) = viewModelScope.launch { settings.update { it.copy(dashboard = f(it.dashboard)) } }

    fun capture(text: String) = viewModelScope.launch {
        if (text.isBlank()) return@launch
        runCatching { daily.add(today, text) }.onSuccess { events.send(R.string.dash_captured) }
    }
}
