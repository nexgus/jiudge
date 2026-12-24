package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.service.recording.RecAlert
import io.github.nexgus.jiudge.service.recording.RecInfo
import io.github.nexgus.jiudge.service.recording.RecState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingViewTest {
    private fun view(
        state: RecState,
        info: RecInfo = RecInfo(),
        alerts: Set<RecAlert> = emptySet(),
    ) = recordingView(state, 34.6f, alerts, info, listOf(section(24.0 to 121.0), section(24.1 to 121.0)), emptyList(), null)

    @Test
    fun `nothing is shown when not recording`() = assertNull(view(RecState.IDLE))

    @Test
    fun `the accuracy is shown until the first point of the section`() {
        val locating = view(RecState.RECORDING)!!
        assertTrue(locating.isLocating)
        assertEquals(35, locating.accuracyM)
        val running = view(RecState.RECORDING, RecInfo(runningSince = 1))!!
        assertFalse(running.isLocating)
        assertNull(running.accuracyM)
        assertEquals(2, running.pointCount)
        assertFalse("paused is not locating", view(RecState.PAUSED)!!.isLocating)
    }

    @Test
    fun `statistics, saving and the way back need two points`() {
        val one = section(24.0 to 121.0)
        assertFalse(hasEnoughPoints(emptyList()))
        assertFalse(hasEnoughPoints(listOf(one)))
        assertTrue("in all sections", hasEnoughPoints(listOf(one, one)))
        assertFalse(RecordingView(pointCount = 1).canOpenStats)
        assertTrue(RecordingView(pointCount = 2).canOpenStats)
    }

    @Test
    fun `alerts are marked only while recording`() {
        val alerts = setOf(RecAlert.NoFix(3))
        assertTrue(view(RecState.RECORDING, alerts = alerts)!!.hasAlert)
        assertNull("the last accuracy is outdated", view(RecState.RECORDING, alerts = alerts)!!.accuracyM)
        assertFalse(view(RecState.PAUSED, alerts = alerts)!!.hasAlert)
        assertFalse(view(RecState.RECORDING, alerts = setOf(RecAlert.WriteFailed))!!.hasAlert)
    }
}
