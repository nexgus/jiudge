package io.github.nexgus.jiudge.core.places

import io.github.nexgus.jiudge.core.geo.CoordFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong

class PlaceSearchTest {
    private val coverage = BoundingBox(20.6, 118.0, 26.8, 123.1)

    private fun place(
        name: String,
        elevation: Int? = null,
    ) = Place(name, "summit", elevation, LatLong(23.0, 121.0), null)

    private fun names(
        query: String,
        places: List<Place>,
    ) = PlaceSearch.searchIn(query, places, coverage).places.map { it.name }

    @Test
    fun `prefix first, then higher, then without elevation`() {
        val places = listOf(place("南玉山", 3383), place("玉山瀑布"), place("玉山前峰", 3239), place("玉山", 3952), place("雪山", 3886))
        assertEquals(listOf("玉山", "玉山前峰", "玉山瀑布", "南玉山"), names(" 玉山 ", places))
    }

    @Test
    fun `equal rank is ordered by code point, not by UTF-16 unit`() {
        // U+20000 的代理對單元小於 U+FA0E, 碼位則較大.
        val extension = "山" + String(Character.toChars(0x20000))
        val compatibility = "山\uFA0E"
        val places = listOf(place(extension), place(compatibility), place("山"))
        assertEquals(listOf("山", compatibility, extension), names("山", places))
    }

    @Test
    fun `matching ignores case`() {
        assertEquals(listOf("K2 峰"), names("k2", listOf(place("K2 峰"))))
    }

    @Test
    fun `at most 50 places, flagged when there are more`() {
        val places = (1..51).map { place("山$it", it) }
        val full = PlaceSearch.searchIn("山", places.drop(1), coverage)
        assertEquals(50, full.places.size)
        assertFalse(full.overflow)
        val over = PlaceSearch.searchIn("山", places, coverage)
        assertEquals(50, over.places.size)
        assertEquals("山51", over.places.first().name)
        assertTrue(over.overflow)
    }

    @Test
    fun `blank input gives nothing`() {
        assertEquals(SearchResult(emptyList(), emptyList(), false), PlaceSearch.searchIn("  ", listOf(place("玉山")), coverage))
    }

    @Test
    fun `coordinates work without an index`() {
        val result = PlaceSearch.search("23.47, 120.957", coverage)
        assertEquals(CoordFormat.DECIMAL, result.coordinates.single().format)
        assertEquals(emptyList<Place>(), result.places)
    }

    @Test
    fun `input that is not a coordinate is a name`() {
        val result = PlaceSearch.searchIn("101", listOf(place("101 高地")), coverage)
        assertEquals(emptyList<Any>(), result.coordinates)
        assertEquals(1, result.places.size)
    }
}
