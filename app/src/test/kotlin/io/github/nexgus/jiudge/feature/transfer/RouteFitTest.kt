package io.github.nexgus.jiudge.feature.transfer

import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.map.PixelArea
import io.github.nexgus.jiudge.core.overlay.unitPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong

class RouteFitTest {
    private fun extents(vararg points: LatLong) =
        points.mapIndexed { i, at -> unitPoint(at).let { Extent(it.x, it.y, 80.0, 130.0, if (i == 0) 240.0 else 80.0, 50.0) } }

    private fun assertInside(
        projection: MapProjection,
        extents: List<Extent>,
        points: List<LatLong>,
    ) {
        for ((extent, point) in extents.zip(points)) {
            val at = projection.toScreen(point)
            assertTrue(at.x - extent.left >= -TOLERANCE && at.x + extent.right <= projection.width + TOLERANCE)
            assertTrue(at.y - extent.top >= -TOLERANCE && at.y + extent.bottom <= projection.height + TOLERANCE)
        }
    }

    private fun check(vararg points: LatLong): MapProjection {
        val extents = extents(*points)
        val height = RouteFit.heightFor(WIDTH, extents, MAX_WORLD).coerceIn(720, 1260)
        val projection = RouteFit.fit(WIDTH, height, extents, MAX_WORLD)
        assertInside(projection, extents, points.toList())
        assertEquals(0, projection.tileSize % 64)
        assertTrue(projection.tileSize in RouteFit.MIN_TILE..RouteFit.MAX_TILE)
        return projection
    }

    @Test
    fun `the route and its marks are inside the map`() {
        check(LatLong(25.18, 121.52), LatLong(25.17, 121.50), LatLong(25.20, 121.55))
        check(LatLong(24.0, 121.0), LatLong(24.001, 121.4))
        check(LatLong(24.0, 121.0), LatLong(24.6, 121.001))
        check(LatLong(22.0, 120.0), LatLong(25.3, 122.0))
    }

    @Test
    fun `a wide map uses most of the width`() {
        val points = listOf(LatLong(24.0, 121.0), LatLong(24.05, 121.4))
        val projection = check(*points.toTypedArray())
        val used = points.map(projection::toScreen).let { (a, b) -> b.x - a.x } + 80 + 240
        // 圖磚的邊長以 64 像素為間隔, 至多小一成.
        assertTrue("$used", used >= WIDTH * 0.8)
    }

    @Test
    fun `a single point is not enlarged beyond the limit`() {
        val projection = check(LatLong(24.0, 121.0))
        assertEquals(17.0, projection.camera.zoom, 0.0)
        assertEquals(768, projection.tileSize)
    }

    @Test
    fun `the rendered map has the size of the block`() {
        for (i in 0 until 200) {
            val points = arrayOf(LatLong(24.0 + i * 0.00137, 121.0 + i * 0.00211), LatLong(24.05, 121.4 - i * 0.0013))
            val projection = check(*points)
            val area = PixelArea.of(projection.bounds, projection.camera.zoom.toInt(), projection.tileSize)
            assertEquals(projection.width to projection.height, area.width to area.height)
        }
    }

    private companion object {
        const val WIDTH = 1080
        const val MAX_WORLD = 768.0 * (1 shl 17)
        const val TOLERANCE = 1e-3
    }
}
