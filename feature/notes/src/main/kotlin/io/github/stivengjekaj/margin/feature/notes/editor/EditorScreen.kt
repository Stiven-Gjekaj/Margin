package io.github.stivengjekaj.margin.feature.notes.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stivengjekaj.margin.core.model.Mention
import io.github.stivengjekaj.margin.core.model.MentionStatus
import io.github.stivengjekaj.margin.core.model.NoteMeta
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.ConfirmDialog
import io.github.stivengjekaj.margin.core.ui.DateTimeLabels
import io.github.stivengjekaj.margin.core.ui.DateTimePickerDialog
import io.github.stivengjekaj.margin.core.ui.EmptyState
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import io.github.stivengjekaj.margin.core.ui.MarginIconButton
import io.github.stivengjekaj.margin.core.ui.MarginListItem
import io.github.stivengjekaj.margin.core.ui.MarginTopBar
import io.github.stivengjekaj.margin.core.ui.ThreeWayDialog
import io.github.stivengjekaj.margin.core.ui.formatMoment
import io.github.stivengjekaj.margin.feature.notes.R
import io.github.stivengjekaj.margin.feature.notes.reader.MarkdownReader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit,
    initialOffset: Int?,
    onOpenCalendar: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditorViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val backlinks by viewModel.backlinks.collectAsStateWithLifecycle()
    var showBacklinks by remember { mutableStateOf(false) }
    var askCreate by remember { mutableStateOf<String?>(null) }
    val mentions by viewModel.mentions.collectAsStateWithLifecycle()
    val use24 by viewModel.use24Hour.collectAsStateWithLifecycle()
    var editMention by remember { mutableStateOf<Mention?>(null) }
    // A span is shown only while the text at that place is still the mention text, so edits that are not indexed yet do not shift it.
    val highlights = remember(mentions, state.value.text) {
        mentions.filter { m -> m.spanEnd <= state.value.text.length && state.value.text.substring(m.spanStart, m.spanEnd) == m.originalText }
            .map { Highlight(it.spanStart until it.spanEnd, it.id) }
    }
    val scroll = rememberScrollState()
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var scrolledToOffset by remember { mutableStateOf(initialOffset == null) }
    val density = LocalDensity.current

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE -> viewModel.flush()
                Lifecycle.Event.ON_RESUME -> viewModel.checkExternalChange()
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { e ->
            when (e) {
                is EditorEvent.OpenNote -> onOpenNote(e.path)
                is EditorEvent.AskCreate -> askCreate = e.name
            }
        }
    }
    // Open at an exact place: put the cursor there and scroll to its line.
    LaunchedEffect(state.loading, layout, initialOffset) {
        val l = layout
        if (!scrolledToOffset && !state.loading && l != null && initialOffset != null) {
            val o = initialOffset.coerceIn(0, state.value.text.length)
            viewModel.select(o)
            val top = l.getLineTop(l.getLineForOffset(o))
            scroll.scrollTo((top - with(density) { 120.dp.toPx() }).toInt().coerceAtLeast(0))
            scrolledToOffset = true
        }
    }

    val title = remember(state.value.text, state.path) {
        Regex("""^#\s+(.+)$""", RegexOption.MULTILINE).find(state.value.text)?.groupValues?.get(1)?.trim()
            ?: state.path.substringAfterLast('/').removeSuffix(".md")
    }
    val colors = MarkdownColors(
        text = Margin.colors.textPrimary,
        muted = Margin.colors.textSecondary,
        faint = Margin.colors.textTertiary,
        accent = Margin.colors.accent,
        link = Margin.colors.primary,
        codeBackground = Margin.colors.surfaceHigh,
        mention = Margin.colors.mentionHighlight,
        headingFamily = Margin.type.headingFamily,
        monoFamily = Margin.type.monoFamily,
        baseSize = Margin.type.editor.fontSize
    )
    val transformation = remember(colors, highlights) { MarkdownTransformation(colors, highlights) }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        topBar = {
            MarginTopBar(
                title = title,
                onBack = {
                    viewModel.flush()
                    onBack()
                },
                backDescription = stringResource(R.string.editor_back),
                actions = {
                    SaveIndicator(state.status)
                    MarginIconButton(
                        if (state.readMode) AppIcon.Edit else AppIcon.Visibility,
                        stringResource(if (state.readMode) R.string.editor_edit_mode else R.string.editor_read_mode),
                        { viewModel.setReadMode(!state.readMode) }
                    )
                    MarginIconButton(AppIcon.Link, stringResource(R.string.editor_backlinks), { showBacklinks = true })
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            when {
                state.missing -> EmptyState(AppIcon.Warning, stringResource(R.string.editor_missing), "")

                state.loading -> Box(Modifier.weight(1f))

                state.readMode -> MarkdownReader(
                    text = state.value.text,
                    onLink = viewModel::openLink,
                    onToggleTask = { offset ->
                        viewModel.edit { s -> MarkdownEdits.toggleTask(s.copy(selectionStart = offset, selectionEnd = offset)) }
                    },
                    modifier = Modifier.weight(1f)
                )

                else -> {
                    Box(Modifier.weight(1f).verticalScroll(scroll)) {
                        BasicTextField(
                            value = state.value,
                            onValueChange = viewModel::onValueChange,
                            textStyle = Margin.type.editor.copy(color = Margin.colors.textPrimary),
                            cursorBrush = SolidColor(Margin.colors.primary),
                            visualTransformation = transformation,
                            onTextLayout = { layout = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Margin.spacing.screenGutter + Margin.spacing.xs, vertical = Margin.spacing.md)
                                .heightIn(min = 400.dp)
                                .semantics { contentDescription = "" },
                            decorationBox = { inner ->
                                if (state.value.text.isEmpty()) {
                                    Text(
                                        stringResource(R.string.editor_hint),
                                        style = Margin.type.editor,
                                        color = Margin.colors.textTertiary
                                    )
                                }
                                inner()
                            }
                        )
                    }
                    val cursor = state.value.selection.start
                    val atCursor = highlights.firstOrNull { cursor in it.range.first..(it.range.last + 1) }?.let { h -> mentions.firstOrNull { it.id == h.id } }
                    if (atCursor != null) {
                        MentionBar(
                            mention = atCursor,
                            use24Hour = use24,
                            onConfirm = { viewModel.confirmMention(atCursor.id) },
                            onDismiss = { viewModel.dismissMention(atCursor.id) },
                            onEdit = { editMention = atCursor },
                            onCalendar = { onOpenCalendar(atCursor.effectiveStart) }
                        )
                    }
                    BottomBar(state, notes, viewModel)
                }
            }
        }
    }

    editMention?.let { m ->
        val start = java.time.Instant.ofEpochMilli(m.effectiveStart).atZone(java.time.ZoneId.systemDefault())
        DateTimePickerDialog(
            initialDate = start.toLocalDate(),
            initialTime = if (m.hasTime) start.toLocalTime() else null,
            use24Hour = use24,
            labels = DateTimeLabels(
                ok = stringResource(R.string.date_ok),
                cancel = stringResource(R.string.date_cancel),
                next = stringResource(R.string.date_next),
                back = stringResource(R.string.date_back),
                withTime = stringResource(R.string.date_with_time)
            ),
            onConfirm = { d, t ->
                viewModel.editMention(m.id, d, t)
                editMention = null
            },
            onDismiss = { editMention = null }
        )
    }
    if (showBacklinks) {
        ModalBottomSheet(onDismissRequest = { showBacklinks = false }, containerColor = Margin.colors.surface) {
            BacklinksSheet(backlinks) {
                showBacklinks = false
                onOpenNote(it)
            }
        }
    }
    state.conflict?.let {
        ThreeWayDialog(
            title = stringResource(R.string.editor_conflict_title),
            message = stringResource(R.string.editor_conflict_message),
            first = stringResource(R.string.editor_keep_mine),
            second = stringResource(R.string.editor_keep_theirs),
            third = stringResource(R.string.editor_save_copy),
            onFirst = viewModel::keepMine,
            onSecond = viewModel::keepTheirs,
            onThird = viewModel::saveCopy
        )
    }
    askCreate?.let { name ->
        ConfirmDialog(
            title = stringResource(R.string.editor_create),
            message = stringResource(R.string.editor_link_missing, name),
            confirmLabel = stringResource(R.string.editor_create),
            dismissLabel = stringResource(R.string.notes_cancel),
            onConfirm = {
                askCreate = null
                viewModel.createLinked(name)
            },
            onDismiss = { askCreate = null }
        )
    }
}

