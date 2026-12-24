package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PlanSegment
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.service.recording.GuidanceState
import io.github.nexgus.jiudge.service.recording.GuidanceTarget
import io.github.nexgus.jiudge.service.recording.RecOutcome
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.service.recording.RecoveryInfo
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mapsforge.core.model.LatLong

/** 錄製與導引的對話框, 命令與結果 (PES 第 9 章). */
class RecordingControlTest {
    @get:Rule
    val dirs = StorageRule()

    @get:Rule
    internal val status = RecordingStatusRule()

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val store = PathStore()
    private val opened: OpenedPaths =
        OpenedPaths(scope, store, { true }, Dispatchers.Unconfined, onLeft = { control.routeLeft(it) })
    private val commands = FakeRecordingCommands()
    private val host = FakeRecordingHost()
    private val control: RecordingControl by lazy {
        RecordingControl(scope, commands, opened, host).also { it.setStarted(true) }
    }
    private val south = LatLong(24.0, 121.0)
    private val north = LatLong(24.01, 121.0)

    @After
    fun tearDown() = scope.cancel()

    private fun open(name: String): OpenedPath {
        val path = SavedPath(name, PathKind.PLAN, 1, SavedPath.ORIGIN_JIUDGE, segments = listOf(PlanSegment(listOf(south, north))))
        val file = store.saveNew(path, name)
        runBlocking { opened.open(file) }
        return opened.paths.value.last()
    }

    private fun names() = opened.paths.value.map { it.path.name }

    private fun become(state: RecState) {
        RecordingStatus.mutableState.value = state
    }

    private fun finish(outcome: RecOutcome) {
        RecordingStatus.mutableOutcome.value = outcome
    }

    private fun guide(path: OpenedPath) {
        val target = GuidanceTarget.Path(path.file, path.path.name, path.parts, reversed = false)
        RecordingStatus.mutableGuidance.value = GuidanceState(target, path.parts, 100.0, false)
    }

    // 開始與接續.

    @Test
    fun `a new recording starts only after the permissions are granted and only once`() {
        host.asking = CompletableDeferred()
        control.startNew()
        control.startNew()
        assertTrue(commands.sent.isEmpty())
        host.asking!!.complete(Unit)
        assertEquals(listOf("start"), commands.sent)
        host.isAllowed = false
        control.startNew()
        assertEquals(listOf("start"), commands.sent)
    }

    @Test
    fun `nothing starts when a recording began while the permission was asked`() {
        host.asking = CompletableDeferred()
        control.startNew()
        become(RecState.RECORDING)
        host.asking!!.complete(Unit)
        assertTrue(commands.sent.isEmpty())
    }

    @Test
    fun `continuing asks first and returns to the map when it starts`() {
        control.askContinue("a.jsonl", "a")
        assertEquals(RecordingDialog.Continue("a.jsonl", "a"), control.dialog.value)
        control.confirmContinue()
        assertNull(control.dialog.value)
        assertEquals(listOf("continue a.jsonl"), commands.sent)
        assertEquals(0, host.closed)
        become(RecState.RECORDING)
        assertEquals(1, host.closed)
        control.askContinue("b.jsonl", "b")
        assertNull("not while recording", control.dialog.value)
    }

    @Test
    fun `resuming does not leave the current screen`() {
        become(RecState.RECORDING)
        control
        become(RecState.PAUSED)
        become(RecState.RECORDING)
        assertEquals(0, host.closed)
    }

    @Test
    fun `the source of a continuation is taken off the map and put back when discarded`() {
        control
        val files = listOf("a", "b", "c").map { open(it).file }
        RecordingStatus.mutableSourceFile.value = files[1]
        become(RecState.RECORDING)
        assertEquals(listOf("a", "c"), names())
        RecordingStatus.mutableSourceFile.value = null
        become(RecState.IDLE)
        finish(RecOutcome.Discarded(files[1]))
        assertEquals(listOf("a", "b", "c"), names())
        assertNull(RecordingStatus.outcome.value)
    }

