package io.github.nexgus.jiudge.core.map

import org.junit.Assert.assertEquals
import org.junit.Test
import org.mapsforge.core.graphics.Canvas
import org.mapsforge.core.graphics.Display
import org.mapsforge.core.graphics.Matrix
import org.mapsforge.core.mapelements.MapElementContainer
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle
import org.mapsforge.core.model.Rotation
import org.mapsforge.core.util.MercatorProjection

class LabelLayoutTest {
    private val summit = LatLong(24.5, 121.5)
    private val at = MercatorProjection.getPixel(summit, MercatorProjection.getMapSize(ZOOM, TILE_SIZE))

    @Test
    fun `higher priority wins where labels overlap`() {
        val low = label(0.0, priority = 1)
        val high = label(10.0, priority = 5)
        val apart = label(200.0, priority = 0)

        assertEquals(setOf(high, apart), layout(listOf(low, high, apart), pinned = null))
    }

    @Test
    fun `symbol of the pinned place is kept over any other`() {
        val pinned = label(0.5, priority = 1)
        val high = label(10.0, priority = 5)
        val apart = label(200.0, priority = 0)

        assertEquals(setOf(pinned, apart), layout(listOf(high, pinned, apart), pinnedWith(right = 1.0)))
    }

    @Test
    fun `labels make way for the name beside the pin`() {
        val covered = label(150.0, priority = 5)
        val apart = label(300.0, priority = 0)

        assertEquals(setOf(apart), layout(listOf(covered, apart), pinnedWith(right = 120.0)))
    }

    /** 地圖順時針轉 90 度後, 東方的地名在畫面下方, 不再與右側的名稱重疊. */
    @Test
    fun `the name beside the pin stays in place when the map turns`() {
        val east = label(150.0, priority = 5)

        assertEquals(setOf(east), layout(listOf(east), pinnedWith(right = 120.0), Rotation(90f, 0f, 0f)))
    }

    @Test
    fun `labels repeated by neighboring tiles are drawn once`() {
        val first = label(0.0, priority = 1)
        val second = label(0.0, priority = 1)

        assertEquals(1, layout(listOf(first, second), pinnedWith(right = 1.0)).size)
    }

    @Test
    fun `given labels keep their order`() {
        val raw = listOf(label(0.0, 1), label(200.0, 5), label(400.0, 3))
        val given = raw.toList()

        layout(raw, pinned = null)

        assertEquals(given, raw)
    }

    private fun layout(
        raw: List<MapElementContainer>,
        pinned: PinnedPlace?,
        rotation: Rotation = Rotation.NULL_ROTATION,
    ) = LabelLayout.of(raw, ZOOM, rotation, pinned, TILE_SIZE).items.toSet()

    private fun pinnedWith(right: Double) = PinnedPlace(summit, Rectangle(-5.0, -30.0, right, 0.0))

    /** 地點東方 [east] 像素處, 寬 100 像素的名稱. */
    private fun label(
        east: Double,
        priority: Int,
    ) = Label(Point(at.x + east, at.y), priority)

    private class Label(
        point: Point,
        priority: Int,
    ) : MapElementContainer(point, Display.IFSPACE, priority) {
        override fun getBoundary() = Rectangle(-50.0, -10.0, 50.0, 10.0)

        override fun draw(
            canvas: Canvas,
            origin: Point,
            matrix: Matrix,
            rotation: Rotation,
        ) = Unit

        override fun equals(other: Any?) = this === other

        override fun hashCode() = System.identityHashCode(this)
    }

    private companion object {
        const val ZOOM: Byte = 15
        const val TILE_SIZE = 512
    }
}
