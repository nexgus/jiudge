package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.feature.preflight.MapVersionStatus
import io.github.nexgus.jiudge.service.download.CheckState
import io.github.nexgus.jiudge.service.download.ItemCheck
import io.github.nexgus.jiudge.service.download.ItemStatus
import io.github.nexgus.jiudge.service.download.JobState
import io.github.nexgus.jiudge.service.download.Phase
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapUpdateStateTest {
    private class FakeSource : MapUpdateSource {
        override val update = MutableStateFlow<JobState>(JobState.Idle)
        override val check = MutableStateFlow<CheckState>(CheckState.Idle)
        override val generation = MutableStateFlow(0)
        val calls = mutableListOf<String>()
        var pending = false
        var applyError: ErrorCode? = null

        override fun startCheck() {
            calls += "check"
            check.value = CheckState.Checking
        }

        override fun startUpdate(items: List<String>) {
            calls += "update $items"
        }

        override fun cancelUpdate() {
            calls += "cancel"
        }

        override fun consumeCheck() {
            if (check.value != CheckState.Checking) check.value = CheckState.Idle
        }

        override fun consumeUpdate(handled: JobState) {
            update.compareAndSet(handled, JobState.Idle)
        }

        override fun installedLabel() = "v${generation.value}"

        override fun isPending() = pending

        override fun applyPending(): Boolean {
            applyError?.let { throw JiudgeException(it) }
            if (!pending) return false
            pending = false
            generation.value++
            return true
        }

        override fun availableBytes() = 123L
    }

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val source = FakeSource()
    private val messages = mutableListOf<String>()
    private val state =
        MapUpdateState(scope, source, { source.calls += "notifications" }, { messages += it }, {}, Dispatchers.Unconfined)

    @After
    fun tearDown() = scope.cancel()

    private fun checked(status: ItemStatus) = CheckState.Checked(listOf(ItemCheck("dem", status, null, 1, 1)))

    private fun finishUpdate() {
        source.pending = true
        source.update.value = JobState.ReadyToApply
    }

    @Test
    fun openingDropsOldResultAndChecks() {
        source.check.value = checked(ItemStatus.UP_TO_DATE)
        state.open()
        state.open()
        assertEquals(listOf("check"), source.calls)
        assertEquals(CheckState.Checking, state.check.value)
    }

    @Test
    fun openingDoesNotCheckWhileUpdatingOrReady() {
        source.update.value = JobState.Running("dem", Phase.DOWNLOADING, 1, 1, 1)
        state.open()
        state.close()
        finishUpdate()
        state.open()
        assertTrue(source.calls.isEmpty())
    }

    private fun openWhileRunning() {
        source.update.value = JobState.Running("dem", Phase.DOWNLOADING, 1, 1, 1)
        state.open()
    }

    /** 更新中開啟的對話框沒有進行檢查, 不關閉時會一直顯示檢查中. */
    @Test
    fun dialogClosesWhenUpdateEndsWithoutNewVersion() {
        openWhileRunning()
        state.cancel()
        source.update.value = JobState.Idle
        assertFalse(state.isOpen.value)
        openWhileRunning()
        source.update.value = JobState.Failed("dem", ErrorCode.NET_INTERRUPTED, null)
        assertFalse(state.isOpen.value)
        assertEquals(listOf("cancel"), source.calls)
    }

    @Test
    fun dialogStaysWhenUpdateFinishesAndClosesOnApply() {
        openWhileRunning()
        finishUpdate()
        assertTrue(state.isOpen.value)
        assertTrue(state.isReady.value)
        state.apply()
        assertFalse(state.isOpen.value)
        assertEquals(listOf(Messages.MapUpdate.APPLIED), messages)
    }

    @Test
    fun resultIsKeptForPreflightAfterClosing() {
        state.open()
        source.check.value = checked(ItemStatus.NEWER)
        assertEquals(123L, state.availableBytes.value)
        state.close()
        assertEquals(CheckState.Idle, source.check.value)
        assertEquals(MapVersionStatus.NEWER, state.version.value)
    }

    /** 下載畫面查詢下載量時使用同一個狀態. */
    @Test
    fun resultWithoutDialogIsNotRecorded() {
        source.check.value = checked(ItemStatus.NEWER)
        assertEquals(MapVersionStatus.UNKNOWN, state.version.value)
    }

    @Test
    fun startingAsksForNotificationsFirst() {
        state.open()
        state.start(listOf("dem"))
        assertEquals(listOf("check", "notifications", "update [dem]"), source.calls)
        assertFalse(state.isOpen.value)
    }

    @Test
    fun applying() {
        state.open()
        source.check.value = checked(ItemStatus.NEWER)
        state.close()
        finishUpdate()
        assertTrue(state.isReady.value)
        state.apply()
        assertFalse(state.isReady.value)
        assertEquals("v1", state.label.value)
        assertEquals(JobState.Idle, source.update.value)
        assertEquals(listOf(Messages.MapUpdate.APPLIED), messages)
        assertEquals(MapVersionStatus.UNKNOWN, state.version.value)
    }

    @Test
    fun applyFailureKeepsNewVersionReady() {
        finishUpdate()
        source.applyError = ErrorCode.IO_ERROR
        state.apply()
        assertEquals(Messages.MapUpdate.applyFailedBody(ErrorCode.IO_ERROR.reason), state.failure.value)
        assertTrue(state.isReady.value)
        assertTrue(messages.isEmpty())
        source.applyError = null
        state.apply()
        assertFalse(state.isReady.value)
    }

    @Test
    fun failedDownloadIsReportedOnce() {
        source.update.value = JobState.Failed("dem", ErrorCode.NET_INTERRUPTED, null)
        assertEquals(Messages.MapUpdate.failedBody(Messages.Download.REASON_INTERRUPTED), state.failure.value)
        assertEquals(JobState.Idle, source.update.value)
        state.dismissFailure()
        assertNull(state.failure.value)
    }
}
