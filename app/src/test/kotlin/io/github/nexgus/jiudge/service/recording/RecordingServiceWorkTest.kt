package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.elevation.RunningTotals
import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.StorageRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.RandomAccessFile
import io.github.nexgus.jiudge.service.recording.RecordingServiceCommand as Command

private const val CAMERA = "camera"

class RecordingServiceWorkTest {
    @get:Rule
    val dirs = StorageRule()

    /** 照片檔在 [isWritten] 之前大小為 0. */
    private class Album : PhotoAlbum {
        val photos = mutableListOf<AlbumPhoto>()
        val copied = mutableListOf<Long>()
        var isWritten = true
        var observers = 0

        override fun latestId() = photos.maxOfOrNull { it.id } ?: 0

        override fun photosAfter(id: Long) = photos.filter { it.id > id }

        override fun cameraApps() = setOf(CAMERA)

        override fun size(id: Long) = if (isWritten) 100L else 0L

        override fun exif(id: Long) = PhotoExif("Google", "Pixel", null, null)

        override fun copy(
            recId: String,
            id: Long,
            takenAt: Long,
        ): String {
            copied += id
            return "$id.jpg"
        }

        override fun observe(onChange: () -> Unit): () -> Unit {
            observers++
            return { observers-- }
        }
    }

    private class Host : RecordingServiceHost {
        var isPrecise = true
        var canEnter = true
        var entered = 0
        var isShowFailing = false
        val states = mutableListOf<RecState>()

        /** 目前顯示的通知. */
        val shown = mutableMapOf<RecordingNotif, String>()
        val errors = mutableListOf<Throwable>()

        override fun hasPreciseLocation() = isPrecise

        override suspend fun enterForeground(): Boolean {
            if (canEnter) entered++
            return canEnter
        }

        override fun onStateChanged(state: RecState) {
            states += state
        }

        override fun show(content: RecordingNotifContent) {
            check(!isShowFailing)
            shown[content.kind] = content.text
        }

        override fun cancel(kind: RecordingNotif) {
            shown -= kind
        }

        override fun report(error: Throwable) {
            errors += error
        }
    }

    private val time = RecordingAlertsTime()
    private val album = Album()
    private val host = Host()
    private val every = MutableSharedFlow<LocationFix>(extraBufferCapacity = 64)
    private val current = MutableStateFlow<LocationFix?>(null)
    private val serviceEnabled = MutableStateFlow(true)
    private val startup = CompletableDeferred<Unit>(Unit)
    private val store = PathStore()
    private var isWriteFailing = false
    private var isTotalsFailing = false
    private lateinit var work: RecordingServiceWork

    private val state get() = RecordingStatus.state.value
    private val outcome get() = RecordingStatus.outcome.value
    private val pointCount get() = RecordingStatus.parts.value.sumOf { it.size }

    @Before
    fun setUp() {
        reset()
        work = newWork()
    }

    @After
    fun tearDown() {
        RecordingStatus.sourceFile.value?.let(store::unlock)
        reset()
    }

    private fun reset() {
        RecordingSessionHarness.resetStatus()
        RecordingStatus.mutableRecoveryChecked.value = false
        RecordingStatus.mutableGuidance.value = null
        RecordingStatus.mutableAlerts.value = emptySet()
    }

    private fun newWork(startup: CompletableDeferred<Unit> = this.startup): RecordingServiceWork {
        val scope = CoroutineScope(SupervisorJob() + time)
        return RecordingServiceWork(
            scope = scope,
            host = host,
            fixes = RecordingServiceFixes(every, current, serviceEnabled),
            newSession = { onWriteFailed ->
                RecordingSession(
                    store = store,
                    newTotals = { if (isTotalsFailing) error("totals") else RunningTotals(::hills) },
                    listPhotos = { emptyList() },
                    removePhoto = { _, _ -> },
                    onWriteFailed = onWriteFailed,
                    journal = RecordingJournal(::write),
                    clock = { T0 + time.now },
                )
            },
            newPhotos = { onAdded -> PhotoWatcher(album, scope, time, {}, onAdded) },
            awaitStartup = startup::await,
            newAlerts = { RecordingAlerts(scope, { time.now }, it) },
        )
    }

    private fun write(
        file: RandomAccessFile,
        bytes: ByteArray,
    ) {
        if (isWriteFailing) throw JiudgeException(ErrorCode.NO_SPACE)
        file.write(bytes)
    }

    private fun send(command: Command): Job = work.submit(command).also { time.runFor(0) }

