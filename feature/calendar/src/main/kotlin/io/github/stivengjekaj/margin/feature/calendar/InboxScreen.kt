package io.github.stivengjekaj.margin.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stivengjekaj.margin.core.data.mentions.CalendarEntry
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.EmptyState
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import io.github.stivengjekaj.margin.core.ui.MarginIconButton
import io.github.stivengjekaj.margin.core.ui.MarginTopBar
import io.github.stivengjekaj.margin.core.ui.formatMoment

/** New and unsure dates. Swipe right to confirm, left to dismiss. */
@Composable
fun InboxScreen(onBack: () -> Unit, onOpenNote: (String, Int) -> Unit, modifier: Modifier = Modifier, viewModel: CalendarViewModel = hiltViewModel()) {
    val items by viewModel.inbox.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        topBar = { MarginTopBar(stringResource(R.string.inbox_title), onBack = onBack, backDescription = stringResource(R.string.cal_back)) }
    ) { padding ->
        if (items.isEmpty()) {
            EmptyState(AppIcon.Inbox, stringResource(R.string.inbox_empty_title), stringResource(R.string.inbox_empty_message), Modifier.padding(padding))
            return@Scaffold
        }
        Column(Modifier.padding(padding)) {
            Text(
                stringResource(R.string.inbox_hint),
                style = Margin.type.caption,
                color = Margin.colors.textSecondary,
                modifier = Modifier.padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.sm)
            )
            LazyColumn(Modifier.fillMaxSize()) {
                items(items, key = { it.mention.id }) { e ->
                    InboxRow(e, state.use24Hour, viewModel, onOpenNote)
                    HorizontalDivider(color = Margin.colors.border)
                }
            }
        }
    }
}

@Composable
private fun InboxRow(e: CalendarEntry, use24Hour: Boolean, vm: CalendarViewModel, onOpenNote: (String, Int) -> Unit) {
    val m = e.mention
    val swipe = rememberSwipeToDismissBoxState()
    val confirmLabel = stringResource(R.string.cal_confirm)
    val dismissLabel = stringResource(R.string.cal_dismiss)
    SwipeToDismissBox(
        state = swipe,
        onDismiss = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> vm.confirm(m.id)
                SwipeToDismissBoxValue.EndToStart -> vm.dismiss(m.id)
                SwipeToDismissBoxValue.Settled -> Unit
            }
        },
        backgroundContent = {
            val toConfirm = swipe.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                Modifier.fillMaxSize().background(if (toConfirm) Margin.colors.primary else Margin.colors.error).padding(horizontal = Margin.spacing.xl),
                contentAlignment = if (toConfirm) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                MarginIcon(if (toConfirm) AppIcon.Check else AppIcon.Close, null, tint = if (toConfirm) Margin.colors.onPrimary else Margin.colors.onError)
            }
        }
    ) {
        Row(
            Modifier
                .background(Margin.colors.surface)
                .padding(start = Margin.spacing.lg, top = Margin.spacing.sm, bottom = Margin.spacing.sm)
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(confirmLabel) {
                            vm.confirm(m.id)
                            true
                        },
                        CustomAccessibilityAction(dismissLabel) {
                            vm.dismiss(m.id)
                            true
                        }
                    )
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Margin.spacing.xs)) {
                Text(e.title, style = Margin.type.body, color = Margin.colors.textPrimary, maxLines = 2)
                Text(formatMoment(m.effectiveStart, m.hasTime, use24Hour), style = Margin.type.label, color = Margin.colors.primary)
                Text(
                    stringResource(if (m.isPlan) R.string.inbox_plan else R.string.inbox_suggestion) + " · " +
                        stringResource(R.string.cal_from_note, e.noteName),
                    style = Margin.type.caption,
                    color = Margin.colors.textSecondary
                )
            }
            MarginIconButton(AppIcon.Note, stringResource(R.string.cal_open_note), { onOpenNote(m.notePath, m.spanStart) })
            MarginIconButton(AppIcon.Check, confirmLabel, { vm.confirm(m.id) }, tint = Margin.colors.primary)
            MarginIconButton(AppIcon.Close, dismissLabel, { vm.dismiss(m.id) })
        }
    }
}
