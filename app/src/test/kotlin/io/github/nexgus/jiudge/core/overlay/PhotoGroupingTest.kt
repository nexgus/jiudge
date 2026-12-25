package io.github.nexgus.jiudge.core.overlay

import io.github.nexgus.jiudge.core.photos.photoMark
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoGroupingTest {
    private fun group(
        vararg places: Pair<Double, Double>,
        metersPerPixel: Double = 1.0,
        rotation: Float = 0f,
    ): List<List<Int>> {
        val photos = places.mapIndexed { i, (east, north) -> photoMark("$i", i.toLong(), ground(east, north)) }
        return groupPhotos(photos, viewOf(metersPerPixel, rotation = rotation), 1f).map { group ->
            group.map {
                it.photo.key.file
                    .toInt()
            }
        }
    }

    @Test
    fun `photos join when both directions are within 46 dp`() {
        assertEquals(listOf(listOf(0, 1)), group(0.0 to 0.0, 45.0 to 45.0))
        assertEquals(listOf(listOf(0), listOf(1)), group(0.0 to 0.0, 47.0 to 0.0))
        assertEquals(listOf(listOf(0), listOf(1)), group(0.0 to 0.0, 0.0 to 47.0))
    }

    @Test
    fun `the distance is measured to the first photo of the marker`() {
        assertEquals(listOf(listOf(0, 1), listOf(2)), group(0.0 to 0.0, 40.0 to 0.0, 80.0 to 0.0))
    }

    @Test
    fun `a photo joins the nearest marker`() {
        assertEquals(listOf(listOf(0), listOf(1, 2)), group(0.0 to 0.0, 60.0 to 0.0, 35.0 to 0.0))
        assertEquals(listOf(listOf(0, 2), listOf(1)), group(0.0 to 0.0, 60.0 to 0.0, 25.0 to 0.0))
    }

    @Test
    fun `the result depends on the scale and the rotation`() {
        assertEquals(1, group(0.0 to 0.0, 80.0 to 0.0, metersPerPixel = 2.0).size)
        assertEquals(1, group(0.0 to 0.0, 60.0 to 0.0, rotation = 45f).size)
        assertEquals(2, group(0.0 to 0.0, 60.0 to 0.0).size)
    }
}
