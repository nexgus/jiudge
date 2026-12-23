package io.github.nexgus.jiudge.core.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle

class LinePatternTest {
    private val plan = checkNotNull(PathStyleKind.PLAN.banding)
    private val screen = Rectangle(0.0, 0.0, 400.0, 800.0)

    @Test
    fun `dark bands are centred on every period`() {
        assertEquals(listOf(0.0 to 11.0, 21.0 to 43.0, 53.0 to 75.0), darkRanges(0.0, 80.0, plan))
    }

    @Test
    fun `dark bands do not shift when only a stretch is drawn`() {
        assertEquals(listOf(30.0 to 43.0, 53.0 to 60.0), darkRanges(30.0, 60.0, plan))
        assertEquals(emptyList<Pair<Double, Double>>(), darkRanges(44.0, 52.0, plan))
        assertEquals(listOf(-2.0 to 11.0), darkRanges(-2.0, 12.0, plan))
    }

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
