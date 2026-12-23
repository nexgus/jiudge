package io.github.nexgus.jiudge.core.overlay

import io.github.nexgus.jiudge.core.elevation.SlopeClass
import io.github.nexgus.jiudge.core.elevation.SlopeClass.DOWN
import io.github.nexgus.jiudge.core.elevation.SlopeClass.GENTLE
import io.github.nexgus.jiudge.core.elevation.SlopeClass.STEEP_UP
import io.github.nexgus.jiudge.core.elevation.SlopeClass.UP
import io.github.nexgus.jiudge.core.elevation.SlopeProfile
import io.github.nexgus.jiudge.core.elevation.SlopeSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.tan

class SlopeRunTest {
    /** 首尾相接的分段. [runs] 為長度 (m) 與坡度 (度), 坡度為 null 時沒有海拔. 1 dp 為 1 m. */
    private fun runs(vararg runs: Pair<Double, Double?>): List<SlopeRun> {
        var at = 0.0
        var elevation = 100.0
        return runs.map { (length, degrees) ->
            val next = elevation + length * tan(Math.toRadians(degrees ?: 0.0))
            val slope =
                degrees?.let {
                    io.github.nexgus.jiudge.core.elevation.SlopeScale
                        .classOf(it.toFloat())
                }
            SlopeRun(0, at, at + length, at, at + length, elevation, next, slope).also {
                at += length
                elevation = next
            }
        }
    }

    private fun List<SlopeRun>.summary(): List<Pair<SlopeClass?, Int>> = map { it.slope to Math.round(it.length).toInt() }

    @Test
    fun `runs that are long enough stay as they are`() {
        val runs = runs(24.0 to 10.0, 30.0 to 0.0, 24.0 to -10.0)
        assertEquals(listOf(UP to 24, GENTLE to 30, DOWN to 24), mergeShortRuns(runs).summary())
    }

    @Test
    fun `a short run joins the neighbour with the closer slope`() {
        val runs = runs(60.0 to 20.0, 10.0 to 12.0, 60.0 to -8.0)
        assertEquals(listOf(STEEP_UP to 70, DOWN to 60), mergeShortRuns(runs).summary())
    }

    @Test
    fun `the joined run is graded by its average slope`() {
        val merged = mergeShortRuns(runs(26.0 to 17.0, 20.0 to 5.0))
        assertEquals(listOf(UP to 46), merged.summary())
        assertEquals(11.9, merged.single().degrees, 0.1)
    }

    @Test
    fun `a joined run also joins neighbours of the same grade`() {
        val merged = mergeShortRuns(runs(40.0 to 10.0, 10.0 to 0.0, 40.0 to 9.0))
        assertEquals(listOf(UP to 90), merged.summary())
    }

    @Test
    fun `the shortest run is merged first`() {
        // 先併入 6 m 的分段, 其前方的 20 m 因此長於 24 m 而保留.
        val merged = mergeShortRuns(runs(50.0 to -10.0, 20.0 to 10.0, 6.0 to 2.0, 50.0 to -10.0))
        assertEquals(listOf(DOWN to 50, UP to 26, DOWN to 50), merged.summary())
    }

    @Test
    fun `runs never join across missing elevations`() {
        val runs = runs(40.0 to 10.0, 10.0 to null, 5.0 to 0.0, 10.0 to null, 40.0 to 10.0)
        assertEquals(listOf(UP to 40, null to 10, GENTLE to 5, null to 10, UP to 40), mergeShortRuns(runs).summary())
    }

    @Test
    fun `only runs that cannot join anything stay short`() {
        val merged = mergeShortRuns(runs(*Array(300) { (3.0 + it * 7 % 11) to (it * 37 % 50 - 25).toDouble() }))
        assertTrue(merged.all { it.length >= 24 })
        assertEquals((0 until 300).sumOf { 3.0 + it * 7 % 11 }, merged.sumOf { it.length }, 1e-6)
    }

    @Test
    fun `each sample covers the line up to the midpoints`() {
        val part = walk(0.0 to 0.0, 100.0 to 0.0)
        val shape = PathShape.of(PathLine.of(listOf(part, part.reversed())), samplingOf(viewOf(1.0), 1f))
        val end = shape.meters[shape.starts[1] - 1]
        val samples =
            listOf(
                SlopeSample(0.0, 100f, 10f),
                SlopeSample(30.0, 106f, 9f),
                SlopeSample(60.0, null, 9f),
                SlopeSample(90.0, 106f, 0f),
                SlopeSample(end, 106f, 0f),
            )
        val runs = slopeRunsOf(shape, 1, SlopeProfile(samples))
        assertEquals(listOf(UP, null, GENTLE), runs.map { it.slope })
        assertEquals(listOf(0.0, 45.0, 75.0), runs.map { it.fromM - end }.map { Math.round(it).toDouble() })
        assertEquals(2 * end, runs.last().toM, 1e-6)
        assertEquals(shape.endOf(1), runs.last().to, 1e-6)
        assertTrue(runs.all { it.part == 1 })
    }
}
