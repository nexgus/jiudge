package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.paths.CREATED
import io.github.nexgus.jiudge.core.paths.PlanSegment
import io.github.nexgus.jiudge.core.paths.TraceCodec
import io.github.nexgus.jiudge.core.paths.TrackPoint
import io.github.nexgus.jiudge.core.paths.TrackSection
import io.github.nexgus.jiudge.core.paths.at
import io.github.nexgus.jiudge.core.paths.joined
import io.github.nexgus.jiudge.core.paths.ll
import io.github.nexgus.jiudge.core.paths.parse
import io.github.nexgus.jiudge.core.paths.planSections
import io.github.nexgus.jiudge.core.paths.planSegments
import io.github.nexgus.jiudge.core.paths.planWaypoints
import io.github.nexgus.jiudge.core.paths.sectionsOf
import io.github.nexgus.jiudge.core.paths.toSavedPath
import io.github.nexgus.jiudge.core.paths.trackPoint
import io.github.nexgus.jiudge.core.paths.waypointsOf
import io.github.nexgus.jiudge.core.storage.PathKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import kotlin.random.Random

class PlanDocTest {
    /** 沿經線相距約 1.1 km 的點. */
    private fun p(i: Int) = ll(24 + i / 100.0, 121.0)

    private fun seg(
        from: Int,
        to: Int,
        imported: Boolean = false,
        gap: Boolean = false,
    ) = PlanSegment(listOf(p(from), p(to)), imported, gap)

    private fun doc(vararg segments: PlanSegment) = PlanDoc.of(planSections(*segments))

    private val PlanDoc.waypoints: List<LatLong> get() = pathPoints.map { it.at }

    private val single = PlanDoc.EMPTY.appended(p(0), emptyList())
    private val simple = doc(seg(0, 1), seg(1, 2), seg(2, 3))

    /** 0-1-2, 3-4, 5-6-7 三個不相連的部分. */
    private val broken = doc(seg(0, 1), seg(1, 2), seg(3, 4, gap = true), seg(5, 6, gap = true), seg(6, 7))

    @Test
    fun `points are appended after the last point`() {
        assertEquals(listOf(listOf(p(0))), single.parts)
        assertFalse(single.hasRoute)
        val two = single.appended(p(1), listOf(p(0), p(1)))
        assertEquals(doc(seg(0, 1)), two)
        assertTrue(two.hasRoute)
        assertEquals(listOf(p(5), p(6), p(7), p(8)), broken.appended(p(8), listOf(p(7), p(8))).parts.last())
    }

    @Test
    fun `removing the last point drops its segment`() {
        assertEquals(doc(seg(0, 1), seg(1, 2)), simple.withoutLast())
        assertEquals(single, doc(seg(0, 1)).withoutLast())
        assertEquals(PlanDoc.EMPTY, single.withoutLast())
    }

    @Test
    fun `parts stay separate and one with a single segment is removed as a whole`() {
        val shorter = broken.withoutLast()
        assertEquals(listOf(p(5), p(6)), shorter.parts.last())
        val two = shorter.withoutLast()
        assertEquals(listOf(listOf(p(0), p(1), p(2)), listOf(p(3), p(4))), two.parts)
        assertEquals(listOf(listOf(p(0), p(1), p(2))), two.withoutLast().parts)
    }

    @Test
    fun `both ends of an imported segment are fixed`() {
        val doc = doc(seg(0, 1), seg(1, 2, imported = true), seg(2, 3), seg(3, 4))
        assertEquals(listOf(false, true, true, false, false), doc.pathPoints.map { it.isImported })
        assertTrue(doc.canRemoveLast)
        assertFalse(doc(seg(0, 1, imported = true)).canRemoveLast)
        assertFalse(PlanDoc.EMPTY.canRemoveLast)
        assertTrue(single.canRemoveLast)
        // 已不相鄰的匯入的路段不影響下一部分的點.
        val apart = doc(seg(0, 1, imported = true), seg(2, 3, gap = true))
        assertEquals(listOf(true, true, false, false), apart.pathPoints.map { it.isImported })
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
        val doc = PlanDoc.of(sectionsOf(List(3, ::p), listOf(seg(0, 1), PlanSegment(listOf(off, ll(24.015, 121.0), p(2))))))
        assertEquals(listOf(listOf(p(0), p(1), ll(24.015, 121.0), p(2))), doc.parts)
        assertEquals(List(3, ::p), doc.waypoints)
    }

    @Test
    fun `a recorded or imported part is one leg that cannot be removed`() {
        val recorded = TrackSection(listOf(trackPoint(0).copy(network = true), trackPoint(5), trackPoint(9)), endedAt = at(12))
        val alone = TrackSection(listOf(trackPoint(20)))
        val doc = PlanDoc.of(listOf(recorded, alone))
        assertFalse(doc.canRemoveLast)
        assertEquals(listOf(trackPoint(0).at, trackPoint(9).at, trackPoint(20).at), doc.waypoints)
        assertTrue(doc.pathPoints.all { it.isImported })
        val longer = doc.appended(p(1), listOf(trackPoint(20).at, p(1))).appended(p(2), listOf(p(1), p(2)))
        assertTrue(longer.canRemoveLast)
        val once = longer.withoutLast().withoutLast()
        assertEquals(doc, once)
        assertFalse(once.canRemoveLast)
        val one = PlanDoc.of(listOf(recorded))
        assertEquals(one, one.appended(p(1), listOf(trackPoint(9).at, p(1))).withoutLast())
        assertEquals(recorded.endedAt, one.sections.single().endedAt)
    }

