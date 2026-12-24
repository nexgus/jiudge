package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.service.recording.GuidanceEndReason
import io.github.nexgus.jiudge.service.recording.GuidanceTarget
import io.github.nexgus.jiudge.service.recording.RecOutcome
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.service.recording.RecoveryInfo
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.mapsforge.core.model.LatLong

/** 錄製需要主 Activity 進行的操作. */
internal interface RecordingHost {
    /** 依序要求開始錄製所需的權限 (PES §9.2). 不能開始時顯示訊息並回傳 false. */
    suspend fun requestForRecording(): Boolean

    /** 要求繼續錄製所需的權限 (PES §9.3). 未授予時顯示訊息並回傳 false. */
    suspend fun requestForResuming(): Boolean

    /** 檢查檔案存取權. 未授予時顯示訊息並回傳 false. */
    suspend fun requireFiles(): Boolean

    /** 關閉其他畫面, 回到地圖畫面. */
    fun closeToMap()

    /** 路線子資料夾中的檔案已改變. */
    fun filesChanged()

    fun showMessage(text: String)
}

/** 錄製與導引的對話框 (PES §9.2 至 §9.4, §9.8). */
internal sealed interface RecordingDialog {
    /** 接續錄製的確認. */
    data class Continue(
        val file: String,
        val name: String,
    ) : RecordingDialog

    /**
     * 結束錄製.
     *
     * @property name 名稱欄預填的內容.
     * @property isDiscarding 正在顯示不儲存的確認. 取消後回到結束錄製的對話框, 名稱欄仍為原本的輸入.
     */
    data class End(
        val name: String,
        val isNameTaken: Boolean = false,
        val isSaving: Boolean = false,
        val isDiscarding: Boolean = false,
    ) : RecordingDialog

    /** 未儲存的錄製. */
    data class Recovered(
        val info: RecoveryInfo,
    ) : RecordingDialog

    /** 選擇導引的對象. */
    data object Guidance : RecordingDialog

    /** 詢問導引方向. [target] 為依原方向的對象. */
    data class Direction(
        val target: GuidanceTarget.Path,
    ) : RecordingDialog
}

/** 錄製的失敗告知, 疊在 [RecordingDialog] 之上. */
internal data class RecordingFailure(
    val title: String,
    val message: String,
)

/**
 * 錄製與導引的對話框, 命令與結果的呈現 (PES 第 9 章, PIS §4.1.2). 只在負責畫面的執行緒上呼叫.
 *
 * 錄製的狀態取自 [RecordingStatus], 本類別不另外保存.
 */
