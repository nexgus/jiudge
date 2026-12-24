package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.paths.PlanSegment
import io.github.nexgus.jiudge.core.paths.ll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun `removing the last point drops its segment`() {
        assertEquals(PlanDoc(listOf(p(0), p(1), p(2)), listOf(seg(0, 1), seg(1, 2))), simple.withoutLast())
        assertEquals(single, PlanDoc(listOf(p(0), p(1)), listOf(seg(0, 1))).withoutLast())
        assertEquals(PlanDoc.EMPTY, single.withoutLast())
    }

    @Test
    fun `parts stay separate and one with a single segment is removed as a whole`() {
        val shorter = broken.withoutLast()
        assertConsistent(shorter)
        assertEquals(listOf(p(5), p(6)), shorter.parts.last())
        val two = shorter.withoutLast()
        assertConsistent(two)
        assertEquals(listOf(listOf(p(0), p(1), p(2)), listOf(p(3), p(4))), two.parts)
        assertEquals(listOf(listOf(p(0), p(1), p(2))), two.withoutLast().parts)
    }

    @Test
    fun `both ends of an imported segment are fixed`() {
        val doc = PlanDoc(List(5, ::p), listOf(seg(0, 1), seg(1, 2, imported = true), seg(2, 3), seg(3, 4)))
        assertEquals(listOf(false, true, true, false, false), doc.pathPoints().map { it.isImported })
        assertTrue(doc.canRemoveLast)
        assertFalse(PlanDoc(List(2, ::p), listOf(seg(0, 1, imported = true))).canRemoveLast)
        assertFalse(PlanDoc.EMPTY.canRemoveLast)
        assertTrue(single.canRemoveLast)
        // 已不相鄰的匯入的路段不影響下一部分的點.
        val apart = PlanDoc(List(4, ::p), listOf(seg(0, 1, imported = true), seg(2, 3, gap = true)))
        assertEquals(listOf(true, true, false, false), apart.pathPoints().map { it.isImported })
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
