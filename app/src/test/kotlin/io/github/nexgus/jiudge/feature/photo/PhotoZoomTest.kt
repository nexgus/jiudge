package io.github.nexgus.jiudge.feature.photo

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoZoomTest {
    // 4:3 的照片放進 300 x 600 的直式區域, 顯示為 300 x 225.
    private val area = PhotoArea.fit(300f, 600f, 2048, 1536)

    @Test
    fun photoIsFittedWhole() {
        assertEquals(300f, area.photoWidth, 0.01f)
        assertEquals(225f, area.photoHeight, 0.01f)
    }

    @Test
    fun scaleStaysWithinLimits() {
        assertEquals(1f, PhotoZoom().transformed(0.5f, 0f, 0f, 0f, 0f, area).scale)
        assertEquals(MAX_ZOOM, PhotoZoom().transformed(100f, 0f, 0f, 0f, 0f, area).scale)
    }

    @Test
    fun thePointUnderTheFingersStaysPut() {
        val zoomed = PhotoZoom().transformed(4f, 0f, 0f, 50f, 0f, area)
        // 照片上原在 (50, 0) 的點放大後仍在 (50, 0).
        assertEquals(50f, zoomed.x + 50f * zoomed.scale, 0.01f)
    }

    @Test
    fun cannotDragPastTheEdgeOfThePhoto() {
        val dragged = PhotoZoom(scale = 2f).transformed(1f, 1000f, 1000f, 0f, 0f, area)
        assertEquals(150f, dragged.x, 0.01f)
        // 放大兩倍後高 450, 仍小於區域, 不能上下移動.
        assertEquals(0f, dragged.y, 0.01f)
    }

    @Test
    fun zoomingBackOutRecentres() {
        val out = PhotoZoom(3f, 200f, 30f).transformed(0.1f, 5f, 5f, 0f, 0f, area)
        assertEquals(PhotoZoom(), out)
    }
}
