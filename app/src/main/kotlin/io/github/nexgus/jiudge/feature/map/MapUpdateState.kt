package io.github.nexgus.jiudge.feature.map

import android.content.Context
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.feature.preflight.MapVersionStatus
import io.github.nexgus.jiudge.service.download.CheckState
import io.github.nexgus.jiudge.service.download.DownloadService
import io.github.nexgus.jiudge.service.download.DownloadSpace
import io.github.nexgus.jiudge.service.download.DownloadStatus
import io.github.nexgus.jiudge.service.download.JobState
import io.github.nexgus.jiudge.service.download.downloadFailureReason
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 地圖更新對下載服務與地圖資料清單的操作. 讀寫檔案者在背景執行緒呼叫. */
internal interface MapUpdateSource {
    val update: StateFlow<JobState>
    val check: StateFlow<CheckState>
    val generation: StateFlow<Int>

    fun startCheck()

    fun startUpdate(items: List<String>)

    fun cancelUpdate()

    fun consumeCheck()

    fun consumeUpdate(handled: JobState)

    /** 目前的地圖版本, 讀不到時為 null. */
    fun installedLabel(): String?

    /** 新版已下載完成而尚未套用. */
    fun isPending(): Boolean

    /** 套用新版. 沒有可套用者時為 false, 無法寫入時拋出 [JiudgeException]. */
    fun applyPending(): Boolean

    fun availableBytes(): Long
}

internal class DownloadedMapUpdate(
    private val context: Context,
) : MapUpdateSource {
    override val update get() = DownloadStatus.update
    override val check get() = DownloadStatus.check
    override val generation get() = MapDataManifest.generation

    override fun startCheck() = DownloadService.checkUpdate(context)

    override fun startUpdate(items: List<String>) = DownloadService.startUpdate(context, items)

    override fun cancelUpdate() = DownloadService.cancel(context)

    override fun consumeCheck() = DownloadStatus.consumeCheck()

    override fun consumeUpdate(handled: JobState) = DownloadStatus.consumeUpdate(handled)

    override fun installedLabel(): String? = MapDataManifest.current()?.item(MapDataManifest.THEME)?.label

    override fun isPending(): Boolean = MapDataManifest.pending() != null

    override fun applyPending(): Boolean = MapDataManifest.applyPending()

    override fun availableBytes(): Long = DownloadSpace.available()
}

/** 地圖更新 (PES §3.3). 對話框可由主選單與狀態檢查畫面開啟. 只在負責畫面的執行緒上呼叫. */
internal class MapUpdateState(
    private val scope: CoroutineScope,
    private val source: MapUpdateSource,
    private val requestNotifications: suspend () -> Unit,
    private val showMessage: (String) -> Unit,
    private val awaitStartup: suspend () -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _isOpen = MutableStateFlow(false)
    private val _isReady = MutableStateFlow(false)
    private val _label = MutableStateFlow<String?>(null)
    private val _check = MutableStateFlow<CheckState>(CheckState.Idle)
    private val _availableBytes = MutableStateFlow(0L)
    private val _version = MutableStateFlow(MapVersionStatus.UNKNOWN)
    private val _failure = MutableStateFlow<String?>(null)
    private var isApplying = false

    val update: StateFlow<JobState> = source.update

    /** 檢查的狀態. 檢查完成時, [availableBytes] 已先更新. */
    val check: StateFlow<CheckState> = _check.asStateFlow()
    val isOpen: StateFlow<Boolean> = _isOpen.asStateFlow()

    /** 新版已下載完成而尚未套用. */
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    /** 目前的地圖版本, 讀不到時為 null. */
    val label: StateFlow<String?> = _label.asStateFlow()
    val availableBytes: StateFlow<Long> = _availableBytes.asStateFlow()

    /** 最近一次檢查的結果, 供狀態檢查畫面顯示. */
    val version: StateFlow<MapVersionStatus> = _version.asStateFlow()

    /** 更新或套用失敗的說明. 沒有須告知的失敗時為 null. */
    val failure: StateFlow<String?> = _failure.asStateFlow()

    init {
        scope.launch {
            awaitStartup()
            var wasRunning = false
            combine(source.update, source.generation, ::Pair).collect { (update, _) ->
                // 對話框於更新中開啟時沒有進行檢查, 更新未完成而結束後即沒有可顯示的內容.
                if (wasRunning && (update == JobState.Idle || update is JobState.Failed)) close()
                wasRunning = update is JobState.Running
                // 進行中的進度不影響下列各項.
                if (update !is JobState.Running) refresh()
                if (update is JobState.Failed) {
                    _failure.value = Messages.MapUpdate.failedBody(downloadFailureReason(update))
                    source.consumeUpdate(update)
                }
            }
        }
        scope.launch {
            var generation = source.generation.value
            source.generation.collect {
                if (it != generation) _version.value = MapVersionStatus.UNKNOWN
                generation = it
            }
        }
        scope.launch {
            source.check.collect { check ->
                // 下載畫面查詢下載量時使用同一個狀態, 因此只在對話框開啟時記錄.
                if (_isOpen.value && (check is CheckState.Checked || check is CheckState.Failed)) {
                    _availableBytes.value = withContext(io) { source.availableBytes() }
                    _version.value = mapVersionStatus(check)
                }
                _check.value = check
            }
        }
    }

    /** 開啟對話框. 更新進行中, 或新版等待套用時不檢查. */
    fun open() {
        if (_isOpen.value) return
        _isOpen.value = true
        source.consumeCheck()
        if (source.update.value !is JobState.Running && !_isReady.value) source.startCheck()
    }

    fun retryCheck() {
        source.consumeCheck()
        source.startCheck()
    }

    fun close() {
        _isOpen.value = false
        source.consumeCheck()
    }

    /** 下載 [items] 的新版, 對話框隨之關閉. */
    fun start(items: List<String>) {
        close()
        scope.launch {
            requestNotifications()
            source.startUpdate(items)
        }
    }

    fun cancel() = source.cancelUpdate()

    /** 改用已下載的新版, 對話框隨之關閉. 失敗時維持舊版, 可以再次套用. */
    fun apply() {
        if (isApplying) return
        isApplying = true
        close()
        scope.launch {
            try {
                val isApplied = withContext(io) { source.applyPending() }
                source.consumeUpdate(JobState.ReadyToApply)
                if (isApplied) showMessage(Messages.MapUpdate.APPLIED)
            } catch (e: JiudgeException) {
                _failure.value = Messages.MapUpdate.applyFailedBody(e.code.reason)
            } finally {
                isApplying = false
            }
            refresh()
        }
    }

    fun dismissFailure() {
        _failure.value = null
    }

    private suspend fun refresh() {
        val (label, isPending) = withContext(io) { source.installedLabel() to source.isPending() }
        _label.value = label
        _isReady.value = isPending
    }
}
