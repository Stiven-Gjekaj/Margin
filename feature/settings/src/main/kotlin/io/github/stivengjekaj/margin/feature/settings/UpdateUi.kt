package io.github.stivengjekaj.margin.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.data.update.AvailableUpdate
import io.github.stivengjekaj.margin.core.data.update.UpdateRepository
import io.github.stivengjekaj.margin.core.data.update.UpdateState
import io.github.stivengjekaj.margin.core.theme.Margin
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updates: UpdateRepository,
    private val settings: SettingsRepository
) : ViewModel() {
    val state: StateFlow<UpdateState> = updates.state
    val autoCheck: StateFlow<Boolean> = settings.settings.map { it.updateCheck }.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val installedVersion = updates.installedVersion

    /** Set when the user wants to install, but Android does not allow the installer yet. */
    var waitingForPermission by mutableStateOf<File?>(null)

    fun check() = viewModelScope.launch { updates.check() }

    fun download(update: AvailableUpdate) = viewModelScope.launch { updates.download(update) }

    fun setAutoCheck(on: Boolean) = viewModelScope.launch { settings.update { it.copy(updateCheck = on) } }

    fun canInstall() = updates.canInstall()

    fun installIntent(file: File) = updates.installIntent(file)

    fun permissionIntent() = updates.installPermissionIntent()
}

/**
 * Opens the installer for [file]. If Android does not allow it yet, it opens the setting first, and opens the installer
 * when the user comes back. [onLaunched] runs when the installer opens.
 */
@Composable
private fun rememberInstall(vm: UpdateViewModel, onLaunched: () -> Unit = {}): (File) -> Unit {
    val context = LocalContext.current
    LifecycleResumeEffect(vm.waitingForPermission) {
        val file = vm.waitingForPermission
        if (file != null && vm.canInstall()) {
            vm.waitingForPermission = null
            if (runCatching { context.startActivity(vm.installIntent(file)) }.isSuccess) onLaunched()
        }
        onPauseOrDispose { }
    }
    return { file ->
        if (vm.canInstall()) {
            if (runCatching { context.startActivity(vm.installIntent(file)) }.isSuccess) onLaunched()
        } else {
            vm.waitingForPermission = file
            runCatching { context.startActivity(vm.permissionIntent()) }
        }
    }
}

/** The update part of the About page: the version, a check, a download, and the setting for the check on start. */
@Composable
internal fun UpdateSection(vm: UpdateViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val auto by vm.autoCheck.collectAsStateWithLifecycle()
    val install = rememberInstall(vm)
    Column(Modifier.padding(horizontal = Margin.spacing.lg), verticalArrangement = Arrangement.spacedBy(Margin.spacing.sm)) {
        UpdateStatus(state, vm.installedVersion)
        Row(horizontalArrangement = Arrangement.spacedBy(Margin.spacing.sm)) {
            when (val s = state) {
                is UpdateState.Available -> Button(onClick = { vm.download(s.update) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.up_download))
                }

                is UpdateState.Ready -> Button(onClick = { install(s.file) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.up_install))
                }

                is UpdateState.Failed -> OutlinedButton(
                    onClick = { s.update?.let(vm::download) ?: vm.check() },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.up_retry)) }

                is UpdateState.Checking, is UpdateState.Downloading -> Unit

                else -> OutlinedButton(onClick = vm::check, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.up_check))
                }
            }
        }
    }
    SwitchRow(stringResource(R.string.up_auto), auto, vm::setAutoCheck)
}

@Composable
private fun UpdateStatus(state: UpdateState, installed: String) {
    val text = when (state) {
        UpdateState.Idle -> stringResource(R.string.up_installed, installed)
        UpdateState.Checking -> stringResource(R.string.up_checking)
        is UpdateState.UpToDate -> stringResource(R.string.up_latest, installed)
        is UpdateState.Available -> stringResource(R.string.up_available, state.update.version)
        is UpdateState.Downloading -> stringResource(R.string.up_downloading, state.update.version)
        is UpdateState.Ready -> stringResource(R.string.up_ready, state.update.version)
        is UpdateState.Failed -> stringResource(if (state.reason == UpdateState.Reason.NETWORK) R.string.up_failed_network else R.string.up_failed_download)
    }
    Text(text, style = Margin.type.body, color = if (state is UpdateState.Failed) Margin.colors.error else Margin.colors.textPrimary)
    when (state) {
        UpdateState.Checking -> LinearProgressIndicator(Modifier.fillMaxWidth())

        is UpdateState.Downloading -> state.progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
            ?: LinearProgressIndicator(Modifier.fillMaxWidth())

        else -> Unit
    }
    val notes = (state as? UpdateState.Available)?.update?.notes
    if (!notes.isNullOrBlank()) Text(notes, style = Margin.type.bodySmall, color = Margin.colors.textSecondary)
}

/** The dialog that the app shows on start when the check finds a newer version. */
@Composable
fun UpdateDialog(update: AvailableUpdate, onClose: () -> Unit, vm: UpdateViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    // The dialog stays open while the user allows installs in the settings, so it can open the installer on return.
    val install = rememberInstall(vm, onLaunched = onClose)
    var started by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (state !is UpdateState.Downloading) onClose() },
        containerColor = Margin.colors.surface,
        title = { Text(stringResource(R.string.up_dialog_title, update.version), style = Margin.type.title, color = Margin.colors.textPrimary) },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Margin.spacing.sm)) {
                if (started) UpdateStatus(state, vm.installedVersion)
                if (update.notes.isNotBlank()) Text(update.notes, style = Margin.type.bodySmall, color = Margin.colors.textSecondary)
                Text(stringResource(R.string.up_dialog_hint), style = Margin.type.caption, color = Margin.colors.textSecondary)
            }
        },
        confirmButton = {
            when (val s = state) {
                is UpdateState.Ready -> TextButton(onClick = { install(s.file) }) { Text(stringResource(R.string.up_install)) }

                is UpdateState.Downloading -> Unit

                else -> TextButton(onClick = {
                    started = true
                    vm.download(update)
                }) { Text(stringResource(if (s is UpdateState.Failed) R.string.up_retry else R.string.up_update)) }
            }
        },
        dismissButton = {
            if (state !is UpdateState.Downloading) {
                // The dialog comes back with the next daily check.
                TextButton(onClick = onClose) { Text(stringResource(R.string.up_later)) }
            }
        }
    )
}
