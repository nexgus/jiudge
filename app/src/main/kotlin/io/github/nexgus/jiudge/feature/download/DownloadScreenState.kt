package io.github.nexgus.jiudge.feature.download

import android.content.Context
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.MapDataHealth
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import io.github.nexgus.jiudge.service.download.CheckState
import io.github.nexgus.jiudge.service.download.DownloadService
import io.github.nexgus.jiudge.service.download.DownloadSpace
import io.github.nexgus.jiudge.service.download.DownloadStatus
import io.github.nexgus.jiudge.service.download.ItemCheck
import io.github.nexgus.jiudge.service.download.JobState
import io.github.nexgus.jiudge.service.download.downloadFailureReason
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 下載畫面目前的時機 (PES 表 11-2). */
sealed interface DownloadPhase {
    /** 正在查詢下載量, 或正要開始下載. */
    data object Preparing : DownloadPhase

    data class Ready(
        val totalBytes: Long,
        val requiredBytes: Long,
        val availableBytes: Long,
    ) : DownloadPhase {
        val hasSpace: Boolean get() = availableBytes >= requiredBytes
    }

    data class Running(
        val job: JobState.Running,
    ) : DownloadPhase

    data class Failed(
        val reason: String,
    ) : DownloadPhase
}

/** 四項清單中一個項目的狀態. */
sealed interface DownloadItemState {
    /** [bytes] 為尚待下載的大小, 尚未查得時為 null. */
    data class Pending(
        val bytes: Long?,
    ) : DownloadItemState

    data class Current(
        val percent: Int,
    ) : DownloadItemState

    data object Installed : DownloadItemState

    data object Failed : DownloadItemState
}

/**
 * [totalBytes] 為說明中的下載總量, 尚未查得或失敗時為 null, 這時不顯示說明.
 * [items] 為四項地圖資料的代碼與狀態, 依顯示的順序.
 */
data class DownloadUiState(
    val phase: DownloadPhase,
    val totalBytes: Long?,
    val items: List<Pair<String, DownloadItemState>>,
)

/** 下載畫面送給下載服務的命令. */
interface DownloadCommands {
    fun measure(items: List<String>)

    fun startInstall(items: List<String>)

    fun cancel()
}

class ServiceDownloadCommands(
    private val context: Context,
) : DownloadCommands {
    override fun measure(items: List<String>) = DownloadService.measure(context, items)

    override fun startInstall(items: List<String>) = DownloadService.startInstall(context, items)

    override fun cancel() = DownloadService.cancel(context)
}

/**
 * 下載畫面的狀態 (PIS 表 1-1). 只在負責畫面的執行緒上呼叫.
 *
 * [requestNotifications] 於開始下載前要求通知權限, 不論結果皆繼續. [onCompleted] 於四項皆可使用時呼叫,
 * 參數為是否接著開啟出發前檢查畫面.
 */
