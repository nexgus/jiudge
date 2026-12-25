package io.github.nexgus.jiudge.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class JiudgeDirsTest {
    @get:Rule
    val dirs = StorageRule()

    @Test
    fun `reading the locations does not create the folders`() {
        assertEquals(File(dirs.jiudge, "plans"), JiudgeDirs.plans())
        assertEquals(File(dirs.jiudge, "tracks"), JiudgeDirs.tracks())
        assertEquals(File(dirs.jiudge, "paths"), JiudgeDirs.paths())
        assertEquals(File(dirs.jiudge, "photos"), JiudgeDirs.legacyPhotos())
        assertEquals(File(dirs.jiudge, "exports"), JiudgeDirs.exports())
        assertEquals(0, dirs.jiudge.list()!!.size)
    }

    @Test
    fun `ensure creates missing parents and may be repeated`() {
        repeat(2) { JiudgeDirs.ensure(File(dirs.jiudge, "exports/id")) }
        assertTrue(File(dirs.jiudge, "exports/id").isDirectory)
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
    fun `media scan without a context does nothing`() {
        MediaScan.notify(File(JiudgeDirs.exports(), "玉山.gpx"))
    }
}
