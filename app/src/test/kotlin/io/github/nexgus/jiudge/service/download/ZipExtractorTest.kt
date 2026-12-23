package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.put
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

class ZipExtractorTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var zip: File
    private lateinit var dir: File
    private val progress = mutableListOf<Pair<Long, Long>>()

    @Before
    fun setUp() {
        zip = File(tmp.root, "a.zip")
        dir = tmp.newFolder("target")
    }

    private fun extract(keep: (String) -> Boolean = { true }): List<ManifestFile> =
        runBlocking { ZipExtractor.extract(zip, dir, keep) { done, total -> progress += done to total } }

    private fun assertCorrupt() = assertEquals(ErrorCode.FILE_CORRUPT, assertThrows(JiudgeException::class.java) { extract() }.code)

    @Test
    fun `only the selected files are written and replace existing ones`() {
        val large = Random(1).nextBytes(200_000)
        zip.writeBytes(TestSite.zip("res/" to byteArrayOf(), "res/a.svg" to large, "b.hgt" to "b".toByteArray(), "readme" to large))
        dir.put("b.hgt", "old content")
        val files = extract { it != "readme" }
        assertEquals(listOf(ManifestFile("res/a.svg", 200_000), ManifestFile("b.hgt", 1)), files)
        assertArrayEquals(large, File(dir, "res/a.svg").readBytes())
        assertEquals("b", File(dir, "b.hgt").readText())
        assertFalse(File(dir, "readme").exists())
        assertEquals(0L to 200_001L, progress.first())
        assertEquals(200_001L to 200_001L, progress.last())
    }

    @Test
    fun `entries outside the folder are rejected`() {
        for (name in listOf("../escape", "a/../../escape", "../target-sibling/escape")) {
            zip.writeBytes(TestSite.zip(name to byteArrayOf(1)))
            assertCorrupt()
        }
        assertEquals(setOf("a.zip", "target"), tmp.root.list()!!.toSet())
    }

    @Test
    fun `a wrong checksum is corrupt and the target is not written`() {
        val bytes = TestSite.zip("a" to "content".toByteArray())
        // 中央目錄中第一個項目的 CRC 位於其起點之後 16 位元組.
        val directory =
            (0 until bytes.size).first {
                bytes
                    .copyOfRange(
                        it,
                        minOf(it + 4, bytes.size),
                    ).contentEquals(byteArrayOf(0x50, 0x4b, 1, 2))
            }
        bytes[directory + 16] = (bytes[directory + 16] + 1).toByte()
        zip.writeBytes(bytes)
        assertCorrupt()
        assertTrue(dir.list()!!.isEmpty())
    }

    @Test
    fun `a truncated or damaged archive is corrupt`() {
        val content = Random(2).nextBytes(100_000)
        val bytes = TestSite.zip("a" to content)
        zip.writeBytes(bytes.copyOf(50_000))
        assertCorrupt()
        zip.writeBytes(bytes.also { it.fill(0x55, 1_000, 60_000) })
        assertCorrupt()
        zip.writeText("not a zip")
        assertCorrupt()
        assertTrue(dir.list()!!.isEmpty())
    }

    @Test
    fun `a failed write is not reported as a corrupt archive`() {
        zip.writeBytes(TestSite.zip("sub/a" to byteArrayOf(1)))
        dir.put("sub", "a file in the way")
        assertEquals(ErrorCode.DIR_CREATE_FAILED, assertThrows(JiudgeException::class.java) { extract() }.code)
    }

    @Test
    fun `the directory gives the unpacked size of the selected files`() {
        val bytes = TestSite.zip("a.hgt" to ByteArray(5_000), "b.txt" to ByteArray(70), "山/c.hgt" to ByteArray(300))
        val end = ZipDirectory.find(bytes)!!
        val directory = bytes.copyOfRange(end.offset.toInt(), (end.offset + end.size).toInt())
        assertEquals(5_300L, ZipDirectory.unpackedSize(directory) { it.endsWith(".hgt") })
        assertEquals(300L, ZipDirectory.unpackedSize(directory) { it == "山/c.hgt" })
        assertEquals(null, ZipDirectory.unpackedSize(directory.copyOf(directory.size - 60)) { true })
        assertEquals(null, ZipDirectory.find(bytes.copyOf(bytes.size - 1)))
    }
}
