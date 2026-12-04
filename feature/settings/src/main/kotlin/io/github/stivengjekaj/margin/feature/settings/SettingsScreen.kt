package io.github.stivengjekaj.margin.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.EmptyState

@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    EmptyState(icon = AppIcon.Settings, title = "Settings", message = "", modifier = modifier)
}
