package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.paths.TraceCodec.Header
import io.github.nexgus.jiudge.core.paths.TraceCodec.Record
import io.github.nexgus.jiudge.core.paths.TrackPoint
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.has
import io.github.nexgus.jiudge.core.storage.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.RandomAccessFile

class RecordingJournalTest {
    @get:Rule
    val dirs = StorageRule()

    private var writing: ((RandomAccessFile, ByteArray) -> Unit)? = null
    private val header = Header(name = "a", origin = "jiudge", startedAt = T0)
    private val headerLine = """{"v":3,"name":"a","startedAt":$T0}"""

    private fun journal() = RecordingJournal { file, bytes -> writing?.invoke(file, bytes) ?: file.write(bytes) }

    private fun point(second: Int) = Record.Point(TrackPoint(24.0, 121.0, T0 + second))

    private fun install(text: String) = dirs.app.put("recording/journal.jsonl", text)

    private fun restore(revs: Map<String, String> = emptyMap()) = journal().restore { file, rev -> file.takeIf { revs[it] == rev } }

    private fun records(): List<Record> = (restore() as RecordingJournal.Restored.Unfinished).content.records

    /** 每行的種類. */
    private fun kinds(): List<String> =
        AppPaths.journal
            .readText()
            .removeSuffix("\n")
            .lines()
            .drop(1)
            .map { it.substringAfter("\"k\":\"").substringBefore('"') }

    @Test
    fun `each append is on disk at once`() {
        val journal = RecordingJournal()
        journal.create(header, listOf(Record.Section))
        journal.append(point(1))
        assertEquals(listOf(Record.Section, point(1)), records())
        journal.append(listOf(point(2), point(3)))
        assertEquals(listOf(Record.Section, point(1), point(2), point(3)), records())
        assertTrue(AppPaths.journal.readText().endsWith("}\n"))
    }

    @Test
    fun `failed lines are kept and written first, exactly once`() {
        val failures =
            listOf<(RandomAccessFile, ByteArray) -> Unit>(
                { _, _ -> throw JiudgeException(ErrorCode.NO_SPACE) },
                { file, bytes ->
                    file.write(bytes, 0, bytes.size / 2)
                    throw JiudgeException(ErrorCode.NO_SPACE)
                },
                { file, bytes ->
                    file.write(bytes)
                    throw JiudgeException(ErrorCode.IO_ERROR)
                },
            )
        for (failure in failures) {
            val journal = journal()
            journal.create(header, listOf(Record.Section))
            journal.append(point(1))
            writing = failure
            assertThrows(JiudgeException::class.java) { journal.append(point(2)) }
            assertThrows(JiudgeException::class.java) { journal.append(Record.SectionEnd(T0 + 3)) }
            assertThrows(JiudgeException::class.java) { journal.beginSection() }
            assertThrows(JiudgeException::class.java) { journal.commit("x.jsonl", "00000000") }
            assertThrows(JiudgeException::class.java) { journal.changePhoto(Record.PhotoRemoved(PhotoKey("a.jpg", T0))) }
            writing = null
            journal.beginSection()
            journal.append(point(4))
            assertEquals(listOf("sec", "pt", "pt", "end", "sec", "pt"), kinds())
            assertEquals(listOf(point(1), point(2), point(4)), records().filterIsInstance<Record.Point>())
        }
    }

    @Test
    fun `a change of a photo is written after the lines that failed before it`() {
        val photo = PhotoKey("a.jpg", T0)
        val journal = journal()
        journal.create(header, listOf(Record.Section))
        writing = { _, _ -> throw JiudgeException(ErrorCode.NO_SPACE) }
        assertThrows(JiudgeException::class.java) { journal.append(listOf(point(1), Record.Photo(photo))) }
        writing = null
        journal.changePhoto(Record.Photo(photo, "描述"))
        journal.changePhoto(Record.PhotoRemoved(photo))
        val expected = listOf(Record.Section, point(1), Record.Photo(photo), Record.Photo(photo, "描述"), Record.PhotoRemoved(photo))
        assertEquals(expected, records())
    }

