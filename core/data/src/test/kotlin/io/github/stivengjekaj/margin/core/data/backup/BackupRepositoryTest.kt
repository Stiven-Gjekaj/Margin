package io.github.stivengjekaj.margin.core.data.backup

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.stivengjekaj.margin.core.data.db.MarginDatabase
import io.github.stivengjekaj.margin.core.data.db.ReminderEntity
import io.github.stivengjekaj.margin.core.data.mentions.MentionSync
import io.github.stivengjekaj.margin.core.data.notes.Indexer
import io.github.stivengjekaj.margin.core.data.notes.NoteStoreProvider
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.data.reminders.ReminderRepository
import io.github.stivengjekaj.margin.core.data.reminders.ReminderScheduler
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.data.storage.FileNoteStore
import io.github.stivengjekaj.margin.core.data.theme.ThemeRepository
import io.github.stivengjekaj.margin.core.model.MentionStatus
import io.github.stivengjekaj.margin.core.theme.ThemePresets
import java.io.File
import java.time.LocalDateTime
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
class BackupRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val zone = ZoneId.of("Europe/Tirane")
    private val now = LocalDateTime.of(2027, 3, 10, 9, 0).atZone(zone).toInstant().toEpochMilli()
    private val context: Context = ApplicationProvider.getApplicationContext()

    /** One installation of the app: its own database, settings and theme folder, on the same notes. */
    private inner class Install(name: String, root: File) {
        val db: MarginDatabase = Room.inMemoryDatabaseBuilder(context, MarginDatabase::class.java).allowMainThreadQueries().build()
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "$name.preferences_pb") })
        val store = FileNoteStore(root)
        val sync = MentionSync(db.mentions(), db.notes(), settings, Optional.empty()).also {
            it.zone = { zone }
            it.locale = { Locale.UK }
            it.clock = { now }
        }
        val indexer = Indexer(db.notes(), db.mentions(), setOf(sync)) { now }
        val themes = ThemeRepository(context, settings)
        val notes = NotesRepository(NoteStoreProvider(context, settings, scope), db.notes(), db.mentions(), setOf(sync), settings)
        val reminders = ReminderRepository(db.reminders(), db.mentions(), settings, ReminderScheduler(context))
        val backup = BackupRepository(settings, themes, db.mentions(), db.reminders(), reminders, notes).also {
            it.afterRestore = { indexer.reextractAll(store) }
        }
    }

    @Test
    fun correctionsSettingsAndRemindersComeBackOnANewInstall() = runTest {
        val root = tmp.newFolder("notes")
        File(root, "a.md").writeText("# Plans\n\n- [ ] Call the dentist next Friday at 3pm\n")

        val a = Install("a", root)
        a.indexer.scan(a.store)
        val m = a.db.mentions().forNote("a.md").single()
        a.db.mentions().upsert(m.copy(status = MentionStatus.CONFIRMED.name, userTitle = "Dentist", updatedAt = now))
        a.db.reminders().insert(ReminderEntity(mentionId = m.id, minutesBefore = 30, digest = false, triggerAt = 0))
        a.settings.update { it.copy(showSystemCalendars = true, notesRootUri = "content://a", hiddenSystemCalendarIds = setOf(7L), appIconAlias = "ink") }
        a.themes.save(ThemePresets.all.first().copy(id = "user_test", name = "Mine"))
        val text = a.backup.export(now)

        val b = Install("b", root)
        b.indexer.scan(b.store)
        b.settings.update { it.copy(notesRootUri = "content://b", appIconAlias = "default") }
        val report = b.backup.restore(text, now)

        assertEquals(1, report.corrections)
        assertEquals(1, report.themes)
        val s = b.settings.current()
        assertTrue(s.showSystemCalendars)
        assertEquals("The folder of this device stays", "content://b", s.notesRootUri)
        assertEquals(emptySet<Long>(), s.hiddenSystemCalendarIds)
        assertEquals("default", s.appIconAlias)
        val after = b.db.mentions().forNote("a.md")
        assertEquals("One mention, joined with the restored correction: $after", 1, after.size)
        val joined = after.single()
        assertEquals(MentionStatus.CONFIRMED.name, joined.status)
        assertEquals("Dentist", joined.userTitle)
        assertTrue(joined.present)
        assertEquals(listOf(30), b.db.reminders().all().filter { it.mentionId == joined.id }.map { it.minutesBefore })
    }

    @Test
    fun aRestoreTwiceAddsNothingNew() = runTest {
        val root = tmp.newFolder("notes")
        File(root, "a.md").writeText("Lunch with Ana on 12 March at 13:00.\n")
        val a = Install("a", root)
        a.indexer.scan(a.store)
        val m = a.db.mentions().forNote("a.md").single()
        a.db.mentions().upsert(m.copy(status = MentionStatus.CONFIRMED.name, updatedAt = now))
        val text = a.backup.export(now)

        val b = Install("b", root)
        b.indexer.scan(b.store)
        b.backup.restore(text, now)
        val second = b.backup.restore(text, now)
        assertEquals(0, second.corrections)
        assertEquals(1, b.db.mentions().forNote("a.md").size)
    }
}
