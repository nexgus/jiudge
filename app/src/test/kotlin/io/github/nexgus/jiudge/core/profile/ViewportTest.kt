package io.github.nexgus.jiudge.core.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewportTest {
    private val full = Viewport(0.0, 10_000.0)

    @Test
    fun `zooming keeps the position under the fingers`() {
        assertViewport(1000.0, 6000.0, full.zoomed(2f, at = 0.2f))
    }

    @Test
    fun `moving both fingers pans by the same distance`() {
        assertViewport(3000.0, 5000.0, Viewport(4000.0, 6000.0).moved(1f, 0.25f, 0.75f, full, 300.0))
    }

    @Test
    fun `range stays within the whole route`() {
        assertViewport(0.0, 2000.0, Viewport(500.0, 2500.0).moved(1f, 0f, 1f, full, 300.0))
        assertViewport(8000.0, 10_000.0, Viewport(7500.0, 9500.0).moved(1f, 1f, 0f, full, 300.0))
        assertViewport(0.0, 10_000.0, Viewport(4000.0, 6000.0).zoomed(0.01f, at = 0.5f))
    }

    @Test
    fun `range is no narrower than the minimum`() {
        assertViewport(4850.0, 5150.0, full.zoomed(1000f, at = 0.5f))
    }

    @Test
    fun `route shorter than the minimum always shows in full`() {
        val short = Viewport(0.0, 150.0)
        assertViewport(0.0, 150.0, short.moved(5f, 0.5f, 0.1f, short, 300.0))
        val empty = Viewport(0.0, 0.0)
        assertViewport(0.0, 0.0, empty.moved(5f, 0.5f, 0.1f, empty, 300.0))
    }

    private fun Viewport.zoomed(
        zoom: Float,
        at: Float,
    ) = moved(zoom, at, at, full, 300.0)

    private fun assertViewport(
        start: Double,
        end: Double,
        actual: Viewport,
    ) {
        assertEquals(start, actual.start, 0.01)
        assertEquals(end, actual.end, 0.01)
    }
}
