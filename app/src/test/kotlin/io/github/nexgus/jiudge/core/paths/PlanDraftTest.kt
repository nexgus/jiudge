package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.PathKind
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.StringWriter

class PlanDraftTest {
    private fun written(draft: PlanDraft): String = StringWriter().also(draft::write).toString()

    private fun reread(draft: PlanDraft): PlanDraft? = PlanDraft.read(written(draft).reader())

    @Test
    fun `a new plan with a single point survives`() {
        val draft =
            PlanDraft(
                null,
                plan(createdAt = 0).copy(sections = listOf(TrackSection(listOf(TrackPoint(24.0, 121.0, null, mark = WaypointMark.PLAN))))),
            )
        assertEquals(draft, reread(draft))
        assertEquals(setOf("v", "name", "origin"), JSONObject(written(draft).lines().first()).keys().asSequence().toSet())
    }

    @Test
    fun `everything of an edited plan survives`() {
        val segments =
            arrayOf(
                PlanSegment(listOf(ll(1.0, 1.0), ll(2.0, 2.0)), imported = true),
                PlanSegment(listOf(ll(3.0, 3.0), ll(4.0, 4.0)), imported = true, gap = true),
            )
        val draft =
            PlanDraft(
                source = "plans/上山-1.jsonl",
                path =
                    plan(*segments, createdAt = 0, origin = SavedPath.ORIGIN_IMPORT).copy(
                        name = "上山",
                        hidden = listOf(HiddenPlace("山", "peak", ll(1.6, 1.6))),
                        unknown = listOf("""{"k":"new"}"""),
                    ),
            )
        assertEquals(draft, reread(draft))
    }

    @Test
    fun `times, sources, ends, photos and the recording id of an edited track survive`() {
        val base =
            track(listOf(0, 10), listOf(20), recId = REC_ID, photos = listOf(PhotoMark("a.jpg", at(0), ll(24.0, 121.0))), createdAt = 0)
        val sections =
            listOf(
                TrackSection(base.sections[0].points.map { it.copy(network = true) }, endedAt = at(12)),
                TrackSection(base.sections[1].points + TrackPoint(24.1, 121.0, null, mark = WaypointMark.PLAN)),
            )
        val draft = PlanDraft("plans/a.jsonl", base.copy(kind = PathKind.PLAN, sections = sections))
        assertEquals(draft, reread(draft))
    }

    @Test
    fun `a draft of an older version is converted`() {
        val waypoint = """{"k":"wpt","i":0,"lat":1.0,"lon":1.0}"""
        val single = PlanDraft.read(("""{"v":3,"name":"","source":"a.jsonl"}""" + "\n" + waypoint).reader())!!
        assertEquals("a.jsonl", single.source)
        assertEquals(listOf(TrackSection(listOf(TrackPoint(1.0, 1.0, null, mark = WaypointMark.PLAN)))), single.path.sections)
        val legs =
            listOf(
                """{"v":3,"name":"上山","origin":"import"}""",
                """{"k":"seg","i":0,"pts":[[1.0,1.0],[2.0,2.0]],"origin":"import"}""",
                """{"k":"seg","i":1,"pts":[[2.0,2.0],[2.5,2.0],[3.0,3.0]]}""",
            )
        val path = PlanDraft.read(legs.joinToString("\n").reader())!!.path
        assertEquals(
            listOf(null, WaypointMark.FIXED, null, WaypointMark.PLAN),
            path.sections
                .single()
                .points
                .map { it.mark },
        )
        assertEquals(SavedPath.ORIGIN_IMPORT, path.origin)
    }

    @Test
    fun `a draft without points or with an invalid header is rejected`() {
        val header = """{"v":4,"name":""}"""
        assertNull(PlanDraft.read(header.reader()))
        assertNull(PlanDraft.read("""{"v":5,"name":""}""".plus("\n{\"k\":\"wpt\",\"i\":0,\"lat\":1.0,\"lon\":1.0}").reader()))
        assertNull(PlanDraft.read("".reader()))
    }
}
