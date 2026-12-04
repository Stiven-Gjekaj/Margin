package io.github.stivengjekaj.margin.feature.notes.browser

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stivengjekaj.margin.core.model.FolderNode
import io.github.stivengjekaj.margin.core.model.NoteMeta
import io.github.stivengjekaj.margin.core.model.NoteSort
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.ChoiceDialog
import io.github.stivengjekaj.margin.core.ui.EmptyState
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import io.github.stivengjekaj.margin.core.ui.MarginIconButton
import io.github.stivengjekaj.margin.core.ui.MarginTopBar
import io.github.stivengjekaj.margin.core.ui.TextInputDialog
import io.github.stivengjekaj.margin.core.ui.relativeTime
import io.github.stivengjekaj.margin.feature.notes.R

private sealed interface NotesDialog {
    data class NewNote(val folder: String) : NotesDialog

    data class NewFolder(val parent: String) : NotesDialog

    data class Rename(val path: String, val current: String) : NotesDialog

    data class Move(val path: String) : NotesDialog
}

@Composable
fun NotesScreen(
    onOpenNote: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotesViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    var dialog by remember { mutableStateOf<NotesDialog?>(null) }
    var pendingNewFolder by rememberSaveable { mutableStateOf(false) }
    val defaultFolderName = stringResource(R.string.notes_new_folder_default)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            viewModel.pickFolder(uri.toString(), if (pendingNewFolder) defaultFolderName else null)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { e ->
            when (e) {
                is NotesEvent.Open -> onOpenNote(e.path)
                is NotesEvent.Error -> snackbar.showSnackbar(resources.getString(R.string.notes_error, e.message))
            }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            MarginTopBar(
                title = state.folderName ?: stringResource(R.string.notes_title),
                actions = {
                    if (state.hasFolder) {
                        MarginIconButton(AppIcon.Search, stringResource(R.string.notes_search), onOpenSearch)
                        NotesMenu(state, viewModel, onOpenTrash) { dialog = NotesDialog.NewFolder("") }
                    }
                }
            )
        },
        floatingActionButton = {
            if (state.hasFolder) {
                FloatingActionButton(
                    onClick = { dialog = NotesDialog.NewNote("") },
                    containerColor = Margin.colors.primary,
                    contentColor = Margin.colors.onPrimary,
                    shape = Margin.shapes.large
                ) { MarginIcon(AppIcon.Add, stringResource(R.string.notes_new_note), tint = Margin.colors.onPrimary) }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (state.progress.running && state.progress.total > 0) {
                LinearProgressIndicator(
                    progress = { state.progress.done.toFloat() / state.progress.total },
                    modifier = Modifier.fillMaxWidth(),
                    color = Margin.colors.primary,
                    trackColor = Margin.colors.surfaceHigh
                )
                Text(
                    stringResource(R.string.notes_indexing, state.progress.done, state.progress.total),
                    style = Margin.type.caption,
                    color = Margin.colors.textSecondary,
                    modifier = Modifier.padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.xs)
                )
            }
            when {
                state.loading -> Unit

                !state.hasFolder -> FolderPicker(
                    onExisting = {
                        pendingNewFolder = false
                        picker.launch(null)
                    },
                    onNew = {
                        pendingNewFolder = true
                        picker.launch(null)
                    }
                )

                state.flat.isEmpty() && state.tree?.folders.isNullOrEmpty() -> EmptyState(
                    icon = AppIcon.Note,
                    title = stringResource(R.string.notes_empty_title),
                    message = stringResource(R.string.notes_empty_message)
                )

                else -> NoteList(
                    state = state,
                    onOpen = onOpenNote,
                    onToggle = viewModel::toggle,
                    onAction = { action, item ->
                        when (action) {
                            ItemAction.PIN -> viewModel.setPinned(item.path, true)
                            ItemAction.UNPIN -> viewModel.setPinned(item.path, false)
                            ItemAction.RENAME -> dialog = NotesDialog.Rename(item.path, item.name)
                            ItemAction.MOVE -> dialog = NotesDialog.Move(item.path)
                            ItemAction.DELETE -> viewModel.trash(item.path)
                            ItemAction.NEW_NOTE_HERE -> dialog = NotesDialog.NewNote(item.path)
                            ItemAction.NEW_FOLDER_HERE -> dialog = NotesDialog.NewFolder(item.path)
                        }
                    }
                )
            }
        }
    }

    val cancel = stringResource(R.string.notes_cancel)
    val ok = stringResource(R.string.notes_ok)
    val nameLabel = stringResource(R.string.notes_name)
    when (val d = dialog) {
        is NotesDialog.NewNote -> TextInputDialog(stringResource(R.string.notes_new_note), nameLabel, "", ok, cancel, {
            viewModel.newNote(d.folder, it)
            dialog = null
        }, { dialog = null })

        is NotesDialog.NewFolder -> TextInputDialog(stringResource(R.string.notes_new_folder), nameLabel, "", ok, cancel, {
            viewModel.newFolder(d.parent, it)
            dialog = null
        }, { dialog = null })

        is NotesDialog.Rename -> TextInputDialog(
            stringResource(
                R.string.notes_rename
            ),
            nameLabel,
            d.current.removeSuffix(".md"),
            ok,
            cancel,
            {
                viewModel.rename(d.path, it)
                dialog = null
            },
            { dialog = null }
        )

        is NotesDialog.Move -> {
            val root = stringResource(R.string.notes_root_folder)
            val targets = listOf("") + state.folders.filter { it != d.path && !it.startsWith(d.path + "/") }
            ChoiceDialog(stringResource(R.string.notes_move_to), targets, { if (it.isEmpty()) root else it }, cancel, {
                viewModel.move(d.path, it)
                dialog = null
            }, { dialog = null })
        }

        null -> Unit
    }
}

