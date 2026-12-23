package io.github.nexgus.jiudge.core.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartTicksTest {
    @Test
    fun `elevation axis ends at the multiples of the step around the route`() {
        // 高 300 px 容納 6 格, 間距 100 m 時共 5 格.
        assertEquals(ElevationAxis(3000.0, 3500.0, 100.0), ChartTicks.elevation(3010.0, 3427.0, 0.0, 300f, 48f))
        // 高 200 px 只容納 4 格.
        assertEquals(ElevationAxis(3000.0, 3600.0, 200.0), ChartTicks.elevation(3010.0, 3427.0, 0.0, 200f, 48f))
    }

    @Test
    fun `elevation range grows on both sides up to the required one`() {
        val axis = ChartTicks.elevation(100.0, 110.0, 200.0, 300f, 48f)

        assertEquals(ElevationAxis(0.0, 250.0, 50.0), axis)
    }

    @Test
    fun `flat route and low chart still have a range`() {
        assertEquals(ElevationAxis(100.0, 101.0, 1.0), ChartTicks.elevation(100.0, 100.0, 0.0, 300f, 48f))
        val low = ChartTicks.elevation(-20.0, 900.0, 0.0, 30f, 48f)
        assertTrue(low.low <= -20 && low.high >= 900)
    }

    @Test
    fun `distance ticks take the smallest step that is wide enough`() {
        // 每 1 km 為 30 px, 2 km 為 60 px.
        assertEquals(listOf("0 km", "2 km", "4 km", "6 km", "8 km", "10 km"), distance(0.0, 10_000.0))
        assertEquals(listOf("0.0 km", "0.5 km", "1.0 km", "1.5 km"), distance(0.0, 1900.0))
        assertEquals(listOf("0 m", "200 m", "400 m", "600 m", "800 m"), distance(0.0, 900.0))
    }

    @Test
    fun `ticks of a zoomed range start at a multiple of the step`() {
        assertEquals(listOf("12.35 km", "12.40 km", "12.45 km", "12.50 km", "12.55 km", "12.60 km"), distance(12_310.0, 12_610.0))
    }

    @Test
    fun `time ticks fall on whole minutes and half hours`() {
        assertEquals(listOf("0:00", "0:01", "0:02", "0:03", "0:04", "0:05"), time(0, 5))
        assertEquals(listOf("0:00", "0:20", "0:40", "1:00", "1:20", "1:40"), time(0, 110))
        assertEquals(listOf("0:00", "0:30", "1:00", "1:30", "2:00", "2:30"), time(0, 170))
        assertEquals(listOf("5:00", "10:00", "15:00", "20:00"), time(61, 1300))
    }

    @Test
    fun `step grows when the labels are wider than the spacing`() {
        val ticks = ChartTicks.horizontal(Axis.DISTANCE, Viewport(0.0, 10_000.0), 300f, 48f) { 70f }

        assertEquals(listOf(0.0, 5000.0, 10_000.0), ticks.map { it.value })
    }

    @Test
    fun `route without length has no ticks`() {
        assertEquals(emptyList<String>(), distance(0.0, 0.0))
    }

    private fun distance(
        from: Double,
        to: Double,
    ) = ChartTicks.horizontal(Axis.DISTANCE, Viewport(from, to), 300f, 48f) { 10f }.map { it.label }

    private fun time(
        fromMin: Int,
        toMin: Int,
    ) = ChartTicks.horizontal(Axis.TIME, Viewport(fromMin * 60_000.0, toMin * 60_000.0), 300f, 48f) { 10f }.map { it.label }
}
