package io.github.stivengjekaj.margin.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
    val spec = s.themes.pick(isSystemInDarkTheme())
    // The status bar and navigation bar icons follow the brightness of the theme, not of the system.
    val activity = LocalContext.current as? ComponentActivity
    LaunchedEffect(spec.isDark, activity) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = if (spec.isDark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
    MarginTheme(spec = spec, fontResolver = viewModel.fontResolver) {
        val icons = rememberIconPackProvider(spec.icons.iconPackPackage, viewModel.iconPacks)
        CompositionLocalProvider(LocalBackgroundDir provides viewModel.backgroundDir, LocalIconPainterProvider provides icons) {
            MarginShell(settings = s.settings, openRequest = openRequest, onOpenHandled = onOpenHandled)
        }
    }
}

/** A request to open a note at an offset. */
data class OpenRequest(val path: String, val offset: Int)
