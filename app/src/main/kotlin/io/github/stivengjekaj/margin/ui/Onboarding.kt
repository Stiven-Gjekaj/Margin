package io.github.stivengjekaj.margin.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stivengjekaj.margin.R
import io.github.stivengjekaj.margin.core.theme.FontResolver
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.theme.MarginTheme
import io.github.stivengjekaj.margin.core.theme.ThemeSpec
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.MarginCard
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import io.github.stivengjekaj.margin.extraction.ModelStatus

/** The first start of the app: a welcome, the notes folder, the date finder model and a theme. */
@Composable
fun Onboarding(activeThemeId: String, fontResolver: FontResolver, vm: OnboardingViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val steps = OnboardingStep.entries
    BackHandler(enabled = state.step != OnboardingStep.WELCOME) { vm.go(steps[state.step.ordinal - 1]) }
    Column(
        Modifier.fillMaxSize().background(Margin.colors.background).safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StepDots(state.step.ordinal, steps.size)
        AnimatedContent(
            targetState = state.step,
            modifier = Modifier.weight(1f).widthIn(max = 560.dp),
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                (slideInHorizontally { if (forward) it / 4 else -it / 4 } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (forward) -it / 4 else it / 4 } + fadeOut())
            },
            label = "onboarding"
        ) { step ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Margin.spacing.xl, vertical = Margin.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Margin.spacing.lg)
            ) {
                when (step) {
                    OnboardingStep.WELCOME -> Welcome { vm.go(OnboardingStep.FOLDER) }
                    OnboardingStep.FOLDER -> FolderStep(state, vm) { vm.go(OnboardingStep.DATES) }
                    OnboardingStep.DATES -> DatesStep(vm) { vm.go(OnboardingStep.THEME) }
                    OnboardingStep.THEME -> ThemeStep(vm, activeThemeId, fontResolver, state.busy) { vm.finish() }
                }
            }
        }
    }
}

@Composable
private fun StepDots(current: Int, count: Int) {
    val label = stringResource(R.string.ob_step, current + 1, count)
    Row(
        Modifier.padding(top = Margin.spacing.lg).semantics(mergeDescendants = true) { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(Margin.spacing.sm)
    ) {
        repeat(count) { i ->
            Box(Modifier.size(if (i == current) 10.dp else 8.dp).background(if (i <= current) Margin.colors.primary else Margin.colors.border, CircleShape))
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, style = Margin.type.display, color = Margin.colors.textPrimary, modifier = Modifier.semantics { heading() })
}

@Composable
private fun Body(text: String) {
    Text(text, style = Margin.type.body, color = Margin.colors.textSecondary)
}

@Composable
private fun Primary(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = Margin.shapes.medium) { Text(text) }
}

@Composable
private fun Welcome(onNext: () -> Unit) {
    Spacer(Modifier.heightIn(min = Margin.spacing.xl))
    MarginIcon(AppIcon.Note, null, size = 64.dp, tint = Margin.colors.primary)
    Title(stringResource(R.string.ob_welcome_title))
    Body(stringResource(R.string.ob_welcome_body))
    Point(AppIcon.Folder, stringResource(R.string.ob_point_files))
    Point(AppIcon.Calendar, stringResource(R.string.ob_point_dates))
    Point(AppIcon.Lock, stringResource(R.string.ob_point_private))
    Primary(stringResource(R.string.ob_start), onClick = onNext)
}

@Composable
private fun Point(icon: AppIcon, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Margin.spacing.md), verticalAlignment = Alignment.CenterVertically) {
        MarginIcon(icon, null, tint = Margin.colors.primary)
        Text(text, style = Margin.type.body, color = Margin.colors.textPrimary)
    }
}

@Composable
private fun FolderStep(state: OnboardingState, vm: OnboardingViewModel, onNext: () -> Unit) {
    val context = LocalContext.current
    var newFolder by rememberSaveable { mutableStateOf(false) }
    val defaultName = stringResource(R.string.ob_new_folder_name)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            vm.pickFolder(uri.toString(), if (newFolder) defaultName else null)
        }
    }
    MarginIcon(AppIcon.FolderOpen, null, size = 56.dp, tint = Margin.colors.primary)
    Title(stringResource(R.string.ob_folder_title))
    Body(stringResource(R.string.ob_folder_body))
    if (state.folderName != null) {
        MarginCard(Modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(Margin.spacing.lg),
                horizontalArrangement = Arrangement.spacedBy(Margin.spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MarginIcon(AppIcon.Check, null, tint = Margin.colors.primary)
                Text(stringResource(R.string.ob_folder_chosen, state.folderName), style = Margin.type.body, color = Margin.colors.textPrimary)
            }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(state.addSamples, role = Role.Checkbox, onValueChange = vm::setAddSamples),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = state.addSamples, onCheckedChange = null)
            Column(Modifier.padding(start = Margin.spacing.sm)) {
                Text(stringResource(R.string.ob_samples), style = Margin.type.body, color = Margin.colors.textPrimary)
                if (!state.folderEmpty) Text(stringResource(R.string.ob_samples_not_empty), style = Margin.type.caption, color = Margin.colors.textSecondary)
            }
        }
        Primary(stringResource(R.string.ob_next), onClick = onNext)
        TextButton(onClick = {
            newFolder = false
            picker.launch(null)
        }) { Text(stringResource(R.string.ob_folder_other)) }
    } else {
        if (state.folderError) Text(stringResource(R.string.ob_folder_error), style = Margin.type.body, color = Margin.colors.error)
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Primary(stringResource(R.string.ob_folder_new), enabled = !state.busy) {
            newFolder = true
            picker.launch(null)
        }
        OutlinedButton(
            onClick = {
                newFolder = false
                picker.launch(null)
            },
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = Margin.shapes.medium
        ) { Text(stringResource(R.string.ob_folder_existing)) }
        Text(stringResource(R.string.ob_folder_hint), style = Margin.type.caption, color = Margin.colors.textSecondary)
    }
}

