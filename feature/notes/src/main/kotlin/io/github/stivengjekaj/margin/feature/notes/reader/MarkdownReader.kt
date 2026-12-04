package io.github.stivengjekaj.margin.feature.notes.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text as MdText
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.IncludeSourceSpans
import org.commonmark.parser.Parser

/** One rendered block. [sourceOffset] is the start of the block in the note text. */
private sealed interface RBlock {
    data class Para(val text: AnnotatedString, val depth: Int, val quote: Int) : RBlock

    data class Head(val text: AnnotatedString, val level: Int) : RBlock

    data class Item(val marker: String, val text: AnnotatedString, val depth: Int, val quote: Int) : RBlock

    data class Task(val checked: Boolean, val text: AnnotatedString, val depth: Int, val sourceOffset: Int) : RBlock

    data class CodeBlock(val code: String) : RBlock

    data object Rule : RBlock
}

private val parser: Parser = Parser.builder()
    .extensions(listOf(TaskListItemsExtension.create(), StrikethroughExtension.create()))
    .includeSourceSpans(IncludeSourceSpans.BLOCKS)
    .build()

/** Shows the note as formatted text. Tasks can be checked, and links can be opened. */
@Composable
fun MarkdownReader(text: String, onLink: (String) -> Unit, onToggleTask: (Int) -> Unit, modifier: Modifier = Modifier) {
    val linkColor = Margin.colors.primary
    val accent = Margin.colors.accent
    val codeBg = Margin.colors.surfaceHigh
    val mono = Margin.type.monoFamily
    val blocks = remember(text, linkColor, accent, codeBg, mono) {
        val body = stripFrontMatter(text)
        val lineStarts = lineStarts(text)
        val offsetBase = text.length - body.length
        render(parser.parse(body), InlineStyle(linkColor, accent, codeBg, mono), lineStarts, offsetBase, text)
    }
    val uri = LocalUriHandler.current
    LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = PaddingValues(Margin.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Margin.spacing.sm)
    ) {
        items(blocks) { b ->
            when (b) {
                is RBlock.Head -> Text(
                    b.text,
                    style = when (b.level) {
                        1 -> Margin.type.heading1
                        2 -> Margin.type.heading2
                        else -> Margin.type.heading3
                    },
                    color = Margin.colors.textPrimary,
                    modifier = Modifier.padding(top = Margin.spacing.sm).semantics { heading() }
                )

                is RBlock.Para -> Quoted(b.quote) {
                    LinkText(b.text, Margin.type.editor, Modifier.padding(start = (b.depth * 16).dp), onLink, uri::openUri)
                }

                is RBlock.Item -> Quoted(b.quote) {
                    Row(Modifier.padding(start = (b.depth * 16).dp)) {
                        Text(b.marker, style = Margin.type.editor, color = Margin.colors.accent, modifier = Modifier.width(28.dp))
                        LinkText(b.text, Margin.type.editor, Modifier.weight(1f), onLink, uri::openUri)
                    }
                }

                is RBlock.Task -> Row(
                    Modifier
                        .padding(start = (b.depth * 16).dp)
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Checkbox) { onToggleTask(b.sourceOffset) }
                        .semantics { toggleableState = if (b.checked) ToggleableState.On else ToggleableState.Off },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MarginIcon(
                        if (b.checked) AppIcon.Checkbox else AppIcon.CheckboxEmpty,
                        null,
                        tint = if (b.checked) Margin.colors.primary else Margin.colors.textTertiary
                    )
                    LinkText(
                        b.text,
                        Margin.type.editor.copy(
                            color = if (b.checked) Margin.colors.textTertiary else Margin.colors.textPrimary,
                            textDecoration = if (b.checked) TextDecoration.LineThrough else null
                        ),
                        Modifier.padding(start = Margin.spacing.sm),
                        onLink,
                        uri::openUri
                    )
                }

                is RBlock.CodeBlock -> Box(
                    Modifier.fillMaxWidth().background(
                        Margin.colors.surfaceHigh,
                        Margin.shapes.small
                    ).horizontalScroll(rememberScrollState()).padding(Margin.spacing.md)
                ) { Text(b.code, style = Margin.type.mono, color = Margin.colors.textPrimary) }

                RBlock.Rule -> HorizontalDivider(color = Margin.colors.border, modifier = Modifier.padding(vertical = Margin.spacing.sm))
            }
        }
    }
}

@Composable
private fun Quoted(depth: Int, content: @Composable () -> Unit) {
    if (depth == 0) {
        content()
        return
    }
    Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(Margin.colors.border))
        Column(Modifier.padding(start = Margin.spacing.md)) { content() }
    }
}

@Composable
private fun LinkText(text: AnnotatedString, style: TextStyle, modifier: Modifier, onWiki: (String) -> Unit, onUrl: (String) -> Unit) {
    // Links carry a LinkAnnotation, so TalkBack and taps both work.
    val withHandlers = remember(text) {
        buildAnnotatedString {
            append(text)
            text.getStringAnnotations(WIKI, 0, text.length).forEach { a ->
                addLink(LinkAnnotation.Clickable(a.item, TextLinkStyles(SpanStyle())) { onWiki(a.item) }, a.start, a.end)
            }
            text.getStringAnnotations(URL, 0, text.length).forEach { a ->
                addLink(LinkAnnotation.Clickable(a.item, TextLinkStyles(SpanStyle())) { runCatching { onUrl(a.item) } }, a.start, a.end)
            }
        }
    }
    Text(
        withHandlers,
        style = style.copy(color = if (style.color.isSpecifiedColor()) style.color else Margin.colors.textPrimary),
        modifier = modifier
    )
}

