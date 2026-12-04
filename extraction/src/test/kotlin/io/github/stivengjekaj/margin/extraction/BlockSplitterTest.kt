package io.github.stivengjekaj.margin.extraction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BlockSplitterTest {
    @Test
    fun splitsParagraphsListItemsHeadingsAndCode() {
        val text = """
            |---
            |title: x
            |---
            |# Heading
            |
            |First line
            |continues here.
            |
            |- item one
            |- [ ] task two
            |  more of task two
            |
            |```
            |code tomorrow
            |
            |still code
            |```
            |> quote
            |> more
            |After.
        """.trimMargin()
        val blocks = BlockSplitter.split(text)
        assertEquals(
            listOf(
                BlockKind.FRONT_MATTER,
                BlockKind.HEADING,
                BlockKind.PARAGRAPH,
                BlockKind.LIST_ITEM,
                BlockKind.TASK,
                BlockKind.CODE,
                BlockKind.QUOTE,
                BlockKind.PARAGRAPH,
            ),
            blocks.map { it.kind },
        )
        assertEquals("First line\ncontinues here.", blocks[2].text)
        assertEquals("- [ ] task two\n  more of task two", blocks[4].text)
        blocks.forEach { assertEquals(it.text, text.substring(it.start, it.end)) }
    }

    @Test
    fun emptyTextHasNoBlocks() {
        assertEquals(emptyList<TextBlock>(), BlockSplitter.split(""))
        assertEquals(emptyList<TextBlock>(), BlockSplitter.split("\n\n\n"))
    }

    @Test
    fun windowsLineEndsKeepOffsetsRight() {
        val text = "a\r\n\r\nb line\r\n"
        val blocks = BlockSplitter.split(text)
        assertEquals(listOf("a", "b line"), blocks.map { it.text })
        blocks.forEach { assertEquals(it.text, text.substring(it.start, it.end)) }
    }
}