internal class RecordingControl(
    private val scope: CoroutineScope,
    private val commands: RecordingCommands,
    private val opened: OpenedPaths,
    private val host: RecordingHost,
) {
    private val _dialog = MutableStateFlow<RecordingDialog?>(null)
    private val _failure = MutableStateFlow<RecordingFailure?>(null)
    private val _isRequesting = MutableStateFlow(false)
    private val isStarted = MutableStateFlow(false)
    private var last = RecordingStatus.state.value

    val dialog: StateFlow<RecordingDialog?> = _dialog.asStateFlow()
    val failure: StateFlow<RecordingFailure?> = _failure.asStateFlow()

    /** 正在要求權限. */
    val isRequesting: StateFlow<Boolean> = _isRequesting.asStateFlow()

    init {
        scope.launch { RecordingStatus.sourceFile.filterNotNull().collect(opened::takeOut) }
        scope.launch { RecordingStatus.state.collect(::onStateChanged) }
        scope.launch {
            // 主 Activity 不在螢幕上時不呈現, 回到螢幕時才呈現 (PIS §6.5).
            combine(RecordingStatus.outcome, isStarted) { outcome, started -> outcome.takeIf { started } }
                .filterNotNull()
                .collect { outcome ->
                    RecordingStatus.consume(outcome)
                    present(outcome)
                }
        }
    }

    /** 主 Activity 是否在 `onStart` 與 `onStop` 之間. */
    fun setStarted(started: Boolean) {
        isStarted.value = started
    }

    /** 顯示 "未儲存的錄製", 並等待它與由它開啟的對話框處理完. 沒有未儲存的錄製時立即返回. */
    suspend fun offerRecovered() {
        _dialog.value = RecordingDialog.Recovered(RecordingStatus.recovered.value ?: return)
        combine(RecordingStatus.recovered, _dialog, _failure, _isRequesting) { recovered, dialog, failure, requesting ->
            recovered == null && dialog == null && failure == null && !requesting
        }.first { it }
    }

    // 開始, 暫停與繼續.

    fun startNew() = request({ host.requestForRecording() }, RecState.IDLE) { commands.startNew() }

    fun askContinue(
        file: String,
        name: String,
    ) {
        if (RecordingStatus.state.value == RecState.IDLE) _dialog.value = RecordingDialog.Continue(file, name)
    }

    fun confirmContinue() {
        val shown = _dialog.value as? RecordingDialog.Continue ?: return
        _dialog.value = null
        request({ host.requestForRecording() }, RecState.IDLE) { commands.startContinuation(shown.file) }
    }

    /** 不需確認. */
    fun pause() {
        if (RecordingStatus.state.value == RecState.RECORDING) commands.pause()
    }

    /** 不需確認. 由錄製面板, "未儲存的錄製" 對話框與錄製的通知呼叫. */
    fun resume() {
        request({ host.requestForResuming() }, RecState.PAUSED) { commands.resume() }
        leaveRecovered()
    }

    // 結束.

    fun askEnd() {
        if (RecordingStatus.state.value == RecState.IDLE) return
        // offerRecovered 等待至結束錄製的對話框也處理完, 因此先顯示它.
        _dialog.value = RecordingDialog.End(RecordingStatus.name.value)
        leaveRecovered()
    }

    fun save(name: String) {
        val shown = _dialog.value as? RecordingDialog.End ?: return
        if (shown.isSaving) return
        _dialog.value = RecordingDialog.End(name, isSaving = true)
        scope.launch {
            if (host.requireFiles()) commands.save(name) else changeEnd { it.copy(isSaving = false) }
        }
    }

    fun askDiscard() = changeEnd { if (it.isSaving) it else it.copy(isDiscarding = true) }

    fun cancelDiscard() = changeEnd { it.copy(isDiscarding = false) }

    fun confirmDiscard() {
        if ((_dialog.value as? RecordingDialog.End)?.isDiscarding != true) return
        _dialog.value = null
        commands.discard()
    }

    /** 關閉目前的對話框而不進行其操作. "未儲存的錄製" 維持已暫停. */
    fun closeDialog() {
        leaveRecovered()
        _dialog.value = null
    }

    fun dismissFailure() {
        _failure.value = null
    }

    // 導引.

    fun openGuidance() {
        if (RecordingStatus.state.value != RecState.IDLE) _dialog.value = RecordingDialog.Guidance
    }

    /** 導引至 [path]. [here] 距終點較起點近時先詢問方向. 沒有定位時 [here] 為 null, 依原方向. */
    fun guide(
        path: OpenedPath,
        here: LatLong?,
    ) {
        val points = path.parts.flatten()
        if (RecordingStatus.state.value == RecState.IDLE || points.isEmpty()) return
        val target = GuidanceTarget.Path(path.file, path.path.name, path.parts, reversed = false)
        if (here != null && GeoMath.distance(here, points.last()) < GeoMath.distance(here, points.first())) {
            _dialog.value = RecordingDialog.Direction(target)
        } else {
            startGuidance(target)
        }
    }

    fun chooseDirection(reversed: Boolean) {
        val shown = _dialog.value as? RecordingDialog.Direction ?: return
        startGuidance(shown.target.copy(reversed = reversed))
    }

    fun backtrack() = startGuidance(GuidanceTarget.Backtrack)

    fun reverseGuidance() {
        _dialog.value = null
        commands.reverseGuidance()
    }

    fun endGuidance() {
        _dialog.value = null
        commands.endGuidance(GuidanceEndReason.USER)
    }

    /** [path] 已關閉, 刪除或進入編輯. 為導引的對象時結束導引 (PES §9.8). */
    fun routeLeft(path: OpenedPath) {
        val target = RecordingStatus.guidance.value?.target
        // 進入編輯的路線仍在清單中. 內容相同的另一條路線離開時不影響導引.
        if (guidedPath(opened.paths.value + path, target)?.file == path.file) commands.endGuidance(GuidanceEndReason.OTHER)
    }

    // 內部.

    private fun startGuidance(target: GuidanceTarget) {
        _dialog.value = null
        commands.setGuidance(target)
    }

    /** 取得權限後, 錄製的狀態仍為 [expected] 時進行 [action]. 要求期間不重複進行. */
    private fun request(
        permission: suspend () -> Boolean,
        expected: RecState,
        action: () -> Unit,
    ) {
        if (_isRequesting.value || RecordingStatus.state.value != expected) return
        _isRequesting.value = true
        scope.launch {
            try {
                if (permission() && RecordingStatus.state.value == expected) action()
            } finally {
                _isRequesting.value = false
            }
        }
    }

    private fun changeEnd(change: (RecordingDialog.End) -> RecordingDialog.End) {
        (_dialog.value as? RecordingDialog.End)?.let { _dialog.value = change(it) }
    }

    /** "未儲存的錄製" 已處理. */
    private fun leaveRecovered() {
        RecordingStatus.consumeRecovered()
        if (_dialog.value is RecordingDialog.Recovered) _dialog.value = null
    }

    /** 錄製的狀態也會由通知, 寫入失敗或其他原因改變, 這時收起已不適用的對話框. */
    private fun onStateChanged(state: RecState) {
        val previous = last
        last = state
        when (state) {
            RecState.IDLE -> if (_dialog.value !is RecordingDialog.Continue) _dialog.value = null
            RecState.RECORDING -> {
                if (_dialog.value is RecordingDialog.Continue) _dialog.value = null
                leaveRecovered()
                if (previous == RecState.IDLE) host.closeToMap()
            }
            RecState.PAUSED -> Unit
        }
    }

    private suspend fun present(outcome: RecOutcome) {
        when (outcome) {
            is RecOutcome.Saved -> {
                if (_dialog.value is RecordingDialog.End) _dialog.value = null
                opened.replaced(outcome.source, outcome.file)
                host.filesChanged()
                host.showMessage(Messages.Recording.saved(outcome.name))
                if (outcome.guidanceEnded) host.showMessage(Messages.Guidance.ENDED)
            }
            is RecOutcome.SaveFailed ->
                if (outcome.error == ErrorCode.DUPLICATE_NAME) {
                    _dialog.value = RecordingDialog.End(outcome.name, isNameTaken = true)
                } else {
                    changeEnd { it.copy(isSaving = false) }
                    fail(Messages.Common.SAVE_FAILED_TITLE, Messages.Common.saveFailedBody(outcome.error.reason))
                }
            is RecOutcome.Discarded -> {
                outcome.source?.let { opened.putBack(it) }
                if (outcome.guidanceEnded) host.showMessage(Messages.Guidance.ENDED)
            }
            is RecOutcome.StartFailed -> {
                opened.takenOut?.let { opened.putBack(it) }
                fail(Messages.Recording.START_FAILED_TITLE, outcome.error.reason)
            }
            RecOutcome.ResumeDenied -> host.showMessage(Messages.Permission.NO_PRECISE_LOCATION)
            is RecOutcome.WriteFailed ->
                fail(Messages.Recording.WRITE_FAILED_TITLE, Messages.Recording.writeFailedBody(outcome.error.reason))
            RecOutcome.GuidanceEnded -> host.showMessage(Messages.Guidance.ENDED)
        }
    }

    private fun fail(
        title: String,
        message: String,
    ) {
        _failure.value = RecordingFailure(title, message)
    }
}

/**
 * [paths] 中為導引對象的路線. 沒有時為 null.
 *
 * 導引的對象不隨改名更新, 因此檔名不同時以內容比對.
 */
internal fun guidedPath(
    paths: List<OpenedPath>,
    target: GuidanceTarget?,
): OpenedPath? {
    if (target !is GuidanceTarget.Path) return null
    return paths.firstOrNull { it.file == target.file } ?: paths.firstOrNull { it.parts == target.parts }
}