@Composable
private fun NotesMenu(state: NotesUiState, vm: NotesViewModel, onOpenTrash: () -> Unit, onNewFolder: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        MarginIconButton(AppIcon.More, stringResource(R.string.notes_more), { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Margin.colors.surfaceHigh) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.notes_new_folder)) },
                leadingIcon = { MarginIcon(AppIcon.CreateNewFolder, null) },
                onClick = {
                    open = false
                    onNewFolder()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(if (state.treeView) R.string.notes_view_flat else R.string.notes_view_tree)) },
                leadingIcon = { MarginIcon(if (state.treeView) AppIcon.FlatList else AppIcon.Tree, null) },
                onClick = {
                    open = false
                    vm.setTreeView(!state.treeView)
                }
            )
            listOf(
                NoteSort.NAME to R.string.notes_sort_name,
                NoteSort.MODIFIED_NEWEST to R.string.notes_sort_newest,
                NoteSort.MODIFIED_OLDEST to R.string.notes_sort_oldest
            ).forEach { (sort, label) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    leadingIcon = { MarginIcon(if (state.sort == sort) AppIcon.Check else AppIcon.Sort, null) },
                    onClick = {
                        open = false
                        vm.setSort(sort)
                    }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.notes_trash)) },
                leadingIcon = { MarginIcon(AppIcon.Delete, null) },
                onClick = {
                    open = false
                    onOpenTrash()
                }
            )
        }
    }
}

@Composable
private fun FolderPicker(onExisting: () -> Unit, onNew: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(Margin.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Margin.spacing.lg, Alignment.CenterVertically)
    ) {
        MarginIcon(AppIcon.FolderOpen, null, size = 64.dp, tint = Margin.colors.primary)
        Text(
            stringResource(R.string.notes_pick_title),
            style = Margin.type.title,
            color = Margin.colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            stringResource(R.string.notes_pick_message),
            style = Margin.type.body,
            color = Margin.colors.textSecondary,
            textAlign = TextAlign.Center
        )
        Button(onClick = onExisting, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = Margin.shapes.medium) {
            Text(stringResource(R.string.notes_pick_existing))
        }
        OutlinedButton(onClick = onNew, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = Margin.shapes.medium) {
            Text(stringResource(R.string.notes_pick_new))
        }
    }
}

private enum class ItemAction { PIN, UNPIN, RENAME, MOVE, DELETE, NEW_NOTE_HERE, NEW_FOLDER_HERE }

private data class ItemRef(val path: String, val name: String, val isFolder: Boolean, val pinned: Boolean)

@Composable
private fun NoteList(
    state: NotesUiState,
    onOpen: (String) -> Unit,
    onToggle: (String) -> Unit,
    onAction: (ItemAction, ItemRef) -> Unit
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        if (state.treeView && state.tree != null) {
            treeItems(state.tree, 0, state.expanded, onOpen, onToggle, onAction)
        } else {
            items(state.flat, key = { it.path }) { note -> NoteRow(note, 0, true, onOpen, onAction) }
        }
        item(key = "hint") {
            Text(
                stringResource(R.string.notes_hold_hint),
                style = Margin.type.caption,
                color = Margin.colors.textSecondary,
                modifier = Modifier.padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.md)
            )
        }
    }
}