class DownloadScreenState(
    private val scope: CoroutineScope,
    private val commands: DownloadCommands,
    private val settings: AppSettings,
    private val requestNotifications: suspend () -> Unit,
    private val onCompleted: (showPreflight: Boolean) -> Unit,
    private val missingItems: () -> List<String> = { MapDataManifest.missingItems(MapDataHealth) },
    private val availableBytes: () -> Long = DownloadSpace::available,
    private val awaitStartup: suspend () -> Unit = { ProcessStartup.await() },
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _ui = MutableStateFlow(uiOf(DownloadPhase.Preparing, emptyMap()))
    val ui: StateFlow<DownloadUiState> = _ui.asStateFlow()

    /** 尚未安裝的項目. 讀取完成之前為 null. */
    private var missing: List<String>? = null
    private var available = 0L

    /** 最近一次查得的各項下載量. 下載中用於顯示尚未開始的項目. */
    private var sizes = emptyMap<String, Long>()

    /** 重試時須重新檢查可用空間, 因此查得下載量之後才開始. */
    private var startWhenMeasured = false

    /** 已按下開始, 而下載服務尚未更新狀態. */
    private var starting = false

    /** 已呼叫 [onCompleted]. 在背景完成後, 畫面於回到前景時仍可能短暫存在, 不得再次呼叫. */
    private var completed = false

    private var previousInstall: JobState = JobState.Idle

    /** 畫面顯示期間執行, 依下載服務的狀態更新畫面. */
    suspend fun run() {
        completed = false
        // 地圖更新的檢查使用同一個狀態.
        // 下載期間重新建立畫面時, 保留下載前查得的大小.
        if (DownloadStatus.install.value == JobState.Idle) DownloadStatus.consumeCheck()
        previousInstall = DownloadStatus.install.value
        // 兩個狀態一併改變時, 合併的事件可能含有舊值, 因此事件只用於通知.
        merge(DownloadStatus.install, DownloadStatus.check)
            .collect { onStatus(DownloadStatus.install.value, DownloadStatus.check.value) }
    }

    /** 畫面進入可見時呼叫. 這時才能啟動下載服務, 且剩餘空間可能已改變. */
    suspend fun onShown() {
        starting = false
        refresh()
        val check = DownloadStatus.check.value
        val measured = check == CheckState.Checking || check is CheckState.Failed || measuredItems(check) != null
        if (DownloadStatus.install.value == JobState.Idle && !measured) measure()
        updateUi()
    }

    /** 按下 "開始下載". */
    fun start() {
        if (starting) return
        starting = true
        updateUi()
        scope.launch {
            requestNotifications()
            startIfSpaceAllows()
        }
    }

    /** 按下 "重試". */
    fun retry() {
        val failed = DownloadStatus.install.value
        // 失敗之前完成的項目不再下載, 因此先捨棄先前查得的結果.
        DownloadStatus.consumeCheck()
        if (failed is JobState.Failed) {
            startWhenMeasured = true
            DownloadStatus.consumeInstall(failed)
        }
        scope.launch { measure() }
    }

    /** 按下 "取消". */
    fun cancel() {
        startWhenMeasured = false
        commands.cancel()
    }

    private suspend fun onStatus(
        install: JobState,
        check: CheckState,
    ) {
        val stopped = previousInstall is JobState.Running && install == JobState.Idle
        previousInstall = install
        if (install != JobState.Idle) starting = false
        when {
            install == JobState.Done -> {
                DownloadStatus.consumeInstall(install)
                measure()
            }

            // 已下載的部分改變了下載量.
            stopped -> measure()

            // 開啟畫面時進行中的地圖更新的檢查, 其結果不是缺少的項目的下載量.
            install == JobState.Idle && check is CheckState.Checked && missing != null && measuredItems(check) == null -> measure()

            install == JobState.Idle && startWhenMeasured && measuredItems(check) != null -> {
                startWhenMeasured = false
                startIfSpaceAllows()
            }
        }
        updateUi()
    }

    private suspend fun startIfSpaceAllows() {
        refresh()
        val checks = measuredItems(DownloadStatus.check.value)
        starting = checks != null && available >= DownloadSpace.required(checks)
        when {
            starting -> commands.startInstall(missing.orEmpty())

            // 查詢之後缺少的項目已改變.
            checks == null -> measure()
        }
        updateUi()
    }

    /** 查詢尚未安裝的項目的下載量. 四項皆已安裝時離開下載畫面. */
    private suspend fun measure() {
        refresh()
        DownloadStatus.consumeCheck()
        if (missing.orEmpty().isNotEmpty()) commands.measure(missing.orEmpty()) else complete()
    }

    private fun complete() {
        if (completed) return
        completed = true
        val showPreflight = !settings.preflightAutoShown
        if (showPreflight) settings.preflightAutoShown = true
        onCompleted(showPreflight)
    }

    private suspend fun refresh() {
        awaitStartup()
        withContext(io) { missingItems() to availableBytes() }.let { (items, bytes) ->
            missing = items
            available = bytes
        }
    }

    /** [check] 為目前尚未安裝的項目的查詢結果時, 為各項的結果. */
    private fun measuredItems(check: CheckState): List<ItemCheck>? =
        (check as? CheckState.Checked)?.items?.takeIf { items -> items.map { it.item } == missing }

    private fun updateUi() {
        val install = DownloadStatus.install.value
        val check = DownloadStatus.check.value
        val checks = measuredItems(check)
        // 下載期間缺少的項目逐一減少, 仍沿用開始之前的查詢結果.
        val latest = if (install is JobState.Running) (check as? CheckState.Checked)?.items else checks
        if (latest != null) sizes = latest.associate { it.item to it.downloadBytes }
        _ui.value =
            when {
                install is JobState.Running ->
                    uiOf(DownloadPhase.Running(install), sizes, install.item, DownloadItemState.Current(install.percent))

                install is JobState.Failed ->
                    uiOf(DownloadPhase.Failed(downloadFailureReason(install)), sizes, install.item, DownloadItemState.Failed)

                check is CheckState.Failed -> uiOf(DownloadPhase.Failed(downloadFailureReason(check.error)), sizes)

                checks == null || starting || startWhenMeasured -> uiOf(DownloadPhase.Preparing, sizes)

                else ->
                    uiOf(
                        DownloadPhase.Ready(checks.sumOf { it.downloadBytes }, DownloadSpace.required(checks), available),
                        sizes,
                    )
            }
    }

    /** 下載依顯示的順序進行, 因此 [current] 之前的項目皆已安裝. */
    private fun uiOf(
        phase: DownloadPhase,
        sizes: Map<String, Long>,
        current: String? = null,
        currentState: DownloadItemState? = null,
    ): DownloadUiState {
        val currentIndex = MapDataManifest.ITEMS.indexOf(current)
        val items =
            MapDataManifest.ITEMS.mapIndexed { index, id ->
                val state =
                    when {
                        index == currentIndex && currentState != null -> currentState
                        index < currentIndex || missing?.contains(id) == false -> DownloadItemState.Installed
                        else -> DownloadItemState.Pending(sizes[id])
                    }
                id to state
            }
        val total = sizes.values.sum().takeIf { sizes.isNotEmpty() && phase !is DownloadPhase.Failed }
        return DownloadUiState(phase, total, items)
    }
}
