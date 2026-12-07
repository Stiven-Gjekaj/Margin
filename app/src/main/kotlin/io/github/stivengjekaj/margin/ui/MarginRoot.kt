package io.github.stivengjekaj.margin.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stivengjekaj.margin.core.theme.MarginTheme
import io.github.stivengjekaj.margin.core.ui.LocalBackgroundDir
import io.github.stivengjekaj.margin.core.ui.LocalIconPainterProvider

@Composable
fun MarginRoot(openRequest: OpenRequest? = null, onOpenHandled: () -> Unit = {}, viewModel: MainViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.rescan()
        onPauseOrDispose { }
    }
    // The splash screen stays until the first state arrives.
    val s = state ?: return
    // Tells the system that the first real screen is on display. Startup measurements use this moment.
    androidx.activity.compose.ReportDrawn()
    val spec = s.themes.pick(isSystemInDarkTheme())
    // The status bar and navigation bar icons follow the brightness of the theme, not of the system.
    val activity = androidx.activity.compose.LocalActivity.current as? ComponentActivity
    LaunchedEffect(spec.isDark, activity) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = if (spec.isDark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
    MarginTheme(spec = spec, fontResolver = viewModel.fontResolver) {
        val icons = rememberIconPackProvider(spec.icons.iconPackPackage, viewModel.iconPacks)
        CompositionLocalProvider(LocalBackgroundDir provides viewModel.backgroundDir, LocalIconPainterProvider provides icons) {
            val settings = s.settings
            // The app decides one time. The folder step sets a folder, and onboarding must stay open after it.
            val needsOnboarding = rememberSaveable { !settings.onboardingDone && settings.notesRootUri == null }
            when {
                settings.onboardingDone -> {
                    MarginShell(settings = settings, openRequest = openRequest, onOpenHandled = onOpenHandled)
                    val update by viewModel.startUpdate.collectAsStateWithLifecycle()
                    update?.let { io.github.stivengjekaj.margin.feature.settings.UpdateDialog(it, onClose = { viewModel.startUpdate.value = null }) }
                }

                // An install with a folder from before onboarding goes straight to the app.
                !needsOnboarding -> {
                    val onboarding: OnboardingViewModel = hiltViewModel()
                    LaunchedEffect(Unit) { onboarding.skipForExistingFolder() }
                    MarginShell(settings = settings, openRequest = openRequest, onOpenHandled = onOpenHandled)
                }

                else -> Onboarding(activeThemeId = spec.id, fontResolver = viewModel.fontResolver)
            }
        }
    }
}

/** A request to open a note at an offset. */
data class OpenRequest(val path: String, val offset: Int)
