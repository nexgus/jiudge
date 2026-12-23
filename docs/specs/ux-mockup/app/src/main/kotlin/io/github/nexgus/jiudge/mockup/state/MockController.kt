package io.github.nexgus.jiudge.mockup.state

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.data.PathKind
import io.github.nexgus.jiudge.mockup.data.PathRecord
import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.flows.After
import io.github.nexgus.jiudge.mockup.flows.GlobalDialog
import io.github.nexgus.jiudge.mockup.flows.PermissionItem
import io.github.nexgus.jiudge.mockup.nav.NavEntry
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.scene.Scene
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.text.Snack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.Serializable

/** 各畫面以 LocalMock.current 取得 [MockController]. */
val LocalMock = staticCompositionLocalOf<MockController> { error("MockController 尚未提供") }

/**
 * 空殼的控制中心: 全域狀態, 畫面堆疊, 全域對話框, 限時訊息, 以及跨畫面共用的流程.
 * 由根畫面以 rememberSaveable 建立, 旋轉時以 [Saved] 保存.
 */
class MockController private constructor(
    saved: Saved,
) {
    /** 可序列化的保存內容. */
    class Saved(
        val state: MockState,
        val stack: List<NavEntry>,
        val nextId: Int,
        val dialog: GlobalDialog?,
        val panelOpen: Boolean,
        val panelEnabled: Boolean,
        val handleFraction: Float,
    ) : Serializable

    /** 全域狀態. 以 [update] 修改. */
    var state: MockState by mutableStateOf(saved.state)
        private set

    /** 畫面堆疊, 由底而上. */
    var stack: List<NavEntry> by mutableStateOf(saved.stack)
        private set

    private var nextId = saved.nextId

    /** 目前顯示的全域對話框 (由根畫面繪製); null 為沒有. */
    var dialog: GlobalDialog? by mutableStateOf(saved.dialog)
        private set

    /** 狀態面板展開中. */
    var panelOpen: Boolean by mutableStateOf(saved.panelOpen)

    /** 狀態面板的把手是否顯示 (`--ez panel false` 時為 false). */
    var panelEnabled: Boolean by mutableStateOf(saved.panelEnabled)

    /** 把手在畫面右緣的垂直位置, 0 為頂端, 1 為底端. */
    var handleFraction: Float by mutableStateOf(saved.handleFraction)

    /** 限時訊息與根畫面的 SnackbarHost 共用. */
    val snackbarHostState = SnackbarHostState()

    /** 限時訊息距畫面底部的額外距離 (例如地圖畫面的按鍵列高度), 由畫面以 SnackbarOffset 設定. */
    var snackbarBottomOffset: Dp by mutableStateOf(0.dp)

    internal var scope: CoroutineScope? = null
    private var snackJob: Job? = null
    private var mapUpdateJob: Job? = null
    private var videoJob: Job? = null
    private var indexJob: Job? = null
    private var locatingJob: Job? = null

    fun update(f: (MockState) -> MockState) {
        val next = f(state)
        // 路線移出地圖後, 其 "切換去回程" 的狀態一併清除.
        state =
            if (next.routeSwaps.keys.all { it in next.openedPathIds }) {
                next
            } else {
                next.copy(routeSwaps = next.routeSwaps.filterKeys { it in next.openedPathIds })
            }
    }

    /** 路線卡的 "切換去回程": 改由下一次經過的部分在最上面. */
    fun swapRoutePass(id: String) {
        update { it.copy(routeSwaps = it.routeSwaps + (id to (it.routeSwaps[id] ?: 0) + 1)) }
    }

    /** 目前顯示的畫面. */
    val top: NavEntry get() = stack.last()

    /** 推入一個畫面. */
    fun navigate(
        screen: Screen,
        args: Map<String, String> = emptyMap(),
    ) {
        stack = stack + NavEntry(nextId++, screen, args)
    }

    /** 關閉目前的畫面, 回到開啟它的畫面. 已在最底層時回傳 false (由系統離開 App). */
    fun back(): Boolean {
        if (stack.size <= 1) return false
        stack = stack.dropLast(1)
        return true
    }

    /** 關閉地圖畫面以外的全部畫面, 回到地圖畫面. */
    fun backToMap() {
        val idx = stack.indexOfFirst { it.screen == Screen.Map }
        stack = if (idx >= 0) stack.take(idx + 1) else listOf(NavEntry(nextId++, Screen.Map))
    }

    /** 以新的畫面堆疊取代. [args] 套用於最上層. */
    fun resetStack(
        screens: List<Screen>,
        args: Map<String, String> = emptyMap(),
    ) {
        stack = screens.mapIndexed { i, s -> NavEntry(nextId++, s, if (i == screens.lastIndex) args else emptyMap()) }
    }

    /** 顯示全域對話框. */
    fun showDialog(d: GlobalDialog) {
        dialog = d
    }

    fun dismissDialog() {
        dialog = null
    }

    /** 顯示限時訊息: 一般 4 秒, 附按鍵者 8 秒 (PIS §6.9). [onAction] 為按下按鍵時的處理. */
    fun showMessage(
        snack: Snack,
        onAction: (() -> Unit)? = null,
    ) {
        val s = scope ?: return
        snackJob?.cancel()
        snackJob =
            s.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val r =
                    withTimeoutOrNull(if (snack.action != null) 8_000L else 4_000L) {
                        snackbarHostState.showSnackbar(snack.text, snack.action, duration = SnackbarDuration.Indefinite)
                    }
                if (r == SnackbarResult.ActionPerformed) onAction?.invoke()
            }
    }

    /**
     * 套用情境. 深淺色: 有 [theme] 時以它為準; 由啟動參數套用 ([fromIntent]) 而未指定 [theme] 時依情境 (預設跟隨系統);
     * 由狀態面板套用時, 情境未指定深淺色則保留目前的覆蓋.
     */
    fun applyScene(
        scene: Scene,
        theme: ThemeMode? = null,
        fromIntent: Boolean = false,
    ) {
        cancelJobs()
        val keepTheme = state.themeMode
        val s = scene.state(MockState())
        state =
            when {
                theme != null -> s.copy(themeMode = theme)
                fromIntent || s.themeMode != ThemeMode.SYSTEM -> s
                else -> s.copy(themeMode = keepTheme)
            }
        dialog = null
        snackbarHostState.currentSnackbarData?.dismiss()
        resetStack(scene.stack, scene.args)
    }

    private fun cancelJobs() {
        listOf(mapUpdateJob, videoJob, indexJob, locatingJob, snackJob).forEach { it?.cancel() }
    }

    /** banner 整條被點選 (UX 表 4-4 中可點選者). 空殼以模擬的結果代替系統設定頁. */
    fun onBannerClick(kind: BannerKind) {
        when (kind) {
            BannerKind.RECORDING_LOCATION_OFF -> showDialog(GlobalDialog.SimulatedSystem(PermissionItem.LOCATION_SERVICE, After.None))
            BannerKind.RECORDING_NOTIFICATIONS_OFF -> showDialog(GlobalDialog.SimulatedSystem(PermissionItem.NOTIFICATIONS, After.None))
            BannerKind.APPROXIMATE_LOCATION, BannerKind.LOCATION_NOT_ALLOWED -> requestPermission(PermissionItem.PRECISE_LOCATION)
            BannerKind.MAP_UPDATE_READY -> applyMapUpdate()
            else -> Unit
        }
    }

    /** banner 上的按鍵 ("取消") 被按下. */
    fun onBannerAction(kind: BannerKind) {
        when (kind) {
            BannerKind.MAP_UPDATE_PROGRESS -> cancelMapUpdate()
            BannerKind.VIDEO_PROGRESS -> {
                videoJob?.cancel()
                update { it.copy(videoMaking = false, videoPathId = null) }
            }
            else -> Unit
        }
    }

    /**
     * 要求一項權限或手機設定 (狀態檢查的按鍵, 定位權限的 banner, 開啟檔案管理畫面前的檢查).
     * 依 PES §2.3 先顯示說明對話框或模擬的系統對話框, 結果寫回全域狀態, 之後進行 [then].
     */
    fun requestPermission(
        item: PermissionItem,
        then: After = After.None,
    ) {
        val s = state
        when (item) {
            PermissionItem.FILE_ACCESS -> showDialog(GlobalDialog.AllFilesExplain(then))
            PermissionItem.PRECISE_LOCATION ->
                showDialog(
                    if (s.permissionsDeniedForever) {
                        GlobalDialog.DeniedForever(Msg.Permission.Kind.PRECISE_LOCATION, then)
                    } else {
                        GlobalDialog.SimulatedSystem(item, then)
                    },
                )
            PermissionItem.BACKGROUND_LOCATION -> showDialog(GlobalDialog.BackgroundExplain(then))
            PermissionItem.NOTIFICATIONS ->
                showDialog(
                    if (s.permissionsDeniedForever) {
                        GlobalDialog.DeniedForever(Msg.Permission.Kind.NOTIFICATIONS, then)
                    } else {
                        GlobalDialog.SimulatedSystem(item, then)
                    },
                )
            PermissionItem.BATTERY -> showDialog(GlobalDialog.BatterySuggest(then))
            PermissionItem.LOCATION_SERVICE -> showDialog(GlobalDialog.SimulatedSystem(item, then))
        }
    }

    /** 地圖畫面按 "檔案": 尚未授予所有檔案存取權時先要求 (PES §11.5), 之後開啟檔案管理畫面. */
    fun openFiles() {
        if (state.fileAccess) navigate(Screen.Files) else requestPermission(PermissionItem.FILE_ACCESS, After.OpenFiles)
    }

    /**
     * 開始錄製 (按鍵列的 "錄製", 或接續錄製的確認之後). 依 PES §9.2 依序檢查權限, 缺少時要求;
     * 全部通過後轉為定位中, 數秒後轉為錄製中. [continueId] 為接續錄製的對象.
     * 錄製開始後回到地圖畫面, 地圖畫面另把地圖移到現在位置一次. 權限不足而沒有開始時, 停留在原畫面.
     */
    fun startRecording(continueId: String? = null) {
        val s = state
        val next = After.StartRecording(continueId)
        when {
            !s.fileAccess -> requestPermission(PermissionItem.FILE_ACCESS, next)
            s.locationPermission != LocationPermission.GRANTED -> requestPermission(PermissionItem.PRECISE_LOCATION, next)
            !s.notifications && !askedNotifications -> {
                askedNotifications = true
                requestPermission(PermissionItem.NOTIFICATIONS, next)
            }
            !s.backgroundLocation -> requestPermission(PermissionItem.BACKGROUND_LOCATION, next)
            !s.batteryUnrestricted && !askedBattery -> {
                askedBattery = true
                requestPermission(PermissionItem.BATTERY, next)
            }
            else -> {
                askedNotifications = false
                askedBattery = false
                beginRecording(continueId)
            }
        }
    }

    private var askedNotifications = false
    private var askedBattery = false

    /** 權限流程被拒或取消時重設, 下次開始錄製重新詢問. */
    internal fun resetRecordingAsks() {
        askedNotifications = false
        askedBattery = false
    }

    private fun beginRecording(continueId: String?) {
        update {
            it.copy(
                recording = RecordingPhase.LOCATING,
                continuingPathId = continueId,
                openedPathIds = it.openedPathIds - setOfNotNull(continueId),
                guidance = GuidancePhase.NONE,
                guidanceTarget = null,
                signalLost = false,
            )
        }
        backToMap()
        locatingJob?.cancel()
        locatingJob =
            scope?.launch {
                delay(3_000)
                if (state.recording == RecordingPhase.LOCATING) update { it.copy(recording = RecordingPhase.RECORDING) }
            }
    }

    /** 繼續錄製 (PES §9.3): 缺少精確定位或背景定位時先要求, 使用者不授予時維持已暫停. */
    fun resumeRecording() {
        val s = state
        when {
            s.locationPermission != LocationPermission.GRANTED -> requestPermission(PermissionItem.PRECISE_LOCATION, After.ResumeRecording)
            !s.backgroundLocation -> requestPermission(PermissionItem.BACKGROUND_LOCATION, After.ResumeRecording)
            else -> update { it.copy(recording = RecordingPhase.RECORDING) }
        }
    }

    /** 接續錄製 (路線卡或 "更多" 選單): 先顯示確認對話框 (PES §9.2). */
    fun confirmContinueRecording(pathId: String) {
        showDialog(GlobalDialog.ContinueConfirm(pathId))
    }

    /**
     * 開啟一條路線 (檔案管理畫面點選一列, PES §6.2, §6.3):
     * - 接續錄製中的錄製軌跡不開啟, 顯示訊息, 停留在檔案管理畫面.
     * - "無法開啟" 的模擬開啟時, 以對話框顯示, 停留在檔案管理畫面.
     * - 否則成為已開啟 (已開啟者不改變上下順序), 設定 [MockState.frameRequestPathId] 請地圖畫面顯示它的路線卡, 框住它,
     *   回到地圖畫面; 第一次開啟路線而坡度開關關閉時顯示坡度提示 (只出現一次).
     */
    fun openPath(id: String) {
        val s = state
        if (s.path(id) == null) return
        if (id == s.continuingId) {
            showMessage(Msg.Manage.continuingRowTapped)
            return
        }
        if (s.failing(FailureKind.OPEN)) {
            showDialog(GlobalDialog.Failure(Msg.Manage.openFailed(Labels.SampleReason.FILE_DAMAGED)))
            return
        }
        showOpenedPath(id)
    }

    /**
     * 匯入完成 (檔案管理畫面的 "匯入 GPX", 或其他 App 開啟的 GPX 檔, PES 表 6-1 的步驟 3):
     * 以 [name] 加入 [record] 為新的路線, 成為已開啟, 地圖顯示它的路線卡, 框住它, 回到地圖畫面, 顯示已匯入的訊息.
     * 名稱對話框, 名稱重複與匯入失敗 (MockState.importFailure) 由呼叫端先行處理.
     * 回傳新路線的 id.
     */
    fun addImported(
        record: PathRecord,
        name: String,
    ): String {
        val id = "added-${System.currentTimeMillis()}"
        val now = SampleData.NOW
        val activity = if (record.kind == PathKind.TRACK) record.activityAt else now
        update { it.copy(addedPaths = it.addedPaths + record.copy(id = id, name = name, imported = true, addedAt = now, activityAt = activity)) }
        showOpenedPath(id, Msg.Import.imported(name))
        return id
    }

    private fun showOpenedPath(
        id: String,
        message: Snack? = null,
    ) {
        val tip = !state.slopeTipShown && !state.slopeOn
        update {
            it.copy(
                openedPathIds = if (id in it.openedPathIds) it.openedPathIds else it.openedPathIds + id,
                frameRequestPathId = id,
                slopeTipShown = it.slopeTipShown || tip,
            )
        }
        backToMap()
        when {
            message != null -> showMessage(message)
            tip -> showMessage(Msg.MapRoutes.slopeTip)
        }
    }

    /** 狀態面板: 模擬錄製中寫入失敗 (PES 表 9-4): 轉為已暫停並顯示對話框. */
    fun simulateWriteFailure() {
        if (!state.recording.isRecording) return
        update { it.copy(recording = RecordingPhase.PAUSED) }
        showDialog(GlobalDialog.Failure(Msg.Recording.writeFailed(Labels.SampleReason.STORAGE_FULL)))
    }

    /** 狀態面板: 模擬其他 App 以 Jiudge 開啟 GPX 檔 (PES §6.4, §11.1). */
    fun receiveGpx() {
        if (top.screen == Screen.Download) {
            update { it.copy(incomingGpx = true) }
            showMessage(Msg.Download.gpxBeforeReady)
            return
        }
        backToMap()
        update { it.copy(incomingGpx = true) }
    }

    /** 下載畫面: 全部項目下載並安裝完成 (PES 表 3-2 的步驟 4). */
    fun completeDownload() {
        val first = state.firstDownload
        update { it.copy(mapDataInstalled = true, downloadPhase = DownloadPhase.NOT_STARTED, firstDownload = false) }
        resetStack(if (first) listOf(Screen.Map, Screen.Preflight) else listOf(Screen.Map))
    }

    /** "地圖更新" 對話框按 "更新" 或 "重新下載": 開始背景下載, 進度顯示於 banner (PES 表 3-3). */
    fun startMapUpdate() {
        if (state.failing(FailureKind.MAP_UPDATE)) {
            showDialog(GlobalDialog.Failure(Msg.MapUpdate.failed(Msg.Download.Reason.INTERRUPTED)))
            return
        }
        update { it.copy(mapUpdateProgress = MapUpdateProgress.DOWNLOADING, mapUpdateItem = 0, mapUpdatePercent = 0) }
        mapUpdateJob?.cancel()
        mapUpdateJob =
            scope?.launch {
                for (item in 0..1) {
                    for (p in 0..100 step 4) {
                        if (state.mapUpdateProgress != MapUpdateProgress.DOWNLOADING) return@launch
                        update { it.copy(mapUpdateItem = item, mapUpdatePercent = p) }
                        delay(250)
                    }
                }
                update { it.copy(mapUpdateProgress = MapUpdateProgress.READY_TO_APPLY) }
            }
    }

    /** 由 banner, 狀態檢查畫面或 "地圖更新" 對話框取消更新 (PES §3.3). */
    fun cancelMapUpdate() {
        mapUpdateJob?.cancel()
        update { it.copy(mapUpdateProgress = MapUpdateProgress.NONE) }
    }

    /** 由 banner, 狀態檢查畫面或 "地圖更新" 對話框套用新版, 並重新建立地點索引 (PES §3.3). */
    fun applyMapUpdate() {
        update { it.copy(mapUpdateProgress = MapUpdateProgress.NONE, mapUpdateCheck = MapUpdateCheck.ALL_LATEST, mapVersionChecked = false) }
        showMessage(Msg.MapUpdate.applied)
        startPlaceIndexBuild()
    }

    /** 在背景建立地點索引, 進度顯示於 banner. */
    fun startPlaceIndexBuild() {
        update { it.copy(placeIndex = PlaceIndexState.BUILDING, placeIndexPercent = 0) }
        indexJob?.cancel()
        indexJob =
            scope?.launch {
                for (p in 0..100 step 5) {
                    if (state.placeIndex != PlaceIndexState.BUILDING) return@launch
                    update { it.copy(placeIndexPercent = p) }
                    delay(300)
                }
                update { it.copy(placeIndex = PlaceIndexState.READY) }
            }
    }

    /**
     * 開始製作影片 (PES §10.4): 以限時訊息告知, 進度顯示於 banner.
     * 影片製作失敗的模擬開啟時, 製作到一半失敗並以對話框告知.
     */
    fun startVideo(pathId: String) {
        if (state.videoMaking) return
        val fail = state.failing(FailureKind.VIDEO)
        update { it.copy(videoMaking = true, videoPathId = pathId, videoPercent = 0) }
        showMessage(Msg.Video.started)
        videoJob?.cancel()
        videoJob =
            scope?.launch {
                for (p in 0..100 step 2) {
                    if (!state.videoMaking) return@launch
                    update { it.copy(videoPercent = p) }
                    if (fail && p >= 60) {
                        update { it.copy(videoMaking = false, videoPathId = null) }
                        showDialog(GlobalDialog.Failure(Msg.Video.failed(Labels.SampleReason.STORAGE_FULL)))
                        return@launch
                    }
                    delay(200)
                }
                val name = state.path(pathId)?.name ?: ""
                update { it.copy(videoMaking = false, videoPathId = null) }
                showMessage(Msg.Video.done(exportLocation(name, "mp4")))
            }
    }

    /**
     * 匯出檔案的完整位置, 寫法為使用者在檔案管理程式中看到的路徑 (PES §10), 檔名中不可使用的字元換為 "-".
     * 匯出子資料夾的名稱由 PIS 規定, "匯出" 為空殼的範例.
     */
    fun exportLocation(
        name: String,
        ext: String,
    ): String = "文件／Jiudge／匯出／${name.replace(Regex("""[\\/:*?"<>|]"""), "-")}.$ext"

    companion object {
        /** 預設的控制中心: 地圖資料齊全, 顯示地圖畫面. */
        fun initial(): MockController =
            MockController(
                Saved(
                    state = MockState(openedPathIds = SampleData.REAL_TRACK_IDS),
                    stack = listOf(NavEntry(0, Screen.Map)),
                    nextId = 1,
                    dialog = null,
                    panelOpen = false,
                    panelEnabled = true,
                    handleFraction = 0.5f,
                ),
            )

        val saver: Saver<MockController, Saved> =
            Saver(
                save = { Saved(it.state, it.stack, it.nextId, it.dialog, it.panelOpen, it.panelEnabled, it.handleFraction) },
                restore = { MockController(it) },
            )

        /** 本次錄製的開始時刻 (未儲存的錄製對話框代入). */
        val liveStart: Long get() = SampleData.liveRecordingStart
    }
}
