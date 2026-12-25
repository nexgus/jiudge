package io.github.nexgus.jiudge.service.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoCaptionTest {
    /** 全形字寬為字級, 其餘為一半. */
    private fun width(
        text: String,
        size: Int,
    ): Float = text.sumOf { if (it.code < 0x2000) 0.5 else 1.0 }.toFloat() * size

    private fun captionOf(description: String?) = PhotoCaption.of(description, ::width)

    @Test
    fun `a photo without a description uses the whole frame`() {
        val caption = captionOf(null)
        assertTrue(caption.lines.isEmpty())
        assertEquals(1_920.0, caption.photoHeight, 0.0)
    }

    @Test
    fun `one line holds 21 full width characters`() {
        assertEquals(listOf("字".repeat(21)), captionOf("字".repeat(21)).lines)
        val caption = captionOf("字".repeat(22))
        assertEquals(listOf(21, 1), caption.lines.map { it.length })
        assertEquals(1_800.0 - 2 * 62, caption.top, 0.0)
    }

    @Test
    fun `60 full width characters take three lines and leave a 3 to 4 photo at full width`() {
        val caption = captionOf("字".repeat(60))
        assertEquals(listOf(21, 21, 18), caption.lines.map { it.length })
        assertEquals(44, caption.textSize)
        assertEquals(1_574.0, caption.photoHeight, 0.0)
        assertEquals(1_080 to 1_440, fittedSize(1_200, 1_600, caption.photoHeight))
    }

    @Test
    fun `text that needs more than three lines becomes smaller and is never cut`() {
        val wide = List(12) { "山".repeat(1) + "W".repeat(15) }.joinToString(" ")
        val caption = captionOf(wide)
        assertTrue(caption.textSize < 44)
        assertEquals(0, caption.textSize % 2)
        assertTrue(caption.lines.size <= 3)
        assertEquals(wide.replace(" ", ""), caption.lines.joinToString("").replace(" ", ""))
        assertTrue(caption.lines.all { width(it, caption.textSize) <= PhotoCaption.MAX_WIDTH })
        // 行高隨字級等比例縮小.
        assertEquals(1_800 - caption.lines.size * 62.0 * caption.textSize / 44, caption.top, 1e-9)
    }

    @Test
    fun `punctuation does not start a line and words are not split`() {
        val punctuated = captionOf("字".repeat(21) + "，" + "字".repeat(3)).lines
        assertEquals(listOf("字".repeat(20), "字，字字字"), punctuated)
        assertEquals(listOf("字".repeat(20), "Datun Peak"), captionOf("字".repeat(20) + "Datun Peak").lines)
    }

    @Test
    fun `a word longer than a line is split between characters`() {
        val word = "a".repeat(60)
        val lines = captionOf(word).lines
        assertEquals(word, lines.joinToString(""))
        assertEquals(listOf(42, 18), lines.map { it.length })
    }

    @Test
    fun `photos are fitted without cropping`() {
        assertEquals(1_080 to 810, fittedSize(1_600, 1_200, 1_920.0))
        assertEquals(1_080 to 1_920, fittedSize(900, 1_600, 1_920.0))
        assertEquals(885 to 1_574, fittedSize(900, 1_600, 1_574.0))
    }
}
