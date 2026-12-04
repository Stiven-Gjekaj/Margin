package io.github.stivengjekaj.margin.core.data.storage

import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileNoteStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun writeReadScanMoveDelete() = runTest {
        val root = tmp.newFolder("notes")
        val s = FileNoteStore(root)
        s.write("a.md", "A")
        s.write("sub/b.md", "B")
        File(root, ".obsidian").mkdirs()
        File(root, ".obsidian/x.md").writeText("hidden")
        File(root, "image.png").writeText("not a note")
        assertEquals(setOf("a.md", "sub", "sub/b.md"), s.scan().map { it.path }.toSet())
        assertEquals("B", s.read("sub/b.md"))
        s.move("sub/b.md", "c/b2.md")
        assertNull(s.stat("sub/b.md"))
        assertEquals("B", s.read("c/b2.md"))
        s.delete("c")
        assertNull(s.stat("c/b2.md"))
    }

    @Test
    fun writeLeavesNoTemporaryFiles() = runTest {
        val root = tmp.newFolder("notes")
        val s = FileNoteStore(root)
        s.write("a.md", "one")
        s.write("a.md", "two")
        assertEquals(listOf("a.md"), root.list()!!.toList())
        assertEquals("two", s.read("a.md"))
    }

    @Test
    fun recoverAfterCrashBeforeFinalRename() = runTest {
        val root = tmp.newFolder("notes")
        // The crash came after the backup and the complete temp file. The real file is missing.
        File(root, "a.md.margin-bak").writeText("old")
        File(root, "a.md.margin-tmp").writeText("new")
        FileNoteStore(root).recover()
        assertEquals("new", File(root, "a.md").readText())
        assertEquals(listOf("a.md"), root.list()!!.toList())
    }

    @Test
    fun recoverAfterCrashDuringTempWrite() = runTest {
        val root = tmp.newFolder("notes")
        // The crash came while the temp file was written. The real file is complete and stays.
        File(root, "a.md").writeText("old complete")
        File(root, "a.md.margin-tmp").writeText("new partial")
        FileNoteStore(root).recover()
        assertEquals("old complete", File(root, "a.md").readText())
        assertFalse(File(root, "a.md.margin-tmp").exists())
    }

    @Test
    fun pathsCannotLeaveTheRoot() = runTest {
        val s = FileNoteStore(tmp.newFolder("notes"))
        assertThrows(IllegalArgumentException::class.java) { kotlinx.coroutines.runBlocking { s.write("../x.md", "x") } }
        assertThrows(IllegalArgumentException::class.java) { kotlinx.coroutines.runBlocking { s.write("a//b.md", "x") } }
    }
}
