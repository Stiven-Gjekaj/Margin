package io.github.stivengjekaj.margin.extraction.rules

/** The regular expressions of one language, built once from its [LanguageData]. */
internal class CompiledLanguage(val data: LanguageData) {
    /**
     * One compiled template with its kind, for example "weekdayNext".
     * [literals] and [slots] let the parser skip a template when the text cannot match it.
     */
    class Template(val kind: String, val regex: Regex, val literals: List<String>, val slots: Set<String>)

    private fun alt(words: Collection<String>): String = words
        .filter { it.isNotBlank() }
        .sortedByDescending { it.length }
        .joinToString("|") { phrase -> phrase.trim().split(Regex("\\s+")).joinToString("\\s+") { Regex.escape(it) } }

    val monthWords: Map<String, Int> = data.months.flatMap { (k, v) -> v.map { it.lowercase() to k.toInt() } }.toMap()
    val weekdayWords: Map<String, Int> = data.weekdays.flatMap { (k, v) -> v.map { it.lowercase() to k.toInt() } }.toMap()
    val unitWords: Map<String, String> = data.units.flatMap { (k, v) -> v.map { it.lowercase() to k } }.toMap()
    val numberWords: Map<String, Int> = data.numbers.mapKeys { it.key.lowercase() }
    val dayPartWords: Map<String, String> = data.dayParts.flatMap { (k, v) -> v.map { it.lowercase() to k } }.toMap()

    private val ord = data.ordinal.ifEmpty { "(?!)" }
    private val slots: Map<String, String> = mapOf(
        "weekday" to "(?<wd>${alt(weekdayWords.keys)})",
        "weekdayFull" to "(?<wd>${alt(weekdayWords.keys.filter { it.replace(".", "").length > 4 })})",
        "month" to "(?<mo>${alt(monthWords.keys)})",
        "monthFull" to "(?<mo>${alt(monthWords.keys.filter { it.length > 3 && !it.endsWith(".") })})",
        "day" to "(?<d>3[01]|[12]\\d|0?[1-9])(?:$ord)?",
        "dayOrd" to "(?<d>3[01]|[12]\\d|0?[1-9])$ord",
        "dayNum" to "(?<d>3[01]|[12]\\d|0?[1-9])(?:$ord)?(?![\\d:./])",
        "year" to "(?<y>(?:19|20)\\d{2})",
        "num" to "(?<n>\\d{1,3}|${alt(numberWords.keys)})",
        "unit" to "(?<u>${alt(unitWords.keys)})",
        "hour" to "(?<h>[01]?\\d|2[0-3])(?::(?<mi>[0-5]\\d))?(?:\\s*(?<ap>[aApP]\\.?[mM]\\.?))?(?![\\d:./])",
        "hourStrict" to "(?<h>[01]?\\d|2[0-3])(?::(?<mi>[0-5]\\d))(?![\\d:./])"
    )

    private fun compile(template: String): Regex {
        val sb = StringBuilder()
        var i = 0
        while (i < template.length) {
            val c = template[i]
            when {
                c == '{' -> {
                    val close = template.indexOf('}', i)
                    val name = template.substring(i + 1, close)
                    sb.append(slots[name] ?: error("Unknown slot {$name} in ${data.code}"))
                    i = close + 1
                }

                c.isWhitespace() -> {
                    while (i < template.length && template[i].isWhitespace()) i++
                    sb.append("\\s+")
                }

                else -> {
                    val next = template.indexOfAny(charArrayOf('{', ' ', '\t'), i).let { if (it < 0) template.length else it }
                    sb.append(Regex.escape(template.substring(i, next)))
                    i = next
                }
            }
        }
        return Regex("(?<![\\p{L}\\p{N}])(?:$sb)(?![\\p{L}\\p{N}])", setOf(RegexOption.IGNORE_CASE))
    }

    val templates: List<Template> = data.templates.flatMap { (kind, list) ->
        list.map { t ->
            val slotNames = Regex("\\{([a-zA-Z]+)\\}").findAll(t).map { it.groupValues[1] }.toSet()
            val literals = t.replace(Regex("\\{[a-zA-Z]+\\}"), " ").lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            Template(kind, compile(t), literals, slotNames)
        }
    }

    /** One quick scan per word family. The parser runs a template only when its families are in the text. */
    val monthAny = wordsRegex(monthWords.keys)
    val weekdayAny = wordsRegex(weekdayWords.keys)
    val unitAny = wordsRegex(unitWords.keys)
    val numberAny = wordsRegex(numberWords.keys)

    private fun wordsRegex(words: Collection<String>): Regex? =
        if (words.isEmpty()) null else Regex("(?<![\\p{L}\\p{N}])(?:${alt(words)})(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)

    val relativeDayRegex = wordsRegex(data.relativeDays.keys)
    val relativeDayValues = data.relativeDays.mapKeys { normalize(it.key) }
    val eveningWords = data.eveningWords.map(::normalize).toSet()
    val dayPartRegex = wordsRegex(dayPartWords.keys + data.todayPhrases)
    val todayPhrases = data.todayPhrases.map(::normalize).toSet()

    /** The day part of a phrase such as "this morning": the longest day part word at its end. */
    fun dayPartOf(phrase: String): String? = dayPartWords[phrase]
        ?: dayPartWords.entries.filter { phrase.endsWith(it.key) }.maxByOrNull { it.key.length }?.value
    val shorthandRegex = wordsRegex(data.shorthand.keys)
    val shorthandValues = data.shorthand.mapKeys { normalize(it.key) }

    val prefixes = data.prefixes.map(::normalize).sortedByDescending { it.length }
    val glue = data.dateTimeGlue.map(::normalize).toSet()
    val rangeStart = data.rangeStart.map(::normalize).sortedByDescending { it.length }
    val rangeJoin = data.rangeJoin.map(::normalize).toSet()
    val weekPrefixes = data.weekPrefixes.map(::normalize).sortedByDescending { it.length }

    /** A fast check: does the text hold any word of this language that can start a date? */
    val triggerRegex: Regex = Regex(
        "(?<![\\p{L}\\p{N}])(?:" + alt(
            monthWords.keys + weekdayWords.keys + data.relativeDays.keys + unitWords.keys + dayPartWords.keys + data.shorthand.keys +
                data.templates.values.flatten().flatMap { t -> t.split(Regex("\\{[^}]*\\}|\\s+")).filter { it.length >= 3 } }
        ) + ")(?![\\p{L}\\p{N}])",
        RegexOption.IGNORE_CASE
    )

    fun number(s: String): Int? = s.toIntOrNull() ?: numberWords[normalize(s)]

    companion object {
        fun normalize(s: String) = s.trim().lowercase().replace(Regex("\\s+"), " ")
    }
}
