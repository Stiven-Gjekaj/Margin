package io.github.stivengjekaj.margin.extraction.rules

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The words and patterns of one language. Each language is a JSON file in
 * `resources/margin/lang/`. To add a language, add a file and list it in [LanguagePacks.CODES].
 */
@Serializable
data class LanguageData(
    val code: String,
    val months: Map<String, List<String>>,
    val weekdays: Map<String, List<String>>,
    val relativeDays: Map<String, Int>,
    val eveningWords: List<String> = emptyList(),
    val units: Map<String, List<String>>,
    val numbers: Map<String, Int> = emptyMap(),
    val dayParts: Map<String, List<String>> = emptyMap(),
    val todayPhrases: List<String> = emptyList(),
    val ordinal: String = "",
    val templates: Map<String, List<String>> = emptyMap(),
    val prefixes: List<String> = emptyList(),
    val dateTimeGlue: List<String> = emptyList(),
    val rangeStart: List<String> = emptyList(),
    val rangeJoin: List<String> = emptyList(),
    val weekPrefixes: List<String> = emptyList(),
    val shorthand: Map<String, String> = emptyMap(),
    val planVerbs: List<String> = emptyList(),
    val incidentalWords: List<String> = emptyList(),
    val imperativeVerbs: List<String> = emptyList(),
)

object LanguagePacks {
    /** The languages that ship with the app. */
    val CODES = listOf("en", "sq")

    private val json = Json { ignoreUnknownKeys = true }

    fun load(code: String): LanguageData {
        val stream = LanguagePacks::class.java.getResourceAsStream("/margin/lang/$code.json")
            ?: error("No language file for $code")
        return json.decodeFromString(LanguageData.serializer(), stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    val all: List<LanguageData> by lazy { CODES.map(::load) }
}
