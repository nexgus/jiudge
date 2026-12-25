package io.github.nexgus.jiudge.core.map

import org.junit.Assert.assertEquals
import org.junit.Test
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong

class PixelAreaTest {
    @Test
    fun `the tiles cover the area and nothing else`() {
        val area = PixelArea(left = 1000, top = 500, width = 536, height = 12, zoom = 5, tileSize = 512)
        assertEquals(listOf(1 to 0, 2 to 0), area.copy(top = 499).tiles.map { it.tileX to it.tileY })
        assertEquals(listOf(1 to 0, 2 to 0), area.tiles.map { it.tileX to it.tileY })
        assertEquals(listOf(1 to 0, 2 to 0, 1 to 1, 2 to 1), area.copy(top = 501).tiles.map { it.tileX to it.tileY })
        assertEquals(3, area.copy(width = 537).tiles.size)
    }

    @Test
    fun `no tile lies outside the world`() {
        val area = PixelArea.of(BoundingBox(-85.0, -180.0, 85.0, 180.0), 1, 256)
        assertEquals(512, area.width)
        assertEquals(4, area.tiles.size)
    }

    @Test
    fun `the size does not depend on where the area begins`() {
        val sizes =
            (0 until 100).map {
                val projection = MapProjection(MapCamera(LatLong(24 + it * 0.0001, 121 + it * 0.0001), 15.0), 333, 777, 704)
                PixelArea.of(projection.bounds, 15, 704).let { area -> area.width to area.height }
            }
        assertEquals(setOf(333 to 777), sizes.toSet())
    }
}
