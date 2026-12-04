package io.github.stivengjekaj.margin.core.data.onboarding

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.stivengjekaj.margin.core.data.db.MarginDatabase
import io.github.stivengjekaj.margin.core.data.mentions.MentionSync
import io.github.stivengjekaj.margin.core.data.notes.Indexer
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.data.storage.FileNoteStore
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.Optional
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SampleNotesTest {
    @get:Rule val tmp = TemporaryFolder()
    private val zone = ZoneId.of("Europe/Tirane")
    private val today = LocalDate.of(2027, 3, 10)

    /** Writes the notes, indexes them, and returns the plan dates per note, as days. */
    private suspend fun plans(notes: List<SampleNote>, locale: Locale): Map<String, List<LocalDate>> {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MarginDatabase::class.java).allowMainThreadQueries().build()
        val root = tmp.newFolder()
        val now = today.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        // Relative dates count from the time of the edit, so the files have the time of the test.
        notes.forEach { File(root, it.path).apply { writeText(it.text) }.setLastModified(now) }
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) {
            File(tmp.root, "${root.name}.preferences_pb")
        }
        val sync = MentionSync(db.mentions(), db.notes(), SettingsRepository(store), Optional.empty()).also {
            it.zone = { zone }
            it.locale = { locale }
            it.clock = { now }
        }
        Indexer(db.notes(), db.mentions(), setOf(sync)) { now }.scan(FileNoteStore(root))
        val out = notes.associate { n ->
            n.path to
                db.mentions().forNote(n.path).filter { it.isPlan }.map { java.time.Instant.ofEpochMilli(it.effectiveStart).atZone(zone).toLocalDate() }.sorted()
        }
        db.close()
        return out
    }

    @Test
    fun theEnglishPlansFillTheNextDays() = runTest {
        val notes = SampleNotes.forLocale(today, Locale.UK)
        val p = plans(notes, Locale.UK)
        val days = p.getValue("Plans.md")
        assertTrue("Tomorrow, in five days and next Friday: $days", days.containsAll(listOf(today.plusDays(1), today.plusDays(5), LocalDate.of(2027, 3, 19))))
        assertEquals("No plan in the notes with no plans: $p", emptyList<LocalDate>(), p.getValue("Ideas.md"))
        assertEquals("The examples in the welcome note are code: $p", emptyList<LocalDate>(), p.getValue("Welcome to Margin.md"))
    }

    @Test
    fun theAlbanianPlansFillTheNextDays() = runTest {
        val sq = Locale.forLanguageTag("sq-AL")
        val notes = SampleNotes.forLocale(today, sq)
        assertTrue(notes.any { it.path == "Plane.md" })
        val p = plans(notes, sq)
        assertEquals("The examples in the welcome note are code: $p", emptyList<LocalDate>(), p.getValue("Mirë se vjen në Margin.md"))
        val days = p.getValue("Plane.md")
        assertTrue("Tomorrow, in five days and next Friday: $days", days.containsAll(listOf(today.plusDays(1), today.plusDays(5), LocalDate.of(2027, 3, 19))))
    }

    @Test
    fun theWelcomeLinkPointsToARealNote() {
        for (locale in listOf(Locale.UK, Locale.forLanguageTag("sq"))) {
            val notes = SampleNotes.forLocale(today, locale)
            val names = notes.map { it.path.removeSuffix(".md") }.toSet()
            val links = Regex("\\[\\[([^\\]]+)]]").findAll(notes.first().text).map { it.groupValues[1] }.toList()
            assertTrue(links.isNotEmpty())
            assertTrue("$links in $names", links.all { it in names })
        }
    }
}
