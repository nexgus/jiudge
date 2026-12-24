package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.paths.TrackPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import kotlin.random.Random

class BacktrackRouteTest {
    private fun TrackPoint.place() = LatLong(lat, lon)

    @Test
    fun `a track without detours is walked back point by point`() {
        val recorded = track(0 to 0, 600 to 0, 600 to 400)
        assertEquals(recorded.map { it.place() }.reversed(), backtrackRoute(listOf(recorded)))
    }

    @Test
    fun `a side trip out and back is skipped`() {
        // 於 (500, 0) 往北走 400 m 後原路折返, 再往東.
        val route = backtrackRoute(listOf(track(0 to 0, 500 to 0, 500 to 400, 500 to 0, 1000 to 0)))
        assertEquals(1000.0, GeoMath.length(route), 45.0)
        assertTrue(route.none { it.latitude > at(0.0, 25.0).latitude })
        assertEquals(at(0.0), route.last())
        assertEquals(at(1000.0), route.first())
    }

    @Test
    fun `a loop back to the same place is skipped`() {
        val route = backtrackRoute(listOf(track(0 to 0, 300 to 0, 300 to 300, 600 to 300, 600 to 0, 300 to 0, 300 to -500)))
        assertEquals(800.0, GeoMath.length(route), 45.0)
        assertTrue(route.none { it.latitude > at(0.0, 25.0).latitude })
    }

    @Test
    fun `returning near a place within 200 m of walking is not a detour`() {
        // 往北 80 m 後折返, 沿錄製軌跡只有 160 m.
        val route = backtrackRoute(listOf(track(0 to 0, 500 to 0, 500 to 80, 500 to 0, 1000 to 0)))
        assertEquals(1160.0, GeoMath.length(route), 5.0)
    }

    @Test
    fun `a parallel stretch farther than 20 m is not the same place`() {
        val route = backtrackRoute(listOf(track(0 to 0, 500 to 0, 500 to 25, 0 to 25)))
        assertEquals(1025.0, GeoMath.length(route), 5.0)
    }

    @Test
    fun `sections are joined across the pause`() {
        val route = backtrackRoute(listOf(track(0 to 0, 300 to 0), track(600 to 0, 900 to 0)))
        assertEquals(900.0, GeoMath.length(route), 5.0)
        assertEquals(at(900.0), route.first())
        assertEquals(at(0.0), route.last())
    }

    @Test
    fun `a detour spanning several sections is skipped`() {
        val route =
            backtrackRoute(listOf(track(0 to 0, 500 to 0, 500 to 200), emptyList(), track(500 to 210, 500 to 0, 900 to 0)))
        assertEquals(900.0, GeoMath.length(route), 45.0)
    }

    @Test
    fun `fewer than two points give no route to walk`() {
        assertEquals(0, backtrackRoute(emptyList()).size)
        assertEquals(1, backtrackRoute(listOf(track(0 to 0))).size)
    }

    @Test
    fun `the grid finds the same route as comparing every pair`() {
        val random = Random(7)
        var x = 0.0
        var y = 0.0
        val recorded =
            List(1500) {
                x += random.nextDouble(-15.0, 16.0)
                y += random.nextDouble(-15.0, 16.0)
                at(x, y).let { TrackPoint(it.latitude, it.longitude, 0) }
            }
        val points = recorded.map { it.place() }
        val along = GeoMath.cumulativeDistances(points)
        val expected = mutableListOf(points.last())
        var i = points.lastIndex
        while (i > 0) {
            i = (0 until i).firstOrNull { along[it] <= along[i] - 200 && GeoMath.distance(points[it], points[i]) <= 20 } ?: (i - 1)
            expected += points[i]
        }
        assertEquals(expected, backtrackRoute(listOf(recorded)))
    }
}
