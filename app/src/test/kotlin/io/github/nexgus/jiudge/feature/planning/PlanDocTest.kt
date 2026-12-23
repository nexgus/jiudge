package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.overlay.CrosshairTarget
import io.github.nexgus.jiudge.core.paths.PlanSegment
import io.github.nexgus.jiudge.core.paths.ll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong

class PlanDocTest {
    /** 沿經線相距約 1.1 km 的點. */
    private fun p(i: Int) = ll(24 + i / 100.0, 121.0)

    private fun seg(
        from: Int,
        to: Int,
        imported: Boolean = false,
        gap: Boolean = false,
    ) = PlanSegment(listOf(p(from), p(to)), imported, gap)

    private val single = PlanDoc(listOf(p(0)), emptyList())
    private val simple = PlanDoc(List(4, ::p), listOf(seg(0, 1), seg(1, 2), seg(2, 3)))

    /** 0-1-2, 3-4, 5-6-7 三個不相連的部分. */
    private val broken =
        PlanDoc(List(8, ::p), listOf(seg(0, 1), seg(1, 2), seg(3, 4, gap = true), seg(5, 6, gap = true), seg(6, 7)))

    private fun aimed(
        at: LatLong,
        toleranceM: Double = 50.0,
    ) = Crosshair(at, toleranceM, 100.0)

    /** 每一段的首尾與對應的點相同, 且點數等於段數加上部分數 (PIS §2.1.2). */
    private fun assertConsistent(doc: PlanDoc) {
        if (!doc.hasRoute) return assertTrue(doc.waypoints.size <= 1)
        assertFalse(doc.segments.first().gap)
        assertEquals(doc.waypoints.size, doc.segments.size + doc.parts.size)
        var gaps = 0
        doc.segments.forEachIndexed { i, segment ->
            if (segment.gap) gaps++
            assertEquals(doc.waypoints[i + gaps], segment.points.first())
            assertEquals(doc.waypoints[i + gaps + 1], segment.points.last())
        }
    }

    @Test
    fun `points are appended after the last point`() {
        val one = PlanDoc.EMPTY.appended(p(0), emptyList())
        assertEquals(single, one)
        assertEquals(listOf(listOf(p(0))), one.parts)
        assertFalse(one.hasRoute)
        val two = one.appended(p(1), listOf(p(0), p(1)))
        assertEquals(PlanDoc(listOf(p(0), p(1)), listOf(seg(0, 1))), two)
        assertConsistent(broken.appended(p(8), listOf(p(7), p(8))))
    }

    @Test
    fun `removing an end drops its segment and needs no route`() {
        assertFalse(simple.needsRouteToRemove(0))
        assertFalse(simple.needsRouteToRemove(3))
        assertEquals(PlanDoc(listOf(p(1), p(2), p(3)), listOf(seg(1, 2), seg(2, 3))), simple.removed(0))
        assertEquals(PlanDoc(listOf(p(0), p(1), p(2)), listOf(seg(0, 1), seg(1, 2))), simple.removed(3))
        assertEquals(single, PlanDoc(listOf(p(0), p(1)), listOf(seg(0, 1))).removed(1))
        assertEquals(PlanDoc(listOf(p(1)), emptyList()), PlanDoc(listOf(p(0), p(1)), listOf(seg(0, 1))).removed(0))
        assertEquals(PlanDoc.EMPTY, single.removed(0))
    }

    @Test
    fun `removing a middle point joins its neighbours`() {
        assertTrue(simple.needsRouteToRemove(1))
        assertEquals(PlanDoc(listOf(p(0), p(2), p(3)), listOf(seg(0, 2), seg(2, 3))), simple.removed(1, listOf(p(0), p(2))))
    }

    @Test
    fun `parts stay separate when points are removed`() {
        for (point in broken.waypoints.indices) {
            val route = if (broken.needsRouteToRemove(point)) listOf(p(point - 1), p(point + 1)) else emptyList()
            assertConsistent(broken.removed(point, route))
        }
        // 第一點與中間的點.
        assertEquals(3, broken.removed(0).parts.size)
        assertEquals(3, broken.removed(6, listOf(p(5), p(7))).parts.size)
        // 部分的第一點, 下一段仍不與前一部分相連.
        assertEquals(listOf(p(6), p(7)), broken.removed(5).parts.last())
        // 只有一段的部分整個移除.
        for (point in listOf(3, 4)) {
            assertEquals(listOf(listOf(p(0), p(1), p(2)), listOf(p(5), p(6), p(7))), broken.removed(point).parts)
        }
    }

    @Test
    fun `the first part can be removed as a whole`() {
        val doc = PlanDoc(List(4, ::p), listOf(seg(0, 1), seg(2, 3, gap = true)))
        assertEquals(PlanDoc(listOf(p(2), p(3)), listOf(seg(2, 3))), doc.removed(0))
        assertEquals(PlanDoc(listOf(p(0), p(1)), listOf(seg(0, 1))), doc.removed(3))
    }