private fun LazyListScope.treeItems(
    node: FolderNode,
    depth: Int,
    expanded: Set<String>,
    onOpen: (String) -> Unit,
    onToggle: (String) -> Unit,
    onAction: (ItemAction, ItemRef) -> Unit
) {
    node.folders.forEach { f ->
        item(key = "f:" + f.path) {
            FolderRow(f, depth, f.path in expanded, onToggle, onAction)
        }
        if (f.path in expanded) treeItems(f, depth + 1, expanded, onOpen, onToggle, onAction)
    }
    items(node.notes, key = { "n:" + it.path }) { note -> NoteRow(note, depth, false, onOpen, onAction) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderRow(f: FolderNode, depth: Int, open: Boolean, onToggle: (String) -> Unit, onAction: (ItemAction, ItemRef) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val label = stringResource(if (open) R.string.notes_close_folder else R.string.notes_open_folder, f.name)
    val actionsLabel = stringResource(R.string.notes_more_actions)
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .combinedClickable(onClickLabel = label, onClick = { onToggle(f.path) }, onLongClickLabel = actionsLabel, onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menu = true
                })
                .semantics { stateDescription = if (open) "open" else "closed" }
                .padding(start = Margin.spacing.lg + (depth * 20).dp, end = Margin.spacing.lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MarginIcon(if (open) AppIcon.ExpandMore else AppIcon.ChevronRight, null, size = 20.dp)
            Spacer(Modifier.width(Margin.spacing.sm))
            MarginIcon(if (open) AppIcon.FolderOpen else AppIcon.Folder, null, tint = Margin.colors.primary)
            Spacer(Modifier.width(Margin.spacing.md))
            Text(f.name, style = Margin.type.body, color = Margin.colors.textPrimary, modifier = Modifier.weight(1f))
        }
        ItemMenu(menu, { menu = false }, ItemRef(f.path, f.name, true, false), onAction)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteRow(note: NoteMeta, depth: Int, showFolder: Boolean, onOpen: (String) -> Unit, onAction: (ItemAction, ItemRef) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val justNow = stringResource(R.string.notes_just_now)
    val subtitle = buildString {
        if (showFolder && note.folder.isNotEmpty()) append(note.folder).append(" · ")
        append(relativeTime(note.modifiedAt, justNow = justNow))
    }
    val openLabel = stringResource(R.string.notes_open_note)
    val actionsLabel = stringResource(R.string.notes_more_actions)
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .combinedClickable(onClickLabel = openLabel, onClick = { onOpen(note.path) }, onLongClickLabel = actionsLabel, onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menu = true
                })
                .padding(
                    start = Margin.spacing.lg + (depth * 20).dp + if (depth > 0 ||
                        !showFolder
                    ) {
                        28.dp
                    } else {
                        0.dp
                    },
                    end = Margin.spacing.lg
                )
                .padding(vertical = Margin.spacing.sm)
                .semantics(mergeDescendants = true) { contentDescription = note.title },
            verticalAlignment = Alignment.CenterVertically
        ) {
            MarginIcon(AppIcon.Note, null, tint = Margin.colors.textTertiary)
            Spacer(Modifier.width(Margin.spacing.md))
            Column(Modifier.weight(1f)) {
                Text(note.title, style = Margin.type.body, color = Margin.colors.textPrimary, maxLines = 1)
                Text(subtitle, style = Margin.type.caption, color = Margin.colors.textSecondary, maxLines = 1)
            }
            if (note.pinned) MarginIcon(AppIcon.Pin, stringResource(R.string.notes_pinned), size = 18.dp, tint = Margin.colors.accent)
        }
        ItemMenu(menu, { menu = false }, ItemRef(note.path, note.name, false, note.pinned), onAction)
    }
}

@Composable
private fun ItemMenu(open: Boolean, onClose: () -> Unit, item: ItemRef, onAction: (ItemAction, ItemRef) -> Unit) {
    DropdownMenu(expanded = open, onDismissRequest = onClose, containerColor = Margin.colors.surfaceHigh) {
        val entries = buildList {
            if (item.isFolder) {
                add(ItemAction.NEW_NOTE_HERE to (R.string.notes_new_note to AppIcon.Add))
                add(ItemAction.NEW_FOLDER_HERE to (R.string.notes_new_folder to AppIcon.CreateNewFolder))
            } else if (item.pinned) {
                add(ItemAction.UNPIN to (R.string.notes_unpin to AppIcon.Pin))
            } else {
                add(ItemAction.PIN to (R.string.notes_pin to AppIcon.Pin))
            }
            add(ItemAction.RENAME to (R.string.notes_rename to AppIcon.Edit))
            add(ItemAction.MOVE to (R.string.notes_move to AppIcon.DriveFileMove))
            add(ItemAction.DELETE to (R.string.notes_delete to AppIcon.Delete))
        }
        entries.forEach { (action, pair) ->
            DropdownMenuItem(
                text = { Text(stringResource(pair.first)) },
                leadingIcon = { MarginIcon(pair.second, null) },
                onClick = {
                    onClose()
                    onAction(action, item)
                }
            )
        }
    }
}
