package io.github.stivengjekaj.margin.feature.calendar

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.EmptyState

@Composable
fun CalendarScreen(modifier: Modifier = Modifier) {
    EmptyState(icon = AppIcon.Calendar, title = "Calendar", message = "", modifier = modifier)
}