private fun androidx.compose.ui.graphics.Color.isSpecifiedColor() = this != androidx.compose.ui.graphics.Color.Unspecified

private data class InlineStyle(
    val link: androidx.compose.ui.graphics.Color,
    val accent: androidx.compose.ui.graphics.Color,
    val codeBg: androidx.compose.ui.graphics.Color,
    val mono: androidx.compose.ui.text.font.FontFamily
)

private const val WIKI = "wiki"
private const val URL = "url"

private fun stripFrontMatter(text: String): String {
    val m = Regex("""\A---\r?\n.*?\r?\n---[ \t]*(\r?\n|\z)""", RegexOption.DOT_MATCHES_ALL).find(text) ?: return text
    return text.substring(m.range.last + 1)
}

private fun lineStarts(text: String): IntArray {
    val list = ArrayList<Int>()
    list += 0
    text.forEachIndexed { i, c -> if (c == '\n') list += i + 1 }
    return list.toIntArray()
}

private fun render(doc: Node, st: InlineStyle, lineStarts: IntArray, offsetBase: Int, full: String): List<RBlock> {
    val out = ArrayList<RBlock>()
    val baseLine = lineStarts.indexOfLast { it <= offsetBase }.coerceAtLeast(0)

    fun sourceOffset(n: Node): Int {
        val span = n.sourceSpans.firstOrNull() ?: return 0
        val line = baseLine + span.lineIndex
        return (lineStarts.getOrElse(line) { full.length } + span.columnIndex).coerceIn(0, full.length)
    }

    fun walk(node: Node, depth: Int, quote: Int) {
        var child = node.firstChild
        var ordinal = (node as? OrderedList)?.markerStartNumber ?: 1
        while (child != null) {
            when (child) {
                is Heading -> out += RBlock.Head(inline(child, st), child.level)

                is Paragraph -> out += RBlock.Para(inline(child, st), depth, quote)

                is BlockQuote -> walk(child, depth, quote + 1)

                is BulletList, is OrderedList -> walk(child, depth + if (node is ListItem) 1 else 0, quote)

                is ListItem -> {
                    // The task extension puts the marker before the first paragraph, or inside it.
                    val kids = generateSequence(child.firstChild) { it.next }.toList()
                    val para = kids.firstOrNull { it is Paragraph } as? Paragraph
                    val taskMarker = (
                        kids.firstOrNull {
                            it is TaskListItemMarker
                        } ?: para?.firstChild as? TaskListItemMarker
                        ) as? TaskListItemMarker
                    val textAnn = if (para != null) inline(para, st) else AnnotatedString("")
                    if (taskMarker != null) {
                        out += RBlock.Task(taskMarker.isChecked, textAnn, depth, sourceOffset(child))
                    } else {
                        val m = if (node is OrderedList) "${ordinal++}." else "•"
                        out += RBlock.Item(m, textAnn, depth, quote)
                    }
                    kids.filter { it !== para && it !is TaskListItemMarker }.forEach { rest ->
                        when (rest) {
                            is BulletList, is OrderedList -> walk(rest, depth + 1, quote)
                            is Paragraph -> out += RBlock.Para(inline(rest, st), depth + 1, quote)
                            else -> walk(rest, depth + 1, quote)
                        }
                    }
                }

                is FencedCodeBlock -> out += RBlock.CodeBlock(child.literal.trimEnd())

                is IndentedCodeBlock -> out += RBlock.CodeBlock(child.literal.trimEnd())

                is ThematicBreak -> out += RBlock.Rule

                else -> walk(child, depth, quote)
            }
            child = child.next
        }
    }
    walk(doc, 0, 0)
    return out
}

private val tagRegex = Regex("""(?<![\p{L}\p{N}_#&/])#[\p{L}_][\p{L}\p{N}_\-/]*""")

private val wikiRegex = Regex("""\[\[([^\[\]|#]+)(?:#[^\[\]|]*)?(?:\|([^\[\]]*))?]]""")

private fun inline(node: Node, st: InlineStyle): AnnotatedString = buildAnnotatedString {
    fun appendTags(s: String) {
        var last = 0
        tagRegex.findAll(s).forEach { m ->
            append(s.substring(last, m.range.first))
            withStyle(SpanStyle(color = st.accent)) { append(m.value) }
            last = m.range.last + 1
        }
        append(s.substring(last))
    }

    fun appendText(s: String) {
        var last = 0
        wikiRegex.findAll(s).forEach { m ->
            appendTags(s.substring(last, m.range.first))
            val target = m.groupValues[1].trim()
            val label = m.groupValues[2].ifBlank { target }
            pushStringAnnotation(WIKI, target)
            withStyle(SpanStyle(color = st.link, textDecoration = TextDecoration.Underline)) { append(label) }
            pop()
            last = m.range.last + 1
        }
        appendTags(s.substring(last))
    }

    fun walk(n: Node) {
        var c = n.firstChild
        while (c != null) {
            when (c) {
                is MdText -> appendText(c.literal)

                is SoftLineBreak -> append(' ')

                is HardLineBreak -> append('\n')

                is Code -> withStyle(SpanStyle(fontFamily = st.mono, background = st.codeBg)) { append(c.literal) }

                is Emphasis -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { walk(c) }

                is StrongEmphasis -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { walk(c) }

                is Strikethrough -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { walk(c) }

                is Link -> {
                    pushStringAnnotation(URL, c.destination)
                    withStyle(SpanStyle(color = st.link, textDecoration = TextDecoration.Underline)) { walk(c) }
                    pop()
                }

                is TaskListItemMarker -> Unit

                else -> walk(c)
            }
            c = c.next
        }
    }
    walk(node)
}
