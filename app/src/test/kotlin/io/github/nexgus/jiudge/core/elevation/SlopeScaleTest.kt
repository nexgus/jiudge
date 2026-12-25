package io.github.nexgus.jiudge.core.elevation

import org.junit.Assert.assertEquals
import org.junit.Test

class SlopeScaleTest {
    @Test
    fun `bounds belong to the steeper class on both sides`() {
        val expected =
            listOf(
                16f to SlopeClass.STEEP_UP,
                15.99f to SlopeClass.UP,
                4f to SlopeClass.UP,
                3.99f to SlopeClass.GENTLE,
                0f to SlopeClass.GENTLE,
                -3.99f to SlopeClass.GENTLE,
                -4f to SlopeClass.DOWN,
                -15.99f to SlopeClass.DOWN,
                -16f to SlopeClass.STEEP_DOWN,
            )
        assertEquals(expected, expected.map { (slope, _) -> slope to SlopeScale.classOf(slope) })
    }

    @Test
    fun `colors match UX table 3-4`() {
        val expected = listOf(0xFF8D2A0E, 0xFFE65100, 0xFF8A8F94, 0xFF2F6FDB, 0xFF1A237E).map { it.toInt() }
        assertEquals(expected, SlopeClass.entries.map(SlopeScale::color))
    }
}
