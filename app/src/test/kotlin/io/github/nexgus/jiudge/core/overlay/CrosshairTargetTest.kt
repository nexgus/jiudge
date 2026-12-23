package io.github.nexgus.jiudge.core.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrosshairTargetTest {
    private val points = listOf(ground(0.0, 0.0), ground(100.0, 0.0), ground(100.0, 100.0))
    private val segments = listOf(walk(0.0 to 0.0, 100.0 to 0.0), walk(100.0 to 0.0, 100.0 to 100.0))

    private fun at(
        east: Double,
        north: Double,
    ) = crosshairTarget(ground(east, north), 5.0, points, segments)

    @Test
    fun `the tolerance is two millimetres on the screen`() {
        // 254 dpi 時 2 mm 為 20 像素.
        assertEquals(30.0, crosshairToleranceM(metersPerPixel = 1.5, xdpi = 254f), 1e-9)
    }

    @Test
    fun `a point wins over the path`() {
        assertEquals(CrosshairTarget.OnPoint(1), at(96.0, 0.0))
        assertEquals(CrosshairTarget.OnPoint(2), at(103.0, 103.0))
    }

    @Test
    fun `the nearest of several points is hit and the later one when they coincide`() {
        val near = listOf(ground(0.0, 0.0), ground(4.0, 0.0), ground(0.0, 0.0))
        assertEquals(CrosshairTarget.OnPoint(1), crosshairTarget(ground(3.0, 0.0), 5.0, near, emptyList()))
        assertEquals(CrosshairTarget.OnPoint(2), crosshairTarget(ground(1.0, 0.0), 5.0, near, emptyList()))
    }

    @Test
    fun `the path is hit at the nearest place`() {
        val target = at(50.0, 4.0) as CrosshairTarget.OnSegment
        assertEquals(0, target.index)
        assertEquals(50.0, target.at.alongM, 0.1)
        assertEquals(4.0, target.at.distanceM, 0.1)
    }

    @Test
    fun `nothing is hit beyond the tolerance`() {
        assertNull(at(50.0, 6.0))
        assertNull(crosshairTarget(ground(0.0, 0.0), 5.0, emptyList(), emptyList()))
    }

    @Test
    fun `where the path repeats the last pass is hit`() {
        val out = walk(0.0 to 0.0, 200.0 to 0.0)
        val within = crosshairTarget(ground(100.0, 0.5), 5.0, emptyList(), listOf(out + out.reversed())) as CrosshairTarget.OnSegment
        assertEquals(300.0, within.at.alongM, 0.5)
        val across = crosshairTarget(ground(100.0, 0.0), 5.0, emptyList(), listOf(out, out.reversed())) as CrosshairTarget.OnSegment
        assertEquals(1, across.index)
        assertTrue(across.at.distanceM < 0.5)
    }
}
