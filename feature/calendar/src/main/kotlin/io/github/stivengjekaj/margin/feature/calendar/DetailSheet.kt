package io.github.stivengjekaj.margin.feature.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.stivengjekaj.margin.core.data.mentions.CalendarEntry
import io.github.stivengjekaj.margin.core.model.MentionStatus
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.DateTimeLabels
import io.github.stivengjekaj.margin.core.ui.DateTimePickerDialog
import io.github.stivengjekaj.margin.core.ui.MarginCard
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import io.github.stivengjekaj.margin.core.ui.TextInputDialog
import io.github.stivengjekaj.margin.core.ui.formatMoment
import java.time.Instant
import java.time.ZoneId

/** Extra content for the detail sheet, such as the reminder button. The reminder feature gives it. */
fun interface DetailExtras {
    @Composable
    fun Content(entry: CalendarEntry)
}

/** The details of one entry: the source sentence with the date marked, and the actions. */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun DetailSheet(
    entry: CalendarEntry,
    use24Hour: Boolean,
    onDismissSheet: () -> Unit,
    onOpenNote: (String, Int) -> Unit,
    vm: CalendarViewModel,
    extras: DetailExtras?
) {
    val m = entry.mention
    var editDate by remember { mutableStateOf(false) }
    var editTitle by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismissSheet, containerColor = Margin.colors.surface) {
        Column(
            Modifier.padding(horizontal = Margin.spacing.lg).padding(bottom = Margin.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Margin.spacing.md)
        ) {
            Text(entry.title, style = Margin.type.title, color = Margin.colors.textPrimary, modifier = Modifier.semantics { heading() })
            Row(verticalAlignment = Alignment.CenterVertically) {
                MarginIcon(AppIcon.Event, null, tint = Margin.colors.mentionHighlight, size = 20.dp)
                Text(
                    formatMoment(m.effectiveStart, m.hasTime, use24Hour) + (m.effectiveEnd?.let { " – " + formatMoment(it, m.hasTime, use24Hour) } ?: ""),
                    style = Margin.type.label,
                    color = Margin.colors.textPrimary,
                    modifier = Modifier.padding(start = Margin.spacing.sm)
                )
            }
            Text(
                stringResource(
                    when (m.status) {
                        MentionStatus.AUTO -> R.string.cal_status_auto
                        MentionStatus.CONFIRMED -> R.string.cal_status_confirmed
                        else -> R.string.cal_status_edited
                    }
                ) + " · " + stringResource(R.string.cal_from_note, entry.noteName),
                style = Margin.type.caption,
                color = Margin.colors.textSecondary
            )
            MarginCard(contentPadding = Margin.spacing.md) {
                Text(stringResource(R.string.cal_sentence), style = Margin.type.caption, color = Margin.colors.textTertiary)
                val accent = Margin.colors.mentionHighlight
                val sentence = remember(m.sentence, m.originalText) {
                    AnnotatedString.Builder(m.sentence).apply {
                        val i = m.sentence.indexOf(m.originalText)
                        if (i >= 0) {
                            addStyle(
                                SpanStyle(color = accent, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline),
                                i,
                                i + m.originalText.length
                            )
                        }
                    }.toAnnotatedString()
                }
                Text(sentence, style = Margin.type.editor, color = Margin.colors.textPrimary)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Margin.spacing.sm), modifier = Modifier.fillMaxWidth()) {
                AssistChip(onClick = {
                    onOpenNote(m.notePath, m.spanStart)
                }, label = { Text(stringResource(R.string.cal_open_note)) }, leadingIcon = { MarginIcon(AppIcon.Note, null, size = 18.dp) })
                if (m.status == MentionStatus.AUTO) {
                    AssistChip(onClick = {
                        vm.confirm(m.id)
                    }, label = { Text(stringResource(R.string.cal_confirm)) }, leadingIcon = { MarginIcon(AppIcon.Check, null, size = 18.dp) })
                }
                AssistChip(onClick = {
                    editDate = true
                }, label = { Text(stringResource(R.string.cal_edit_date)) }, leadingIcon = { MarginIcon(AppIcon.Edit, null, size = 18.dp) })
                AssistChip(onClick = {
                    editTitle = true
                }, label = { Text(stringResource(R.string.cal_edit_title)) }, leadingIcon = { MarginIcon(AppIcon.TextSize, null, size = 18.dp) })
                if (m.userStart != null) {
                    AssistChip(onClick = {
                        vm.resetDate(m.id)
                    }, label = { Text(stringResource(R.string.cal_reset_date)) }, leadingIcon = { MarginIcon(AppIcon.Restore, null, size = 18.dp) })
                }
                AssistChip(onClick = {
                    vm.dismiss(m.id)
                }, label = { Text(stringResource(R.string.cal_dismiss)) }, leadingIcon = { MarginIcon(AppIcon.Close, null, size = 18.dp) })
            }
            extras?.Content(entry)
        }
    }
    if (editDate) {
        val start = Instant.ofEpochMilli(m.effectiveStart).atZone(ZoneId.systemDefault())
        DateTimePickerDialog(
            initialDate = start.toLocalDate(),
            initialTime = if (m.hasTime) start.toLocalTime() else null,
            use24Hour = use24Hour,
            labels = DateTimeLabels(
                stringResource(R.string.cal_ok),
                stringResource(R.string.cal_cancel),
                stringResource(R.string.cal_next_step),
                stringResource(R.string.cal_back),
                stringResource(R.string.cal_with_time)
            ),
            onConfirm = { d, t ->
                vm.editDate(m.id, d, t)
                editDate = false
            },
            onDismiss = { editDate = false }
        )
    }
    if (editTitle) {
        TextInputDialog(
            title = stringResource(R.string.cal_edit_title),
            label = stringResource(R.string.cal_title_label),
            initial = entry.title,
            confirmLabel = stringResource(R.string.cal_ok),
            dismissLabel = stringResource(R.string.cal_cancel),
            onConfirm = {
                vm.editTitle(m.id, it)
                editTitle = false
            },
            onDismiss = { editTitle = false }
        )
    }
}
