package io.github.stivengjekaj.margin.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.stivengjekaj.margin.core.theme.Margin
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * Asks for a date, then for a time when [withTime] is on.
 * The user can turn the time off, for an all-day entry.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimePickerDialog(
    initialDate: LocalDate,
    initialTime: LocalTime?,
    use24Hour: Boolean,
    labels: DateTimeLabels,
    onConfirm: (LocalDate, LocalTime?) -> Unit,
    onDismiss: () -> Unit
) {
    var step by remember { mutableStateOf(0) }
    var pickedDate by remember { mutableStateOf(initialDate) }
    var withTime by remember { mutableStateOf(initialTime != null) }
    val dateState = rememberDatePickerState(initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    val timeState = rememberTimePickerState(initialHour = initialTime?.hour ?: 9, initialMinute = initialTime?.minute ?: 0, is24Hour = use24Hour)
    if (step == 0) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { pickedDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    if (withTime) step = 1 else onConfirm(pickedDate, null)
                }) { Text(if (withTime) labels.next else labels.ok) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(labels.cancel) } }
        ) {
            Column {
                DatePicker(state = dateState)
                Row(Modifier.padding(horizontal = Margin.spacing.xl), verticalAlignment = Alignment.CenterVertically) {
                    Text(labels.withTime, style = Margin.type.body, color = Margin.colors.textPrimary, modifier = Modifier.weight(1f))
                    Switch(checked = withTime, onCheckedChange = { withTime = it })
                }
            }
        }
    } else {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = Margin.colors.surface,
            confirmButton = { TextButton(onClick = { onConfirm(pickedDate, LocalTime.of(timeState.hour, timeState.minute)) }) { Text(labels.ok) } },
            dismissButton = { TextButton(onClick = { step = 0 }) { Text(labels.back) } },
            text = { TimePicker(state = timeState) }
        )
    }
}

/** The words of the date dialog, from the string resources of the caller. */
data class DateTimeLabels(val ok: String, val cancel: String, val next: String, val back: String, val withTime: String)
