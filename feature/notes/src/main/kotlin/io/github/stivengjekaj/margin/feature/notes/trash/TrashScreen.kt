package io.github.stivengjekaj.margin.feature.notes.trash

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.data.notes.TrashItem
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.ConfirmDialog
import io.github.stivengjekaj.margin.core.ui.EmptyState
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import io.github.stivengjekaj.margin.core.ui.MarginIconButton
import io.github.stivengjekaj.margin.core.ui.MarginListItem
import io.github.stivengjekaj.margin.core.ui.MarginTopBar
import io.github.stivengjekaj.margin.core.ui.relativeTime
import io.github.stivengjekaj.margin.feature.notes.R
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class TrashViewModel @Inject constructor(private val repo: NotesRepository) : ViewModel() {
    private val _items = MutableStateFlow<List<TrashItem>?>(null)
    val items: StateFlow<List<TrashItem>?> = _items.asStateFlow()

    init {
        reload()
    }

    private fun reload() {
        viewModelScope.launch { _items.value = runCatching { repo.trashItems() }.getOrDefault(emptyList()) }
    }

    fun restore(i: TrashItem) = viewModelScope.launch {
        runCatching { repo.restore(i) }
        reload()
    }

    fun deleteForever(i: TrashItem) = viewModelScope.launch {
        runCatching { repo.deleteForever(i) }
        reload()
    }

    fun emptyAll() = viewModelScope.launch {
        runCatching { repo.emptyTrash() }
        reload()
    }
}

@Composable
fun TrashScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: TrashViewModel = hiltViewModel()) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf<(() -> Unit)?>(null) }
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        topBar = {
            MarginTopBar(
                stringResource(
                    R.string.trash_title
                ),
                onBack = onBack,
                backDescription = stringResource(R.string.editor_back),
                actions = {
                    if (!items.isNullOrEmpty()) {
                        MarginIconButton(AppIcon.Delete, stringResource(R.string.trash_empty_all), {
                            confirm =
                                { viewModel.emptyAll() }
                        })
                    }
                }
            )
        }
    ) { padding ->
        val list = items
        when {
            list == null -> Unit

            list.isEmpty() -> EmptyState(
                AppIcon.Delete,
                stringResource(R.string.trash_empty_title),
                stringResource(R.string.trash_empty_message),
                Modifier.padding(padding)
            )

            else -> LazyColumn(Modifier.padding(padding).fillMaxSize()) {
                items(list, key = { it.trashPath }) { item ->
                    MarginListItem(
                        title = item.originalPath,
                        subtitle = stringResource(R.string.trash_deleted_on, relativeTime(item.modifiedAt)),
                        leading = { MarginIcon(AppIcon.Note, null) },
                        trailing = {
                            Row {
                                TextButton(onClick = { viewModel.restore(item) }) { Text(stringResource(R.string.trash_restore)) }
                                MarginIconButton(AppIcon.Close, stringResource(R.string.trash_delete_forever), {
                                    confirm =
                                        { viewModel.deleteForever(item) }
                                }, tint = Margin.colors.error)
                            }
                        }
                    )
                }
            }
        }
    }
    confirm?.let { action ->
        ConfirmDialog(
            title = stringResource(R.string.trash_confirm_title),
            message = stringResource(R.string.trash_confirm_message),
            confirmLabel = stringResource(R.string.trash_delete_forever),
            dismissLabel = stringResource(R.string.notes_cancel),
            onConfirm = {
                confirm = null
                action()
            },
            onDismiss = { confirm = null },
            destructive = true
        )
    }
}
