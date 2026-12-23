package io.github.nexgus.jiudge.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.IOException

class SafeWriteTest {
    @get:Rule
    val dirs = StorageRule()

    private fun names(dir: File = dirs.app): List<String> = dir.list().orEmpty().sorted()

    @Test
    fun `creates the folder and leaves only the target`() {
        val target = File(dirs.app, "a/b/x.json")
        SafeWrite.write(target) { it.write("new".toByteArray()) }
        assertEquals("new", target.readText())
        assertEquals(listOf("x.json"), names(target.parentFile!!))
    }

    @Test
    fun `replaces the target even when the body closes the stream`() {
        val target = dirs.app.put("x.json", "a longer old content")
        SafeWrite.write(target) { out -> out.bufferedWriter().use { it.write("new") } }
        assertEquals("new", target.readText())
        assertEquals(listOf("x.json"), names())
    }

    @Test
    fun `the temporary name is recognised and lies beside the target`() {
        val target = File(dirs.app, "上山-1766112000000.jsonl")
        SafeWrite.write(target) {
            val temp = names().single()
            assertTrue(temp, temp.matches(Regex("""\.上山-1766112000000\.jsonl\.[0-9a-f]{8}\.tmp""")))
            assertTrue(SafeWrite.isTempName(temp))
        }
    }

    @Test
    fun `isTempName needs both the leading dot and the suffix`() {
        assertFalse(SafeWrite.isTempName("x.tmp"))
        assertFalse(SafeWrite.isTempName(".recording-1.jsonl"))
    }

    @Test
    fun `a failure while writing keeps the target and removes the temporary file`() {
        val target = dirs.app.put("x.json", "old")
        val e =
            assertThrows(JiudgeException::class.java) {
                SafeWrite.write(target) {
                    it.write("half".toByteArray())
                    throw IOException("disk")
                }
            }
        assertEquals(ErrorCode.IO_ERROR, e.code)
        assertEquals("old", target.readText())
        assertEquals(listOf("x.json"), names())
    }

    @Test
    fun `exceptions other than IO failures pass through unchanged`() {
        val failure = IllegalStateException()
        val thrown =
            assertThrows(IllegalStateException::class.java) {
                SafeWrite.write(File(dirs.app, "x.json")) { throw failure }
            }
        assertSame(failure, thrown)
        assertEquals(emptyList<String>(), names())
    }

    @Test
    fun `a failed rename keeps the target and removes the temporary file`() {
        dirs.app.put("target/child")
        val e = assertThrows(JiudgeException::class.java) { SafeWrite.write(File(dirs.app, "target")) {} }
        assertEquals(ErrorCode.IO_ERROR, e.code)
        assertEquals(listOf("target"), names())
        assertTrue(dirs.app.has("target/child"))
    }

    @Test
    fun `a folder that cannot be created is reported as such`() {
        dirs.app.put("file")
        val e = assertThrows(JiudgeException::class.java) { SafeWrite.write(File(dirs.app, "file/x.json")) {} }
        assertEquals(ErrorCode.DIR_CREATE_FAILED, e.code)
    }

    @Test
    fun `errno decides the error code`() {
        assertEquals(ErrorCode.NO_SPACE, SafeWrite.codeOf(28))
        assertEquals(ErrorCode.NO_ACCESS, SafeWrite.codeOf(13))
        assertEquals(ErrorCode.NO_ACCESS, SafeWrite.codeOf(1))
        assertEquals(ErrorCode.IO_ERROR, SafeWrite.codeOf(5))
        assertEquals(ErrorCode.IO_ERROR, SafeWrite.codeOf(null))
    }

    @Test
    fun `an error code thrown by the body is kept`() {
        val e =
            assertThrows(JiudgeException::class.java) {
                SafeWrite.write(File(dirs.app, "x")) { throw JiudgeException(ErrorCode.NO_SPACE) }
            }
        assertEquals(ErrorCode.NO_SPACE, e.code)
    }
}