    /** 每秒往北 [stepM] m 走 [seconds] 秒. */
    private fun walk(
        seconds: Int,
        stepM: Int = 6,
        eastM: Double = 0.0,
    ) = repeat(seconds) {
        time.runFor(1_000)
        northM += stepM
        val here = fix(eastM, northM.toDouble(), T0 + time.now)
        current.value = here
        every.tryEmit(here)
        time.runFor(0)
    }

    private var northM = 0

    private fun takePhoto(id: Long) {
        album.photos += AlbumPhoto(id, CAMERA, "DCIM/Camera/", T0 + time.now, T0 + time.now)
    }

    private fun startRecording(seconds: Int = 5) {
        send(Command.StartNew)
        walk(seconds)
        assertEquals(RecState.RECORDING, state)
    }

    private fun route() = GuidanceTarget.Path("route.jsonl", "route", listOf(line(0 to 0, 0 to 5_000)), reversed = false)

    @Test
    fun `the very first fix after starting is recorded`() {
        work.submit(Command.StartNew)
        time.runFor(0)
        walk(1)
        assertEquals(1, pointCount)
        assertEquals(listOf(RecState.RECORDING), host.states)
    }

    @Test
    fun `commands wait for the startup work and keep their order`() {
        val startup = CompletableDeferred<Unit>()
        work = newWork(startup)
        val started = send(Command.StartNew)
        send(Command.Pause)
        assertFalse(started.isCompleted)
        assertFalse(AppPaths.journal.exists())
        startup.complete(Unit)
        time.runFor(0)
        assertTrue(started.isCompleted)
        assertEquals(listOf(RecState.RECORDING, RecState.PAUSED), host.states)
    }

    @Test
    fun `commands without a recording do nothing and leave the service idle`() {
        val commands =
            listOf(
                Command.Pause,
                Command.Resume,
                Command.Save("a"),
                Command.Discard,
                Command.SetGuidance(route()),
                Command.ReverseGuidance,
                Command.EndGuidance(GuidanceEndReason.OTHER),
                Command.PhotoRemoved("1.jpg"),
                Command.CheckPhotos,
            )
        for (command in commands) assertTrue("$command", send(command).isCompleted)
        assertTrue(work.isIdle)
        assertNull(outcome)
        assertNull(RecordingStatus.guidance.value)
        assertEquals(0, host.entered)
        assertEquals(emptyList<Throwable>(), host.errors)
    }

    @Test
    fun `starting again during a recording is ignored`() {
        startRecording()
        val recId = RecordingStatus.recId.value
        send(Command.StartNew)
        send(Command.StartContinuation("none.jsonl"))
        assertEquals(recId, RecordingStatus.recId.value)
        assertNull(outcome)
        assertEquals(1, album.observers)
    }

    @Test
    fun `a failed start leaves the service idle with the reason`() {
        send(Command.StartContinuation("none.jsonl"))
        assertEquals(RecOutcome.StartFailed(ErrorCode.NOT_FOUND), outcome)
        assertTrue(work.isIdle)
        assertEquals(0, album.observers)
    }

    @Test
    fun `an unexpected exception is reported and the following commands still run`() {
        isTotalsFailing = true
        assertTrue(send(Command.StartNew).isCompleted)
        assertEquals(RecOutcome.StartFailed(ErrorCode.IO_ERROR), outcome)
        assertTrue(work.isIdle)
        assertEquals(1, host.errors.size)
        isTotalsFailing = false
        send(Command.Discard)
        send(Command.StartNew)
        // 第一次開始已建立錄製暫存檔, 因此恢復它而不取代.
        assertEquals(RecState.PAUSED, state)
    }

    @Test
    fun `a failing notification does not stop the recording`() {
        startRecording()
        host.isShowFailing = true
        serviceEnabled.value = false
        walk(3)
        assertEquals(8, pointCount)
        assertEquals(setOf<RecAlert>(RecAlert.LocationOff), RecordingStatus.alerts.value)
        assertEquals(1, host.errors.size)
    }

    @Test
    fun `photos taken while recording are added and those while paused are not`() {
        takePhoto(1)
        startRecording()
        takePhoto(2)
        send(Command.CheckPhotos)
        time.runFor(1_000)
        send(Command.Pause)
        time.runFor(10_000)
        takePhoto(3)
        send(Command.CheckPhotos)
        time.runFor(1_000)
        assertEquals(listOf("2.jpg"), RecordingStatus.photos.value.map { it.file })
        send(Command.Resume)
        walk(2)
        takePhoto(4)
        send(Command.CheckPhotos)
        time.runFor(1_000)
        assertEquals(listOf("2.jpg", "4.jpg"), RecordingStatus.photos.value.map { it.file })
        send(Command.PhotoRemoved("2.jpg"))
        assertEquals(listOf("4.jpg"), RecordingStatus.photos.value.map { it.file })
    }

