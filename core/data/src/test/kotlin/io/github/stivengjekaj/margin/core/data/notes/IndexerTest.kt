package io.github.stivengjekaj.margin.core.data.notes

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.stivengjekaj.margin.core.data.db.MarginDatabase
import io.github.stivengjekaj.margin.core.data.storage.FileNoteStore
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class IndexerTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MarginDatabase
    private lateinit var root: File
    private lateinit var store: FileNoteStore
    private lateinit var indexer: Indexer
    private val events = mutableListOf<String>()
    private var now = 1_000L

    private val listener = object : IndexListener {
        override suspend fun onNoteIndexed(path: String, text: String, blocks: List<TrackedBlock>) {
            events += "indexed $path changed=${blocks.count { it.changed }}"
        }

        override suspend fun onNoteRemoved(path: String) {
            events += "removed $path"
        }

        override suspend fun onNoteMoved(from: String, to: String) {
            events += "moved $from $to"
        }
    }

    @Before
    fun setUp() {
        db =
            Room.inMemoryDatabaseBuilder(
                ApplicationProvider.getApplicationContext(),
                MarginDatabase::class.java
            ).allowMainThreadQueries().build()
        root = tmp.newFolder("notes")
        store = FileNoteStore(root)
        indexer = Indexer(db.notes(), db.mentions(), setOf(listener)) { now }
    }

    @After
    fun tearDown() = db.close()

    private fun write(path: String, text: String, mtime: Long) {
        val f = File(root, path)
        f.parentFile?.mkdirs()
        f.writeText(text)
        f.setLastModified(mtime)
    }

    @Test
    fun firstScanIndexesTitleTagsLinksAndSearch() = runTest {
        write("a.md", "# Alpha\nSee [[Beta]] #work\n\nDentist friday", 10_000)
        write("dir/b.md", "Beta text", 10_000)
        val r = indexer.scan(store)
        assertEquals(2, r.added)
        val a = db.notes().get("a.md")!!
        assertEquals("Alpha", a.title)
        assertEquals(listOf("work"), db.notes().allTags())
        assertEquals(listOf("beta"), db.notes().linksFrom("a.md").map { it.target })
        assertEquals(listOf("a.md"), db.notes().search("dent*", 10).map { it.path })
        assertEquals(listOf("dir"), indexer.folders.value)
    }

    @Test
    fun secondScanSkipsUnchangedAndSeesChanges() = runTest {
        write("a.md", "one", 10_000)
        indexer.scan(store)
        events.clear()
        assertEquals(1, indexer.scan(store).unchanged)
        assertTrue(events.isEmpty())
        write("a.md", "one\n\ntwo", 20_000)
        val r = indexer.scan(store)
        assertEquals(1, r.changed)
        assertEquals(listOf("indexed a.md changed=1"), events)
        // The changed block takes the file time, because another app wrote it.
        val blocks = db.notes().blocks("a.md")
        assertEquals(listOf(10_000L, 20_000L), blocks.map { it.editedAt })
    }

    @Test
    fun renameOnDiskKeepsPinAndBlockTimes() = runTest {
        write("a.md", "unique content", 10_000)
        indexer.scan(store)
        db.notes().setPinned("a.md", true)
        File(root, "a.md").renameTo(File(root, "renamed.md"))
        File(root, "renamed.md").setLastModified(30_000)
        val r = indexer.scan(store)
        assertEquals(1, r.moved)
        assertNull(db.notes().get("a.md"))
        assertTrue(db.notes().get("renamed.md")!!.pinned)
        assertEquals(10_000L, db.notes().blocks("renamed.md").single().editedAt)
        assertTrue("moved a.md renamed.md" in events)
    }

    @Test
    fun deleteOnDiskRemovesFromIndex() = runTest {
        write("a.md", "x", 10_000)
        indexer.scan(store)
        File(root, "a.md").delete()
        assertEquals(1, indexer.scan(store).removed)
        assertNull(db.notes().get("a.md"))
        assertTrue(db.notes().search("x*", 10).isEmpty())
    }
}
