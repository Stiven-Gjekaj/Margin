package io.github.stivengjekaj.margin.feature.notes

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.EmptyState

@Composable
fun NotesScreen(modifier: Modifier = Modifier) {
    EmptyState(icon = AppIcon.Notes, title = "Notes", message = "", modifier = modifier)
}
