package io.github.stivengjekaj.margin.extraction

/** The kind of a Markdown block. */
enum class BlockKind { PARAGRAPH, HEADING, LIST_ITEM, TASK, QUOTE, CODE, FRONT_MATTER, TABLE }

/**
 * One block of a note: a paragraph, a list item, a heading, or a code block.
 * [start] and [end] are offsets in the full note text. [end] is exclusive.
 */
data class TextBlock(
    val start: Int,
    val end: Int,
    val text: String,
    val kind: BlockKind
)

/** Splits Markdown into blocks. It is a small line scanner. It does not build a full syntax tree. */
object BlockSplitter {
    private val listItem = Regex("""^\s{0,8}([-*+]|\d{1,3}[.)])\s+""")
    private val task = Regex("""^\s{0,8}([-*+]|\d{1,3}[.)])\s+\[[ xX]]\s""")
    private val heading = Regex("""^#{1,6}\s""")
    private val fence = Regex("""^\s{0,3}(```|~~~)""")

    fun split(text: String): List<TextBlock> {
        val out = ArrayList<TextBlock>()
        var pos = 0
        val n = text.length
        // Front matter at the very start.
        if (text.startsWith("---\n") || text.startsWith("---\r\n")) {
            val close = Regex("""\r?\n---\s*(\r?\n|$)""").find(text, 3)
            if (close != null) {
                val end = close.range.last + 1
                out += TextBlock(0, end, text.substring(0, end), BlockKind.FRONT_MATTER)
                pos = end
            }
        }
        var blockStart = -1
        var blockKind = BlockKind.PARAGRAPH
        var inFence = false
        var fenceMarker = ""

        fun close(endExclusive: Int) {
            if (blockStart >= 0) {
                var e = endExclusive
                while (e > blockStart && (text[e - 1] == '\n' || text[e - 1] == '\r')) e--
                if (e > blockStart) out += TextBlock(blockStart, e, text.substring(blockStart, e), blockKind)
            }
            blockStart = -1
        }

        while (pos < n) {
            val lineEnd = text.indexOf('\n', pos).let { if (it < 0) n else it + 1 }
            val line = text.substring(pos, lineEnd).trimEnd('\n', '\r')
            if (inFence) {
                if (line.trimStart().startsWith(fenceMarker)) {
                    inFence = false
                    close(lineEnd)
                }
                pos = lineEnd
                continue
            }
            val fm = fence.find(line)
            when {
                fm != null -> {
                    close(pos)
                    inFence = true
                    fenceMarker = fm.groupValues[1]
                    blockStart = pos
                    blockKind = BlockKind.CODE
                }

                line.isBlank() -> close(pos)

                heading.containsMatchIn(line) -> {
                    close(pos)
                    blockStart = pos
                    blockKind = BlockKind.HEADING
                    close(lineEnd)
                }

                task.containsMatchIn(line) || listItem.containsMatchIn(line) -> {
                    close(pos)
                    blockStart = pos
                    blockKind = if (task.containsMatchIn(line)) BlockKind.TASK else BlockKind.LIST_ITEM
                }

                line.trimStart().startsWith(">") -> {
                    if (blockStart < 0 || blockKind != BlockKind.QUOTE) {
                        close(pos)
                        blockStart = pos
                        blockKind = BlockKind.QUOTE
                    }
                }

                line.trimStart().startsWith("|") -> {
                    if (blockStart < 0 || blockKind != BlockKind.TABLE) {
                        close(pos)
                        blockStart = pos
                        blockKind = BlockKind.TABLE
                    }
                }

                else -> {
                    // A line that continues a paragraph or a list item.
                    if (blockStart < 0) {
                        blockStart = pos
                        blockKind = BlockKind.PARAGRAPH
                    } else if (blockKind == BlockKind.QUOTE || blockKind == BlockKind.TABLE) {
                        close(pos)
                        blockStart = pos
                        blockKind = BlockKind.PARAGRAPH
                    }
                }
            }
            pos = lineEnd
        }
        close(n)
        return out
    }
}
