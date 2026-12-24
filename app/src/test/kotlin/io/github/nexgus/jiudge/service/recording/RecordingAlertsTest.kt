package io.github.nexgus.jiudge.service.recording

import kotlinx.coroutines.CoroutineScope
import org.junit.Assert.assertEquals
import org.junit.Test

private const val MINUTE = 60_000L

class RecordingAlertsTest {
    private val time = RecordingAlertsTime()
    private val started = mutableListOf<RecAlert>()
    private val alerts = RecordingAlerts(CoroutineScope(time), { time.now }) { started += it }

    private fun active() = alerts.active.value

    @Test
    fun `no fix starts after five minutes and is notified once while the minutes grow`() {
        alerts.onResumed()
        time.runFor(5 * MINUTE - 1)
        assertEquals(emptySet<RecAlert>(), active())
        time.runFor(1)
        assertEquals(setOf(RecAlert.NoFix(5)), active())
        time.runFor(MINUTE)
        assertEquals(setOf(RecAlert.NoFix(6)), active())
        time.runFor(3 * MINUTE)
        assertEquals(setOf(RecAlert.NoFix(9)), active())
        assertEquals(listOf<RecAlert>(RecAlert.NoFix(5)), started)
    }

    @Test
    fun `a fix ends the alert and restarts the count from that fix`() {
        alerts.onResumed()
        time.runFor(5 * MINUTE + 20_000)
        alerts.onFix()
        assertEquals(emptySet<RecAlert>(), active())
        time.runFor(5 * MINUTE - 1)
        assertEquals(emptySet<RecAlert>(), active())
        time.runFor(1)
        assertEquals(setOf(RecAlert.NoFix(5)), active())
        assertEquals(2, started.size)
    }

    @Test
    fun `fixes keep arriving and nothing starts`() {
        alerts.onResumed()
        repeat(20) {
            time.runFor(MINUTE)
            alerts.onFix()
        }
        assertEquals(emptyList<RecAlert>(), started)
    }

    @Test
    fun `pausing ends no fix and resuming counts from the start`() {
        alerts.onResumed()
        time.runFor(6 * MINUTE)
        alerts.onPaused()
        assertEquals(emptySet<RecAlert>(), active())
        time.runFor(60 * MINUTE)
        assertEquals(1, started.size)
        alerts.onResumed()
        time.runFor(5 * MINUTE - 1)
        assertEquals(emptySet<RecAlert>(), active())
        time.runFor(1)
        assertEquals(setOf(RecAlert.NoFix(5)), active())
    }

    @Test
    fun `location off is one occurrence until it is turned on again`() {
        alerts.onResumed()
        alerts.onServiceEnabled(false)
        alerts.onServiceEnabled(false)
        assertEquals(setOf(RecAlert.LocationOff), active())
        assertEquals(1, started.size)
        alerts.onServiceEnabled(true)
        assertEquals(emptySet<RecAlert>(), active())
        alerts.onServiceEnabled(false)
        assertEquals(2, started.size)
    }

    @Test
    fun `location off is judged only while recording`() {
        alerts.onServiceEnabled(false)
        assertEquals(emptySet<RecAlert>(), active())
        alerts.onResumed()
        assertEquals(setOf(RecAlert.LocationOff), active())
        alerts.onPaused()
        assertEquals(emptySet<RecAlert>(), active())
    }

    @Test
    fun `alerts of different kinds coexist`() {
        alerts.onResumed()
        alerts.onServiceEnabled(false)
        time.runFor(6 * MINUTE)
        assertEquals(setOf(RecAlert.LocationOff, RecAlert.NoFix(6)), active())
        assertEquals(listOf(RecAlert.LocationOff, RecAlert.NoFix(5)), started)
    }

    @Test
    fun `write failure survives the pause it causes and ends on resume`() {
        alerts.onResumed()
        alerts.onWriteFailed()
        alerts.onPaused()
        alerts.onWriteFailed()
        assertEquals(setOf(RecAlert.WriteFailed), active())
        assertEquals(1, started.size)
        alerts.onResumed()
        assertEquals(emptySet<RecAlert>(), active())
        alerts.onWriteFailed()
        assertEquals(2, started.size)
    }

    @Test
    fun `ending the recording ends every alert`() {
        alerts.onResumed()
        alerts.onServiceEnabled(false)
        alerts.onWriteFailed()
        alerts.onEnded()
        assertEquals(emptySet<RecAlert>(), active())
        time.runFor(60 * MINUTE)
        assertEquals(emptySet<RecAlert>(), active())
    }
}
