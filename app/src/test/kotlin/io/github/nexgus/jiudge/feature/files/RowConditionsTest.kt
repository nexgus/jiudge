package io.github.nexgus.jiudge.feature.files

import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.PathSummary
import io.github.nexgus.jiudge.service.recording.RecState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 清單各列在錄製期間的操作 (PES §6.3, §9.2). */
class RowConditionsTest {
    private val track = path("a", PathKind.TRACK)
    private val plan = path("p", PathKind.PLAN)

    private fun path(
        name: String,
        kind: PathKind,
    ) = PathSummary("$name.jsonl", name, kind, "jiudge", 1, 1, 0.0)

    @Test
    fun `only a track can be continued, and only when not recording`() {
        assertTrue(RowConditions().canContinue(track))
        assertFalse(RowConditions().canContinue(plan))
        for (state in listOf(RecState.RECORDING, RecState.PAUSED)) assertFalse(RowConditions(recording = state).canContinue(track))
    }

    @Test
    fun `the source of a continuation cannot be renamed or deleted`() {
        val conditions = RowConditions(recording = RecState.RECORDING, source = track.file)
        assertTrue(conditions.isRecording(track))
        assertFalse(conditions.canChange(track))
        assertTrue(conditions.canChange(plan))
        assertTrue("the other items use the content of the file", conditions.canExport)
    }

    @Test
    fun `one export at a time`() = assertFalse(RowConditions(isExporting = true).canExport)

    @Test
    fun `only one video is made at a time`() {
        assertTrue(RowConditions().canMakeVideo)
        assertFalse(RowConditions(isMakingVideo = true).canMakeVideo)
    }
}
