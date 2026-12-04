package io.github.stivengjekaj.margin.feature.notes.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.stivengjekaj.margin.core.data.di.AppScope
import io.github.stivengjekaj.margin.core.data.markdown.NoteParser
import io.github.stivengjekaj.margin.core.data.mentions.MentionRepository
import io.github.stivengjekaj.margin.core.data.notes.NoteContent
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.data.notes.SaveResult
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.model.Granularity
import io.github.stivengjekaj.margin.core.model.Mention
import io.github.stivengjekaj.margin.core.model.NoteMeta
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class SaveStatus { SAVED, DIRTY, SAVING, FAILED }

data class EditorUiState(
    val path: String,
    val loading: Boolean = true,
    val missing: Boolean = false,
    val value: TextFieldValue = TextFieldValue(""),
    val status: SaveStatus = SaveStatus.SAVED,
    val error: String? = null,
    val conflict: NoteContent? = null,
    val readMode: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val words: Int = 0
)

sealed interface EditorEvent {
    data class OpenNote(val path: String) : EditorEvent

    data class AskCreate(val name: String) : EditorEvent
}

@HiltViewModel
class EditorViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val repo: NotesRepository,
    private val mentionRepo: MentionRepository,
    settings: SettingsRepository,
    @param:AppScope private val appScope: CoroutineScope
) : ViewModel() {
    val path: String = checkNotNull(saved.get<String>("path"))
    private val _state = MutableStateFlow(EditorUiState(path))
    val state: StateFlow<EditorUiState> = _state.asStateFlow()
    private val events = Channel<EditorEvent>(Channel.BUFFERED)
    val eventFlow: Flow<EditorEvent> = events.receiveAsFlow()

    val notes: StateFlow<List<NoteMeta>> = repo.notes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val mentions: StateFlow<List<Mention>> = mentionRepo.forNote(path).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val use24Hour: StateFlow<Boolean> = settings.settings.map { it.layout.use24Hour }.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun confirmMention(id: Long) = viewModelScope.launch { mentionRepo.confirm(id) }

    fun dismissMention(id: Long) = viewModelScope.launch { mentionRepo.dismiss(id) }

    fun editMention(id: Long, date: LocalDate, time: LocalTime?) = viewModelScope.launch {
        val zone = ZoneId.systemDefault()
        val start = (if (time != null) date.atTime(time) else date.atStartOfDay()).atZone(zone).toInstant().toEpochMilli()
        mentionRepo.edit(id, start, null, null, if (time != null) Granularity.TIME else Granularity.DAY)
    }

    val backlinks: StateFlow<List<NoteMeta>> = repo.backlinks(
        path
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var baseHash: String? = null
    private var history = EditHistory(EditState("", 0, 0))
    private var saveJob: Job? = null
    private val saveLock = Mutex()

    init {
        load()
    }

    private fun load(select: Int? = null) {
        viewModelScope.launch {
            try {
                val c = repo.read(path)
                baseHash = c.hash
                val sel = (select ?: 0).coerceIn(0, c.text.length)
                history.reset(EditState(c.text, sel, sel))
                _state.update {
                    it.copy(
                        loading = false,
                        missing = false,
                        value = TextFieldValue(c.text, TextRange(sel)),
                        status = SaveStatus.SAVED,
                        words = MarkdownEdits.wordCount(c.text),
                        canUndo = false,
                        canRedo = false,
                        conflict = null
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, missing = true) }
            }
        }
    }

    fun onValueChange(new: TextFieldValue) {
        val old = _state.value.value
        var next = new
        if (new.text != old.text) {
            val cont = MarkdownEdits.continueList(old.toEdit(), new.toEdit())
            if (cont != null) next = cont.toValue(new)
        }
        apply(next, recordHistory = true)
    }

    private fun apply(next: TextFieldValue, recordHistory: Boolean) {
        val old = _state.value.value
        val changed = next.text != old.text
        if (recordHistory) history.record(next.toEdit(), System.currentTimeMillis())
        _state.update {
            it.copy(
                value = next,
                status = if (changed) SaveStatus.DIRTY else it.status,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                words = if (changed) MarkdownEdits.wordCount(next.text) else it.words
            )
        }
        if (changed) scheduleSave()
    }

    /** Applies a toolbar edit. */
    fun edit(transform: (EditState) -> EditState) {
        val cur = _state.value.value
        apply(transform(cur.toEdit()).toValue(cur), recordHistory = true)
    }

    fun undo() {
        history.undo()?.let { apply(it.toValue(_state.value.value), recordHistory = false) }
    }

    fun redo() {
        history.redo()?.let { apply(it.toValue(_state.value.value), recordHistory = false) }
    }

    fun setReadMode(read: Boolean) {
        if (read) flush()
        _state.update { it.copy(readMode = read) }
    }

    /** Sets the cursor at [offset], for "open at this place". */
    fun select(offset: Int) {
        val v = _state.value.value
        val o = offset.coerceIn(0, v.text.length)
        _state.update { it.copy(value = v.copy(selection = TextRange(o))) }
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(AUTOSAVE_DELAY_MS)
            save()
        }
    }

    private suspend fun save(force: Boolean = false) = saveLock.withLock {
        val s = _state.value
        if (s.status == SaveStatus.SAVED && !force) return@withLock
        if (s.conflict != null && !force) return@withLock
        val text = s.value.text
        _state.update { it.copy(status = SaveStatus.SAVING) }
        try {
            when (val r = repo.save(path, text, baseHash, force)) {
                is SaveResult.Saved -> {
                    baseHash = r.content.hash
                    _state.update { cur ->
                        // The user can type while the save runs. Then the note is still dirty.
                        cur.copy(status = if (cur.value.text == text) SaveStatus.SAVED else SaveStatus.DIRTY, error = null)
                    }
                    if (_state.value.status == SaveStatus.DIRTY) scheduleSave()
                }

                is SaveResult.Conflict -> _state.update { it.copy(status = SaveStatus.DIRTY, conflict = r.theirs) }
            }
        } catch (e: Exception) {
            _state.update { it.copy(status = SaveStatus.FAILED, error = e.message ?: e.javaClass.simpleName) }
        }
    }

    /** Saves now, also when the screen closes. The save runs in the app scope, so it is not cancelled. */
    fun flush() {
        val s = _state.value
        if (s.status == SaveStatus.SAVED || s.loading || s.missing || s.conflict != null) return
        saveJob?.cancel()
        appScope.launch { save() }
    }

    /** Checks for a change from another app, for example after the user comes back to the app. */
    fun checkExternalChange() {
        viewModelScope.launch {
            val c = runCatching { repo.read(path) }.getOrNull() ?: return@launch
            if (c.hash == baseHash) return@launch
            val s = _state.value
            if (s.status == SaveStatus.SAVED) {
                load(s.value.selection.start)
            } else if (NoteParser.hash(s.value.text) != c.hash) {
                _state.update { it.copy(conflict = c) }
            }
        }
    }

    fun keepMine() {
        viewModelScope.launch {
            _state.update { it.copy(conflict = null) }
            save(force = true)
        }
    }

    fun keepTheirs() {
        _state.update { it.copy(conflict = null) }
        load(_state.value.value.selection.start)
    }

    fun saveCopy() {
        viewModelScope.launch {
            val mine = _state.value.value.text
            val name = path.substringAfterLast('/').removeSuffix(".md") + " (copy)"
            runCatching { repo.create(path.substringBeforeLast('/', ""), name, mine) }
            _state.update { it.copy(conflict = null) }
            load(_state.value.value.selection.start)
        }
    }

    fun openLink(target: String) {
        viewModelScope.launch {
            flush()
            val p = repo.resolveLink(target)
            if (p != null) events.send(EditorEvent.OpenNote(p)) else events.send(EditorEvent.AskCreate(target))
        }
    }

    fun createLinked(name: String) {
        viewModelScope.launch {
            val p = runCatching { repo.create(path.substringBeforeLast('/', ""), name) }.getOrNull() ?: return@launch
            events.send(EditorEvent.OpenNote(p))
        }
    }

    override fun onCleared() {
        flush()
        super.onCleared()
    }

    private fun TextFieldValue.toEdit() = EditState(text, selection.start, selection.end)

    private fun EditState.toValue(base: TextFieldValue) = base.copy(
        text = text,
        selection = TextRange(selectionStart, selectionEnd),
        composition = null
    )

    companion object {
        const val AUTOSAVE_DELAY_MS = 800L
    }
}
