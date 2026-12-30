package io.github.stivengjekaj.margin.extraction.rules

import io.github.stivengjekaj.margin.core.model.Granularity
import io.github.stivengjekaj.margin.core.model.Source
import io.github.stivengjekaj.margin.extraction.Candidate
import io.github.stivengjekaj.margin.extraction.DateExtractor
import io.github.stivengjekaj.margin.extraction.ExtractionContext
import io.github.stivengjekaj.margin.extraction.ExtractionOptions
import io.github.stivengjekaj.margin.extraction.dayFirst
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** A piece of a date expression, before pieces join into candidates. */
internal sealed interface Atom {
    val start: Int
    val end: Int
    val strength: Float
}

/** A date. [lastDate] is set for a weekend, a week or a month. [time] is set by words such as "tonight". */
internal data class DateAtom(
    override val start: Int,
    override val end: Int,
    val date: LocalDate,
    val granularity: Granularity,
    val lastDate: LocalDate? = null,
    val time: LocalTime? = null,
    override val strength: Float
) : Atom

/** A time of day. [explicitMeridiem] is true for "3pm" or "15:00". [vague] is true for "morning". */
internal data class TimeAtom(
    override val start: Int,
    override val end: Int,
    val time: LocalTime,
    val explicitMeridiem: Boolean,
    val vague: Boolean,
    override val strength: Float,
    val dayPart: String? = null
) : Atom

internal data class TimeRangeAtom(
    override val start: Int,
    override val end: Int,
    val from: LocalTime,
    val to: LocalTime,
    override val strength: Float
) : Atom

/**
 * The deterministic rule parser. It always runs, also without Google Play services.
 * The words of each language come from data files. The code holds only the grammar of dates.
 */
class RuleDateExtractor(languages: List<LanguageData> = LanguagePacks.all) : DateExtractor {
    private val langs = languages.map(::CompiledLanguage)

    override suspend fun extract(text: String, context: ExtractionContext): List<Candidate> = extractSync(text, context)

    /** The same as [extract], without a coroutine. The parser is pure CPU work. */
    fun extractSync(text: String, context: ExtractionContext): List<Candidate> {
        if (text.isBlank()) return emptyList()
        // All languages run, also when the language of the block is known. People mix languages in one note,
        // and a wrong guess of the language must not hide a date. Overlaps keep the longer match.
        val chosen = langs
        val ref = context.referenceTime
        val results = ArrayList<Candidate>()
        // Each language finds its own candidates. Overlaps between languages keep the stronger one.
        for (lang in chosen) {
            val hasDigit = text.any { it.isDigit() }
            if (!hasDigit && !lang.triggerRegex.containsMatchIn(text)) continue
            results += Parse(text, lang, ref, context.options, context.dayFirst()).run()
        }
        return dedupe(results)
    }

    private fun dedupe(list: List<Candidate>): List<Candidate> {
        val sorted = list.sortedWith(compareByDescending<Candidate> { it.span.last - it.span.first }.thenByDescending { it.confidence })
        val kept = ArrayList<Candidate>()
        for (c in sorted) if (kept.none { it.span.first <= c.span.last && c.span.first <= it.span.last }) kept += c
        return kept.sortedBy { it.span.first }
    }
}

