package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.storage.ErrorCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/** 錄製服務的命令 (PIS 表 4-2). */
internal sealed interface RecordingServiceCommand {
    data object StartNew : RecordingServiceCommand

    data class StartContinuation(
        val file: String,
    ) : RecordingServiceCommand

    data object Pause : RecordingServiceCommand

    data object Resume : RecordingServiceCommand

    data class Save(
        val name: String,
    ) : RecordingServiceCommand

    data object Discard : RecordingServiceCommand

    data object Recover : RecordingServiceCommand

    data class SetGuidance(
        val target: GuidanceTarget,
    ) : RecordingServiceCommand

    data object ReverseGuidance : RecordingServiceCommand

    data class EndGuidance(
        val reason: GuidanceEndReason,
    ) : RecordingServiceCommand

    data class PhotoRemoved(
        val file: String,
    ) : RecordingServiceCommand

    data object CheckPhotos : RecordingServiceCommand
}

/** [RecordingServiceWork] 對錄製服務的要求. 皆由專用執行緒呼叫. */
internal interface RecordingServiceHost {
    fun hasPreciseLocation(): Boolean

    /** 成為前景服務, 已是前景服務時重新發出錄製的通知. 沒有位置權限或系統不允許時為 false. */
    suspend fun enterForeground(): Boolean

    /** 錄製的狀態已改變. 該次改變引起的異常通知已先發出. */
    fun onStateChanged(state: RecState)

    fun show(content: RecordingNotifContent)

    fun cancel(kind: RecordingNotif)

    /** 非預期的例外. 錄製繼續進行. */
    fun report(error: Throwable)
}

/** 錄製服務使用的定位 (PIS §4.2.8). */
internal class RecordingServiceFixes(
    val every: Flow<LocationFix>,
    val current: StateFlow<LocationFix?>,
    val serviceEnabled: Flow<Boolean>,
)

/**
 * 錄製服務在專用執行緒上的工作, 即依序處理命令, 定位與照片, 並使導引, 異常與照片的監看符合錄製的狀態 (PIS §7.4).
 *
 * @param scope 專用執行緒. 除 [submit] 與 [close] 以外, 全部的工作皆在其上執行.
 * @param newSession 參數為寫入失敗的回呼.
 * @param newPhotos 參數為照片複本已寫入的回呼.
 * @param awaitStartup 等待行程啟動的資料轉換完成. 它完成之前收到的命令保留到那時處理.
 */
