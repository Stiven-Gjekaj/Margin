package io.github.stivengjekaj.margin.core.data.calendar

import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.model.DailyNotePrefs
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Daily notes, such as `Daily/2027-03-12.md`. Quick add from the calendar writes to them,
 * so the calendar never holds data that the files do not hold.
 */
@Singleton
class DailyNotes @Inject constructor(
    private val notes: NotesRepository,
    private val settings: SettingsRepository,
) {
    suspend fun pathFor(date: LocalDate): String = pathFor(date, settings.current().daily)

    /** Adds [text] as a list item to the daily note of [date]. It returns the path of the note. */
    suspend fun add(date: LocalDate, text: String): String {
        val prefs = settings.current().daily
        val path = pathFor(date, prefs)
        val clean = text.trim().replace('\n', ' ')
        val header = "# " + DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.getDefault()).format(date)
        return notes.append(path, "- [ ] $clean", header)
    }

    companion object {
        fun pathFor(date: LocalDate, prefs: DailyNotePrefs): String {
            val name = runCatching { DateTimeFormatter.ofPattern(prefs.fileNamePattern, Locale.ROOT).format(date) }
                .getOrDefault(date.toString())
            val folder = prefs.folder.trim('/')
            return if (folder.isEmpty()) "$name.md" else "$folder/$name.md"
        }

        /** The date of a daily note, or null when [path] is not a daily note. */
        fun dateOf(path: String, prefs: DailyNotePrefs): LocalDate? {
            val folder = prefs.folder.trim('/')
            val parent = path.substringBeforeLast('/', "")
            if (parent != folder) return null
            val name = path.substringAfterLast('/').removeSuffix(".md")
            return runCatching { LocalDate.parse(name, DateTimeFormatter.ofPattern(prefs.fileNamePattern, Locale.ROOT)) }.getOrNull()
        }
    }
}
