package io.github.stivengjekaj.margin.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.github.stivengjekaj.margin.core.theme.Margin

/** A dialog that asks for one line of text. */
@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initial: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length)))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Margin.colors.surface,
        title = { Text(title, style = Margin.type.title, color = Margin.colors.textPrimary) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (value.text.isNotBlank()) onConfirm(value.text.trim()) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value.text.trim()) }, enabled = value.text.isNotBlank()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } }
    )
}

/** A dialog that asks the user to confirm an action. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Margin.colors.surface,
        title = { Text(title, style = Margin.type.title, color = Margin.colors.textPrimary) },
        text = { Text(message, style = Margin.type.body, color = Margin.colors.textSecondary) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = if (destructive) Margin.colors.error else Margin.colors.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } }
    )
}

/** A dialog with a list of choices. */
@Composable
fun <T> ChoiceDialog(
    title: String,
    items: List<T>,
    label: (T) -> String,
    dismissLabel: String,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Margin.colors.surface,
        title = { Text(title, style = Margin.type.title, color = Margin.colors.textPrimary) },
        text = {
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                items(items) { item ->
                    MarginListItem(title = label(item), onClick = { onPick(item) })
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } }
    )
}

/** A dialog with three choices, for a conflict. */
@Composable
fun ThreeWayDialog(
    title: String,
    message: String,
    first: String,
    second: String,
    third: String,
    onFirst: () -> Unit,
    onSecond: () -> Unit,
    onThird: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = Margin.colors.surface,
        title = { Text(title, style = Margin.type.title, color = Margin.colors.textPrimary) },
        text = {
            Column {
                Text(message, style = Margin.type.body, color = Margin.colors.textSecondary)
                TextButton(onClick = onFirst, modifier = Modifier.fillMaxWidth()) { Text(first) }
                TextButton(onClick = onSecond, modifier = Modifier.fillMaxWidth()) { Text(second) }
                TextButton(onClick = onThird, modifier = Modifier.fillMaxWidth()) { Text(third) }
            }
        },
        confirmButton = {}
    )
}