@Composable
private fun DatesStep(vm: OnboardingViewModel, onNext: () -> Unit) {
    val status by vm.modelStatus.collectAsStateWithLifecycle()
    MarginIcon(AppIcon.Event, null, size = 56.dp, tint = Margin.colors.primary)
    Title(stringResource(R.string.ob_dates_title))
    Body(stringResource(R.string.ob_dates_body))
    MarginCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Margin.spacing.lg), verticalArrangement = Arrangement.spacedBy(Margin.spacing.sm)) {
            Text(stringResource(R.string.ob_model_title), style = Margin.type.title, color = Margin.colors.textPrimary)
            Text(stringResource(R.string.ob_model_body), style = Margin.type.bodySmall, color = Margin.colors.textSecondary)
            when (val s = status) {
                ModelStatus.Ready -> Row(horizontalArrangement = Arrangement.spacedBy(Margin.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    MarginIcon(AppIcon.Check, null, tint = Margin.colors.primary)
                    Text(stringResource(R.string.ob_model_ready), style = Margin.type.body, color = Margin.colors.textPrimary)
                }

                is ModelStatus.Downloading -> {
                    Text(stringResource(R.string.ob_model_downloading), style = Margin.type.body, color = Margin.colors.textPrimary)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }

                is ModelStatus.Failed -> {
                    Text(stringResource(R.string.ob_model_failed), style = Margin.type.body, color = Margin.colors.error)
                    OutlinedButton(onClick = vm::downloadModel, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ob_retry)) }
                }

                ModelStatus.Unavailable -> Text(stringResource(R.string.ob_model_unavailable), style = Margin.type.body, color = Margin.colors.textSecondary)

                ModelStatus.Unknown, ModelStatus.NotDownloaded -> OutlinedButton(onClick = vm::downloadModel, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.ob_model_download))
                }
            }
        }
    }
    Primary(stringResource(if (status is ModelStatus.Downloading) R.string.ob_next_background else R.string.ob_next), onClick = onNext)
}

@Composable
private fun ThemeStep(vm: OnboardingViewModel, activeId: String, fonts: FontResolver, busy: Boolean, onDone: () -> Unit) {
    val dark = isSystemInDarkTheme()
    Title(stringResource(R.string.ob_theme_title))
    Body(stringResource(R.string.ob_theme_body))
    // Plain rows, because the page scrolls as one column.
    vm.themeChoices.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(Margin.spacing.md)) {
            row.forEach { t -> Box(Modifier.weight(1f)) { ThemeTile(t, t.id == activeId, fonts) { vm.applyTheme(t, dark) } } }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    Text(stringResource(R.string.ob_theme_later), style = Margin.type.caption, color = Margin.colors.textSecondary)
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    Primary(stringResource(R.string.ob_finish), enabled = !busy, onClick = onDone)
}

@Composable
private fun ThemeTile(spec: ThemeSpec, selected: Boolean, fonts: FontResolver, onClick: () -> Unit) {
    val selectedLabel = stringResource(R.string.ob_theme_selected)
    MarginTheme(spec = spec, fontResolver = fonts) {
        Column(
            Modifier
                .fillMaxWidth()
                .border(if (selected) 3.dp else 1.dp, if (selected) Margin.colors.primary else Margin.colors.border, Margin.shapes.medium)
                .background(Margin.colors.background, Margin.shapes.medium)
                .clickable(role = Role.RadioButton, onClick = onClick)
                .semantics { if (selected) stateDescription = selectedLabel }
                .padding(Margin.spacing.md),
            verticalArrangement = Arrangement.spacedBy(Margin.spacing.xs)
        ) {
            Text(spec.name, style = Margin.type.title, color = Margin.colors.textPrimary, maxLines = 2, minLines = 2)
            Text("Aa 12:30", style = Margin.type.body, color = Margin.colors.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(Margin.spacing.xs)) {
                listOf(Margin.colors.primary, Margin.colors.secondary, Margin.colors.surfaceHighest).forEach {
                    Box(Modifier.size(18.dp).background(it, CircleShape))
                }
            }
        }
    }
}
