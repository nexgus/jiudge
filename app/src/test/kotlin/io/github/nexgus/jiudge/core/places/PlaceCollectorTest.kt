package io.github.nexgus.jiudge.core.places

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Tag

class PlaceCollectorTest {
    private val collector = PlaceCollector()
    private val origin = LatLong(23.47, 120.957)

    // 緯度 23.47 度處, 緯度 1 度約 110,740 m.
    private fun north(meters: Double) = LatLong(origin.latitude + meters / 110_740.0, origin.longitude)

    private fun add(
        vararg tags: Pair<String, String>,
        at: LatLong = origin,
    ) = collector.add(tags.map { Tag(it.first, it.second) }, at)

    @Test
    fun `summit height is taken out of the name and used when ele is absent`() {
        add("man_made" to "summit_board", "name" to "玉山, 3952m")
        val place = collector.places().single()
        assertEquals("玉山", place.name)
        assertEquals(3952, place.elevationM)
        assertEquals("summit", place.kind)
    }

    @Test
    fun `ele tag wins over the number in the name`() {
        add("man_made" to "summit_board", "name" to "甲山, 100m", "ele" to "101.6")
        assertEquals(102, collector.places().single().elevationM)
    }

    @Test
    fun `only summits take a height from the name`() {
        add("waterway" to "waterfall", "name" to "乙瀑布, 30m")
        val place = collector.places().single()
        assertEquals("乙瀑布, 30m", place.name)
        assertNull(place.elevationM)
    }

    @Test
    fun `a feature of several kinds takes the earliest kind of the table`() {
        add("tourism" to "viewpoint", "natural" to "valley", "tourism" to "attraction", "name" to "丙")
        assertEquals("valley", collector.places().single().kind)
    }

    @Test
    fun `features without a name or a listed tag are ignored`() {
        add("natural" to "peak", "name" to "丁")
        add("natural" to "spring")
        add("natural" to "spring", "name" to " ")
        assertEquals(emptyList<Place>(), collector.places())
    }

    @Test
    fun `same name and kind within 5 m is one place, the one with elevation`() {
        add("natural" to "spring", "name" to "戊")
        add("natural" to "spring", "name" to "戊", "ele" to "50", at = north(4.9))
        assertEquals(listOf<Int?>(50), collector.places().map { it.elevationM })
    }

    @Test
    fun `farther apart, or of another kind or name, stays separate`() {
        add("natural" to "spring", "name" to "戊")
        add("natural" to "spring", "name" to "戊", at = north(5.2))
        add("natural" to "hot_spring", "name" to "戊")
        add("natural" to "spring", "name" to "己")
        assertEquals(4, collector.places().size)
    }

    @Test
    fun `near is the closest city, town or village`() {
        add("natural" to "spring", "name" to "庚")
        add("place" to "hamlet", "name" to "小聚落", at = north(10.0))
        add("place" to "village", "name" to "近村", at = north(500.0))
        add("place" to "city", "name" to "遠市", at = north(-900.0))
        assertEquals("近村", collector.places().single().near)
    }

    @Test
    fun `near is null without any settlement`() {
        add("natural" to "spring", "name" to "辛")
        assertNull(collector.places().single().near)
    }
}
