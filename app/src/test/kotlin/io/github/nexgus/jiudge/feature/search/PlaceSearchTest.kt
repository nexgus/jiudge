package io.github.nexgus.jiudge.feature.search

import io.github.nexgus.jiudge.core.index.Place
import io.github.nexgus.jiudge.core.index.PlaceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceSearchTest {
    private fun place(
        name: String,
        ele: Int? = null,
        kind: PlaceKind = PlaceKind.SUMMIT,
    ) = Place(name = name, kind = kind, eleMeters = ele, latitude = 0.0, longitude = 0.0)

    private val places =
        listOf(
            place("玉山, 3952m", 3952),
            place("玉山前峰, 3239m", 3239),
            place("南玉山, 3383m", 3383),
            place("雪山主峰, 3886m", 3886),
        )

    @Test
    fun `blank query returns nothing`() {
        assertEquals(emptyList<Place>(), PlaceSearch.search(places, "   "))
    }

    @Test
    fun `substring matches anywhere in the name`() {
        val names = PlaceSearch.search(places, "玉山").map { it.name }
        assertEquals(setOf("玉山, 3952m", "玉山前峰, 3239m", "南玉山, 3383m"), names.toSet())
    }

    @Test
    fun `prefix matches rank above interior matches`() {
        val results = PlaceSearch.search(places, "玉山")
        // 南玉山 only matches in the interior, so it must sort after the two 玉山-prefixed places.
        assertEquals("南玉山, 3383m", results.last().name)
    }

    @Test
    fun `among equal-prefix matches the higher place comes first`() {
        val results = PlaceSearch.search(places, "玉山")
        assertEquals("玉山, 3952m", results.first().name)
        assertTrue(results.indexOf(results.first { it.name.startsWith("玉山前峰") }) > 0)
    }

    @Test
    fun `no match yields an empty list`() {
        assertEquals(emptyList<Place>(), PlaceSearch.search(places, "合歡"))
    }

    @Test
    fun `places without elevation sort after those with elevation`() {
        val mixed =
            listOf(
                place("玉山步道登山口", null, PlaceKind.TRAILHEAD),
                place("玉山瀑布", 10, PlaceKind.WATERFALL),
                place("玉山, 3952m", 3952),
            )
        val names = PlaceSearch.search(mixed, "玉山").map { it.name }
        assertEquals(listOf("玉山, 3952m", "玉山瀑布", "玉山步道登山口"), names)
    }

    @Test
    fun `search matches across kinds`() {
        val mixed = listOf(place("七星山", 1120), place("七星瀑布", 400, PlaceKind.WATERFALL))
        assertEquals(2, PlaceSearch.search(mixed, "七星").size)
    }
}
