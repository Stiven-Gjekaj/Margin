package io.github.stivengjekaj.margin.core.data.mentions

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.stivengjekaj.margin.core.data.db.MarginDatabase
import io.github.stivengjekaj.margin.core.data.notes.Indexer
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.data.storage.FileNoteStore
import io.github.stivengjekaj.margin.core.model.MentionStatus
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.Optional
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MentionSyncTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MarginDatabase
    private lateinit var root: File
    private lateinit var store: FileNoteStore
    private lateinit var indexer: Indexer
    private lateinit var sync: MentionSync
    private lateinit var repo: MentionRepository
    private val zone = ZoneId.of("Europe/Tirane")

    // Wednesday 10 March 2027, 09:00.
    private val t0 = LocalDateTime.of(2027, 3, 10, 9, 0).atZone(zone).toInstant().toEpochMilli()
    private var now = t0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MarginDatabase::class.java).allowMainThreadQueries().build()
        root = tmp.newFolder("notes")
        store = FileNoteStore(root)
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) { File(tmp.root, "s.preferences_pb") }
        sync = MentionSync(db.mentions(), db.notes(), SettingsRepository(dataStore), Optional.empty())
        sync.zone = { zone }
        sync.locale = { Locale.UK }
        sync.clock = { now }
        indexer = Indexer(db.notes(), db.mentions(), setOf(sync)) { now }
        repo = MentionRepository(db.mentions(), sync)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun write(path: String, text: String) {
        now += 60_000
        val f = File(root, path)
        f.parentFile?.mkdirs()
        f.writeText(text)
        f.setLastModified(now)
        indexer.scan(store)
    }

    private suspend fun all() = db.mentions().forNote("a.md").sortedBy { it.spanStart }

    private fun day(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toString()

    @Test
    fun findsMentionsWithPlaceAndPlanScore() = runTest {
        write("a.md", "# Plans\n\n- [ ] Call the dentist next Friday at 3pm\n\nShe was born on 3 March 1990.")
        val m = all()
        assertEquals(2, m.size)
        assertEquals("next Friday at 3pm", m[0].originalText)
        assertTrue(m[0].isPlan)
        assertFalse(m[1].isPlan)
        val text = File(root, "a.md").readText()
        assertEquals("next Friday at 3pm", text.substring(m[0].spanStart, m[0].spanEnd))
        assertEquals("Call the dentist next Friday at 3pm", m[0].sentence)
    }

    @Test
    fun relativeDatesUseTheBlockEditTime() = runTest {
        write("a.md", "Meet Ana tomorrow")
        val first = all().single()
        assertEquals("2027-03-11", day(first.resolvedStart))
        // Two days later another block changes. The old block keeps its time, so "tomorrow" stays 11 March.
        now += 2 * 86_400_000L
        write("a.md", "Meet Ana tomorrow\n\nCall Bob tomorrow")
        val m = all()
        assertEquals("2027-03-11", day(m[0].resolvedStart))
        assertEquals("2027-03-13", day(m[1].resolvedStart))
    }

    @Test
    fun editingTextKeepsTheMentionAndUpdatesIt() = runTest {
        write("a.md", "Lunch tomorrow")
        val id = all().single().id
        write("a.md", "Lunch with Sam tomorrow at noon")
        val m = all().single()
        assertEquals(id, m.id)
        assertEquals("tomorrow at noon", m.originalText)
    }

    @Test
    fun insertingTextAboveMovesTheSpan() = runTest {
        write("a.md", "Lunch tomorrow")
        write("a.md", "A new first paragraph.\n\nLunch tomorrow")
        val m = all().single()
        val text = File(root, "a.md").readText()
        assertEquals("tomorrow", text.substring(m.spanStart, m.spanEnd))
    }

    @Test
    fun deletedTextRemovesAutoMention() = runTest {
        write("a.md", "Lunch tomorrow\n\nDinner on Friday")
        write("a.md", "Dinner on Friday")
        assertEquals(listOf("on Friday"), all().map { it.originalText })
    }

    @Test
    fun dismissedMentionNeverComesBack() = runTest {
        write("a.md", "Gym tomorrow")
        repo.dismiss(all().single().id)
        write("a.md", "Gym tomorrow, maybe")
        val m = all().single()
        assertEquals(MentionStatus.DISMISSED.name, m.status)
        // The text leaves and comes back in a new block: still dismissed, no new mention.
        write("a.md", "Other text")
        write("a.md", "Other text\n\nGym tomorrow")
        val after = all()
        assertEquals(1, after.size)
        assertEquals(MentionStatus.DISMISSED.name, after.single().status)
        assertTrue(after.single().present)
    }

    @Test
    fun userValuesWinOverParsedValues() = runTest {
        write("a.md", "Dentist next Friday")
        val id = all().single().id
        val userDate = LocalDateTime.of(2027, 3, 30, 10, 0).atZone(zone).toInstant().toEpochMilli()
        repo.edit(id, userDate, null, "Dentist (moved)")
        write("a.md", "Dentist next Friday, bring the card")
        val m = all().single()
        assertEquals(MentionStatus.EDITED.name, m.status)
        assertEquals(userDate, m.userStart)
        assertEquals(userDate, m.effectiveStart)
        assertEquals("Dentist (moved)", m.userTitle)
    }

    @Test
    fun movedTextKeepsTheConfirmation() = runTest {
        write("a.md", "First block\n\nReview on Monday")
        val id = all().single().id
        repo.confirm(id)
        // The sentence moves to another place in a different block.
        write("a.md", "First block with Review on Monday")
        val m = all().single()
        assertEquals(id, m.id)
        assertEquals(MentionStatus.CONFIRMED.name, m.status)
    }

    @Test
    fun renameKeepsTheMentions() = runTest {
        write("a.md", "Unique content: meet on Monday")
        repo.confirm(all().single().id)
        File(root, "a.md").renameTo(File(root, "b.md"))
        indexer.scan(store)
        val moved = db.mentions().forNote("b.md")
        assertEquals(1, moved.size)
        assertEquals(MentionStatus.CONFIRMED.name, moved.single().status)
        assertTrue(db.mentions().forNote("a.md").isEmpty())
    }

    @Test
    fun deletedNoteKeepsUserMentionsAsTombstones() = runTest {
        write("a.md", "Call on Monday\n\nLunch tomorrow")
        repo.confirm(all().first().id)
        File(root, "a.md").delete()
        indexer.scan(store)
        val left = all()
        assertEquals(1, left.size)
        assertFalse(left.single().present)
    }

    @Test
    fun confirmAndDismissTeachTheClassifier() = runTest {
        write("a.md", "Lunch tomorrow")
        repo.dismiss(all().single().id)
        val f = db.mentions().feedback("tomorrow")!!
        assertEquals(1, f.dismisses)
    }

    @Test
    fun dailyNoteItemsBelongToTheirDay() = runTest {
        write("Daily/2027-03-20.md", "# Saturday 20 March 2027\n\n- [ ] Buy flowers\n- Call Bob tomorrow at 3")
        val m = db.mentions().forNote("Daily/2027-03-20.md").sortedBy { it.spanStart }
        // The heading is not scanned, so only the two items are mentions.
        assertEquals(2, m.size)
        assertEquals("Buy flowers", m[0].originalText)
        assertEquals("2027-03-20", day(m[0].resolvedStart))
        // "tomorrow" in a daily note counts from the date of the note.
        assertEquals("tomorrow at 3", m[1].originalText)
        assertEquals("2027-03-21", day(m[1].resolvedStart))
    }
}
