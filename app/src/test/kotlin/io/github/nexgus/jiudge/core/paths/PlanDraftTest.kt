package io.github.nexgus.jiudge.core.paths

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
        val draft = PlanDraft("", null, SavedPath.ORIGIN_JIUDGE, listOf(ll(24.0, 121.0)), emptyList())
        assertEquals(draft, reread(draft))
        assertEquals(setOf("v", "name", "origin"), JSONObject(written(draft).lines().first()).keys().asSequence().toSet())
    }

    @Test
    fun `everything of an edited plan survives`() {
        val segments =
            listOf(
                PlanSegment(listOf(ll(1.0, 1.0), ll(2.0, 2.0)), imported = true),
                PlanSegment(listOf(ll(3.0, 3.0), ll(4.0, 4.0)), imported = true, gap = true),
            )
        val draft =
            PlanDraft(
                name = "上山",
                source = "上山-1.jsonl",
                origin = SavedPath.ORIGIN_IMPORT,
                waypoints = waypointsOf(segments),
                segments = segments,
                added = listOf(AddedPlace("0a1b2c3d", "涼亭", ll(1.5, 1.5), 3.0)),
                hidden = listOf(HiddenPlace("山", "peak", ll(1.6, 1.6))),
                unknown = listOf("""{"k":"new"}"""),
            )
        assertEquals(draft, reread(draft))
    }

    @Test
    fun `a draft without points or with an invalid header is rejected`() {
        val header = """{"v":3,"name":""}"""
        assertNull(PlanDraft.read(header.reader()))
        assertNull(PlanDraft.read("""{"v":4,"name":""}""".plus("\n{\"k\":\"wpt\",\"i\":0,\"lat\":1.0,\"lon\":1.0}").reader()))
        assertNull(PlanDraft.read("".reader()))
    }
}