@Composable
private fun MentionBar(
    mention: Mention,
    use24Hour: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onCalendar: () -> Unit
) {
    Surface(color = Margin.colors.surfaceHigh, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = Margin.spacing.lg), verticalAlignment = Alignment.CenterVertically) {
            MarginIcon(AppIcon.Event, null, tint = Margin.colors.mentionHighlight, size = 20.dp)
            Column(Modifier.weight(1f).padding(horizontal = Margin.spacing.sm)) {
                Text(
                    formatMoment(mention.effectiveStart, mention.hasTime, use24Hour),
                    style = Margin.type.label,
                    color = Margin.colors.textPrimary
                )
                Text(
                    stringResource(if (mention.status == MentionStatus.AUTO) R.string.mention_suggestion else R.string.mention_confirmed),
                    style = Margin.type.caption,
                    color = Margin.colors.textSecondary
                )
            }
            MarginIconButton(AppIcon.Today, stringResource(R.string.mention_open_calendar), onCalendar)
            MarginIconButton(AppIcon.Edit, stringResource(R.string.mention_edit), onEdit)
            if (mention.status ==
                MentionStatus.AUTO
            ) {
                MarginIconButton(AppIcon.Check, stringResource(R.string.mention_confirm), onConfirm, tint = Margin.colors.primary)
            }
            MarginIconButton(AppIcon.Close, stringResource(R.string.mention_dismiss), onDismiss)
        }
    }
}