/** One parse of one text in one language. */
private class Parse(
    val text: String,
    val lang: CompiledLanguage,
    val ref: ZonedDateTime,
    val opt: ExtractionOptions,
    val dayFirst: Boolean
) {
    private val today: LocalDate = ref.toLocalDate()
    private val lower = text.lowercase()
    private val atoms = ArrayList<Atom>()

    fun run(): List<Candidate> {
        numericDates()
        templates()
        relativeDays()
        shorthand()
        dayParts()
        times()
        return combine(resolveOverlaps(atoms))
    }

    // ---- Atoms ----

    private fun add(a: Atom) {
        atoms += a
    }

    private fun numericDates() {
        // 2027-03-12
        Regex("(?<![\\d./-])((?:19|20)\\d{2})-(\\d{1,2})-(\\d{1,2})(?![\\d./-])").findAll(text).forEach { m ->
            val (y, mo, d) = m.destructured
            safeDate(y.toInt(), mo.toInt(), d.toInt())?.let { add(DateAtom(m.range.first, m.range.last + 1, it, Granularity.DAY, strength = 0.95f)) }
        }
        // 12.03.2027, 12/03/27, 12/03, 12.03
        Regex("(?<![\\d./:-])(\\d{1,2})([./])(\\d{1,2})(?:\\2((?:19|20)?\\d{2}))?(?![\\d:]|[./][\\p{L}\\d])").findAll(text).forEach { m ->
            val a = m.groupValues[1]
            val sep = m.groupValues[2]
            val b = m.groupValues[3]
            val yRaw = m.groupValues[4]
            val hasYear = yRaw.isNotEmpty()
            val contextual = hasPrefixBefore(m.range.first)
            // A bare "1/2" is a fraction, and "3.5" is a number. Accept them only with a year or a date word in front.
            if (!hasYear && !contextual && (a.length < 2 || b.length < 2)) return@forEach
            val x = a.toInt()
            val z = b.toInt()
            val dotted = sep == "."
            val (day, month) = when {
                dotted -> x to z
                x > 12 && z <= 12 -> x to z
                z > 12 && x <= 12 -> z to x
                dayFirst -> x to z
                else -> z to x
            }
            val year = when {
                yRaw.length == 4 -> yRaw.toInt()
                yRaw.length == 2 -> 2000 + yRaw.toInt()
                else -> null
            }
            val date = if (year != null) safeDate(year, month, day) else inferYear(month, day)
            if (date != null) {
                val s = when {
                    hasYear -> 0.92f
                    contextual -> 0.85f
                    else -> 0.7f
                }
                add(DateAtom(m.range.first, m.range.last + 1, date, Granularity.DAY, strength = s))
            }
        }
    }

    private fun templates() {
        val hasDigit = text.any { it.isDigit() }
        val hasMonth = lang.monthAny?.containsMatchIn(lower) ?: false
        val hasWeekday = lang.weekdayAny?.containsMatchIn(lower) ?: false
        val hasUnit = lang.unitAny?.containsMatchIn(lower) ?: false
        val hasNumberWord = lang.numberAny?.containsMatchIn(lower) ?: false
        for (t in lang.templates) {
            if (t.literals.any { it !in lower }) continue
            val possible = t.slots.all { slot ->
                when (slot) {
                    "month", "monthFull" -> hasMonth
                    "weekday", "weekdayFull" -> hasWeekday
                    "unit" -> hasUnit
                    "num" -> hasDigit || hasNumberWord
                    else -> hasDigit
                }
            }
            if (possible) t.regex.findAll(text).forEach { m -> fromTemplate(t.kind, m) }
        }
    }

    private fun group(m: MatchResult, name: String): String? = runCatching { m.groups[name]?.value }.getOrNull()

    private fun fromTemplate(kind: String, m: MatchResult) {
        val s = m.range.first
        val e = m.range.last + 1
        val wd = group(m, "wd")?.let { lang.weekdayWords[CompiledLanguage.normalize(it)] }
        val unit = group(m, "u")?.let { lang.unitWords[CompiledLanguage.normalize(it)] }
        when (kind) {
            "weekdayNext" -> wd?.let { add(DateAtom(s, e, nextWeek(it), Granularity.DAY, strength = 0.88f)) }

            "weekdayThis", "weekdayBare" -> wd?.let {
                add(
                    DateAtom(
                        s,
                        e,
                        upcoming(it),
                        Granularity.DAY,
                        strength = if (kind ==
                            "weekdayThis"
                        ) {
                            0.86f
                        } else {
                            0.78f
                        }
                    )
                )
            }

            "weekdayLast" -> wd?.let { add(DateAtom(s, e, previous(it), Granularity.DAY, strength = 0.86f)) }

            "unitNext", "unitThis", "unitLast" -> unit?.let {
                val shift = when (kind) {
                    "unitNext" -> 1L
                    "unitLast" -> -1L
                    else -> 0L
                }
                unitAtom(s, e, it, shift)?.let(::add)
            }

            "inN", "nFromNow", "nAgo" -> {
                val n = group(m, "n")?.let(lang::number) ?: return
                val u = unit ?: return
                val signed = if (kind == "nAgo") -n.toLong() else n.toLong()
                val date = when (u) {
                    "day" -> today.plusDays(signed)
                    "week" -> today.plusWeeks(signed)
                    "month" -> today.plusMonths(signed)
                    else -> today.plusYears(signed)
                }
                add(DateAtom(s, e, date, Granularity.DAY, strength = 0.88f))
            }

            "endOf" -> unit?.let { endOf(it)?.let { (d, t) -> add(DateAtom(s, e, d, Granularity.DAY, time = t, strength = 0.85f)) } }

            "weekendThis", "weekendNext", "weekendLast" -> {
                val sat = when (kind) {
                    "weekendNext" -> mondayOf(today).plusWeeks(1).plusDays(5)
                    "weekendLast" -> mondayOf(today).minusWeeks(1).plusDays(5)
                    else -> if (today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY) today else mondayOf(today).plusDays(5)
                }
                val sun = mondayOf(sat).plusDays(6)
                add(DateAtom(s, e, sat, Granularity.RANGE, lastDate = sun, strength = if (kind == "weekendThis") 0.8f else 0.86f))
            }

            "dayMonth", "monthDay" -> {
                val d = group(m, "d")?.toIntOrNull() ?: return
                val mo = group(m, "mo")?.let { lang.monthWords[CompiledLanguage.normalize(it)] } ?: return
                val y = group(m, "y")?.toIntOrNull()
                val date = if (y != null) safeDate(y, mo, d) else inferYear(mo, d)
                date?.let { add(DateAtom(s, e, it, Granularity.DAY, strength = if (y != null) 0.95f else 0.9f)) }
            }

            "weekOf" -> {
                val d = group(m, "d")?.toIntOrNull() ?: return
                val mo = group(m, "mo")?.let { lang.monthWords[CompiledLanguage.normalize(it)] }
                val date = if (mo != null) inferYear(mo, d) else dayOfMonth(d)
                date?.let { add(DateAtom(s, e, it, Granularity.WEEK, lastDate = it.plusDays(6), strength = 0.85f)) }
            }

            "dayOfMonth" -> {
                // "the 21st century" and "the 4th of the list" are not dates: the next word must end the date.
                if (!dateMayEndAt(e)) return
                val d = group(m, "d")?.toIntOrNull() ?: return
                var ym = YearMonth.from(today)
                if (d < today.dayOfMonth) ym = ym.plusMonths(1)
                // Skip months that are too short, for example the 31st in a month of 30 days.
                var tries = 0
                while (d > ym.lengthOfMonth() && tries++ < 3) ym = ym.plusMonths(1)
                if (d <= ym.lengthOfMonth()) add(DateAtom(s, e, ym.atDay(d), Granularity.DAY, strength = 0.75f))
            }

            "monthOnly" -> {
                val mo = group(m, "mo")?.let { lang.monthWords[CompiledLanguage.normalize(it)] } ?: return
                val y = group(m, "y")?.toIntOrNull() ?: if (mo >= today.monthValue) today.year else today.year + 1
                val ym = YearMonth.of(y, mo)
                add(DateAtom(s, e, ym.atDay(1), Granularity.MONTH, lastDate = ym.atEndOfMonth(), strength = 0.65f))
            }

            "timeAt" -> {
                val h = group(m, "h")?.toIntOrNull() ?: return
                val mi = group(m, "mi")?.toIntOrNull() ?: 0
                val ap = group(m, "ap")
                // "at 3:30" with no am or pm is a 24-hour time.
                val time = if (ap == null && group(m, "mi") != null) LocalTime.of(h, mi) else applyMeridiem(h, mi, ap, null) ?: return
                add(TimeAtom(s, e, time, explicitMeridiem = ap != null || h == 0 || h > 12 || group(m, "mi") != null, vague = false, strength = 0.8f))
            }
        }
    }

    private fun relativeDays() {
        lang.relativeDayRegex?.findAll(text)?.forEach { m ->
            val key = CompiledLanguage.normalize(m.value)
            val offset = lang.relativeDayValues[key] ?: return@forEach
            val time = if (key in lang.eveningWords) LocalTime.of(opt.eveningHour, 0) else null
            add(DateAtom(m.range.first, m.range.last + 1, today.plusDays(offset.toLong()), Granularity.DAY, time = time, strength = 0.9f))
        }
    }

    private fun shorthand() {
        lang.shorthandRegex?.findAll(text)?.forEach { m ->
            val v = lang.shorthandValues[CompiledLanguage.normalize(m.value)] ?: return@forEach
            val (date, time, g) = when (v) {
                "EOD" -> Triple(today, LocalTime.of(opt.endOfDayHour, 0), Granularity.TIME)

                "EOW" -> {
                    val fri = mondayOf(today).plusDays(4)
                    Triple(if (fri.isBefore(today)) fri.plusWeeks(1) else fri, LocalTime.of(opt.endOfDayHour, 0), Granularity.TIME)
                }

                "EOM" -> Triple(YearMonth.from(today).atEndOfMonth(), null, Granularity.DAY)

                else -> return@forEach
            }
            add(DateAtom(m.range.first, m.range.last + 1, date, g, time = time, strength = 0.85f))
        }
    }

    private fun dayParts() {
        lang.dayPartRegex?.findAll(text)?.forEach { m ->
            val key = CompiledLanguage.normalize(m.value)
            val part = lang.dayPartOf(key) ?: return@forEach
            val time = dayPartTime(part)
            if (key in lang.todayPhrases) {
                add(DateAtom(m.range.first, m.range.last + 1, today, Granularity.DAY, time = time, strength = 0.8f))
            } else {
                val exact = part == "noon" || part == "midnight"
                add(
                    TimeAtom(
                        m.range.first,
                        m.range.last + 1,
                        time,
                        explicitMeridiem = exact,
                        vague = !exact,
                        strength = if (exact) 0.8f else 0.5f,
                        dayPart = part
                    )
                )
            }
        }
    }

    /** The day [d] of this month, or of the next month when it has passed. */
    private fun dayOfMonth(d: Int): LocalDate? {
        var ym = YearMonth.from(today)
        if (d < today.dayOfMonth) ym = ym.plusMonths(1)
        var tries = 0
        while (d > ym.lengthOfMonth() && tries++ < 3) ym = ym.plusMonths(1)
        return if (d <= ym.lengthOfMonth()) ym.atDay(d) else null
    }

    /** True when the text after [index] ends or goes on with a date or time word. */
    private fun dateMayEndAt(index: Int): Boolean {
        val rest = lower.substring(index)
        val word = Regex("^\\s*([\\p{L}]+(?:\\s+[\\p{L}]+)?)").find(rest)?.groupValues?.get(1) ?: return true
        val first = word.substringBefore(' ')
        if (rest.isNotEmpty() && !rest[0].isWhitespace()) return !rest[0].isLetterOrDigit()
        val follow = lang.glue + lang.rangeJoin + lang.prefixes + listOf("and", "dhe", "or", "ose")
        return first in follow || word in follow || lang.dayPartWords.keys.any { word.startsWith(it) || first == it } ||
            lang.monthWords.containsKey(first) || lang.weekdayWords.containsKey(first)
    }

    private fun dayPartTime(part: String): LocalTime = when (part) {
        "morning" -> LocalTime.of(opt.morningHour, 0)
        "noon" -> LocalTime.of(opt.noonHour, 0)
        "afternoon" -> LocalTime.of(opt.afternoonHour, 0)
        "evening" -> LocalTime.of(opt.eveningHour, 0)
        "night" -> LocalTime.of(opt.nightHour, 0)
        "midnight" -> LocalTime.of(23, 59)
        else -> LocalTime.NOON
    }

    private fun times() {
        val ap = "(?:[aApP]\\.?[mM]\\.?)"
        // 3-5pm, 3:30 - 5 pm, 15:00-17:00
        Regex("(?<![\\d:./])(\\d{1,2})(?::(\\d{2}))?\\s*($ap)?\\s*(?:-|–|—)\\s*(\\d{1,2})(?::(\\d{2}))?\\s*($ap)(?![\\p{L}])").findAll(text).forEach { m ->
            timeRange(m.range, m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4], m.groupValues[5], m.groupValues[6])
        }
        Regex("(?<![\\d:./])([01]?\\d|2[0-3]):([0-5]\\d)\\s*(?:-|–|—)\\s*([01]?\\d|2[0-3]):([0-5]\\d)(?![\\d])").findAll(text).forEach { m ->
            timeRange(m.range, m.groupValues[1], m.groupValues[2], "", m.groupValues[3], m.groupValues[4], "")
        }
        // 15:00, 3:30 pm
        Regex("(?<![\\d:./])([01]?\\d|2[0-3]):([0-5]\\d)(?:\\s*($ap))?(?![\\d:])").findAll(text).forEach { m ->
            val apText = m.groupValues[3].ifEmpty { null }
            val t = if (apText ==
                null
            ) {
                LocalTime.of(m.groupValues[1].toInt(), m.groupValues[2].toInt())
            } else {
                applyMeridiem(m.groupValues[1].toInt(), m.groupValues[2].toInt(), apText, null)
                    ?: return@forEach
            }
            add(TimeAtom(m.range.first, m.range.last + 1, t, explicitMeridiem = true, vague = false, strength = 0.75f))
        }
        // 3pm, 11 a.m.
        Regex("(?<![\\d:./])(1[0-2]|0?[1-9])\\s*($ap)(?![\\p{L}])").findAll(text).forEach { m ->
            val t = applyMeridiem(m.groupValues[1].toInt(), 0, m.groupValues[2], null) ?: return@forEach
            add(TimeAtom(m.range.first, m.range.last + 1, t, explicitMeridiem = true, vague = false, strength = 0.75f))
        }
        // 15h, 15h30
        Regex("(?<![\\d:./])([01]?\\d|2[0-3])[hH]([0-5]\\d)?(?![\\p{L}\\d])").findAll(text).forEach { m ->
            val t = LocalTime.of(m.groupValues[1].toInt(), m.groupValues[2].ifEmpty { "0" }.toInt())
            add(TimeAtom(m.range.first, m.range.last + 1, t, explicitMeridiem = true, vague = false, strength = 0.7f))
        }
    }

    private fun timeRange(range: IntRange, h1: String, m1: String, ap1: String, h2: String, m2: String, ap2: String) {
        val a2 = ap2.ifEmpty { null }
        val a1 = ap1.ifEmpty { null } ?: a2?.let { second ->
            // "11-1pm" means 11 am to 1 pm. Otherwise the first time takes the meridiem of the second.
            val start = h1.toInt()
            val end = h2.toInt()
            val pm = second.lowercase().startsWith("p")
            if (pm && start < 12 && (start > end || end == 12)) "am" else second
        }
        // A range with a colon and no am or pm is a 24-hour time (D13), so the afternoon rule does not apply.
        val clock = a1 == null && a2 == null && m1.isNotEmpty() && m2.isNotEmpty()
        val t1 = applyMeridiem(h1.toInt(), m1.ifEmpty { "0" }.toInt(), a1, null, clock) ?: return
        val t2 = applyMeridiem(h2.toInt(), m2.ifEmpty { "0" }.toInt(), a2, null, clock) ?: return
        // "11:30-1:30" is 11:30 to 13:30, not to 01:30 on the next day. A 24-hour range that starts
        // before 13:00 takes an end that is not after its start as the afternoon hour.
        val afterNoon = clock && t1 < LocalTime.of(13, 0) && t2 <= t1 && t2.plusHours(12) > t1
        add(TimeRangeAtom(range.first, range.last + 1, t1, if (afterNoon) t2.plusHours(12) else t2, 0.85f))
    }

    /**
     * Turns an hour into a time. With "am" or "pm", it follows them.
     * A bare hour from 1 to 6 means the afternoon, because people seldom plan at 3 in the night.
     */
    private fun applyMeridiem(h: Int, m: Int, ap: String?, dayPart: String?, twentyFourHour: Boolean = false): LocalTime? {
        if (h > 23 || m > 59) return null
        val a = ap?.lowercase()?.replace(".", "")
        val hour = when {
            a == "am" -> if (h == 12) {
                0
            } else if (h > 12) {
                return null
            } else {
                h
            }

            a == "pm" -> if (h == 12) {
                12
            } else if (h > 12) {
                return null
            } else {
                h + 12
            }

            dayPart == "morning" -> if (h == 12) 0 else h

            dayPart in setOf("afternoon", "evening", "night") -> if (h in 1..11) h + 12 else h

            h == 0 || h > 12 -> h

            h == 12 -> 12

            twentyFourHour -> h

            h <= 6 -> h + 12

            else -> h
        }
        return LocalTime.of(hour, m)
    }

    // ---- Date math ----

    private fun safeDate(y: Int, m: Int, d: Int): LocalDate? = runCatching { LocalDate.of(y, m, d) }.getOrNull()

    /** A date with no year is this year, unless that is more than 60 days ago. Then it is next year. */
    private fun inferYear(month: Int, day: Int): LocalDate? {
        if (month !in 1..12 || day !in 1..31) return null
        val thisYear = safeDate(today.year, month, day)
        val next = safeDate(today.year + 1, month, day)
        if (thisYear == null) {
            // February 29 in a year that is not a leap year: take the next leap year within 4 years.
            return (1..4).firstNotNullOfOrNull { safeDate(today.year + it, month, day) }
        }
        return if (ChronoUnit.DAYS.between(thisYear, today) > 60) next else thisYear
    }

    private fun mondayOf(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** The next day with weekday [wd] (1 = Monday). Today counts. */
    private fun upcoming(wd: Int): LocalDate = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.of(wd)))

    /** The day with weekday [wd] in the week after this one. */
    private fun nextWeek(wd: Int): LocalDate = mondayOf(today).plusWeeks(1).plusDays((wd - 1).toLong())

    /** The last day with weekday [wd] before today. */
    private fun previous(wd: Int): LocalDate = today.with(TemporalAdjusters.previous(DayOfWeek.of(wd)))

    private fun unitAtom(s: Int, e: Int, unit: String, shift: Long): DateAtom? = when (unit) {
        "day" -> DateAtom(s, e, today.plusDays(shift), Granularity.DAY, strength = 0.8f)

        "week" -> {
            val mon = mondayOf(today).plusWeeks(shift)
            DateAtom(s, e, mon, Granularity.WEEK, lastDate = mon.plusDays(6), strength = 0.82f)
        }

        "month" -> {
            val ym = YearMonth.from(today).plusMonths(shift)
            DateAtom(s, e, ym.atDay(1), Granularity.MONTH, lastDate = ym.atEndOfMonth(), strength = 0.82f)
        }

        "year" -> {
            val y = today.year + shift.toInt()
            DateAtom(s, e, LocalDate.of(y, 1, 1), Granularity.MONTH, lastDate = LocalDate.of(y, 12, 31), strength = 0.7f)
        }

        else -> null
    }

    private fun endOf(unit: String): Pair<LocalDate, LocalTime?>? = when (unit) {
        "day" -> today to LocalTime.of(opt.endOfDayHour, 0)

        "week" -> {
            val fri = mondayOf(today).plusDays(4)
            (if (today.isAfter(fri)) mondayOf(today).plusDays(6) else fri) to null
        }

        "month" -> YearMonth.from(today).atEndOfMonth() to null

        "year" -> LocalDate.of(today.year, 12, 31) to null

        else -> null
    }

    // ---- Combination ----

    private fun hasPrefixBefore(index: Int): Boolean {
        val before = lower.substring(0, index).trimEnd()
        return lang.prefixes.any { p -> before.endsWith(p) && boundaryBefore(before, before.length - p.length) } ||
            lang.weekPrefixes.any { p -> before.endsWith(p) && boundaryBefore(before, before.length - p.length) }
    }

    private fun boundaryBefore(s: String, i: Int) = i <= 0 || !s[i - 1].isLetterOrDigit()

    /** Keeps the longest atoms when two atoms of the same family overlap. A date and a time can overlap. */
    private fun resolveOverlaps(list: List<Atom>): List<Atom> {
        val sorted = list.sortedWith(compareByDescending<Atom> { it.end - it.start }.thenByDescending { it.strength })
        val kept = ArrayList<Atom>()
        for (a in sorted) {
            val clash = kept.any { k -> k.start < a.end && a.start < k.end }
            if (!clash) kept += a
        }
        return kept.sortedBy { it.start }
    }

    private fun gap(a: Int, b: Int): String = if (b <= a) "" else CompiledLanguage.normalize(lower.substring(a, b))

    private fun isGlue(g: String): Boolean {
        val t = g.replace(",", " ").trim().replace(Regex("\\s+"), " ")
        return t.isEmpty() || t in lang.glue
    }

    private fun isRangeJoin(g: String): Boolean = g.trim() in lang.rangeJoin

    private fun combine(atoms: List<Atom>): List<Candidate> {
        val out = ArrayList<Candidate>()
        val used = BooleanArray(atoms.size)
        var i = 0
        while (i < atoms.size) {
            if (used[i]) {
                i++
                continue
            }
            val a = atoms[i]
            val b = atoms.getOrNull(i + 1)
            val c = atoms.getOrNull(i + 2)
            val gapAB = b?.let { gap(a.end, it.start) }

            // Date range: [from] DATE to DATE
            if (a is DateAtom && b is DateAtom && gapAB != null && isRangeJoin(gapAB) && a.granularity == Granularity.DAY && b.granularity == Granularity.DAY &&
                ChronoUnit.DAYS.between(a.date, b.date) > -7
            ) {
                // "from Monday to Wednesday": the end is the first such day on or after the start.
                var endDate = b.date
                while (endDate.isBefore(a.date)) endDate = endDate.plusWeeks(1)
                val s = extendRangeStart(a.start)
                out += build(s, b.end, a.date.atStartOfDay(), endDate.atTime(LocalTime.of(23, 59)), Granularity.RANGE, (a.strength + b.strength) / 2 + 0.05f)
                used[i] = true
                used[i + 1] = true
                i += 2
                continue
            }
            // Time range from two times: from 3 to 5pm
            if (a is TimeAtom && b is TimeAtom && gapAB != null && isRangeJoin(gapAB) && !a.vague && !b.vague) {
                val t1 = if (!a.explicitMeridiem && b.time.hour >= 12 && a.time.hour < 12) a.time.plusHours(12) else a.time
                val merged = TimeRangeAtom(extendRangeStart(a.start), b.end, t1, b.time, 0.85f)
                val withDate = attachDate(merged, atoms, i - 1, i + 2, used)
                out += withDate
                used[i] = true
                used[i + 1] = true
                i += 2
                continue
            }
            // "from 3 to 5pm" or "nga ora 3 deri në 5": one side is a bare number.
            if (a is TimeAtom && !a.vague) {
                val r = bareRangeAround(a)
                if (r != null) {
                    out += attachDate(r, atoms, i - 1, i + 1, used)
                    used[i] = true
                    i++
                    continue
                }
            }
            if (a is DateAtom && b is TimeRangeAtom && gapAB != null && isGlue(gapAB) && a.granularity == Granularity.DAY) {
                out += build(a.start, b.end, a.date.atTime(b.from), endDate(a.date, b.from, b.to).atTime(b.to), Granularity.RANGE, 0.9f)
                used[i] = true
                used[i + 1] = true
                i += 2
                continue
            }
            if (a is TimeRangeAtom) {
                out += attachDate(a, atoms, i - 1, i + 1, used)
                used[i] = true
                i++
                continue
            }
            // Date and time in either order.
            if (a is DateAtom && b is TimeAtom && gapAB != null && isGlue(gapAB) && a.granularity == Granularity.DAY) {
                var time = b.time
                var end = b.end
                // "tomorrow at 8 in the evening": a day part after the time sets am or pm.
                if (c is TimeAtom && c.vague && isGlue(gap(b.end, c.start)) && !b.explicitMeridiem) {
                    time = applyMeridiem(b.time.hour.let { if (it > 12) it - 12 else it }, b.time.minute, null, c.dayPart) ?: time
                    end = c.end
                    used[i + 2] = true
                }
                out += build(a.start, end, a.date.atTime(time), null, Granularity.TIME, maxOf(a.strength, b.strength) + 0.05f)
                used[i] = true
                used[i + 1] = true
                i += 2
                continue
            }
            if (a is TimeAtom && b is DateAtom && gapAB != null && isGlue(gapAB) && b.granularity == Granularity.DAY && !(a.vague && b.time != null)) {
                out += build(a.start, b.end, b.date.atTime(a.time), null, Granularity.TIME, maxOf(a.strength, b.strength) + 0.05f)
                used[i] = true
                used[i + 1] = true
                i += 2
                continue
            }
            if (a is TimeAtom && b is TimeAtom && gapAB != null && isGlue(gapAB) && b.vague && !a.vague) {
                // "at 8 in the evening" with no date: today.
                val t = applyMeridiem(a.time.hour.let { if (it > 12) it - 12 else it }, a.time.minute, null, b.dayPart) ?: a.time
                val fixed = if (a.explicitMeridiem) a.time else t
                out += build(a.start, b.end, today.atTime(fixed), null, Granularity.TIME, 0.65f)
                used[i] = true
                used[i + 1] = true
                i += 2
                continue
            }
            when (a) {
                is DateAtom -> {
                    val weekPrefix = weekPrefixBefore(a.start)
                    when {
                        weekPrefix != null && a.granularity == Granularity.DAY ->
                            out +=
                                build(weekPrefix, a.end, a.date.atStartOfDay(), a.date.plusDays(6).atTime(LocalTime.of(23, 59)), Granularity.WEEK, a.strength)

                        a.time != null -> out += build(a.start, a.end, a.date.atTime(a.time), null, Granularity.TIME, a.strength)

                        a.lastDate != null ->
                            out +=
                                build(a.start, a.end, a.date.atStartOfDay(), a.lastDate.atTime(LocalTime.of(23, 59)), a.granularity, a.strength)

                        else -> out += build(a.start, a.end, a.date.atStartOfDay(), null, a.granularity, a.strength)
                    }
                }

                is TimeAtom -> if (!a.vague) {
                    // A time with no date means today.
                    out += build(a.start, a.end, today.atTime(a.time), null, Granularity.TIME, a.strength - 0.15f)
                }

                is TimeRangeAtom -> Unit
            }
            used[i] = true
            i++
        }
        return out
    }

    private val joinAlt = lang.rangeJoin.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it).replace(" ", "\\s+") }
    private val startAlt = lang.rangeStart.joinToString("|") { Regex.escape(it).replace(" ", "\\s+") }
    private val apAlt = "(?:[ap]\\.?m\\.?)"

    /** Builds a time range from a time and a bare hour on its left or its right. */
    private fun bareRangeAround(a: TimeAtom): TimeRangeAtom? {
        if (joinAlt.isEmpty()) return null
        val after = Regex("^\\s*(?:$joinAlt)\\s+(?:[\\p{L}]+\\s+)?(\\d{1,2})(?::(\\d{2}))?(?:\\s*($apAlt))?(?![\\d:./])").find(lower.substring(a.end))
        if (after != null) {
            val h = after.groupValues[1].toInt()
            val mi = after.groupValues[2].ifEmpty { "0" }.toInt()
            val ap = after.groupValues[3].ifEmpty { null }
            val t2 = if (ap == null && h < 12 && a.time.hour >= 12) applyMeridiem(h, mi, "pm", null) else applyMeridiem(h, mi, ap, null)
            if (t2 != null && t2.isAfter(a.time)) return TimeRangeAtom(extendRangeStart(a.start), a.end + after.range.last + 1, a.time, t2, 0.85f)
        }
        val head = lower.substring(0, a.start)
        val before = Regex("(?:(?:$startAlt)\\s+)?(\\d{1,2})(?::(\\d{2}))?(?:\\s*($apAlt))?\\s*(?:$joinAlt)\\s*$").find(head)
        if (before != null && (before.range.first == 0 || !head[before.range.first - 1].isLetterOrDigit())) {
            val h = before.groupValues[1].toInt()
            val mi = before.groupValues[2].ifEmpty { "0" }.toInt()
            val ap = before.groupValues[3].ifEmpty { null } ?: if (a.time.hour >= 12 && h < 12) "pm" else null
            val t1 = applyMeridiem(h, mi, ap, null)
            if (t1 != null && t1.isBefore(a.time)) return TimeRangeAtom(before.range.first, a.end, t1, a.time, 0.85f)
        }
        return null
    }

    /** Joins a time range with a date next to it, or with today. */
    private fun attachDate(r: TimeRangeAtom, atoms: List<Atom>, before: Int, after: Int, used: BooleanArray): Candidate {
        val prev = atoms.getOrNull(before)?.takeIf { before >= 0 && !used[before] }
        val next = atoms.getOrNull(after)
        if (next is DateAtom && next.granularity == Granularity.DAY && isGlue(gap(r.end, next.start))) {
            used[after] = true
            return build(r.start, next.end, next.date.atTime(r.from), endDate(next.date, r.from, r.to).atTime(r.to), Granularity.RANGE, 0.9f)
        }
        if (prev is DateAtom && prev.granularity == Granularity.DAY && isGlue(gap(prev.end, r.start))) {
            used[before] = true
            return build(prev.start, r.end, prev.date.atTime(r.from), endDate(prev.date, r.from, r.to).atTime(r.to), Granularity.RANGE, 0.9f)
        }
        return build(r.start, r.end, today.atTime(r.from), endDate(today, r.from, r.to).atTime(r.to), Granularity.RANGE, 0.7f)
    }

    /** The day the end of a range falls on: the next day when the end time is not after the start time. */
    private fun endDate(date: java.time.LocalDate, from: LocalTime, to: LocalTime): java.time.LocalDate =
        if (to > from) date else date.plusDays(1)

    private fun extendRangeStart(start: Int): Int {
        val before = lower.substring(0, start).trimEnd()
        val p = lang.rangeStart.firstOrNull { before.endsWith(it) && boundaryBefore(before, before.length - it.length) } ?: return start
        return before.length - p.length
    }

    private fun weekPrefixBefore(start: Int): Int? {
        val before = lower.substring(0, start).trimEnd()
        val p = lang.weekPrefixes.firstOrNull { before.endsWith(it) && boundaryBefore(before, before.length - it.length) } ?: return null
        return before.length - p.length
    }

    /** Adds a date word in front, such as "on" or "by", to the span. The title of the entry then reads better. */
    private fun extendPrefix(start: Int): Int {
        val before = lower.substring(0, start)
        val trimmed = before.trimEnd()
        if (trimmed.length == before.length) return start
        val p = lang.prefixes.firstOrNull { trimmed.endsWith(it) && boundaryBefore(trimmed, trimmed.length - it.length) } ?: return start
        return trimmed.length - p.length
    }

    private fun build(
        s: Int,
        e: Int,
        start: java.time.LocalDateTime,
        end: java.time.LocalDateTime?,
        g: Granularity,
        conf: Float
    ): Candidate {
        val zone = ref.zone
        val from = extendPrefix(s)
        return Candidate(
            span = from until e,
            start = start.atZone(zone),
            end = end?.atZone(zone),
            granularity = g,
            confidence = conf.coerceIn(0.05f, 0.99f),
            source = Source.RULES,
            text = text.substring(from, e)
        )
    }
}