    @Test
    fun `a segment is split without changing its shape`() {
        val at = ll(24.015, 121.0)
        val found = broken.target(aimed(at)) as CrosshairTarget.OnSegment
        assertEquals(1, found.index)
        val split = broken.split(found.index, found.at)
        assertEquals(2, broken.insertedPoint(found.index))
        assertConsistent(split)
        assertEquals(broken.lengthM, split.lengthM, 0.01)
        assertEquals(9, split.waypoints.size)
        val later = broken.target(aimed(ll(24.065, 121.0))) as CrosshairTarget.OnSegment
        assertConsistent(broken.split(later.index, later.at))
        assertEquals(7, broken.insertedPoint(later.index))
        val atGap = broken.target(aimed(ll(24.035, 121.0))) as CrosshairTarget.OnSegment
        assertConsistent(broken.split(atGap.index, atGap.at))
        assertEquals(3, broken.split(atGap.index, atGap.at).parts.size)
    }

    @Test
    fun `moving a point replaces the segments joined to it`() {
        val to = ll(24.01, 121.01)
        val moved = simple.moved(1, to, listOf(p(0), to), listOf(to, p(2)))
        assertConsistent(moved)
        assertEquals(listOf(p(0), to, p(2), p(3)), moved.waypoints)
        assertConsistent(simple.moved(0, to, null, listOf(to, p(1))))
        assertConsistent(simple.moved(3, to, listOf(p(2), to), null))
        assertConsistent(broken.moved(3, to, null, listOf(to, p(4))))
        assertEquals(PlanDoc(listOf(to), emptyList()), single.moved(0, to, null, null))
    }

    @Test
    fun `neighbours do not cross a gap`() {
        assertEquals(p(1), broken.previous(2))
        assertNull(broken.next(2))
        assertNull(broken.previous(3))
        assertEquals(p(4), broken.next(3))
        assertNull(broken.previous(0))
        assertNull(broken.next(7))
    }

    @Test
    fun `both ends of an imported segment are fixed`() {
        val doc = PlanDoc(List(5, ::p), listOf(seg(0, 1), seg(1, 2, imported = true), seg(2, 3), seg(3, 4)))
        assertEquals(listOf(false, true, true, false, false), doc.waypoints.indices.map(doc::isFixed))
        assertTrue(doc.canRemoveLast)
        assertFalse(PlanDoc(List(2, ::p), listOf(seg(0, 1, imported = true))).canRemoveLast)
        assertFalse(PlanDoc.EMPTY.canRemoveLast)
        assertTrue(single.canRemoveLast)
        // 已不相鄰的匯入的路段不影響下一部分的點.
        val apart = PlanDoc(List(4, ::p), listOf(seg(0, 1, imported = true), seg(2, 3, gap = true)))
        assertEquals(listOf(true, true, false, false), apart.waypoints.indices.map(apart::isFixed))
    }

    @Test
    fun `the crosshair is on a point before it is on a segment`() {
        assertEquals(CrosshairTarget.OnPoint(1), simple.target(aimed(ll(24.0101, 121.0))))
        assertTrue(simple.target(aimed(ll(24.015, 121.0001))) is CrosshairTarget.OnSegment)
        assertNull(simple.target(aimed(ll(24.015, 121.01))))
        assertNull(broken.target(aimed(ll(24.025, 121.0))))
        assertNull(PlanDoc.EMPTY.target(aimed(p(0))))
    }

    @Test
    fun `the segments joined to a moving point are located along the whole path`() {
        val unit = simple.lengthM / 3
        assertEquals(0.0, simple.rangeAround(0)!!.start, 0.01)
        assertEquals(unit, simple.rangeAround(0)!!.endInclusive, 1.0)
        assertEquals(unit, simple.rangeAround(2)!!.start, 1.0)
        assertEquals(3 * unit, simple.rangeAround(2)!!.endInclusive, 1.0)
        // 不計入部分之間的空隙.
        assertEquals(2 * unit, broken.rangeAround(3)!!.start, 1.0)
        assertEquals(3 * unit, broken.rangeAround(3)!!.endInclusive, 1.0)
        assertNull(single.rangeAround(0))
    }

    @Test
    fun `route ends become the points themselves`() {
        val near = ll(24.000001, 121.0)
        assertEquals(listOf(p(0), p(1), p(2)), joined(p(0), listOf(near, p(1), p(2)), p(2)))
        // 離路的端點以直線連接.
        val road = ll(24.0, 121.001)
        assertEquals(listOf(p(0), road, p(2)), joined(p(0), listOf(road, p(2)), p(2)))
        assertEquals(listOf(p(0), p(2)), joined(p(0), listOf(p(0), p(2)), p(2)))
    }

    @Test
    fun `segments of an older file are made to meet at the points`() {
        val off = ll(24.010003, 121.0)
        val doc = PlanDoc.of(List(3, ::p), listOf(seg(0, 1), PlanSegment(listOf(off, ll(24.015, 121.0), p(2)))))
        assertConsistent(doc)
        assertEquals(listOf(p(1), ll(24.015, 121.0), p(2)), doc.segments[1].points)
        assertEquals(broken, PlanDoc.of(broken.waypoints, broken.segments))
    }
}