@Composable
private fun SaveIndicator(status: SaveStatus) {
    val (text, color) = when (status) {
        SaveStatus.SAVED -> stringResource(R.string.editor_saved) to Margin.colors.textTertiary
        SaveStatus.SAVING -> stringResource(R.string.editor_saving) to Margin.colors.textTertiary
        SaveStatus.DIRTY -> stringResource(R.string.editor_unsaved) to Margin.colors.textSecondary
        SaveStatus.FAILED -> stringResource(R.string.editor_save_failed, "") to Margin.colors.error
    }
    Text(text, style = Margin.type.caption, color = color, modifier = Modifier.padding(end = Margin.spacing.sm))
}

@Composable
private fun BottomBar(state: EditorUiState, notes: List<NoteMeta>, vm: EditorViewModel) {
    val edit = EditState(state.value.text, state.value.selection.start, state.value.selection.end)
    val query = remember(edit) { MarkdownEdits.openWikilinkQuery(edit) }
    val linkAtCursor = remember(edit) { wikilinkAt(edit.text, edit.selectionStart) }
    Surface(color = Margin.colors.surface, modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
        Column {
            HorizontalDivider(color = Margin.colors.border)
            if (query != null) {
                val matches = remember(query, notes) {
                    notes.filter { it.title.contains(query, true) || it.name.contains(query, true) }.take(8)
                }
                if (matches.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Margin.spacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(Margin.spacing.sm)
                    ) {
                        matches.forEach { n ->
                            AssistChip(
                                onClick = { vm.edit { s -> MarkdownEdits.completeWikilink(s, n.name.removeSuffix(".md")) } },
                                label = { Text(n.title) },
                                leadingIcon = { MarginIcon(AppIcon.Note, null, size = 18.dp) },
                                colors = AssistChipDefaults.assistChipColors(labelColor = Margin.colors.textPrimary)
                            )
                        }
                    }
                }
            } else if (linkAtCursor != null) {
                Row(Modifier.padding(horizontal = Margin.spacing.sm)) {
                    AssistChip(
                        onClick = { vm.openLink(linkAtCursor) },
                        label = { Text(linkAtCursor) },
                        leadingIcon = { MarginIcon(AppIcon.OpenInNew, null, size = 18.dp) }
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MarginIconButton(AppIcon.Undo, stringResource(R.string.editor_undo), vm::undo, enabled = state.canUndo)
                MarginIconButton(AppIcon.Redo, stringResource(R.string.editor_redo), vm::redo, enabled = state.canRedo)
                MarginIconButton(AppIcon.Heading, stringResource(R.string.editor_heading), { vm.edit { MarkdownEdits.heading(it, 2) } })
                MarginIconButton(AppIcon.Bold, stringResource(R.string.editor_bold), { vm.edit { MarkdownEdits.wrap(it, "**") } })
                MarginIconButton(AppIcon.Italic, stringResource(R.string.editor_italic), { vm.edit { MarkdownEdits.wrap(it, "*") } })
                MarginIconButton(AppIcon.Strikethrough, stringResource(R.string.editor_strike), {
                    vm.edit { MarkdownEdits.wrap(it, "~~") }
                })
                MarginIconButton(AppIcon.Checkbox, stringResource(R.string.editor_task), { vm.edit(MarkdownEdits::toggleTask) })
                MarginIconButton(AppIcon.BulletList, stringResource(R.string.editor_bullets), {
                    vm.edit { MarkdownEdits.togglePrefix(it, "- ", Regex("""^[-*+]\s""")) }
                })
                MarginIconButton(AppIcon.NumberList, stringResource(R.string.editor_numbers), {
                    vm.edit { MarkdownEdits.togglePrefix(it, "1. ", Regex("""^\d+[.)]\s""")) }
                })
                MarginIconButton(AppIcon.Quote, stringResource(R.string.editor_quote), { vm.edit { MarkdownEdits.togglePrefix(it, "> ") } })
                MarginIconButton(AppIcon.Code, stringResource(R.string.editor_code), { vm.edit { MarkdownEdits.wrap(it, "`") } })
                MarginIconButton(AppIcon.Link, stringResource(R.string.editor_link), { vm.edit(MarkdownEdits::link) })
                MarginIconButton(AppIcon.Tag, stringResource(R.string.editor_wikilink), { vm.edit { MarkdownEdits.insert(it, "[[") } })
                Text(
                    stringResource(R.string.editor_words, state.words),
                    style = Margin.type.caption,
                    color = Margin.colors.textTertiary,
                    modifier = Modifier.padding(horizontal = Margin.spacing.md)
                )
            }
        }
    }
}

/** The target of the wikilink around [cursor], or null. */
internal fun wikilinkAt(text: String, cursor: Int): String? {
    Regex("""\[\[([^\[\]|#]+)(?:[#|][^\[\]]*)?]]""").findAll(text).forEach { m ->
        if (cursor in (m.range.first + 1)..m.range.last) return m.groupValues[1].trim()
    }
    return null
}

@Composable
private fun BacklinksSheet(links: List<NoteMeta>, onOpen: (String) -> Unit) {
    Column(Modifier.padding(bottom = Margin.spacing.xl)) {
        Text(
            stringResource(R.string.editor_backlinks),
            style = Margin.type.title,
            color = Margin.colors.textPrimary,
            modifier = Modifier.padding(Margin.spacing.lg)
        )
        if (links.isEmpty()) {
            Text(
                stringResource(R.string.editor_no_backlinks),
                style = Margin.type.body,
                color = Margin.colors.textSecondary,
                modifier = Modifier.padding(horizontal = Margin.spacing.lg)
            )
        }
        links.forEach { n ->
            MarginListItem(title = n.title, subtitle = n.path, leading = { MarginIcon(AppIcon.Note, null) }, onClick = { onOpen(n.path) })
        }
    }
}

/** Styles Markdown in the editor. It keeps the text the same, so the offset mapping is the identity. */
private class MarkdownTransformation(
    private val colors: MarkdownColors,
    private val highlights: List<Highlight>
) : VisualTransformation {
    private var lastText: String? = null
    private var lastResult: AnnotatedString? = null

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val styled = if (raw == lastText && lastResult != null) {
            lastResult!!
        } else {
            MarkdownStyler.style(raw, colors, highlights).also {
                lastText = raw
                lastResult = it
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }

    override fun equals(other: Any?) = other is MarkdownTransformation && other.colors == colors && other.highlights == highlights

    override fun hashCode() = colors.hashCode() * 31 + highlights.hashCode()
}
