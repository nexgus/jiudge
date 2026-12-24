package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

private const val NOW = 10_000_000L

class RecordingNotifContentTest {
    private val info = RecInfo(distanceM = 3_456.0, finishedMs = 3_600_000, runningSince = NOW - 65_000)

    private fun guidance(remainingM: Double) = GuidanceState(GuidanceTarget.Backtrack, emptyList(), remainingM, arrived = false)

    private fun notif(
        isPaused: Boolean = false,
        alerts: Set<RecAlert> = emptySet(),
        guidance: GuidanceState? = null,
        now: Long = NOW,
        canResume: Boolean = true,
        info: RecInfo = this.info,
    ) = recordingNotif(isPaused, info, alerts, guidance, now, canResume)

    @Test
    fun `recording shows the running time and the distance without any key`() {
        val content = notif()
        assertEquals("錄製中", content.title)
        assertEquals("1:01:05・3.46 km", content.text)
        assertEquals(R.drawable.ms_fiber_manual_record_fill1, content.icon)
        assertEquals(ResumeKey.NONE, content.resumeKey)
        assertEquals("1:01:06・3.46 km", notif(now = NOW + 1_000).text)
    }

    @Test
    fun `the remaining distance is shown only while recording`() {
        assertEquals("1:01:05・3.46 km・剩餘 820 m", notif(guidance = guidance(820.0)).text)
        assertEquals("1:01:05・3.46 km・已抵達", notif(guidance = guidance(20.0).copy(arrived = true)).text)
        val paused = info.copy(finishedMs = 3_665_000, runningSince = null)
        assertEquals("1:01:05・3.46 km", notif(isPaused = true, guidance = guidance(820.0), info = paused).text)
    }

    @Test
    fun `an alert replaces the text while recording and location off comes first`() {
        assertEquals("定位功能已關閉", notif(alerts = setOf(RecAlert.LocationOff)).text)
        assertEquals("7 分鐘收不到定位訊號", notif(alerts = setOf(RecAlert.NoFix(7)), guidance = guidance(820.0)).text)
        val both = notif(alerts = linkedSetOf(RecAlert.NoFix(7), RecAlert.LocationOff))
        assertEquals("定位功能已關閉", both.text)
        assertEquals("錄製中", both.title)
    }

    @Test
    fun `paused after a write failure still shows what was recorded and can resume`() {
        val content = notif(isPaused = true, alerts = setOf(RecAlert.WriteFailed), info = info.copy(runningSince = null))
        assertEquals("已暫停", content.title)
        assertEquals("1:00:00・3.46 km", content.text)
        assertEquals(R.drawable.ms_pause, content.icon)
        assertEquals(ResumeKey.COMMAND, content.resumeKey)
    }

    @Test
    fun `without the permissions the resume key opens the app and the notification differs`() {
        val denied = notif(isPaused = true, canResume = false)
        assertEquals(ResumeKey.ACTIVITY, denied.resumeKey)
        assertNotEquals(denied, notif(isPaused = true, canResume = true))
        assertEquals(ResumeKey.NONE, notif(canResume = false).resumeKey)
    }

    @Test
    fun `each alert has its own text on the alert channel`() {
        assertEquals("手機的定位功能已關閉", alertNotif(RecAlert.LocationOff).text)
        assertEquals("已經 5 分鐘收不到定位訊號", alertNotif(RecAlert.NoFix(5)).text)
        val failed = alertNotif(RecAlert.WriteFailed)
        assertEquals("無法寫入軌跡，錄製已暫停", failed.text)
        assertEquals("錄製異常", failed.title)
        assertEquals("recording_alert", failed.kind.channel)
        assertEquals(2002, failed.kind.id)
    }
}
