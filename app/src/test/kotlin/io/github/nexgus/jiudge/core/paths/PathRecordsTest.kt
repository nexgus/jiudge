package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.PathKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PathRecordsTest {
    private fun position(
        second: Double,
        vararg sections: List<Int>,
    ): Double? = photoPosition(track(*sections).sections, CREATED + (second * 1000).toLong())?.let { (it.latitude - 24) * 10_000 }

    private fun assertPosition(
        expected: Double,
        second: Double,
        vararg sections: List<Int>,
    ) = assertEquals(expected, position(second, *sections)!!, 1e-6)

    @Test
    fun `a photo is placed by time between two points`() {
        assertPosition(12.5, 12.5, listOf(0, 10, 20))
        assertPosition(10.0, 10.0, listOf(0, 10, 20))
    }

    @Test
    fun `a photo outside the recording takes the nearer end`() {
        assertPosition(5.0, 1.0, listOf(5, 10))
        assertPosition(10.0, 99.0, listOf(5, 10))
    }

    @Test
    fun `a photo between sections takes the end of the earlier one`() {
        assertPosition(10.0, 90.0, listOf(0, 10), listOf(100, 110))
        assertPosition(105.0, 105.0, listOf(0, 10), listOf(100, 110))
    }

    @Test
    fun `points whose time goes backwards do not break the placement`() {
        assertPosition(6.0, 6.0, listOf(0, 10, 5, 20))
    }

    @Test
    fun `a photo is placed along the line between the points with a time`() {
        // 第二點沒有時刻且偏離前後兩點的連線, 照片仍在路線上.
        val line =
            listOf(
                ll(24.0, 121.0) to null,
                ll(24.01, 121.0) to 0,
                ll(24.01, 121.01) to null,
                ll(24.0, 121.01) to 100,
                ll(23.9, 121.0) to null,
            )
        val section = TrackSection(line.map { (at, second) -> TrackPoint(at.latitude, at.longitude, second?.let(::at)) })

        assertEquals(ll(24.01, 121.0), photoPosition(listOf(section), at(-5)))
        assertEquals(ll(24.0, 121.01), photoPosition(listOf(section), at(500)))
        assertEquals(24.01, photoPosition(listOf(section), at(20))!!.latitude, 1e-9)
        assertEquals(121.01, photoPosition(listOf(section), at(80))!!.longitude, 1e-9)
    }

    @Test
    fun `a photo on a line without any time takes the first point`() {
        val sections = track(listOf(0, 10), listOf(20)).sections.map { s -> s.copy(points = s.points.map { it.copy(timeMs = null) }) }

        assertEquals(ll(24.0, 121.0), photoPosition(sections, at(15)))
    }

    @Test
    fun `without points there is no position`() {
        assertNull(photoPosition(emptyList(), CREATED))
    }

    @Test
    fun `joints are listed once and gaps split the line`() {
        val path =
            plan(
                PlanSegment(listOf(ll(1.0, 0.0), ll(2.0, 0.0))),
                PlanSegment(listOf(ll(2.0, 0.0), ll(3.0, 0.0))),
                PlanSegment(listOf(ll(3.0, 0.0), ll(4.0, 0.0)), gap = true),
            )
        assertEquals(listOf(listOf(1.0, 2.0, 3.0), listOf(3.0, 4.0)), path.parts().map { p -> p.map { it.latitude } })
    }

    @Test
    fun `the distance between parts is not counted`() {
        val near = PlanSegment(listOf(ll(24.0, 121.0), ll(24.01, 121.0)))
        val far = PlanSegment(listOf(ll(25.0, 121.0), ll(25.01, 121.0)), gap = true)
        val whole = plan(near, far).toSummary("a").distanceM
        assertEquals(plan(near).toSummary("a").distanceM + plan(far).toSummary("a").distanceM, whole, 1e-6)
    }

    @Test
    fun `the activity date is the first point of a track and the creation of a plan`() {
        assertEquals(at(7), track(listOf(7, 9)).activityAt)
        assertEquals(CREATED, plan().activityAt)
        assertEquals(CREATED, track(listOf(7, 9)).copy(kind = PathKind.PLAN).activityAt)
        val untimed = TrackSection(listOf(trackPoint(1).copy(timeMs = null)))
        assertEquals(at(7), track(listOf(7, 9)).let { it.copy(sections = listOf(untimed) + it.sections) }.activityAt)
        assertEquals(CREATED, track(listOf(7)).copy(sections = listOf(untimed)).activityAt)
    }
}
