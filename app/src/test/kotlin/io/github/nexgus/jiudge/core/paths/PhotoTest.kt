package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.has
import io.github.nexgus.jiudge.core.storage.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PhotoTest {
    @get:Rule
    val dirs = StorageRule()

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
    fun `only the long side limits the scale and nothing is enlarged`() {
        assertEquals(0.5f, shrinkScale(3000, 4096, 2048), 1e-6f)
        assertEquals(1f, shrinkScale(2048, 1000, 2048), 0f)
        assertEquals(1f, shrinkScale(640, 480, 2048), 0f)
    }

    @Test
    fun `copies are jpg and do not take a name in use`() {
        assertEquals("PXL_1.jpg", photoCopyName("PXL_1.HEIC") { false })
        val used = setOf("PXL_1.jpg", "PXL_1-2.jpg")
        assertEquals("PXL_1-3.jpg", photoCopyName("PXL_1.jpg", used::contains))
        assertEquals("a.b.jpg", photoCopyName(".a.b.png") { false })
        assertEquals("-.jpg", photoCopyName(".jpg") { false })
    }

    @Test
    fun `listing skips temporary files and a missing folder is empty`() {
        assertEquals(emptyList<String>(), PhotoFiles.list(REC_ID))
        dirs.jiudge.put("photos/$REC_ID/b.jpg")
        dirs.jiudge.put("photos/$REC_ID/a.jpg")
        dirs.jiudge.put("photos/$REC_ID/.c.jpg.12345678.tmp")
        assertEquals(listOf("a.jpg", "b.jpg"), PhotoFiles.list(REC_ID))
        PhotoFiles.removeAll(REC_ID)
        assertFalse(dirs.jiudge.has("photos/$REC_ID"))
    }

    @Test
    fun `removing the last photo removes the folder`() {
        dirs.jiudge.put("photos/$REC_ID/a.jpg")
        dirs.jiudge.put("photos/$REC_ID/b.jpg")
        PhotoFiles.remove(REC_ID, "a.jpg")
        assertTrue(dirs.jiudge.has("photos/$REC_ID/b.jpg"))
        PhotoFiles.remove(REC_ID, "b.jpg")
        assertFalse(dirs.jiudge.has("photos/$REC_ID"))
    }

    @Test
    fun `an id that is not a recording id never reaches the file system`() {
        dirs.jiudge.put("paths/a.jsonl")
        for (id in listOf("", ".", "../paths")) {
            assertThrows(IllegalArgumentException::class.java) { PhotoFiles.removeAll(id) }
        }
        assertTrue(dirs.jiudge.has("paths/a.jsonl"))
    }
}