    /** 一個檔案轉換後的編輯行為, 與以點及路段為內容時逐步相同. */
    private fun assertSameAsBefore(vararg lines: String) {
        val parsed = parse(*lines)!!
        val segments = parsed.planSegments()
        assertSame(
            OldPlanDoc.of(parsed.planWaypoints(segments), segments),
            PlanDoc.of(parsed.toSections()),
        )
    }

    private fun TraceCodec.Parsed.toSections() = toSavedPath(PathKind.PLAN, CREATED, emptySet())!!.sections

    private fun assertSame(
        old: OldPlanDoc,
        new: PlanDoc,
    ) {
        assertStep(old, new)
        // 加點後逐一取消, 直到不能取消為止.
        val at = p(900)
        val route = { last: LatLong? -> listOfNotNull(last, p(899), at) }
        var (before, after) = old.appended(at, route(old.waypoints.lastOrNull())) to new.appended(at, route(new.last))
        assertStep(before, after)
        while (before.canRemoveLast) {
            before = before.withoutLast()
            after = after.withoutLast()
            assertStep(before, after)
        }
    }

    private fun assertStep(
        old: OldPlanDoc,
        new: PlanDoc,
    ) {
        assertEquals(old.pathPoints(), new.pathPoints)
        assertEquals(old.parts, new.parts)
        assertEquals(old.canRemoveLast, new.canRemoveLast)
        assertEquals(old.hasRoute, new.hasRoute)
        assertEquals(old.isEmpty, new.isEmpty)
        assertEquals(old.lengthM, new.lengthM, 1e-6)
    }

    private fun wpt(
        i: Int,
        lat: Double,
    ) = """{"k":"wpt","i":$i,"lat":$lat,"lon":121.0}"""

    private fun line(
        i: Int,
        vararg lats: Double,
        extra: String = "",
    ) = """{"k":"seg","i":$i,"pts":[${lats.joinToString { "[$it,121.0]" }}]$extra}"""

    @Test
    fun `plans of every older version are edited as before`() {
        val imported = ""","origin":"gpx""""
        val importedNow = ""","origin":"import""""
        val gap = ""","gap":true"""
        val (v1, v2, v3) =
            listOf(
                """{"v":1,"type":"plan","name":"a","createdAt":$CREATED,"app":"jiudge","appVersion":"0.1"}""",
                """{"v":2,"name":"a","createdAt":$CREATED,"app":"jiudge"}""",
                """{"v":3,"name":"a","createdAt":$CREATED,"origin":"import"}""",
            )
        for (header in listOf(v1, v2)) {
            assertSameAsBefore(header, wpt(0, 24.0), wpt(1, 24.1), wpt(2, 24.2), line(0, 24.0, 24.05, 24.1), line(1, 24.1, 24.2))
            // 接點相差數十公分.
            assertSameAsBefore(header, line(0, 24.0, 24.05, 24.1), line(1, 24.100003, 24.2))
            // 匯入的路段不相連, 其後為規劃的路段.
            assertSameAsBefore(
                header,
                line(0, 24.0, 24.1, extra = imported),
                line(1, 24.3, 24.4, extra = imported),
                line(2, 24.4, 24.45, 24.5),
            )
        }
        val marks = (0..5).map { wpt(it, 24 + it / 10.0) }.toTypedArray()
        assertSameAsBefore(
            v3,
            *marks,
            line(0, 24.0, 24.1),
            line(1, 24.2, 24.3, extra = importedNow + gap),
            line(2, 24.4, 24.5, extra = gap),
        )
        // 點與路段的端點不同, 以及中間的路段遺失.
        assertSameAsBefore(v3, wpt(0, 24.01), wpt(1, 24.11), line(0, 24.0, 24.1))
        assertSameAsBefore(v3, line(0, 24.0, 24.1), line(2, 24.2, 24.3))
    }

    @Test
    fun `any mixture of legs and gaps is edited as before`() {
        val random = Random(4)
        repeat(300) {
            var next = 0
            val segments =
                List(random.nextInt(1, 7)) { i ->
                    val isGap = i > 0 && random.nextInt(3) == 0
                    if (isGap) next++
                    val from = next
                    next += random.nextInt(1, 4)
                    PlanSegment((from..next).map(::p), imported = random.nextInt(3) == 0, gap = isGap)
                }
            val waypoints = waypointsOf(segments)
            assertSame(OldPlanDoc.of(waypoints, segments), PlanDoc.of(sectionsOf(waypoints, segments)))
        }
        assertSame(OldPlanDoc.EMPTY, PlanDoc.EMPTY)
        assertSame(OldPlanDoc(listOf(p(0)), emptyList()), PlanDoc.of(sectionsOf(listOf(p(0)), emptyList())))
    }

    @Test
    fun `an unmarked last point becomes the end of a leg before points follow it`() {
        val section = TrackSection(listOf(TrackPoint(24.0, 121.0, null), TrackPoint(24.01, 121.0, null)))
        val doc = PlanDoc.of(listOf(section))
        assertEquals(doc, PlanDoc.of(doc.sections))
        assertEquals(listOf(p(0), p(1), p(2)), doc.appended(p(2), listOf(p(1), p(2))).waypoints)
    }
}
