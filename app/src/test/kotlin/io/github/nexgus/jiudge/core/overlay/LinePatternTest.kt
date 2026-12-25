package io.github.nexgus.jiudge.core.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle

class LinePatternTest {
    private val screen = Rectangle(0.0, 0.0, 400.0, 800.0)

    @Test
    fun `dots start at the recorded point`() {
        val dots = dotsAlong(Point(10.0, 10.0), Point(28.0, 10.0), 6.0, screen)
        assertEquals(listOf(10f, 10f, 16f, 10f, 22f, 10f, 28f, 10f), dots.toList())
        assertEquals(0, dotsAlong(Point(10.0, 10.0), Point(10.0, 10.0), 6.0, screen).size)
    }

    @Test
    fun `dots outside the screen are left out without shifting the others`() {
        val dots = dotsAlong(Point(-60_000.0, 300.0), Point(60_000.0, 300.0), 6.0, screen)
        assertTrue(dots.size in 2 * 66..2 * 68)
        assertEquals(0.0, (dots[0] + 60_000.0) % 6, 1e-3)
        assertEquals(0, dotsAlong(Point(-100.0, -10.0), Point(500.0, -10.0), 6.0, screen).size)
    }
}
