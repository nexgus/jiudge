package io.github.nexgus.jiudge.core.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle
import org.mapsforge.core.util.MercatorProjection

class MapCameraTest {
    private val center = LatLong(24.5, 121.5)

    private fun projection(
        zoom: Double = 15.0,
        rotation: Float = 0f,
        at: LatLong = center,
    ) = MapProjection(MapCamera(at, zoom, rotation), 1000, 2000, 512)

    @Test
    fun `position matches the projection of mapsforge at whole zoom`() {
        val at = LatLong(24.51, 121.52)
        val size = MercatorProjection.getMapSize(15, 512)

        val screen = projection().toScreen(at)

        assertEquals(
            500 + MercatorProjection.longitudeToPixelX(at.longitude, size) - MercatorProjection.longitudeToPixelX(121.5, size),
            screen.x,
            0.01,
        )
        assertEquals(
            1000 + MercatorProjection.latitudeToPixelY(at.latitude, size) - MercatorProjection.latitudeToPixelY(24.5, size),
            screen.y,
            0.01,
        )
    }

    @Test
    fun `positive rotation turns the map clockwise`() {
        val north = projection(rotation = 90f).toScreen(LatLong(24.51, 121.5))

        assertEquals(1000.0, north.y, 0.001)
        assertEquals(true, north.x > 600)
    }

    @Test
    fun `screen and map positions convert back and forth with rotation and fractional zoom`() {
        val projection = projection(zoom = 15.7, rotation = 33f)

        assertPoint(Point(123.0, 456.0), projection.toScreen(projection.toLatLong(123.0, 456.0)))
    }

    @Test
    fun `ground distance per pixel halves with each zoom`() {
        val point = LatLong(24.5, 121.51)
        val meters = center.vincentyDistance(point)
        val pixels = projection().toScreen(point).x - 500

        assertEquals(meters / pixels, projection().metersPerPixel, meters / pixels * 0.005)
        assertEquals(projection().metersPerPixel / 2, projection(zoom = 16.0).metersPerPixel, 1e-9)
    }

    @Test
    fun `camera puts the point at the requested place`() {
        val at = LatLong(24.47, 121.53)

        val camera = projection(rotation = 20f).cameraWith(at, 200.0, 1500.0, zoom = 16.3, rotation = 250f)

        assertEquals(16.3, camera.zoom, 0.0)
        assertEquals(250f, camera.rotation)
        assertPoint(Point(200.0, 1500.0), projection(16.3, 250f, camera.center).toScreen(at))
    }

    @Test
    fun `fitting fills the visible area up to the margin`() {
        val points = listOf(LatLong(24.4, 121.4), LatLong(24.6, 121.45), LatLong(24.5, 121.6))
        val area = Rectangle(0.0, 100.0, 1000.0, 1100.0)

        val camera = projection(rotation = 30f).cameraFitting(points, area, 50.0, 17.0)!!
        val screen = points.map(projection(camera.zoom, camera.rotation, camera.center)::toScreen)
        val left = screen.minOf { it.x }
        val right = screen.maxOf { it.x }
        val top = screen.minOf { it.y }
        val bottom = screen.maxOf { it.y }

        assertEquals(30f, camera.rotation)
        assertEquals(500.0, (left + right) / 2, 0.01)
        assertEquals(600.0, (top + bottom) / 2, 0.01)
        assertEquals(900.0, maxOf(right - left, bottom - top), 0.01)
    }

    @Test
    fun `fitting leaves room on the right of the last point`() {
        val area = Rectangle(0.0, 100.0, 1000.0, 1100.0)

        fun screen(points: List<LatLong>): List<Point> {
            val camera = projection().cameraFitting(points, area, 50.0, 17.0, endRoom = 200.0)!!
            return points.map(projection(camera.zoom, camera.rotation, camera.center)::toScreen)
        }
        val east = screen(listOf(LatLong(24.5, 121.4), LatLong(24.5, 121.6)))
        assertEquals(50.0, east.first().x, 0.01)
        assertEquals(750.0, east.last().x, 0.01)
        // 終點不在右側時不縮小.
        val west = screen(listOf(LatLong(24.5, 121.6), LatLong(24.5, 121.4)))
        assertEquals(950.0, west.first().x, 0.01)
        assertEquals(50.0, west.last().x, 0.01)
    }

    @Test
    fun `fitting a short route or a single point stops at the largest zoom`() {
        val area = Rectangle(0.0, 0.0, 1000.0, 1000.0)
        val single = projection().cameraFitting(listOf(LatLong(24.0, 121.0)), area, 50.0, 17.0)!!

        assertEquals(17.0, single.zoom, 0.0)
        assertPoint(Point(500.0, 500.0), projection(17.0, 0f, single.center).toScreen(LatLong(24.0, 121.0)))
        assertNull(projection().cameraFitting(emptyList(), area, 50.0, 17.0))
    }

    @Test
    fun `anchor stays in place while the map turns about it`() {
        val pivot = LatLong(24.51, 121.49)
        val from = projection(rotation = 350f)
        val place = from.toScreen(pivot)
        val to = projection(15.0, 30f, from.cameraWith(pivot, place.x, place.y, rotation = 30f).center)

        val half = interpolateCamera(from, to, pivot, 0.5)

        assertEquals(10f, half.rotation, 0.001f)
        assertPoint(place, projection(half.zoom, half.rotation, half.center).toScreen(pivot))
    }

    @Test
    fun `turning takes the shorter way`() {
        assertEquals(-20f, turn(10f, 350f), 0.001f)
        assertEquals(20f, turn(350f, 10f), 0.001f)
        assertEquals(0f, turn(45f, 45f), 0.001f)
    }

    private fun assertPoint(
        expected: Point,
        actual: Point,
    ) {
        assertEquals(expected.x, actual.x, 0.01)
        assertEquals(expected.y, actual.y, 0.01)
    }
}
