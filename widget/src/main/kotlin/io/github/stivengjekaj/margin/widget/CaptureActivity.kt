package io.github.stivengjekaj.margin.widget

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import io.github.stivengjekaj.margin.core.data.calendar.DailyNotes
import io.github.stivengjekaj.margin.core.data.theme.ThemeRepository
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.theme.MarginTheme
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.launch

/** A small sheet that adds a plan to the daily note of today. The quick capture widget opens it. */
@AndroidEntryPoint
class CaptureActivity : ComponentActivity() {
    @Inject lateinit var daily: DailyNotes

    @Inject lateinit var themes: ThemeRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch { themes.load() }
        setContent {
            val choice by themes.choice.collectAsState(initial = null)
            val c = choice ?: return@setContent
            MarginTheme(c.pick(isSystemInDarkTheme())) {
                var text by remember { mutableStateOf("") }
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                val save = {
                    if (text.isNotBlank()) {
                        lifecycleScope.launch {
                            val ok = runCatching { daily.add(LocalDate.now(), text) }.isSuccess
                            Toast.makeText(this@CaptureActivity, getString(if (ok) R.string.cap_saved else R.string.cap_no_folder), Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    }
                }
                AlertDialog(
                    onDismissRequest = { finish() },
                    containerColor = Margin.colors.surface,
                    title = { Text(stringResource(R.string.cap_title), style = Margin.type.title, color = Margin.colors.textPrimary) },
                    text = {
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            placeholder = { Text(stringResource(R.string.cap_hint)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { save() }),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus)
                        )
                    },
                    confirmButton = { TextButton(onClick = { save() }, enabled = text.isNotBlank()) { Text(stringResource(R.string.cap_save)) } },
                    dismissButton = { TextButton(onClick = { finish() }) { Text(stringResource(R.string.cap_cancel)) } }
                )
            }
        }
    }
}
