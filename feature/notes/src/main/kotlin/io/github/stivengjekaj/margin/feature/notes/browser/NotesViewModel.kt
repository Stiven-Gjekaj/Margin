package io.github.stivengjekaj.margin.feature.notes.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.model.FolderNode
import io.github.stivengjekaj.margin.core.model.IndexProgress
import io.github.stivengjekaj.margin.core.model.NoteMeta
import io.github.stivengjekaj.margin.core.model.NoteSort
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotesUiState(
    val loading: Boolean = true,
    val hasFolder: Boolean = false,
    val folderName: String? = null,
    val tree: FolderNode? = null,
    val flat: List<NoteMeta> = emptyList(),
    val treeView: Boolean = true,
    val sort: NoteSort = NoteSort.NAME,
    val expanded: Set<String> = emptySet(),
    val progress: IndexProgress = IndexProgress.Idle,
    val folders: List<String> = emptyList()
)

sealed interface NotesEvent {
    data class Open(val path: String) : NotesEvent

    data class Error(val message: String) : NotesEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NotesViewModel @Inject constructor(
    private val repo: NotesRepository,
    private val settings: SettingsRepository
) : ViewModel() {
    private val expanded = MutableStateFlow<Set<String>>(emptySet())
    private val events = Channel<NotesEvent>(Channel.BUFFERED)
    val eventFlow: Flow<NotesEvent> = events.receiveAsFlow()

    private val sortAndView = settings.settings.map { it.noteSort to it.notesTreeView }

    val state: StateFlow<NotesUiState> = combine(
        repo.hasFolder,
        sortAndView.flatMapLatest { (sort, tree) -> repo.tree(sort).map { Triple(it, sort, tree) } },
        repo.notes,
        expanded,
        repo.progress
    ) { has, (tree, sort, treeView), all, exp, progress ->
        NotesUiState(
            loading = false,
            hasFolder = has,
            folderName = repo.folderName(),
            tree = tree,
            flat = repo.sorted(all, sort),
            treeView = treeView,
            sort = sort,
            expanded = exp,
            progress = progress,
            folders = collectFolders(tree)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NotesUiState())

    private fun collectFolders(node: FolderNode): List<String> = node.folders.flatMap { listOf(it.path) + collectFolders(it) }

    fun refresh() = launchSafely { repo.scan() }

    fun toggle(folder: String) {
        expanded.value = if (folder in expanded.value) expanded.value - folder else expanded.value + folder
    }

    fun setSort(sort: NoteSort) = launchSafely { settings.update { it.copy(noteSort = sort) } }

    fun setTreeView(tree: Boolean) = launchSafely { settings.update { it.copy(notesTreeView = tree) } }

    fun pickFolder(uri: String, newFolderName: String?) = launchSafely {
        repo.setRoot(uri, newFolderName)
        repo.scan()
    }

    fun newNote(folder: String, name: String) = launchSafely {
        val path = repo.create(folder, name)
        if (folder.isNotEmpty()) expanded.value += folder
        events.send(NotesEvent.Open(path))
    }

    fun newFolder(parent: String, name: String) = launchSafely {
        val p = repo.createFolder(parent, name)
        expanded.value += listOfNotNull(parent.takeIf { it.isNotEmpty() }, p)
    }

    fun rename(path: String, name: String) = launchSafely { repo.rename(path, name) }

    fun move(path: String, folder: String) = launchSafely {
        repo.move(path, if (folder.isEmpty()) path.substringAfterLast('/') else "$folder/${path.substringAfterLast('/')}")
    }

    fun trash(path: String) = launchSafely { repo.trash(path) }

    fun setPinned(path: String, pinned: Boolean) = launchSafely { repo.setPinned(path, pinned) }

    private fun launchSafely(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                events.send(NotesEvent.Error(e.message ?: e.javaClass.simpleName))
            }
        }
    }
}
