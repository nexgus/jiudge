package io.github.nexgus.jiudge.core.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mapsforge.core.model.LatLong

class GeoMathTest {
    // 先向北約 1,108 m, 再向東約 1,017 m.
    private val line = listOf(LatLong(24.0, 121.0), LatLong(24.01, 121.0), LatLong(24.01, 121.01))
    private val cumulative = GeoMath.cumulativeDistances(line)

    @Test
    fun `distance and length follow the ellipsoid`() {
        assertEquals(1_107.6, GeoMath.distance(line[0], line[1]), 1.0)
        assertEquals(cumulative.last(), GeoMath.length(line), 1e-9)
        assertEquals(0.0, GeoMath.distance(line[0], line[0]), 0.0)
        assertEquals(0.0, GeoMath.length(emptyList()), 0.0)
    }

    @Test
    fun `bearing is clockwise from north`() {
        val origin = LatLong(24.0, 121.0)
        assertEquals(0.0, GeoMath.bearing(origin, LatLong(24.01, 121.0)), 0.01)
        assertEquals(90.0, GeoMath.bearing(origin, LatLong(24.0, 121.01)), 0.01)
        assertEquals(180.0, GeoMath.bearing(origin, LatLong(23.99, 121.0)), 0.01)
        assertEquals(270.0, GeoMath.bearing(origin, LatLong(24.0, 120.99)), 0.01)
    }

    @Test
    fun `point along the line is interpolated and clamped`() {
        assertEquals(line.first(), GeoMath.pointAlong(line, cumulative, -5.0))
        assertEquals(line.last(), GeoMath.pointAlong(line, cumulative, 1e9))
        assertEquals(line[1], GeoMath.pointAlong(line, cumulative, cumulative[1]))
        val middle = GeoMath.pointAlong(line, cumulative, cumulative[1] / 2)
        assertEquals(24.005, middle.latitude, 1e-9)
        assertEquals(121.0, middle.longitude, 1e-9)
    }

    @Test
    fun `nearest point on a segment is clamped to its ends`() {
        val beside = GeoMath.nearestOnSegment(LatLong(24.005, 121.001), line[0], line[1])
        assertEquals(0.5, beside.fraction, 1e-6)
        assertEquals(101.7, beside.distanceM, 0.5)
        val beyond = GeoMath.nearestOnSegment(LatLong(24.02, 121.0), line[0], line[1])
        assertEquals(1.0, beyond.fraction, 0.0)
        assertEquals(cumulative[1], beyond.alongM, 1e-9)
        assertEquals(0.0, GeoMath.nearestOnSegment(line[1], line[0], line[0]).fraction, 0.0)
    }

    @Test
    fun `nearest point on a line reports the distance along it`() {
        val found = GeoMath.nearestOnLine(line, LatLong(24.011, 121.005), cumulative)!!
        assertEquals(1, found.segment)
        assertEquals(0.5, found.fraction, 1e-6)
        assertEquals(cumulative[1] + (cumulative[2] - cumulative[1]) / 2, found.alongM, 1e-3)
        assertEquals(110.8, found.distanceM, 0.5)
    }

    @Test
    fun `nearest point search can be limited to a window along the line`() {
        val p = LatLong(24.002, 121.0)
        val clamped = GeoMath.nearestOnLine(line, p, cumulative, fromM = 500.0, toM = 800.0)!!
        assertEquals(500.0, clamped.alongM, 1e-6)
        val later = GeoMath.nearestOnLine(line, p, cumulative, fromM = cumulative[1] + 100)!!
        assertEquals(cumulative[1] + 100, later.alongM, 1e-6)
        assertNull(GeoMath.nearestOnLine(line, p, cumulative, fromM = 5_000.0))
        assertNull(GeoMath.nearestOnLine(line, p, cumulative, fromM = 800.0, toM = 500.0))
    }

    @Test
    fun `ranges within a radius are reported once per pass`() {
        // 向北走到底再原路折回, 中段的同一處經過兩次.
        val outAndBack = listOf(line[0], line[1], line[0])
        val ranges = GeoMath.rangesWithin(outAndBack, LatLong(24.005, 121.0), 50.0)
        assertEquals(2, ranges.size)
        assertEquals(cumulative[1] / 2 - 50, ranges[0].start, 0.5)
        assertEquals(cumulative[1] / 2 + 50, ranges[0].endInclusive, 0.5)
        assertEquals(cumulative[1] * 1.5 - 50, ranges[1].start, 0.5)
    }

    @Test
    fun `ranges spanning a vertex are merged`() {
        val ranges = GeoMath.rangesWithin(line, line[1], 100.0, cumulative)
        assertEquals(1, ranges.size)
        assertEquals(cumulative[1] - 100, ranges[0].start, 0.5)
        assertEquals(cumulative[1] + 100, ranges[0].endInclusive, 0.5)
        assertEquals(0, GeoMath.rangesWithin(line, LatLong(24.1, 121.1), 100.0, cumulative).size)
        assertEquals(listOf(0.0..cumulative.last()), GeoMath.rangesWithin(line, line[1], 5_000.0, cumulative))
    }

    @Test
    fun `degenerate lines`() {
        assertNull(GeoMath.nearestOnLine(emptyList(), line[0]))
        assertEquals(0.0, GeoMath.nearestOnLine(listOf(line[0]), line[0])!!.distanceM, 0.0)
    }
}
