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
}
