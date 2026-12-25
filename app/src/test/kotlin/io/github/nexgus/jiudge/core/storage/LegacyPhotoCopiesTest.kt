package io.github.nexgus.jiudge.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LegacyPhotoCopiesTest {
    @get:Rule
    val dirs = StorageRule()

    private val notified = mutableListOf<String>()
    private val copies = LegacyPhotoCopies { notified += it.relativeTo(dirs.jiudge).path }

    private fun delete() = copies.delete { JiudgeDirs.legacyPhotos() }

    private fun install() {
        dirs.jiudge.put("photos/20251219-104000-ab12/a.jpg")
        dirs.jiudge.put("photos/20251219-104000-ab12/.b.jpg.1a2b3c4d.tmp")
        dirs.jiudge.put("photos/20251220-104000-ab12/deep/c.jpg")
        dirs.jiudge.put("photos/loose.txt")
        dirs.jiudge.put("tracks/a-1.jsonl")
    }

    @Test
    fun `the folder is deleted with everything in it and nothing else`() {
        install()
        delete()
        assertFalse(dirs.jiudge.has("photos"))
        assertTrue(dirs.jiudge.has("tracks/a-1.jsonl"))
        val expected =
            setOf("photos", "photos/20251219-104000-ab12", "photos/20251220-104000-ab12", "photos/20251220-104000-ab12/deep")
        assertEquals(expected, notified.toSet())
        assertEquals(expected.size, notified.size)
    }

    @Test
    fun `without the folder nothing happens`() {
        delete()
        assertEquals(emptyList<String>(), notified)
        assertEquals(0, dirs.jiudge.list()!!.size)
    }

    @Test
    fun `a file of the same name is kept`() {
        dirs.jiudge.put("photos", "mine")
        delete()
        assertTrue(dirs.jiudge.has("photos"))
        assertEquals(emptyList<String>(), notified)
    }

    @Test
    fun `the deletion waits for access and is tried once in a process`() {
        install()
        copies.delete { null }
        assertTrue(dirs.jiudge.has("photos/loose.txt"))
        delete()
        assertFalse(dirs.jiudge.has("photos"))
        install()
        delete()
        assertTrue(dirs.jiudge.has("photos/loose.txt"))
        LegacyPhotoCopies {}.delete { JiudgeDirs.legacyPhotos() }
        assertFalse(dirs.jiudge.has("photos"))
    }

    @Test
    fun `what cannot be deleted does not stop the rest and is tried in the next process`() {
        install()
        val locked = File(dirs.jiudge, "photos/20251219-104000-ab12")
        assumeTrue(locked.setWritable(false))
        try {
            delete()
            assertTrue(dirs.jiudge.has("photos/20251219-104000-ab12/a.jpg"))
            assertFalse(dirs.jiudge.has("photos/20251220-104000-ab12"))
            assertFalse(dirs.jiudge.has("photos/loose.txt"))
            assertEquals(setOf("photos", "photos/20251220-104000-ab12", "photos/20251220-104000-ab12/deep"), notified.toSet())
        } finally {
            locked.setWritable(true)
        }
        LegacyPhotoCopies {}.delete { JiudgeDirs.legacyPhotos() }
        assertFalse(dirs.jiudge.has("photos"))
    }

    @Test
    fun `a link is removed without following it`() {
        dirs.jiudge.put("album/a.jpg")
        File(dirs.jiudge, "photos").mkdirs()
        Files.createSymbolicLink(File(dirs.jiudge, "photos/link").toPath(), File(dirs.jiudge, "album").toPath())
        delete()
        assertFalse(dirs.jiudge.has("photos"))
        assertTrue(dirs.jiudge.has("album/a.jpg"))
    }
}