    @Test
    fun `a failed start puts the source back and tells the reason`() {
        control
        val file = open("a").file
        RecordingStatus.mutableSourceFile.value = file
        assertTrue(names().isEmpty())
        finish(RecOutcome.StartFailed(ErrorCode.NO_SPACE))
        assertEquals(listOf("a"), names())
        assertTrue(ErrorCode.NO_SPACE.reason in control.failure.value!!.message)
        control.dismissFailure()
        assertNull(control.failure.value)
    }

    @Test
    fun `a start denied by the system is told and leaves the opened paths`() {
        control
        open("a")
        finish(RecOutcome.ResumeDenied)
        assertEquals(listOf(Messages.Permission.NO_PRECISE_LOCATION), host.messages)
        assertEquals(listOf("a"), names())
        assertNull(RecordingStatus.outcome.value)
    }

    @Test
    fun `guidance that ended with the recording is told after the result`() {
        control
        val path = open("new")
        finish(RecOutcome.Saved(path.file, "new", null, guidanceEnded = true))
        assertEquals(listOf(Messages.Recording.saved("new"), Messages.Guidance.ENDED), host.messages)
        host.messages.clear()
        finish(RecOutcome.Discarded(null))
        assertTrue(host.messages.isEmpty())
        finish(RecOutcome.Discarded(null, guidanceEnded = true))
        assertEquals(listOf(Messages.Guidance.ENDED), host.messages)
    }

    // 暫停與結束.

    @Test
    fun `pausing takes effect at once and only while recording`() {
        control.pause()
        become(RecState.PAUSED)
        control.pause()
        assertTrue(commands.sent.isEmpty())
        become(RecState.RECORDING)
        control.pause()
        assertEquals(listOf("pause"), commands.sent)
        assertNull(control.dialog.value)
    }

    @Test
    fun `resuming needs the permissions but no confirmation`() {
        become(RecState.PAUSED)
        host.isAllowed = false
        control.resume()
        assertTrue(commands.sent.isEmpty())
        host.isAllowed = true
        control.resume()
        assertEquals(listOf("resume"), commands.sent)
    }

    @Test
    fun `a taken name shows the dialog again with the entered name`() {
        RecordingStatus.mutableName.value = "2026-12-23_080000"
        become(RecState.RECORDING)
        control.askEnd()
        assertEquals(RecordingDialog.End("2026-12-23_080000"), control.dialog.value)
        control.save("大屯山")
        control.save("大屯山")
        assertEquals(listOf("save 大屯山"), commands.sent)
        finish(RecOutcome.SaveFailed(ErrorCode.DUPLICATE_NAME, "大屯山"))
        assertEquals(RecordingDialog.End("大屯山", isNameTaken = true), control.dialog.value)
        assertNull(control.failure.value)
    }

    @Test
    fun `another failure to save keeps the dialog below the notice`() {
        become(RecState.RECORDING)
        control.askEnd()
        control.save("大屯山")
        finish(RecOutcome.SaveFailed(ErrorCode.NO_SPACE, "大屯山"))
        assertEquals(RecordingDialog.End("大屯山"), control.dialog.value)
        assertEquals(Messages.Common.SAVE_FAILED_TITLE, control.failure.value!!.title)
    }

    @Test
    fun `without file access the dialog stays so that saving can be tried again`() {
        become(RecState.RECORDING)
        control.askEnd()
        host.isAllowed = false
        control.save("a")
        assertEquals(RecordingDialog.End("a"), control.dialog.value)
        assertTrue(commands.sent.isEmpty())
    }

    @Test
    fun `a saved recording becomes the topmost opened path`() {
        control
        open("a")
        val path = open("new")
        opened.close(path.file)
        become(RecState.RECORDING)
        control.askEnd()
        become(RecState.IDLE)
        assertNull(control.dialog.value)
        finish(RecOutcome.Saved(path.file, "new", null))
        assertEquals(listOf("a", "new"), names())
        assertEquals(listOf(Messages.Recording.saved("new")), host.messages)
        assertEquals(1, host.changed)
    }

