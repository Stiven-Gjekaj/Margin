package io.github.stivengjekaj.margin.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stivengjekaj.margin.core.theme.MarginTheme
import io.github.stivengjekaj.margin.core.ui.LocalBackgroundDir

@Composable
fun MarginRoot(openRequest: OpenRequest? = null, onOpenHandled: () -> Unit = {}, viewModel: MainViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.rescan()
        onPauseOrDispose { }
    }
    // The splash screen stays until the first state arrives.
    val s = state ?: return
    val spec = s.themes.pick(isSystemInDarkTheme())
    MarginTheme(spec = spec, fontResolver = viewModel.fontResolver) {
        CompositionLocalProvider(LocalBackgroundDir provides viewModel.backgroundDir) {
            MarginShell(settings = s.settings, openRequest = openRequest, onOpenHandled = onOpenHandled)
        }
    }
}

/** A request to open a note at an offset. */
data class OpenRequest(val path: String, val offset: Int)
