package io.github.stivengjekaj.margin.core.data.markdown

/** Facts about one note that the index keeps. */
data class ParsedNote(
    val title: String,
    val tags: List<String>,
    val links: List<String>,
    /** The text without front matter, for search. */
    val body: String
)

/** Reads the title, tags and wikilinks of a note. It is pure Kotlin. */
object NoteParser {
    private val frontMatter = Regex("""\A---\r?\n(.*?)\r?\n---[ \t]*(\r?\n|\z)""", RegexOption.DOT_MATCHES_ALL)
    private val h1 = Regex("""^#\s+(.+?)\s*#*\s*$""", RegexOption.MULTILINE)

    // A tag starts with a letter or "_" and can hold letters, digits, "_", "-" and "/".
    // The character before it must not be a word character, "#" or "&", so "C#" and "&#39;" are not tags.
    private val tag = Regex("""(?<![\p{L}\p{N}_#&/])#([\p{L}_][\p{L}\p{N}_\-/]*)""")
    private val wikilink = Regex("""\[\[([^\[\]|#^]+)(?:#[^\[\]|]*)?(?:\|[^\[\]]*)?]]""")
    private val fencedCode = Regex("""^\s{0,3}(```|~~~).*?^\s{0,3}\1""", setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL))
    private val inlineCode = Regex("""`[^`\n]*`""")
    private val urlRegex = Regex("""https?://\S+""")

    data class Split(val frontMatter: String?, val bodyStart: Int)

    fun splitFrontMatter(text: String): Split {
        val m = frontMatter.find(text) ?: return Split(null, 0)
        return Split(m.groupValues[1], m.range.last + 1)
    }

    fun parse(text: String, fileName: String): ParsedNote {
        val split = splitFrontMatter(text)
        val body = text.substring(split.bodyStart)
        val fm = split.frontMatter?.let(::parseFrontMatter) ?: emptyMap()
        val title = fm["title"]?.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: h1.find(stripCode(body))?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
            ?: fileName.substringBeforeLast('.')
        val plain = urlRegex.replace(stripCode(body), " ")
        val tags = LinkedHashSet<String>()
        fm["tags"]?.forEach { t -> t.removePrefix("#").trim().takeIf { it.isNotEmpty() }?.let { tags += it.lowercase() } }
        plain.lineSequence().forEach { line ->
            // A heading marker is not a tag.
            tag.findAll(line).forEach { m -> if (!m.groupValues[1].all { it.isDigit() }) tags += m.groupValues[1].lowercase() }
        }
        val links = wikilink.findAll(stripCode(body)).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.distinct().toList()
        return ParsedNote(title, tags.toList(), links, body)
    }

    private fun stripCode(text: String): String = inlineCode.replace(
        fencedCode.replace(text) { m ->
            " ".repeat(m.value.length)
        }
    ) { m -> " ".repeat(m.value.length) }

    /** A small YAML reader for flat keys, inline lists, and dash lists. It is enough for title and tags. */
    fun parseFrontMatter(yaml: String): Map<String, List<String>> {
        val out = LinkedHashMap<String, MutableList<String>>()
        var currentKey: String? = null
        for (raw in yaml.lines()) {
            val line = raw.trimEnd()
            if (line.isBlank() || line.trimStart().startsWith("#")) continue
            val dash = Regex("""^\s+-\s+(.*)$""").find(line) ?: Regex("""^-\s+(.*)$""").find(line)
            if (dash != null && currentKey != null) {
                out.getOrPut(currentKey) { mutableListOf() } += unquote(dash.groupValues[1])
                continue
            }
            val kv = Regex("""^([A-Za-z0-9_\-]+)\s*:\s*(.*)$""").find(line) ?: continue
            currentKey = kv.groupValues[1].lowercase()
            val value = kv.groupValues[2].trim()
            val list = out.getOrPut(currentKey) { mutableListOf() }
            when {
                value.isEmpty() -> Unit

                value.startsWith("[") && value.endsWith("]") ->
                    value.substring(1, value.length - 1).split(',').map { unquote(it.trim()) }.filter { it.isNotEmpty() }.forEach {
                        list +=
                            it
                    }

                currentKey == "tags" && ',' in value -> value.split(',').map { unquote(it.trim()) }.filter { it.isNotEmpty() }.forEach {
                    list +=
                        it
                }

                currentKey == "tags" && ' ' in value -> value.split(' ').map { unquote(it.trim()) }.filter { it.isNotEmpty() }.forEach {
                    list +=
                        it
                }

                else -> list += unquote(value)
            }
        }
        return out
    }

    private fun unquote(s: String): String {
        val t = s.trim()
        return if (t.length >= 2 &&
            ((t.first() == '"' && t.last() == '"') || (t.first() == '\'' && t.last() == '\''))
        ) {
            t.substring(1, t.length - 1)
        } else {
            t
        }
    }

    /** A stable hash of the text, for change checks. */
    fun hash(text: String): String {
        val md = java.security.MessageDigest.getInstance("SHA-1")
        return md.digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }.take(20)
    }
}
