package io.github.stivengjekaj.margin.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.stivengjekaj.margin.core.data.custom.AppIconManager
import io.github.stivengjekaj.margin.core.data.custom.IconPack
import io.github.stivengjekaj.margin.core.data.custom.IconPackRepository
import io.github.stivengjekaj.margin.core.data.custom.ImportFiles
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.data.reminders.ReminderRepository
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.data.theme.ThemeRepository
import io.github.stivengjekaj.margin.core.model.AppSettings
import io.github.stivengjekaj.margin.core.theme.ThemeCodec
import io.github.stivengjekaj.margin.core.theme.ThemeFormatException
import io.github.stivengjekaj.margin.core.theme.ThemePresets
import io.github.stivengjekaj.margin.core.theme.ThemeSpec
import io.github.stivengjekaj.margin.extraction.ModelBackedExtractor
import io.github.stivengjekaj.margin.extraction.ModelStatus
import java.util.Optional
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SettingsMessage {
    data class Text(val res: Int, val arg: String? = null, val arg2: String? = null) : SettingsMessage

    /** Asks the screen to share [text] with other apps. */
    data class Share(val text: String) : SettingsMessage
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository,
    private val themes: ThemeRepository,
    private val notes: NotesRepository,
    private val files: ImportFiles,
    private val iconPacks: IconPackRepository,
    private val appIcons: AppIconManager,
    private val reminders: ReminderRepository,
    private val ml: Optional<ModelBackedExtractor>,
    private val backup: io.github.stivengjekaj.margin.core.data.backup.BackupRepository
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val allThemes: StateFlow<List<ThemeSpec>> = themes.allThemes.stateIn(viewModelScope, SharingStarted.Eagerly, ThemePresets.all)
    val modelStatus: StateFlow<ModelStatus> = ml.map { it.status }.orElse(null) ?: MutableStateFlow(ModelStatus.Unavailable)

    private val _messages = Channel<SettingsMessage>(Channel.BUFFERED)
    val messages: Flow<SettingsMessage> = _messages.receiveAsFlow()

    private val _packs = MutableStateFlow<List<IconPack>>(emptyList())
    val packs: StateFlow<List<IconPack>> = _packs.asStateFlow()

    private val _appIcon = MutableStateFlow(AppIconManager.DEFAULT)
    val appIcon: StateFlow<String> = _appIcon.asStateFlow()

    /** The theme in the editor. Null when the editor is closed. */
    private val _working = MutableStateFlow<ThemeSpec?>(null)
    val working: StateFlow<ThemeSpec?> = _working.asStateFlow()
    private var editorBase: ThemeSpec? = null

    /** A theme read from a file or a text, shown before the user saves it. */
    private val _pendingImport = MutableStateFlow<ThemeSpec?>(null)
    val pendingImport: StateFlow<ThemeSpec?> = _pendingImport.asStateFlow()

    val fontDir get() = themes.fontDir
    val backgroundDir get() = themes.backgroundDir

    init {
        viewModelScope.launch { themes.load() }
        viewModelScope.launch { _packs.value = iconPacks.installedPacks() }
        viewModelScope.launch { ml.orElse(null)?.refreshStatus() }
        _appIcon.value = runCatching { appIcons.current() }.getOrDefault(AppIconManager.DEFAULT)
    }

    fun update(f: (AppSettings) -> AppSettings) = viewModelScope.launch { settingsRepo.update(f) }

    fun updateAndReschedule(f: (AppSettings) -> AppSettings) = viewModelScope.launch {
        settingsRepo.update(f)
        reminders.rescheduleAll()
    }

    // ---- Themes ----

    fun activeIds(): Pair<String, String> = settings.value.activeThemeId to settings.value.darkThemeId

    /** Set by the screen from the current system mode. */
    var systemDark: Boolean = false

    fun apply(theme: ThemeSpec) = viewModelScope.launch { themes.apply(theme, systemDark) }

    fun delete(theme: ThemeSpec) = viewModelScope.launch { themes.delete(theme.id) }

    fun startEditing(theme: ThemeSpec) {
        val copy = if (ThemePresets.byId(theme.id) != null) theme.copy(id = "", name = theme.name + " +") else theme
        editorBase = copy
        _working.value = copy
    }

    fun edit(f: (ThemeSpec) -> ThemeSpec) {
        _working.value = _working.value?.let(f)
    }

    fun hasChanges() = _working.value != editorBase

    fun closeEditor() {
        _working.value = null
        editorBase = null
    }

    fun saveWorking(applyIt: Boolean) = viewModelScope.launch {
        val t = _working.value ?: return@launch
        val saved = themes.save(t)
        if (applyIt) themes.apply(saved, systemDark)
        editorBase = saved
        _working.value = saved
        _messages.send(SettingsMessage.Text(R.string.th_saved))
    }

    /** The text of a backup file that waits for the user to confirm the restore. */
    private val _pendingRestore = MutableStateFlow<String?>(null)
    val pendingRestore: StateFlow<String?> = _pendingRestore.asStateFlow()

    fun exportBackup(uri: Uri) = viewModelScope.launch {
        val ok = runCatching { files.writeText(uri, backup.export()) }.getOrDefault(false)
        _messages.send(SettingsMessage.Text(if (ok) R.string.bk_saved else R.string.bk_save_failed))
    }

    fun pickRestore(uri: Uri) = viewModelScope.launch {
        val text = files.readText(uri)
        if (text.isNullOrBlank()) _messages.send(SettingsMessage.Text(R.string.bk_restore_failed)) else _pendingRestore.value = text
    }

    fun confirmRestore() = viewModelScope.launch {
        val text = _pendingRestore.value ?: return@launch
        _pendingRestore.value = null
        runCatching { backup.restore(text) }
            .onSuccess { r -> _messages.send(SettingsMessage.Text(R.string.bk_restored, r.corrections.toString(), r.themes.toString())) }
            .onFailure { _messages.send(SettingsMessage.Text(R.string.bk_restore_failed)) }
    }

    fun cancelRestore() {
        _pendingRestore.value = null
    }

    fun shareText(theme: ThemeSpec) = viewModelScope.launch { _messages.send(SettingsMessage.Share(ThemeCodec.toShareString(theme))) }

    fun exportTo(uri: Uri, theme: ThemeSpec) = viewModelScope.launch { files.writeText(uri, ThemeCodec.encode(theme)) }

    fun importFrom(uri: Uri) = viewModelScope.launch {
        val text = files.readText(uri)
        parseImport(text)
    }

    fun importText(text: String) = viewModelScope.launch { parseImport(text) }

    private suspend fun parseImport(text: String?) {
        try {
            _pendingImport.value = themes.parse(text ?: throw ThemeFormatException("empty"))
        } catch (e: Exception) {
            _messages.send(SettingsMessage.Text(R.string.th_import_failed))
        }
    }

    fun confirmImport(applyIt: Boolean) = viewModelScope.launch {
        val t = _pendingImport.value ?: return@launch
        val saved = themes.save(t)
        if (applyIt) themes.apply(saved, systemDark)
        _pendingImport.value = null
        _messages.send(SettingsMessage.Text(R.string.th_imported, saved.name))
    }

    fun cancelImport() {
        _pendingImport.value = null
    }

    // ---- Files ----

    fun importFont(uri: Uri, onDone: (String) -> Unit) = viewModelScope.launch {
        val name = files.importFont(uri)
        if (name == null) _messages.send(SettingsMessage.Text(R.string.ty_import_failed)) else onDone(name)
    }

    fun importedFonts(): List<String> = files.importedFonts()

    fun importBackground(uri: Uri, onDone: (String) -> Unit) = viewModelScope.launch {
        val name = files.importBackground(uri)
        if (name == null) _messages.send(SettingsMessage.Text(R.string.bg_image_failed)) else onDone(name)
    }

    // ---- App icon ----

    fun selectAppIcon(alias: String) = viewModelScope.launch {
        appIcons.select(alias)
        _appIcon.value = alias
        settingsRepo.update { it.copy(appIconAlias = alias) }
        _messages.send(SettingsMessage.Text(R.string.ai_changed))
    }

    fun pinShortcut(uri: Uri, label: String) = viewModelScope.launch {
        val bmp = files.readBitmap(uri)
        val ok = bmp != null && appIcons.canPinShortcut() && appIcons.pinShortcut(label, bmp)
        if (!ok) _messages.send(SettingsMessage.Text(R.string.ai_shortcut_failed))
    }

    // ---- Dates ----

    fun downloadModel() = viewModelScope.launch { ml.orElse(null)?.download("en") }

    fun rescan() = viewModelScope.launch {
        notes.reextractAll()
        _messages.send(SettingsMessage.Text(R.string.dt_rescanned))
    }

    fun changeFolder(uri: String) = viewModelScope.launch {
        runCatching {
            notes.setRoot(uri)
            notes.scan()
        }
    }
}
