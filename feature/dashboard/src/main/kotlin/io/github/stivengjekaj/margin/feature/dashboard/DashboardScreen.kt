package io.github.stivengjekaj.margin.feature.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.EmptyState

@Composable
fun DashboardScreen(modifier: Modifier = Modifier) {
    EmptyState(icon = AppIcon.Dashboard, title = "Dashboard", message = "", modifier = modifier)
}
