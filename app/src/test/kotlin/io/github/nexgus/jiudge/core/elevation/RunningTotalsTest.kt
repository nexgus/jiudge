package io.github.nexgus.jiudge.core.elevation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RunningTotalsTest {
    @Test
    fun `totals after each point equal those of the whole route`() {
        val parts = listOf(winding(120), winding(90).reversed(), north(0), winding(60))
        val totals = RunningTotals(::bumpy)
        parts.forEachIndexed { i, part ->
            totals.startPart()
            part.forEachIndexed { k, point ->
                totals.add(point)
                val whole = TraceStatsCalculator.compute(parts.take(i) + listOf(part.take(k + 1)), null, null, ::bumpy)
                assertEquals(whole.distanceM, totals.distanceM, 0.0)
                assertEquals(whole.ascentM!!, totals.ascentM!!, 0.0)
            }
        }
    }

    @Test
    fun `end of the route counts only while it is the end`() {
        // 40 m 處高 12 m, 但 30 與 60 m 處的取樣點皆在 10 m 以下.
        val totals = RunningTotals(terrain(0 to 0, 30 to 0, 40 to 12, 50 to 0, 60 to 0))
        north(0, 40).forEach(totals::add)
        assertEquals(12.0, totals.ascentM!!, 0.01)

        totals.add(north(60.0))
        assertEquals(0.0, totals.ascentM!!, 0.0)
    }

    @Test
    fun `ascent is null only while every elevation is unreadable`() {
        val totals = RunningTotals(terrain(0 to 0, 100 to 100).except(-1.0..70.0, Elevation.Unreadable))
        assertEquals(0.0, totals.ascentM!!, 0.0)
        north(0, 50).forEach(totals::add)
        assertNull(totals.ascentM)
        totals.startPart()
        assertNull(totals.ascentM)

        totals.add(north(90.0))
        assertEquals(0.0, totals.ascentM!!, 0.0)
    }
}
