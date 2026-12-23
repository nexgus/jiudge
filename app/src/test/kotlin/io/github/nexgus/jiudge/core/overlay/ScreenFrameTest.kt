package io.github.nexgus.jiudge.core.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenFrameTest {
    @Test
    fun `positions agree with the map projection`() {
        for (rotation in listOf(0f, 40f, 270f)) {
            // 縮放的手勢進行中, 平面座標的單位不等於一像素.
            for (worldSize in listOf(1.0, 1234567.0)) {
                val view = viewOf(0.1, rotation = rotation, center = ground(300.0, -200.0))
                val frame = ScreenFrame(view, worldSize)
                val at = ground(310.0, -170.0)
                val expected = view.toScreen(at)
                val plane = unitPoint(at)
                val x = plane.x * worldSize
                val y = plane.y * worldSize
                assertEquals(expected.x, frame.screenX(x, y).toDouble(), 0.01)
                assertEquals(expected.y, frame.screenY(x, y).toDouble(), 0.01)
                val back = frame.planeAt(expected.x, expected.y)
                assertEquals(0.0, (back.x - x) * frame.scale, 0.01)
                assertEquals(0.0, (back.y - y) * frame.scale, 0.01)
            }
        }
    }

    @Test
    fun `the visible area covers the corners of a rotated screen`() {
        val view = viewOf(1.0, rotation = 45f)
        val frame = ScreenFrame(view, worldPixels(view))
        val area = frame.visibleArea(0.0)
        assertEquals((400 + 800) / Math.sqrt(2.0), area.width, 0.1)
        assertTrue(
            area.contains(
                frame.planeAt(0.0, 0.0).let {
                    org.mapsforge.core.model
                        .Point(it.x + 0.01, it.y + 0.01)
                },
            ),
        )
        val screen = frame.screenBounds(area)
        assertTrue(screen.left <= 0 && screen.top <= 0 && screen.right >= 400 && screen.bottom >= 800)
    }
}