    @Test
    fun `saving waits for the photo while fixes and commands go on`() {
        startRecording()
        takePhoto(1)
        album.isWritten = false
        val saved = send(Command.Save("a"))
        val again = send(Command.Save("b"))
        assertTrue(again.isCompleted)
        walk(2)
        assertEquals(7, pointCount)
        send(Command.Pause)
        assertEquals(RecState.PAUSED, state)
        assertFalse(saved.isCompleted)
        album.isWritten = true
        time.runFor(2_000)
        assertTrue(saved.isCompleted)
        val file = (outcome as RecOutcome.Saved).file
        val path = store.load(file)
        assertEquals("a", path.name)
        assertEquals(7, path.sections.sumOf { it.points.size })
        assertEquals(listOf(1L), album.copied)
        assertTrue(work.isIdle)
        assertEquals(0, album.observers)
        assertEquals(RecState.IDLE, host.states.last())
    }

    @Test
    fun `discarding while a save waits wins and nothing is saved`() {
        startRecording()
        takePhoto(1)
        album.isWritten = false
        val saved = send(Command.Save("a"))
        send(Command.Discard)
        time.runFor(1_000)
        assertTrue(saved.isCompleted)
        assertEquals(RecOutcome.Discarded(null), outcome)
        assertEquals(emptyMap<String, Any>(), store.scan(emptyMap()))
        assertTrue(work.isIdle)
        // 之後的錄製可以再儲存.
        album.isWritten = true
        startRecording()
        send(Command.Save("b"))
        time.runFor(2_000)
        assertEquals("b", (outcome as RecOutcome.Saved).name)
    }

    @Test
    fun `a failed save keeps recording and watching and can be repeated`() {
        startRecording()
        send(Command.Save("a"))
        startRecording()
        val failed = send(Command.Save("a"))
        assertTrue(failed.isCompleted)
        assertEquals(RecOutcome.SaveFailed(ErrorCode.DUPLICATE_NAME, "a"), outcome)
        assertEquals(RecState.RECORDING, state)
        assertEquals(1, album.observers)
        send(Command.Save("b"))
        assertEquals("b", (outcome as RecOutcome.Saved).name)
    }

    @Test
    fun `resuming needs the precise location and the foreground`() {
        startRecording()
        send(Command.Pause)
        host.isPrecise = false
        send(Command.Resume)
        assertEquals(RecOutcome.ResumeDenied, outcome)
        assertEquals(0, host.entered)
        host.isPrecise = true
        host.canEnter = false
        RecordingStatus.mutableOutcome.value = null
        send(Command.Resume)
        assertEquals(RecOutcome.ResumeDenied, outcome)
        assertEquals(RecState.PAUSED, state)
        host.canEnter = true
        send(Command.Resume)
        assertEquals(RecState.RECORDING, state)
        // 錄製中再次按下時沒有作用.
        host.isPrecise = false
        RecordingStatus.mutableOutcome.value = null
        send(Command.Resume)
        assertNull(outcome)
    }

    @Test
    fun `a write failure pauses with one alert that ends when resuming succeeds`() {
        startRecording()
        isWriteFailing = true
        walk(1)
        assertEquals(RecState.PAUSED, state)
        assertEquals(RecOutcome.WriteFailed(ErrorCode.NO_SPACE), outcome)
        assertEquals(mapOf(RecordingNotif.ALERT to "無法寫入軌跡，錄製已暫停"), host.shown)
        send(Command.Resume)
        assertEquals(listOf(RecState.RECORDING, RecState.PAUSED), host.states)
        assertEquals(setOf<RecAlert>(RecAlert.WriteFailed), RecordingStatus.alerts.value)
        isWriteFailing = false
        send(Command.Resume)
        assertEquals(RecState.RECORDING, state)
        assertEquals(emptyMap<RecordingNotif, String>(), host.shown)
        assertEquals(emptySet<RecAlert>(), RecordingStatus.alerts.value)
    }

    @Test
    fun `the alert notification is removed when that alert ends`() {
        startRecording()
        time.runFor(5 * 60_000)
        assertEquals("已經 5 分鐘收不到定位訊號", host.shown[RecordingNotif.ALERT])
        serviceEnabled.value = false
        time.runFor(0)
        assertEquals("手機的定位功能已關閉", host.shown[RecordingNotif.ALERT])
        serviceEnabled.value = true
        time.runFor(0)
        assertEquals(setOf<RecAlert>(RecAlert.NoFix(5)), RecordingStatus.alerts.value)
        assertNull(host.shown[RecordingNotif.ALERT])
        walk(1)
        assertEquals(emptySet<RecAlert>(), RecordingStatus.alerts.value)
    }

