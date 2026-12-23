package io.github.nexgus.jiudge.core.storage

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.ZoneId
import kotlin.random.Random

class LegacyRecordingTest {
    @get:Rule
    val dirs = StorageRule()

    private val start = 1_766_112_000_000L
    private val zone = ZoneId.of("Asia/Taipei")

    private fun convert() = LegacyRecording.convert(dirs.jiudge, AppPaths.journal, zone, Random(1))

    private fun install(
        createdAt: Long,
        vararg lines: String,
        age: Int = 0,
    ) = LegacyFixture.installRecording(dirs.jiudge, createdAt, lines.joinToString("") { "$it\n" }, age)

    private fun journal() = AppPaths.journal.readLines()

    private fun journalHeader() = JSONObject(journal().first())

    private fun remaining() =
        JiudgeDirs
            .paths()
            .list()
            .orEmpty()
            .sorted()

    @Test
    fun `a recording becomes a journal with one section`() {
        val points = listOf(LegacyFixture.point(start + 1_000), LegacyFixture.point(start + 2_000, "net"))
        install(start, LegacyFixture.header(start), *points.toTypedArray())
        dirs.jiudge.put("paths/上山-1.jsonl")
        assertTrue(convert())

        val header = journalHeader()
        assertEquals(setOf("v", "name", "origin", "recId", "startedAt"), header.keys().asSequence().toSet())
        assertEquals(3, header.getInt("v"))
        assertEquals("2025-12-19 上午", header.getString("name"))
        assertEquals("jiudge", header.getString("origin"))
        assertEquals(start, header.getLong("startedAt"))
        assertTrue(header.getString("recId").matches(Regex("20251219-104000-[0-9a-f]{4}")))
        assertEquals("sec", JSONObject(journal()[1]).getString("k"))
        assertEquals(points, journal().drop(2))
        assertTrue(AppPaths.journal.readText().endsWith("\n"))
        assertEquals(listOf("上山-1.jsonl"), remaining())
    }

    @Test
    fun `an incomplete last line is dropped`() {
        val point = LegacyFixture.point(start + 1_000)
        val torn = LegacyFixture.point(start + 2_000).dropLast(5)
        LegacyFixture.installRecording(dirs.jiudge, start, "${LegacyFixture.header(start)}\n$point\n$torn")
        assertTrue(convert())
        assertEquals(listOf(point), journal().drop(2))
    }

    @Test
    fun `a recording without any point is converted`() {
        install(start, LegacyFixture.header(start))
        assertTrue(convert())
        assertEquals(2, journal().size)
    }

    @Test
    fun `the most recently modified file wins and all are deleted`() {
        install(start, LegacyFixture.header(start), age = 1)
        install(start - 9_000, LegacyFixture.header(start - 9_000, "接續"), age = 0)
        install(start + 9_000, LegacyFixture.header(start + 9_000), age = 2)
        assertTrue(convert())
        assertEquals("接續", journalHeader().getString("name"))
        assertEquals(start - 9_000, journalHeader().getLong("startedAt"))
        assertEquals(emptyList<String>(), remaining())
    }

    @Test
    fun `files with an invalid header are passed over`() {
        install(start + 1, """{"v":2,"name":"half""", age = 0)
        install(start + 2, LegacyFixture.point(start), LegacyFixture.header(start), age = 1)
        install(start + 3, """{"v":2,"name":"x","createdAt":0}""", age = 2)
        install(start + 4, """{"v":4,"name":"x","createdAt":$start}""", age = 3)
        install(start, """{"v":1,"type":"track","name":"valid","createdAt":$start,"app":"jiudge"}""", age = 4)
        assertTrue(convert())
        assertEquals("valid", journalHeader().getString("name"))
        assertEquals(emptyList<String>(), remaining())
    }

    @Test
    fun `nothing is deleted when every header is invalid`() {
        install(start, "")
        install(start + 1, "{}")
        assertFalse(convert())
        assertFalse(AppPaths.journal.exists())
        assertEquals(2, remaining().size)
    }

    @Test
    fun `an existing journal is kept together with the old files`() {
        install(start, LegacyFixture.header(start))
        dirs.app.put("recording/journal.jsonl", "current")
        assertFalse(convert())
        assertEquals("current", AppPaths.journal.readText())
        assertEquals(1, remaining().size)
    }

    @Test
    fun `the old files are deleted when the journal was converted from one of them`() {
        val text = "${LegacyFixture.header(start)}\n${LegacyFixture.point(start + 1_000)}\n"
        LegacyFixture.installRecording(dirs.jiudge, start, text)
        assertTrue(convert())
        val converted = AppPaths.journal.readText()
        LegacyFixture.installRecording(dirs.jiudge, start, text)
        install(start - 9_000, LegacyFixture.header(start - 9_000), age = 1)
        assertFalse(convert())
        assertEquals(converted, AppPaths.journal.readText())
        assertEquals(emptyList<String>(), remaining())
    }

    @Test
    fun `the old files are kept when the journal cannot be written`() {
        install(start, LegacyFixture.header(start))
        dirs.app.put("recording", "a file in the way")
        assertThrows(JiudgeException::class.java) { convert() }
        assertEquals(1, remaining().size)
    }

    @Test
    fun `no old recording`() {
        assertFalse(convert())
        assertFalse(File(dirs.app, "recording").exists())
        assertFalse(JiudgeDirs.paths().exists())
    }
}
