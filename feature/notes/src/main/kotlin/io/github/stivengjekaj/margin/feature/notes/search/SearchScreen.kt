package io.github.stivengjekaj.margin.feature.notes.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.model.SearchHit
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.EmptyState
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import io.github.stivengjekaj.margin.core.ui.MarginIconButton
import io.github.stivengjekaj.margin.core.ui.MarginTopBar
import io.github.stivengjekaj.margin.feature.notes.R
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(private val repo: NotesRepository, saved: androidx.lifecycle.SavedStateHandle) : ViewModel() {
    val query = MutableStateFlow(saved.get<String>("query").orEmpty())
    val results: StateFlow<List<SearchHit>?> = query
        .debounce(150)
        .mapLatest { q -> if (q.isBlank()) null else repo.search(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
}

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        topBar = {
            MarginTopBar(stringResource(R.string.notes_search), onBack = onBack, backDescription = stringResource(R.string.editor_back))
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.query.value = it },
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                leadingIcon = { MarginIcon(AppIcon.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        MarginIconButton(AppIcon.Close, stringResource(R.string.search_clear), {
                            viewModel.query.value =
                                ""
                        })
                    }
                },
                shape = Margin.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Margin.spacing.lg).focusRequester(focus)
            )
            val r = results
            when {
                r == null -> Unit

                r.isEmpty() -> EmptyState(AppIcon.Search, stringResource(R.string.search_no_results), "")

                else -> LazyColumn(contentPadding = PaddingValues(vertical = Margin.spacing.md)) {
                    items(r, key = { it.note.path }) { hit -> HitRow(hit, query) { onOpen(hit.note.path) } }
                }
            }
        }
    }
}

@Composable
private fun HitRow(hit: SearchHit, query: String, onClick: () -> Unit) {
    val accent = Margin.colors.accent
    val title = remember(hit, query) { highlightWords(hit.note.title, query, accent) }
    val snippet = remember(hit) {
        AnnotatedString.Builder(hit.snippet).apply {
            hit.matches.forEach { addStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold), it.first, it.last + 1) }
        }.toAnnotatedString()
    }
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.md)) {
        Text(title, style = Margin.type.label, color = Margin.colors.textPrimary)
        Text(snippet, style = Margin.type.bodySmall, color = Margin.colors.textSecondary, maxLines = 3)
        Text(hit.note.path, style = Margin.type.caption, color = Margin.colors.textTertiary)
    }
    HorizontalDivider(color = Margin.colors.border)
}

private fun highlightWords(text: String, query: String, color: androidx.compose.ui.graphics.Color): AnnotatedString {
    val b = AnnotatedString.Builder(text)
    query.split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { w ->
        var i = text.indexOf(w, ignoreCase = true)
        while (i >= 0) {
            b.addStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold), i, i + w.length)
            i = text.indexOf(w, i + w.length, ignoreCase = true)
        }
    }
    return b.toAnnotatedString()
}