    @Test
    fun `ending the recording clears alerts and guidance and tells both in one outcome`() {
        startRecording()
        send(Command.SetGuidance(route()))
        assertNotNull(RecordingStatus.guidance.value)
        serviceEnabled.value = false
        time.runFor(0)
        send(Command.Save("a"))
        assertTrue((outcome as RecOutcome.Saved).guidanceEnded)
        assertNull(RecordingStatus.guidance.value)
        assertEquals(emptySet<RecAlert>(), RecordingStatus.alerts.value)
        assertEquals(emptyMap<RecordingNotif, String>(), host.shown)
    }

    @Test
    fun `recovering an unfinished recording`() {
        startRecording()
        takePhoto(1)
        RecordingSessionHarness.resetStatus()
        work = newWork()
        host.canEnter = false
        send(Command.Recover)
        assertTrue(RecordingStatus.recoveryChecked.value)
        assertEquals(RecState.PAUSED, state)
        assertNotNull(RecordingStatus.recovered.value)
        assertFalse(work.isIdle)
        assertEquals(0, host.entered)
        // 取得權限後只重試成為前景服務, 不再重新恢復.
        RecordingStatus.consumeRecovered()
        host.canEnter = true
        send(Command.Recover)
        assertEquals(1, host.entered)
        assertNull(RecordingStatus.recovered.value)
        time.runFor(5_000)
        assertEquals(emptyList<Long>(), album.copied)
    }

    @Test
    fun `recovering without a recording is repeated each time`() {
        send(Command.Recover)
        assertTrue(RecordingStatus.recoveryChecked.value)
        assertTrue(work.isIdle)
        assertEquals(0, host.entered)
        val other = newWork()
        other.submit(Command.StartNew)
        time.runFor(0)
        RecordingSessionHarness.resetStatus()
        send(Command.Recover)
        assertEquals(RecState.PAUSED, state)
    }

    @Test
    fun `the check is reported as finished even when it fails`() {
        startRecording()
        RecordingSessionHarness.resetStatus()
        isTotalsFailing = true
        work = newWork()
        send(Command.Recover)
        assertTrue(RecordingStatus.recoveryChecked.value)
        assertEquals(1, host.errors.size)
        assertTrue(work.isIdle)
    }

    @Test
    fun `the remaining distance keeps updating while paused`() {
        startRecording()
        send(Command.SetGuidance(route()))
        // 離開起點 50 m 以上, 使位置不再取路線的起點.
        walk(20)
        send(Command.Pause)
        val points = pointCount
        val before = RecordingStatus.guidance.value!!.remainingM
        walk(10)
        assertEquals(before - 60, RecordingStatus.guidance.value!!.remainingM, 1.0)
        assertEquals(points, pointCount)
    }

    @Test
    fun `leaving the guided route notifies nothing`() {
        startRecording()
        send(Command.SetGuidance(route()))
        walk(120, eastM = 100.0)
        walk(60)
        assertEquals(emptyMap<RecordingNotif, String>(), host.shown)
    }

    @Test
    fun `guidance that cannot start keeps the previous one`() {
        send(Command.StartNew)
        send(Command.SetGuidance(route()))
        send(Command.SetGuidance(GuidanceTarget.Backtrack))
        assertEquals(route(), RecordingStatus.guidance.value?.target)
        send(Command.ReverseGuidance)
        assertEquals(route().copy(reversed = true), RecordingStatus.guidance.value?.target)
    }

    @Test
    fun `only an end for another reason is reported`() {
        startRecording()
        send(Command.SetGuidance(route()))
        send(Command.EndGuidance(GuidanceEndReason.USER))
        assertNull(RecordingStatus.guidance.value)
        assertNull(outcome)
        send(Command.EndGuidance(GuidanceEndReason.OTHER))
        assertNull(outcome)
        send(Command.SetGuidance(route()))
        send(Command.EndGuidance(GuidanceEndReason.OTHER))
        assertEquals(RecOutcome.GuidanceEnded, outcome)
    }

    @Test
    fun `closing stops watching the album and all the work`() {
        startRecording()
        work.close()
        time.runFor(0)
        assertEquals(0, album.observers)
        walk(2)
        assertEquals(5, pointCount)
    }
}
