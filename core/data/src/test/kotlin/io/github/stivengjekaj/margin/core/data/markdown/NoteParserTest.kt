package io.github.stivengjekaj.margin.core.data.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteParserTest {
    @Test
    fun titleComesFromFrontMatterThenHeadingThenFileName() {
        assertEquals("FM", NoteParser.parse("---\ntitle: FM\n---\n# H\n", "f.md").title)
        assertEquals("H", NoteParser.parse("text\n# H\n", "f.md").title)
        assertEquals("f", NoteParser.parse("no heading", "f.md").title)
        assertEquals("Quoted", NoteParser.parse("---\ntitle: \"Quoted\"\n---\n", "f.md").title)
    }

    @Test
    fun tagsSkipCodeHeadingsUrlsAndNumbers() {
        val text = """
            |---
            |tags: [Work, "home"]
            |---
            |# Heading
            |Plan #project/alpha and #ëndërr.
            |Not C# or &#39; or #123 or `#code`.
            |https://x.com/#anchor
            |```
            |#incode
            |```
        """.trimMargin()
        assertEquals(listOf("work", "home", "project/alpha", "ëndërr"), NoteParser.parse(text, "a.md").tags)
    }

    @Test
    fun tagsFromDashList() {
        val fm = NoteParser.parseFrontMatter("tags:\n  - one\n  - two\nother: x")
        assertEquals(listOf("one", "two"), fm["tags"])
        assertEquals(listOf("x"), fm["other"])
    }

    @Test
    fun wikilinksWithAliasAndHeading() {
        val p = NoteParser.parse("See [[Alpha]], [[Beta|b]], [[Gamma#Part]] and [[Alpha]]. `[[no]]`", "a.md")
        assertEquals(listOf("Alpha", "Beta", "Gamma"), p.links)
    }

    @Test
    fun frontMatterSplitKeepsOffsets() {
        val text = "---\na: 1\n---\nbody"
        val s = NoteParser.splitFrontMatter(text)
        assertEquals("a: 1", s.frontMatter)
        assertEquals("body", text.substring(s.bodyStart))
        assertNull(NoteParser.splitFrontMatter("no fm").frontMatter)
    }
}
