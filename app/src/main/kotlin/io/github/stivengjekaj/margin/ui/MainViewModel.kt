package io.github.stivengjekaj.margin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.stivengjekaj.margin.core.data.custom.IconPackRepository
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.data.theme.ThemeChoice
import io.github.stivengjekaj.margin.core.data.theme.ThemeRepository
import io.github.stivengjekaj.margin.core.model.AppSettings
import io.github.stivengjekaj.margin.core.theme.FontResolver
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val settings: AppSettings,
    val themes: ThemeChoice
)

@HiltViewModel
class MainViewModel @Inject constructor(
    settings: SettingsRepository,
    private val themes: ThemeRepository,
    private val notes: NotesRepository,
    val iconPacks: IconPackRepository
) : ViewModel() {
    val fontResolver = FontResolver(themes.fontDir)
    val backgroundDir: File = themes.backgroundDir

    val state: StateFlow<MainUiState?> = combine(settings.settings, themes.choice) { s, t -> MainUiState(s, t) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { themes.load() }
    }

    /** Scans the notes folder. The app calls it on start and on each return to the app. */
    fun rescan() {
        viewModelScope.launch { runCatching { notes.scan() } }
    }
}