internal class RecordingServiceWork(
    private val scope: CoroutineScope,
    private val host: RecordingServiceHost,
    private val fixes: RecordingServiceFixes,
    newSession: (onWriteFailed: () -> Unit) -> RecordingSession,
    newPhotos: (onAdded: (file: String, takenAt: Long) -> Unit) -> PhotoWatcher,
    awaitStartup: suspend () -> Unit,
    newAlerts: (onStarted: (RecAlert) -> Unit) -> RecordingAlerts = { RecordingAlerts(scope, onStarted = it) },
) {
    private class Request(
        val command: RecordingServiceCommand,
        val done: CompletableDeferred<Unit>,
    )

    private val requests = Channel<Request>(Channel.UNLIMITED)
    private val alerts = newAlerts(::onAlertStarted)
    private val guidance = Guidance()
    private val session = newSession(alerts::onWriteFailed)
    private val photos = newPhotos(::addPhoto)

    /** 導引, 異常與照片的監看目前所依的狀態. */
    private var applied = RecState.IDLE

    /** 等待照片處理完成的儲存. */
    private var saving: Job? = null
    private var shownAlert: RecAlert? = null

    /** 沒有錄製須由服務維持. 於命令完成後判斷. */
    val isIdle: Boolean get() = currentState() == RecState.IDLE

    init {
        // 先訂閱定位再處理命令, 使開始錄製後的第一個定位不會遺漏.
        scope.launch { fixes.every.collect(::onFix) }
        scope.launch { fixes.current.filterNotNull().collect(::onCurrentFix) }
        scope.launch { fixes.serviceEnabled.collect { guarded { alerts.onServiceEnabled(it) } } }
        scope.launch { alerts.active.collect(::onAlertsChanged) }
        scope.launch {
            guarded { awaitStartup() }
            for (request in requests) answer(request)
        }
    }

    /** 依呼叫的順序處理 [command]. 回傳的工作於處理完成後結束, 儲存則包括等待照片的時間. */
    fun submit(command: RecordingServiceCommand): Job {
        val done = CompletableDeferred<Unit>()
        requests.trySend(Request(command, done))
        return done
    }

    /** 停止監看相簿後結束全部的工作. */
    fun close() {
        scope.launch { photos.stop() }.invokeOnCompletion { scope.cancel() }
    }

    private suspend fun answer(request: Request) {
        val command = request.command
        var remaining: Job? = null
        guarded(failureOf(command)) { remaining = handle(command) }
        applyState()
        remaining?.invokeOnCompletion { request.done.complete(Unit) } ?: request.done.complete(Unit)
    }

    /** 非預期的例外中止 [command] 時的結果, 使畫面不致一直等待. */
    private fun failureOf(command: RecordingServiceCommand): RecOutcome? =
        when (command) {
            RecordingServiceCommand.StartNew, is RecordingServiceCommand.StartContinuation -> RecOutcome.StartFailed(ErrorCode.IO_ERROR)
            is RecordingServiceCommand.Save -> RecOutcome.SaveFailed(ErrorCode.IO_ERROR, command.name)
            else -> null
        }

    /** 尚未完成而不阻擋後續命令者, 回傳其工作. */
    private suspend fun handle(command: RecordingServiceCommand): Job? {
        when (command) {
            RecordingServiceCommand.StartNew -> begin { session.startNew() }
            is RecordingServiceCommand.StartContinuation -> begin { session.startContinuation(command.file) }
            RecordingServiceCommand.Pause -> session.pause()
            RecordingServiceCommand.Resume -> resume()
            is RecordingServiceCommand.Save -> return save(command)
            RecordingServiceCommand.Discard -> discard()
            RecordingServiceCommand.Recover -> recover()
            is RecordingServiceCommand.SetGuidance -> guide(command.target)
            RecordingServiceCommand.ReverseGuidance -> guidance.reverse()?.let(::publishGuidance)
            is RecordingServiceCommand.EndGuidance -> endGuidance(command.reason)
            is RecordingServiceCommand.PhotoRemoved -> session.photoRemoved(command.file)
            RecordingServiceCommand.CheckPhotos -> scope.launch { guarded { photos.checkNow() } }
        }
        return null
    }

    private suspend fun begin(start: () -> Unit) {
        if (session.recId != null) return
        // 先取得識別碼, 使開始之後立即拍攝的照片不被排除.
        val latest = photos.latestPhotoId()
        start()
        session.recId?.let { photos.start(it, latest) }
    }

    private suspend fun resume() {
        if (currentState() != RecState.PAUSED) return
        if (!host.hasPreciseLocation() || !host.enterForeground()) {
            RecordingStatus.mutableOutcome.value = RecOutcome.ResumeDenied
            return
        }
        session.resume()
    }

    private fun save(command: RecordingServiceCommand.Save): Job? {
        if (session.recId == null || saving != null) return null
        return scope
            .launch {
                guarded { photos.checkNow() }
                guarded(failureOf(command)) { session.save(command.name) }
                saving = null
                applyState()
            }.also { saving = it }
    }

    /** 等待照片的儲存由使用者較晚確認的不儲存取代. */
    private suspend fun discard() {
        if (session.recId == null) return
        // 停止監看會使儲存不再等待照片, 因此先取消儲存.
        saving?.cancelAndJoin()
        saving = null
        photos.stop()?.join()
        session.discard()
    }

    private suspend fun recover() {
        if (session.recId == null) {
            try {
                session.recover()
            } finally {
                // 主 Activity 等待這個值, 因此失敗時同樣須設定.
                RecordingStatus.mutableRecoveryChecked.value = true
            }
            session.recId?.let { photos.start(it, photos.latestPhotoId()) }
        }
        if (session.recId != null) host.enterForeground()
    }

    private fun guide(target: GuidanceTarget) {
        if (session.recId == null) return
        val started = guidance.start(target, RecordingStatus.parts.value, fixes.current.value) ?: return
        publishGuidance(started)
    }

    private fun endGuidance(reason: GuidanceEndReason) {
        if (RecordingStatus.guidance.value == null) return
        guidance.end()
        publishGuidance(null)
        if (reason == GuidanceEndReason.OTHER) RecordingStatus.mutableOutcome.value = RecOutcome.GuidanceEnded
    }

    private fun onFix(fix: LocationFix) {
        guarded {
            alerts.onFix()
            session.onFix(fix)
        }
        applyState()
    }

    private fun onCurrentFix(fix: LocationFix) = guarded { publishGuidance(guidance.onFix(fix)) }

    private fun addPhoto(
        file: String,
        takenAt: Long,
    ) {
        guarded { session.addPhoto(file, takenAt) }
        applyState()
    }

    /** 服務重新建立而前一個服務的錄製尚未恢復時, 共享狀態仍為先前的值, 因此以 [session] 為準. */
    private fun currentState(): RecState = if (session.recId == null) RecState.IDLE else RecordingStatus.state.value

    /** 狀態也會因寫入失敗而改變, 因此每次呼叫 [session] 之後皆須呼叫. */
    private fun applyState() {
        val state = currentState()
        if (state == applied) return
        applied = state
        guarded {
            photos.setRecordingIntervals(session.recordingIntervals)
            when (state) {
                RecState.RECORDING -> alerts.onResumed()
                RecState.PAUSED -> alerts.onPaused()
                RecState.IDLE -> {
                    photos.stop()
                    alerts.onEnded()
                    onAlertsChanged(emptySet())
                    guidance.end()
                    publishGuidance(null)
                }
            }
        }
        host.onStateChanged(state)
    }

    private fun publishGuidance(state: GuidanceState?) {
        RecordingStatus.mutableGuidance.value = state
    }

    private fun onAlertStarted(alert: RecAlert) {
        shownAlert = alert
        guarded { host.show(alertNotif(alert)) }
    }

    private fun onAlertsChanged(active: Set<RecAlert>) {
        RecordingStatus.mutableAlerts.value = active
        val shown = shownAlert ?: return
        if (active.any { it::class == shown::class }) return
        shownAlert = null
        host.cancel(RecordingNotif.ALERT)
    }

    /** 非預期的例外只中止 [block], 不中止定位與命令的處理. 記憶體不足等 Error 亦同. */
    private inline fun guarded(
        failed: RecOutcome? = null,
        block: () -> Unit,
    ) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            host.report(e)
            if (failed != null) RecordingStatus.mutableOutcome.value = failed
        }
    }
}
