package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.paths.photoPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VideoRouteTest {
    private fun samplesOf(path: SavedPath) = RouteSamples.of(path.parts(), LocalPlane(ORIGIN))

    private val flat = terrain(4_000.0) { _, _ -> 100.0 }

    @Test
    fun `samples are five meters apart`() {
        val samples = samplesOf(recorded(listOf(Triple(0.0, 0.0, 0), Triple(1_000.0, 0.0, 100))))

        assertEquals(1_000.0, samples.totalM, 1.0)
        assertEquals(201, samples.size, 1)
        assertEquals(5.0, samples.along[1] - samples.along[0], 0.05)
        assertTrue(samples.recorded.dropLast(1).all { it })
    }

    @Test
    fun `gap is advanced over but is neither drawn nor counted`() {
        val samples =
            samplesOf(
                recorded(
                    listOf(Triple(0.0, 0.0, 0), Triple(500.0, 0.0, 100)),
                    listOf(Triple(500.0, 300.0, 200), Triple(500.0, 700.0, 300)),
                ),
            )

        assertEquals(1_200.0, samples.totalM, 2.0)
        assertEquals(900.0, samples.distanceM.last(), 2.0)
        val runs = recordedRuns(samples.recorded)
        assertEquals(2, runs.size)
        // 空隙的兩端.
        val end = runs[0].last + 1
        val start = runs[1].first
        assertEquals(500.0, samples.along[end], 1.0)
        assertEquals(800.0, samples.along[start], 1.5)
        assertEquals(samples.distanceM[end], samples.distanceM[start], 1e-9)
        assertEquals(0, samples.section[start - 1])
        assertEquals(1, samples.section[start])
        val route = VideoRoute(samples, flat)
        route.positionAt(650.0 / 1_200).run {
            assertEquals(500.0, x, 15.0)
            assertEquals(-150.0, z, 5.0)
        }
    }

    @Test
    fun `runs exclude the point after each gap`() {
        assertEquals(listOf(0..1, 3..3), recordedRuns(booleanArrayOf(true, true, false, true, false)))
        assertEquals(emptyList<IntRange>(), recordedRuns(booleanArrayOf(false, false)))
    }

    @Test
    fun `route of a single place stays there`() {
        for (count in listOf(1, 20)) {
            val samples = samplesOf(recorded(List(count) { Triple(0.0, 0.0, it) }))

            assertEquals(0.0, samples.totalM, 0.0)
            assertEquals(MIN_DISTANCE_M, chaseDistance(samples), 0.0)
            val route = VideoRoute(samples, flat)
            for (fraction in listOf(0.0, 0.5, 1.0)) assertEquals(route.start, route.positionAt(fraction))
        }
    }

    @Test
    fun `position lies above the enlarged terrain`() {
        val route = VideoRoute(samplesOf(recorded(listOf(Triple(0.0, 0.0, 0), Triple(100.0, 0.0, 100)))), flat)

        assertEquals(100 * HEIGHT_SCALE + 5, route.positionAt(0.37).y, 1e-6)
    }

    @Test
    fun `camera distance grows with the speed`() {
        val slow = samplesOf(recorded(listOf(Triple(0.0, 0.0, 0), Triple(1_000.0, 0.0, 100))))
        val fast = samplesOf(recorded(listOf(Triple(0.0, 0.0, 0), Triple(30_000.0, 0.0, 100))))

        assertEquals(700.0, chaseDistance(slow), 0.0)
        // 每秒 1,000 m, 乘以 4.6 秒.
        assertEquals(4_600.0, chaseDistance(fast), 30.0)
    }

    @Test
    fun `photo stops at the place shown on the map`() {
        val path =
            recorded(
                listOf(Triple(0.0, 0.0, 10), Triple(400.0, 0.0, 50), Triple(400.0, 300.0, null), Triple(800.0, 300.0, 150)),
                listOf(Triple(1_000.0, 900.0, 300), Triple(1_000.0, 1_500.0, 400)),
            )
        val samples = samplesOf(path)
        for (second in listOf(0, 10, 30, 50, 80, 149, 150, 200, 300, 333, 400, 900)) {
            val takenAt = STARTED + second * 1000L

            val target = photoFraction(path.sections, samples, takenAt) * samples.totalM

            val nearest = samples.along.indices.minBy { abs(samples.along[it] - target) }
            val expected = photoPosition(path.sections, takenAt)!!
            assertTrue("$second", GeoMath.distance(expected, samples.points[nearest]) < 5.0)
        }
    }

    @Test
    fun `photo on a route walked twice stops on the right way`() {
        val path = recorded(listOf(Triple(0.0, 0.0, 0), Triple(1_000.0, 0.0, 1_000), Triple(0.0, 0.0, 2_000)))
        val samples = samplesOf(path)

        assertEquals(0.25, photoFraction(path.sections, samples, STARTED + 500_000), 0.01)
        assertEquals(0.75, photoFraction(path.sections, samples, STARTED + 1_500_000), 0.01)
    }

    @Test
    fun `photo of a track without times stops at the start`() {
        val path = recorded(listOf(Triple(0.0, 0.0, null), Triple(100.0, 0.0, null)))

        assertEquals(0.0, photoFraction(path.sections, samplesOf(path), STARTED), 0.0)
    }

    private fun assertEquals(
        expected: Int,
        actual: Int,
        tolerance: Int,
    ) = assertTrue("$actual", actual in expected - tolerance..expected + tolerance)
}