    @Test
    fun `cancelling the discard returns to the end dialog and keeps the entered name`() {
        become(RecState.RECORDING)
        control.askEnd()
        control.save("大屯山")
        finish(RecOutcome.SaveFailed(ErrorCode.DUPLICATE_NAME, "大屯山"))
        control.confirmDiscard()
        assertTrue("needs the confirmation", "discard" !in commands.sent)
        control.askDiscard()
        control.cancelDiscard()
        assertEquals("大屯山", (control.dialog.value as RecordingDialog.End).name)
        control.askDiscard()
        control.confirmDiscard()
        assertEquals("discard", commands.sent.last())
        assertNull(control.dialog.value)
    }

    // 結果的呈現.

    @Test
    fun `outcomes wait until the activity is visible`() {
        control.setStarted(false)
        finish(RecOutcome.GuidanceEnded)
        assertTrue(host.messages.isEmpty())
        control.setStarted(true)
        assertEquals(listOf(Messages.Guidance.ENDED), host.messages)
        control.setStarted(false)
        control.setStarted(true)
        assertEquals("only once", 1, host.messages.size)
    }

    @Test
    fun `a failure to write tells that the recording is paused`() {
        control
        finish(RecOutcome.WriteFailed(ErrorCode.NO_SPACE))
        assertEquals(Messages.Recording.WRITE_FAILED_TITLE, control.failure.value!!.title)
    }

    // 未儲存的錄製.

    @Test
    fun `an unsaved recording is asked first and the following items wait for it`() {
        become(RecState.PAUSED)
        RecordingStatus.mutableRecovered.value = RecoveryInfo(1, 1200.0)
        assertNull("only when asked to", control.dialog.value)
        val handled = scope.async { control.offerRecovered() }
        assertEquals(RecordingDialog.Recovered(RecoveryInfo(1, 1200.0)), control.dialog.value)
        assertFalse(handled.isCompleted)
        control.askEnd()
        assertFalse("the end dialog belongs to it", handled.isCompleted)
        control.closeDialog()
        assertTrue(handled.isCompleted)
        assertNull(RecordingStatus.recovered.value)
        assertTrue(commands.sent.isEmpty())
        assertTrue("nothing to ask", scope.async { control.offerRecovered() }.isCompleted)
        assertNull(control.dialog.value)
    }

    @Test
    fun `an unsaved recording can be resumed`() {
        become(RecState.PAUSED)
        RecordingStatus.mutableRecovered.value = RecoveryInfo(1, 1200.0)
        scope.async { control.offerRecovered() }
        control.resume()
        assertNull(control.dialog.value)
        assertEquals(listOf("resume"), commands.sent)
    }

    // 導引.

    @Test
    fun `the direction is asked only when the end is nearer`() {
        val path = open("a")
        control.guide(path, south)
        assertTrue("not recording", commands.sent.isEmpty())
        become(RecState.RECORDING)
        control.guide(path, null)
        control.guide(path, south)
        assertEquals(listOf("guide", "guide"), commands.sent)
        control.guide(path, north)
        assertEquals(2, commands.sent.size)
        assertTrue(control.dialog.value is RecordingDialog.Direction)
        control.chooseDirection(reversed = true)
        assertTrue((commands.target as GuidanceTarget.Path).reversed)
        assertNull(control.dialog.value)
    }

    @Test
    fun `guidance ends when its route is closed or deleted, also after renaming`() {
        control
        become(RecState.RECORDING)
        val (a, b) = listOf(open("a"), open("b"))
        guide(a)
        opened.close(b.file)
        assertTrue(commands.sent.isEmpty())
        val renamed = store.rename(a.file, "c")
        runBlocking { opened.renamed(a.file, renamed) }
        assertTrue(commands.sent.isEmpty())
        opened.close(renamed)
        assertEquals(listOf("end OTHER"), commands.sent)
    }

    @Test
    fun `the user can reverse and end the guidance`() {
        become(RecState.RECORDING)
        control.openGuidance()
        assertEquals(RecordingDialog.Guidance, control.dialog.value)
        control.reverseGuidance()
        assertNull(control.dialog.value)
        control.endGuidance()
        control.backtrack()
        assertEquals(listOf("reverse", "end USER", "guide"), commands.sent)
        assertEquals(GuidanceTarget.Backtrack, commands.target)
    }
}
