package io.github.nexgus.jiudge.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.ZoneId
import kotlin.random.Random

class JiudgeDirsTest {
    @get:Rule
    val dirs = StorageRule()

    @Test
    fun `reading the locations does not create the folders`() {
        assertEquals(File(dirs.jiudge, "plans"), JiudgeDirs.plans())
        assertEquals(File(dirs.jiudge, "tracks"), JiudgeDirs.tracks())
        assertEquals(File(dirs.jiudge, "paths"), JiudgeDirs.paths())
        assertEquals(File(dirs.jiudge, "photos"), JiudgeDirs.photos())
        assertEquals(File(dirs.jiudge, "exports"), JiudgeDirs.exports())
        assertEquals(0, dirs.jiudge.list()!!.size)
    }

    @Test
    fun `ensure creates missing parents and may be repeated`() {
        repeat(2) { JiudgeDirs.ensure(File(dirs.jiudge, "photos/id")) }
        assertTrue(File(dirs.jiudge, "photos/id").isDirectory)
    }

    @Test
    fun `ensure fails when a file has the same name`() {
        dirs.jiudge.put("paths")
        val e = assertThrows(JiudgeException::class.java) { JiudgeDirs.ensure(JiudgeDirs.paths()) }
        assertEquals(ErrorCode.DIR_CREATE_FAILED, e.code)
    }

    @Test
    fun `displayPath uses the wording shown to users`() {
        assertEquals("文件／Jiudge", JiudgeDirs.displayPath(null))
        assertEquals("文件／Jiudge", JiudgeDirs.displayPath(JiudgeDirs.root()))
        assertEquals("文件／Jiudge／exports／玉山.gpx", JiudgeDirs.displayPath(File(JiudgeDirs.exports(), "玉山.gpx")))
    }

    @Test
    fun `recording id uses the local time and avoids existing folders`() {
        val zone = ZoneId.of("Asia/Taipei")
        val first = RecordingId.create(1_766_112_000_000L, JiudgeDirs.photos(), zone, Random(1))
        assertTrue(first, first.matches(Regex("20251219-104000-[0-9a-f]{4}")))
        assertFalse(JiudgeDirs.photos().exists())
        JiudgeDirs.ensure(File(JiudgeDirs.photos(), first))
        assertNotEquals(first, RecordingId.create(1_766_112_000_000L, JiudgeDirs.photos(), zone, Random(1)))
    }

    @Test
    fun `media scan without a context does nothing`() {
        MediaScan.notify(File(JiudgeDirs.exports(), "玉山.gpx"))
    }
}
