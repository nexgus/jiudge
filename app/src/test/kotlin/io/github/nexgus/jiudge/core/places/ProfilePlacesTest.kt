package io.github.nexgus.jiudge.core.places

import io.github.nexgus.jiudge.core.elevation.Elevation
import io.github.nexgus.jiudge.core.elevation.Profile
import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.paths.AddedPlace
import io.github.nexgus.jiudge.core.paths.HiddenPlace
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mapsforge.core.model.LatLong

class ProfilePlacesTest {
    @Test
    fun `place is marked where the route is nearest to it`() {
        // 路線的頂點遠在 1 km 外, 最近之處在線段的中間.
        val marks = mark(listOf(line(0, 1000)), listOf(summit(610, east = 40)))

        assertEquals(listOf(600), marks.metres(line(0, 1000)))
        assertEquals("山", marks.single().name)
        assertEquals(null, marks.single().addedId)
    }

    @Test
    fun `place farther than 50 m is not passed`() {
        assertEquals(1, mark(listOf(line(0, 1000)), listOf(summit(600, east = 49))).size)
        assertEquals(0, mark(listOf(line(0, 1000)), listOf(summit(600, east = 51))).size)
        assertEquals(0, mark(listOf(line(0, 1000)), listOf(summit(1060))).size)
    }

    @Test
    fun `out and back marks the trailhead twice and the turning point once`() {
        val route = line(0, 900, 0)

        assertEquals(listOf(0, 1800), mark(listOf(route), listOf(summit(0))).metres(route))
        assertEquals(listOf(900), mark(listOf(route), listOf(summit(900))).metres(route))
    }

    @Test
    fun `route passes again only after leaving by more than 100 m`() {
        // 由地點走到 90 m 外再折返, 與走到 110 m 外再折返.
        val lingering = line(-600, 0, 90, 0, 90, -600)
        val returning = line(-600, 0, 110, 0, 110, -600)

        assertEquals(1, mark(listOf(lingering), listOf(summit(0))).size)
        assertEquals(3, mark(listOf(returning), listOf(summit(0))).size)
    }

    @Test
    fun `pausing beside a place does not mark it again`() {
        val parts = listOf(line(0, 600), line(610, 1200))
        assertEquals(1, mark(parts, listOf(summit(605))).size)

        // 在 60 m 處暫停, 於 40 m 外繼續: 前一段沒有進入 50 m 以內, 後一段才經過.
        assertEquals(1, mark(listOf(line(0, 540), line(640, 1200)), listOf(summit(600))).size)
        // 暫停期間移動到遠處, 之後走回來.
        assertEquals(2, mark(listOf(line(0, 600), line(1200, 600)), listOf(summit(600))).size)
    }

    @Test
    fun `mark at a break belongs to the part that is nearer`() {
        // 第一段的終點距地點 40 m, 第二段的起點就在地點上. 兩者的沿線距離相同.
        val parts = listOf(line(0, 600), line(640, 1240))
        val profile = profileOf(parts)
        val marks = ProfilePlaces.mark(parts, profile, listOf(summit(640)), emptyList(), emptyList())

        assertEquals(profile.breaks, marks.map { it.sample })
    }

    @Test
    fun `hidden place matches by name, kind and position`() {
        val place = summit(300)
        val hidden = HiddenPlace(place.name, place.kind, point(304, 0))

        fun count(hide: HiddenPlace) = mark(listOf(line(0, 600)), listOf(place), hidden = listOf(hide)).size
        assertEquals(0, count(hidden))
        assertEquals(1, count(hidden.copy(name = "另一座山")))
        assertEquals(1, count(hidden.copy(kind = PlaceKind.PASS.code)))
        assertEquals(1, count(hidden.copy(at = point(306, 0))))
    }

    @Test
    fun `added place stays at the passing nearest to where it was added`() {
        val route = line(0, 900, 0)
        val near = added(point(300, 10), distanceM = 1490.0)

        assertEquals(listOf(1500), mark(listOf(route), null, listOf(near)).metres(route))
        assertEquals(listOf(300), mark(listOf(route), null, listOf(near.copy(distanceM = 310.0))).metres(route))
        // 加入後路線變短, 沿線距離已超出路線.
        assertEquals(listOf(1560), mark(listOf(route), null, listOf(near.copy(distanceM = 9000.0))).metres(route))
    }

    @Test
    fun `added place that the route no longer passes is not marked`() {
        assertEquals(0, mark(listOf(line(0, 900)), null, listOf(added(point(300, 60), 300.0))).size)
    }

    @Test
    fun `added places are marked without the place index and distances run across parts`() {
        val parts = listOf(line(0, 600), line(2000, 2600))
        val marks = mark(parts, null, listOf(added(point(2300, 0), 900.0)))

        assertEquals("a1", marks.single().addedId)
        assertEquals(900.0, profileOf(parts).samples[marks.single().sample].distanceM, 0.1)
    }

    private fun mark(
        parts: List<List<LatLong>>,
        places: List<Place>?,
        added: List<AddedPlace> = emptyList(),
        hidden: List<HiddenPlace> = emptyList(),
    ): List<ProfileMark> = ProfilePlaces.mark(parts, profileOf(parts), places, added, hidden)

    private fun profileOf(parts: List<List<LatLong>>): Profile =
        TraceStatsCalculator.compute(parts, null, null) { _, _ -> Elevation.Value(0f) }.profile

    /** 各標示處的沿線距離, 皆為 30 m 的倍數. */
    private fun List<ProfileMark>.metres(route: List<LatLong>): List<Int> {
        val samples = profileOf(listOf(route)).samples
        return map { Math.round(samples[it.sample].distanceM).toInt() }
    }

    private fun summit(
        north: Int,
        east: Int = 0,
    ) = Place("山", PlaceKind.SUMMIT.code, 1000, point(north, east), null)

    private fun added(
        at: LatLong,
        distanceM: Double,
    ) = AddedPlace("a1", "休息處", at, distanceM)

    private fun line(vararg north: Int): List<LatLong> = north.map { point(it, 0) }

    private fun point(
        north: Int,
        east: Int,
    ) = LatLong(24.0 + north * NORTH_DEG, 121.0 + east * EAST_DEG)

    private companion object {
        val ORIGIN = LatLong(24.0, 121.0)
        val NORTH_DEG = 0.01 / GeoMath.distance(ORIGIN, LatLong(24.01, 121.0))
        val EAST_DEG = 0.01 / GeoMath.distance(ORIGIN, LatLong(24.0, 121.01))
    }
}
