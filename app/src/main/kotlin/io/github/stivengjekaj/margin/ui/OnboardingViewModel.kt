package io.github.stivengjekaj.margin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.data.onboarding.SampleNotes
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.data.theme.ThemeRepository
import io.github.stivengjekaj.margin.core.theme.ThemePresets
import io.github.stivengjekaj.margin.core.theme.ThemeSpec
import io.github.stivengjekaj.margin.extraction.ModelBackedExtractor
import io.github.stivengjekaj.margin.extraction.ModelStatus
import java.time.LocalDate
import java.util.Locale
import java.util.Optional
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class OnboardingStep { WELCOME, FOLDER, DATES, THEME }

data class OnboardingState(
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val folderName: String? = null,
    val folderEmpty: Boolean = true,
    val addSamples: Boolean = true,
    val folderError: Boolean = false,
    val busy: Boolean = false
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val notes: NotesRepository,
    private val themes: ThemeRepository,
    ml: Optional<ModelBackedExtractor>
) : ViewModel() {
    private val model: ModelBackedExtractor? = ml.orElse(null)
    private val _state = MutableStateFlow(OnboardingState())
    val state: StateFlow<OnboardingState> = _state.asStateFlow()
    val modelStatus: StateFlow<ModelStatus> = model?.status ?: MutableStateFlow(ModelStatus.Unavailable)

    /** The themes that onboarding offers. The gallery in the settings has all of them. */
    val themeChoices: List<ThemeSpec> = ThemePresets.all

    init {
        viewModelScope.launch { model?.refreshStatus() }
    }

    fun go(step: OnboardingStep) = _state.update { it.copy(step = step) }

    fun pickFolder(uri: String, newFolderName: String?) = viewModelScope.launch {
        _state.update { it.copy(busy = true, folderError = false) }
        val ok = runCatching { notes.setRoot(uri, newFolderName) }.isSuccess &&
            withTimeoutOrNull(5_000) { notes.hasFolder.first { it } } == true
        if (!ok) {
            _state.update { it.copy(busy = false, folderError = true) }
            return@launch
        }
        runCatching { notes.scan() }
        val empty = notes.recent(1).first().isEmpty()
        _state.update { it.copy(busy = false, folderName = notes.folderName(), folderEmpty = empty, addSamples = empty) }
    }

    fun setAddSamples(add: Boolean) = _state.update { it.copy(addSamples = add) }

    /** Downloads the ML Kit model for English and for the language of the device, if ML Kit has it. */
    fun downloadModel() = viewModelScope.launch {
        val m = model ?: return@launch
        val device = Locale.getDefault().toLanguageTag()
        if (m.download("en") && m.supports(device) && !device.startsWith("en")) m.download(device)
    }

    fun applyTheme(spec: ThemeSpec, systemDark: Boolean) = viewModelScope.launch { themes.apply(spec, systemDark) }

    /** Writes the sample notes if the user wants them, and closes onboarding. */
    fun finish() = viewModelScope.launch {
        _state.update { it.copy(busy = true) }
        if (_state.value.addSamples) {
            SampleNotes.forLocale(LocalDate.now(), Locale.getDefault()).forEach { n ->
                runCatching { notes.create("", n.path.removeSuffix(".md"), n.text) }
            }
        }
        settings.update { it.copy(onboardingDone = true) }
    }

    /** An install that has a folder from before onboarding existed does not see onboarding. */
    fun skipForExistingFolder() = viewModelScope.launch { settings.update { it.copy(onboardingDone = true) } }
}
