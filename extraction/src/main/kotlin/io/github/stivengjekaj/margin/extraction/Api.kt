package io.github.stivengjekaj.margin.extraction

import io.github.stivengjekaj.margin.core.model.Granularity
import io.github.stivengjekaj.margin.core.model.Source
import java.time.ZonedDateTime
import java.util.Locale

/** Finds dates in text. */
interface DateExtractor {
    suspend fun extract(text: String, context: ExtractionContext): List<Candidate>
}

/** Settings of the parser that the user can change. */
data class ExtractionOptions(
    /** True for 12/03 = 12 March. False for 12/03 = December 3. Null takes it from the locale. */
    val dayFirst: Boolean? = null,
    val morningHour: Int = 9,
    val noonHour: Int = 12,
    val afternoonHour: Int = 15,
    val eveningHour: Int = 19,
    val nightHour: Int = 21,
    /** The hour that "end of day" means. */
    val endOfDayHour: Int = 17,
)

data class ExtractionContext(
    /** Relative dates resolve against this time: the time when the block was written. */
    val referenceTime: ZonedDateTime,
    val locale: Locale,
    /** A BCP 47 tag such as "en" or "sq". Null means that the language is not known. */
    val languageTag: String?,
    val options: ExtractionOptions = ExtractionOptions(),
)

/** A date that an extractor found. */
data class Candidate(
    /** Character offsets in the source text. The range is inclusive. */
    val span: IntRange,
    val start: ZonedDateTime,
    val end: ZonedDateTime?,
    val granularity: Granularity,
    val confidence: Float,
    val source: Source,
    /** The matched text. */
    val text: String = "",
)

/** Finds the language of a text. The ML Kit module gives an implementation. */
fun interface LanguageIdentifier {
    /** Returns a BCP 47 tag, or null when it is not sure. */
    suspend fun identify(text: String): String?
}

/** Locales whose numeric dates put the month first. All other locales put the day first. */
internal val monthFirstCountries = setOf("US", "PH", "FM", "MH", "PW", "CA", "BZ")

fun ExtractionContext.dayFirst(): Boolean = options.dayFirst ?: (locale.country.uppercase() !in monthFirstCountries)