    @Test
    fun `a shorter retry leaves nothing of the failed write`() {
        val journal = journal()
        journal.create(header, listOf(Record.Section))
        writing = { file, bytes ->
            file.write(bytes)
            throw JiudgeException(ErrorCode.IO_ERROR)
        }
        assertThrows(JiudgeException::class.java) { journal.commit("a-long-file-name.jsonl", "00000000") }
        writing = null
        journal.beginSection()
        assertEquals(listOf("sec", "sec"), kinds())
    }

    @Test
    fun `no journal is nothing to restore`() = assertEquals(RecordingJournal.Restored.Nothing, restore())

    @Test
    fun `an incomplete last line is dropped and separated from the next`() {
        install("$headerLine\n{\"k\":\"sec\"}\n{\"k\":\"pt\",\"lat\":24.0,\"lon\":121.0,\"t\":17661")
        val journal = journal()
        assertEquals(listOf(Record.Section), (journal.restore { _, _ -> null } as RecordingJournal.Restored.Unfinished).content.records)
        journal.append(point(5))
        assertEquals(listOf(Record.Section, point(5)), records())
    }

    @Test
    fun `a complete last line without a newline is kept`() {
        install("$headerLine\n{\"k\":\"sec\"}\n{\"k\":\"pt\",\"lat\":24.0,\"lon\":121.0,\"t\":${T0 + 4}}")
        val journal = journal()
        journal.restore { _, _ -> null }
        journal.append(point(5))
        assertEquals(listOf(Record.Section, point(4), point(5)), records())
    }

    @Test
    fun `a commit counts only when it is last and the file has its version`() {
        val commit = """{"k":"commit","file":"a.jsonl","rev":"0a0a0a0a"}"""
        install("$headerLine\n{\"k\":\"sec\"}\n$commit\n")
        assertEquals(RecordingJournal.Restored.Saved(null, null, "a.jsonl"), restore(mapOf("a.jsonl" to "0a0a0a0a")))
        assertTrue(restore(mapOf("a.jsonl" to "0b0b0b0b")) is RecordingJournal.Restored.Unfinished)
        assertTrue(restore() is RecordingJournal.Restored.Unfinished)

        install("$headerLine\n{\"k\":\"sec\"}\n$commit\n{\"k\":\"end\",\"t\":$T0}\n")
        assertTrue(restore(mapOf("a.jsonl" to "0a0a0a0a")) is RecordingJournal.Restored.Unfinished)
    }

    @Test
    fun `optional header fields may be missing`() {
        install("""{"v":3,"name":"","startedAt":$T0}""")
        assertEquals(emptyList<Record>(), records())
    }

    @Test
    fun `an invalid journal is set aside and replaces the previous one`() {
        for (bad in listOf(
            "",
            "garbage",
            headerLine.replace("\"v\":3", "\"v\":6"),
            headerLine.replace("startedAt", "x"),
        )) {
            install(bad)
            assertEquals(RecordingJournal.Restored.Broken, restore())
            assertFalse(dirs.app.has("recording/journal.jsonl"))
            assertEquals(bad, AppPaths.brokenJournal.readText())
        }
    }

    @Test
    fun `a journal that cannot be deleted is not restored in the same process`() {
        val journal = journal()
        journal.create(header, listOf(Record.Section))
        val dir = AppPaths.journal.parentFile!!
        dir.setWritable(false)
        try {
            journal.delete()
            assertTrue(AppPaths.journal.exists())
            assertEquals(RecordingJournal.Restored.Nothing, restore())
        } finally {
            dir.setWritable(true)
        }
        // 之後以相同的時刻開始的錄製仍可恢復.
        journal().create(header, listOf(Record.Section))
        assertEquals(listOf(Record.Section), records())
    }
}
