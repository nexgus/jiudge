package io.github.nexgus.jiudge.core.photos

import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

class PhotoReaderTest {
    @get:Rule
    val dir = TemporaryFolder()

    private val photo = AlbumPhoto(PhotoKey("a.jpg", 1), 1, 1)

    /** 2 x 3 的圖, 以 (x, y) 變換後, 各像素的位置. */
    private fun turned(orientation: Int): List<String> {
        val upright = Upright.of(orientation)
        var rows = listOf("ab", "cd", "ef")
        repeat(upright.degrees / 90) { rows = rows[0].indices.map { x -> rows.reversed().map { it[x] }.joinToString("") } }
        return if (upright.mirrored) rows.map { it.reversed() } else rows
    }

    @Test
    fun `each exif orientation is undone`() {
        // 預期的結果依 EXIF 對各方向的定義, 即第 0 列與第 0 行在正立的影像中所在的邊.
        assertEquals(listOf("ab", "cd", "ef"), turned(1))
        assertEquals(listOf("ba", "dc", "fe"), turned(2))
        assertEquals(listOf("fe", "dc", "ba"), turned(3))
        assertEquals(listOf("ef", "cd", "ab"), turned(4))
        assertEquals(listOf("ace", "bdf"), turned(5))
        assertEquals(listOf("eca", "fdb"), turned(6))
        assertEquals(listOf("fdb", "eca"), turned(7))
        assertEquals(listOf("bdf", "ace"), turned(8))
        assertEquals(listOf("ab", "cd", "ef"), turned(0))
    }

    @Test
    fun `decoding never goes below the wanted size`() {
        assertEquals(1, sampleSize(4080, 2048))
        assertEquals(2, sampleSize(4096, 2048))
        assertEquals(2, sampleSize(8160, 2048))
        assertEquals(4, sampleSize(16320, 2048))
        assertEquals(1, sampleSize(100, 2048))
        assertEquals(1, sampleSize(-1, 2048))
    }

    @Test
    fun `a copy is the same byte for byte`() {
        val bytes = ByteArray(200_000) { (it * 31).toByte() }
        val target = dir.root.resolve("copy")
        PhotoReader({ true }) { bytes.inputStream() }.copyTo(photo, target)
        assertArrayEquals(bytes, target.readBytes())
    }

    private fun errorOf(
        hasAccess: Boolean = true,
        target: File = dir.root.resolve("copy"),
        open: () -> InputStream?,
    ): ErrorCode {
        val e = assertThrows(JiudgeException::class.java) { PhotoReader({ hasAccess }) { open() }.copyTo(photo, target) }
        assertFalse(target.isFile)
        return e.code
    }

    @Test
    fun `a photo that cannot be read is told apart by its reason`() {
        assertEquals(ErrorCode.NOT_FOUND, errorOf { throw FileNotFoundException() })
        assertEquals(ErrorCode.NOT_FOUND, errorOf { null })
        assertEquals(ErrorCode.NO_ACCESS, errorOf(hasAccess = false) { throw FileNotFoundException() })
        assertEquals(ErrorCode.NO_ACCESS, errorOf(hasAccess = false) { throw SecurityException() })
        assertEquals(ErrorCode.SOURCE_UNREADABLE, errorOf { throw IllegalStateException() })
        assertEquals(
            ErrorCode.SOURCE_UNREADABLE,
            errorOf {
                object : InputStream() {
                    override fun read(): Int = throw IOException("disk")
                }
            },
        )
    }

    @Test
    fun `a copy that cannot be written is not mistaken for an unreadable photo`() {
        assertEquals(ErrorCode.IO_ERROR, errorOf(target = dir.root.resolve("missing/copy")) { "x".byteInputStream() })
    }
}
