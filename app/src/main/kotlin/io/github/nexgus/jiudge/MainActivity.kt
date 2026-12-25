package io.github.nexgus.jiudge

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.lifecycleScope
import io.github.nexgus.jiudge.app.ACTION_RESUME_RECORDING
import io.github.nexgus.jiudge.app.AndroidPermissionPlatform
import io.github.nexgus.jiudge.app.AskedPermissions
import io.github.nexgus.jiudge.app.LaunchCoordinator
import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.app.MissingPermission
import io.github.nexgus.jiudge.app.PermissionCoordinator
import io.github.nexgus.jiudge.app.PermissionDialogHost
import io.github.nexgus.jiudge.app.Screen
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.app.ServiceRecordingLauncher
import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.app.openSettings
import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.location.GpsSource
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.photos.PhotoReader
import io.github.nexgus.jiudge.core.places.PlaceIndex
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import io.github.nexgus.jiudge.core.storage.ScreenOrientation
import io.github.nexgus.jiudge.core.storage.openFolder
import io.github.nexgus.jiudge.feature.download.DownloadScreen
import io.github.nexgus.jiudge.feature.download.DownloadScreenState
import io.github.nexgus.jiudge.feature.download.ServiceDownloadCommands
import io.github.nexgus.jiudge.feature.files.FileDialog
import io.github.nexgus.jiudge.feature.files.FileManagerDialogs
import io.github.nexgus.jiudge.feature.files.FileManagerScreen
import io.github.nexgus.jiudge.feature.files.FileManagerState
import io.github.nexgus.jiudge.feature.map.DownloadedMapUpdate
import io.github.nexgus.jiudge.feature.map.InstalledMapQueries
import io.github.nexgus.jiudge.feature.map.MapScreen
import io.github.nexgus.jiudge.feature.map.MapScreenHost
import io.github.nexgus.jiudge.feature.map.MapScreenState
import io.github.nexgus.jiudge.feature.map.MapUpdateDialogs
import io.github.nexgus.jiudge.feature.map.MapUpdateState
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.feature.map.PhoneMapDevice
import io.github.nexgus.jiudge.feature.map.PhotoLookup
import io.github.nexgus.jiudge.feature.map.PlaceSearchState
import io.github.nexgus.jiudge.feature.map.RecordingControl
import io.github.nexgus.jiudge.feature.map.RecordingDialogHost
import io.github.nexgus.jiudge.feature.map.RecordingHost
import io.github.nexgus.jiudge.feature.map.ServiceRecordingCommands
import io.github.nexgus.jiudge.feature.map.outsideMapControls
import io.github.nexgus.jiudge.feature.photo.PhotoDescriptionDialogs
import io.github.nexgus.jiudge.feature.photo.PhotoDescriptionEditor
import io.github.nexgus.jiudge.feature.photo.PhotoViewerScreen
import io.github.nexgus.jiudge.feature.photo.PhotoViewerState
import io.github.nexgus.jiudge.feature.planning.InstalledPlanRouting
import io.github.nexgus.jiudge.feature.planning.PlanDialogHost
import io.github.nexgus.jiudge.feature.planning.PlanEditor
import io.github.nexgus.jiudge.feature.planning.PlanHost
import io.github.nexgus.jiudge.feature.planning.planTotals
import io.github.nexgus.jiudge.feature.preflight.MapVersionAction
import io.github.nexgus.jiudge.feature.preflight.PreflightScreen
import io.github.nexgus.jiudge.feature.preflight.PreflightState
import io.github.nexgus.jiudge.feature.stats.PlaceFailureDialog
import io.github.nexgus.jiudge.feature.stats.StatsScreen
import io.github.nexgus.jiudge.feature.stats.StatsScreenState
import io.github.nexgus.jiudge.feature.stats.StatsSource
import io.github.nexgus.jiudge.feature.stats.StoredStatsSource
import io.github.nexgus.jiudge.feature.transfer.ExportCoordinator
import io.github.nexgus.jiudge.feature.transfer.ExportDialogs
import io.github.nexgus.jiudge.feature.transfer.ExportHost
import io.github.nexgus.jiudge.feature.transfer.ImportCoordinator
import io.github.nexgus.jiudge.feature.transfer.ImportDialogs
import io.github.nexgus.jiudge.feature.transfer.ImportHost
import io.github.nexgus.jiudge.feature.transfer.MapStatus
import io.github.nexgus.jiudge.feature.transfer.PathImage
import io.github.nexgus.jiudge.feature.transfer.UriGpxSource
import io.github.nexgus.jiudge.feature.transfer.gpxUriOf
import io.github.nexgus.jiudge.feature.transfer.shareGpxFile
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingService
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.service.video.VideoService
import io.github.nexgus.jiudge.service.video.VideoState
import io.github.nexgus.jiudge.service.video.VideoStatus
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeSnackbarHost
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.SnackbarAction
import io.github.nexgus.jiudge.ui.SnackbarQueue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/** 等待地圖顯示的時限. 部分圖磚無法繪出時, 仍須建立地點索引. */
private const val MAP_DRAWN_TIMEOUT_MS = 10_000L

/** 唯一的 Activity. 建立並持有各畫面的狀態持有者, 依 [ScreenNavigator] 顯示目前的畫面. */
class MainActivity : ComponentActivity() {
    private val navigator = ScreenNavigator()
    private val snackbars = SnackbarQueue()
    private lateinit var settings: AppSettings
    private lateinit var permissionPlatform: AndroidPermissionPlatform
    private lateinit var permissions: PermissionCoordinator
    private lateinit var launchCoordinator: LaunchCoordinator
    private lateinit var mapUpdate: MapUpdateState
    private var isStarted = false
    private var isResumed = false
    private var isMapConnected = false

    /** 有任何對話框, 或正在要求權限. */
    private val hasDialog = MutableStateFlow(false)

    private val downloadScreen by lazy {
        DownloadScreenState(
            scope = lifecycleScope,
            commands = ServiceDownloadCommands(this),
            settings = settings,
            requestNotifications = { permissions.requestNotifications() },
            onCompleted = navigator::downloadCompleted,
        )
    }
    private val preflightScreen by lazy { PreflightState(permissions, lifecycleScope) }

    // 首次進入地圖畫面時才建立, 地圖資料不齊全時不需要.
    private val mapDevice by lazy { PhoneMapDevice(this) }
    private val mapQueries by lazy { InstalledMapQueries() }
    private val placeSearch by lazy { PlaceSearchState(mapQueries, PlaceIndex.state) }
    private val mapScreenHolder =
        lazy {
            MapScreenState(
                lifecycleScope,
                settings,
                mapDevice,
                mapQueries,
                opened,
                ::createPlanEditor,
                recordingControl,
                MapHost(),
                resources.displayMetrics.xdpi,
                photoLookup,
                thumbnail = photoReader::thumbnail,
            )
        }
    private val mapScreen by mapScreenHolder

    // 路線檔案的各個模組, 共用同一個 PathStore 與 OpenedPaths.
    private val store = PathStore()
    private val photoAlbum by lazy { PhotoAlbum(this) }
    private val photoReader by lazy { PhotoReader(this) }
    private val opened by lazy {
        OpenedPaths(lifecycleScope, store, { permissions.status.value.files })
    }
    private val photoLookup by lazy { PhotoLookup(lifecycleScope, photoAlbum, opened) }
    private val recordingControl: RecordingControl by lazy {
        RecordingControl(lifecycleScope, ServiceRecordingCommands(this), opened, RecordingScreens())
    }
    private val descriptions by lazy {
        PhotoDescriptionEditor(
            lifecycleScope,
            store,
            opened,
            onRenamed = ::onPhotosRenamed,
            describeRecorded = { photo, text -> RecordingService.describePhoto(this, photo, text) },
        )
    }
    private val photoViewer by lazy {
        PhotoViewerState(
            lifecycleScope,
            navigator,
            photoLookup,
            descriptions,
            store,
            opened,
            removeRecorded = { RecordingService.removePhoto(this, it) },
            onRenamed = ::onPhotosRenamed,
        )
    }
    private val files by lazy {
        FileManagerState(
            lifecycleScope,
            navigator,
            settings,
            store,
            opened,
            snackbars::show,
            onRenamed = { old, new -> stats.renamed(old, new) },
            descriptions,
            photoReader,
            videoPhotos = exporter::videoPhotos,
            searchPhotos = exporter::searchPhotos,
            makeVideo = exporter::makeVideo,
        )
    }
    private val stats by lazy { StatsScreenState(lifecycleScope, settings, StatsFiles(), snackbars::show) }
    private val importer by lazy { ImportCoordinator(lifecycleScope, navigator, store, opened, GpxImportHost()) }
    private val exporter by lazy {
        ExportCoordinator(
            lifecycleScope,
            store,
            opened,
            photoAlbum,
            photoReader,
            PathImage(this)::create,
            PathExportHost(),
            settings,
            onRenamed = ::onPhotosRenamed,
        )
    }
    private val gpxPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) importer.receive(UriGpxSource(contentResolver, uri), isPicked = true)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = AppSettings(this)
        permissionPlatform = AndroidPermissionPlatform(this)
        permissions = PermissionCoordinator(permissionPlatform, StoredAskedPermissions(settings), ::showMissing)
        launchCoordinator =
            LaunchCoordinator(
                navigator = navigator,
                settings = settings,
                recording = ServiceRecordingLauncher(this),
                offerRecovered = {
                    combine(hasDialog, navigator.stack) { hasDialog, stack -> !hasDialog && stack.lastOrNull() == Screen.Map }.first { it }
                    recordingControl.offerRecovered()
                },
                tellVideoResult = ::tellVideoResult,
                convertLegacyRecording = { ProcessStartup.convertLegacyRecording(this) },
                deletePhotoCopies = { ProcessStartup.deletePhotoCopies(this) },
                restorePaths = { opened.restore() },
                offerDraft = { mapScreen.plan.offerDraft() },
                importPending = { importer.importPending() },
            )
        mapUpdate =
            MapUpdateState(
                scope = lifecycleScope,
                source = DownloadedMapUpdate(this),
                requestNotifications = { permissions.requestNotifications() },
                showMessage = snackbars::show,
                awaitStartup = ProcessStartup::await,
            )

        applyScreenOrientation()
        // Android 10 以下須如此設定, 畫面才得知鍵盤的高度.
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        setContent {
            JiudgeTheme {
                Content()
            }
        }
        lifecycleScope.launch { launchCoordinator.start() }
        lifecycleScope.launch {
            navigator.stack
                .map { Screen.Map in it }
                .distinctUntilChanged()
                .filter { it }
                .collect {
                    connectMap()
                    awaitMapDrawn()
                    PlaceIndex.ensureUpToDate()
                }
        }
        lifecycleScope.launch { launchCoordinator.followMap() }
        lifecycleScope.launch { launchCoordinator.followRecovered() }
        lifecycleScope.launch { launchCoordinator.holdRecording() }
        lifecycleScope.launch {
            VideoStatus.state.collect { if (it is VideoState.Done || it is VideoState.Failed) launchCoordinator.onVideoFinished() }
        }
        lifecycleScope.launch { RecordingStatus.state.collect { updateKeepScreenOn() } }
        lifecycleScope.launch { navigator.stack.collect { updateMapVisibility() } }
        // 重建時 intent 與先前相同, 其中的檔案已處理過.
        if (savedInstanceState == null) receive(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        // 由最近使用的 App 再次開啟時, intent 為先前已處理的那一個.
        val isFromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (intent.action == ACTION_RESUME_RECORDING && !isFromHistory) resumeRecording()
        if (intent.action == VideoService.ACTION_SHOW_EXPORTS && !isFromHistory) exporter.showExports()
        gpxUriOf(intent)?.let { importer.receive(UriGpxSource(contentResolver, it)) }
    }

    private fun resumeRecording() {
        lifecycleScope.launch {
            RecordingStatus.recoveryChecked.first { it }
            navigator.closeToMap()
            recordingControl.resume()
        }
    }

    /**
     * 等待地圖顯示. 建立地點索引佔用處理器, 與地圖同時進行時地圖較晚出現 (PIS §7.1).
     * 地圖被其他畫面蓋住或無法繪出時不繼續等待, 其他畫面亦使用地點索引.
     */
    private suspend fun awaitMapDrawn() {
        withTimeoutOrNull(MAP_DRAWN_TIMEOUT_MS) {
            combine(mapScreen.isDrawn, navigator.stack) { isDrawn, stack -> isDrawn || stack.last() != Screen.Map }.first { it }
        }
    }

    /** 建立地圖畫面與由它開啟的各畫面的狀態持有者, 並使它們互相得知改變. 地圖資料再次下載後不重複進行. */
    private fun connectMap() {
        if (isMapConnected) return
        isMapConnected = true
        val plan = mapScreen.plan
        recordingControl.setStarted(isStarted)
        if (isStarted) photoLookup.start()
        // Android 10 以下以對話框授予檔案存取權, 主 Activity 不重新進入 onStart.
        lifecycleScope.launch {
            permissions.status
                .map { it.files }
                .distinctUntilChanged()
                .filter { it }
                .collect { photoLookup.refresh() }
        }
        lifecycleScope.launch {
            merge<Any?>(
                mapScreen.ui,
                mapScreen.mode,
                mapScreen.isUnreadableShown,
                plan.state,
                plan.isStarting,
                plan.dialog,
                permissions.dialog,
                mapUpdate.isOpen,
                mapUpdate.failure,
                files.dialog,
                exporter.failure,
                exporter.dialog,
                exporter.videoFailure,
                stats.placeFailure,
                recordingControl.dialog,
                recordingControl.failure,
                recordingControl.isRequesting,
                photoViewer.ui,
                descriptions.dialog,
            ).collect {
                val status = mapStatus()
                hasDialog.value = status.hasDialog
                importer.setMapStatus(status)
            }
        }
        lifecycleScope.launch {
            navigator.stack
                .map { (it.lastOrNull() as? Screen.Stats)?.target }
                .distinctUntilChanged()
                .collect(stats::show)
        }
    }

    private fun mapStatus(): MapStatus {
        val plan = mapScreen.plan
        val hasDialog =
            mapScreen.ui.value.hasDialog ||
                mapScreen.isUnreadableShown.value ||
                plan.dialog.value != null ||
                permissions.dialog.value != null ||
                mapUpdate.isOpen.value ||
                mapUpdate.failure.value != null ||
                files.dialog.value != null ||
                exporter.failure.value != null ||
                exporter.dialog.value != null ||
                exporter.videoFailure.value != null ||
                stats.placeFailure.value != null ||
                recordingControl.dialog.value != null ||
                recordingControl.failure.value != null ||
                recordingControl.isRequesting.value ||
                photoViewer.ui.value.let { it.confirming != null || it.failure != null } ||
                descriptions.dialog.value != null
        return MapStatus(mapScreen.mode.value, hasDialog, plan.isStarting.value || plan.state.value?.isComputing == true)
    }

    private fun createPlanEditor(host: PlanHost): PlanEditor {
        val dem = DemElevation()
        return PlanEditor(lifecycleScope, store, opened, InstalledPlanRouting(), host, measure = { planTotals(it, dem) })
    }

    override fun onStart() {
        super.onStart()
        isStarted = true
        updateMapVisibility()
        if (isMapConnected) {
            recordingControl.setStarted(true)
            photoLookup.start()
        }
        launchCoordinator.onStart()
    }

    override fun onResume() {
        super.onResume()
        isResumed = true
        updateKeepScreenOn()
        permissions.refresh()
        GpsSource.refreshPermissionState(this)
        permissionPlatform.onResume()
        val status = permissions.status.value
        lifecycleScope.launch { launchCoordinator.onResume(status) }
        lifecycleScope.launch { opened.dropMissing() }
    }

    override fun onPause() {
        super.onPause()
        isResumed = false
        updateKeepScreenOn()
    }

    override fun onStop() {
        super.onStop()
        isStarted = false
        if (isMapConnected) {
            recordingControl.setStarted(false)
            photoLookup.stop()
        }
        updateMapVisibility()
        if (mapScreenHolder.isInitialized()) mapScreen.savePosition()
    }

    /** 錄製中且主 Activity 在前景時, 依設定使螢幕保持開啟 (PIS §6.6). */
    private fun updateKeepScreenOn() {
        if (isResumed && settings.keepScreenOn && RecordingStatus.state.value == RecState.RECORDING) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    /**
     * 照片的寫入使路線檔案的指稱改變 (PIS §4.2.7). 畫面堆疊先於已開啟的路線更新, 使照片檢視畫面不被誤判為路線已移出地圖.
     */
    private suspend fun onPhotosRenamed(
        old: String,
        new: String,
    ) {
        navigator.renamed(old, new)
        files.renamed(old, new)
        stats.renamed(old, new)
        opened.renamed(old, new)
    }

    /**
     * 延到主執行緒的下一則訊息: 通知的 intent 可能在 `onStart` 之後才送達, 它清空結果後就不再告知.
     */
    private fun tellVideoResult() {
        lifecycleScope.launch(Dispatchers.Main) { if (isStarted) exporter.tellVideoResult() }
    }

    /** 只在看得到地圖畫面時取得定位. 地圖在其他畫面之下時不算 (PES §4.2). */
    private fun updateMapVisibility() {
        val isVisible = isStarted && navigator.current == Screen.Map
        if (isVisible || mapScreenHolder.isInitialized()) mapScreen.setVisible(isVisible)
    }

    @Composable
    private fun Content() {
        val stack by navigator.stack.collectAsState()
        val current = stack.lastOrNull()
        // Android 11 以下的系統預設行為是結束 Activity, 因此一律在此處理.
        BackHandler { if (!goBack()) moveTaskToBack(true) }
        SystemBars(current)
        // 全螢幕的 "製作影片" 對話框蓋住整個畫面, 其下的內容不供螢幕朗讀程式讀取.
        val fileDialog = if (Screen.Map in stack) files.dialog.collectAsState().value else null
        val isCovered = fileDialog is FileDialog.Video && fileDialog.photos.isNotEmpty()
        Surface(
            Modifier.fillMaxSize().then(if (isCovered) Modifier.clearAndSetSemantics {} else Modifier),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Box(Modifier.fillMaxSize()) {
                // 開啟其他畫面時地圖留在下層, 回來時位置, 角度與卡片不變, 也不必重新載入地圖.
                if (Screen.Map in stack) {
                    Box(if (current == Screen.Map) Modifier else Modifier.clearAndSetSemantics {}) { Map() }
                }
                when (current) {
                    Screen.Download -> DownloadScreen(downloadScreen)
                    Screen.Preflight -> Preflight()
                    Screen.Files ->
                        FileManagerScreen(
                            files,
                            importer,
                            exporter,
                            onImport = { gpxPicker.launch(arrayOf("*/*")) },
                            onContinue = { recordingControl.askContinue(it.file, it.name) },
                            onClose = { navigator.close() },
                        )
                    is Screen.Stats -> StatsScreen(stats, exporter, onClose = { navigator.close() })
                    is Screen.Photos -> PhotoViewerScreen(photoViewer, photoReader, onClose = { navigator.close() })
                    Screen.Map, null -> Unit
                }
                JiudgeSnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter).then(snackbarPadding(current == Screen.Map)))
            }
        }
        // 首次下載完成前沒有這些操作, 因此不建立它們的狀態持有者.
        if (Screen.Map in stack) {
            PlanDialogHost(mapScreen.plan)
            RecordingDialogHost(recordingControl)
            FileManagerDialogs(files)
            ExportDialogs(exporter)
            PhotoDescriptionDialogs(descriptions)
            PlaceFailureDialog(stats)
        }
        ImportDialogs(importer)
        MapUpdateDialogs(mapUpdate)
        PermissionDialogHost(permissions)
    }

    /** 沒有可以返回之處時為 false. */
    private fun goBack(): Boolean = if (navigator.current == Screen.Map) mapScreen.back() else navigator.close()

    @Composable
    private fun Map() {
        MapScreen(
            state = mapScreen,
            search = placeSearch,
            update = mapUpdate,
            device = mapDevice,
            permissions = permissions.status,
            placeIndex = PlaceIndex.state,
            settings = settings,
            exporting = exporter.busy,
            onScreenOrientation = ::applyScreenOrientation,
            onKeepScreenOn = ::updateKeepScreenOn,
            onOpenPreflight = { navigator.open(Screen.Preflight) },
            onCancelVideo = { VideoService.cancel(this) },
        )
    }

    @Composable
    private fun Preflight() {
        val version by mapUpdate.version.collectAsState()
        val update by mapUpdate.update.collectAsState()
        val isReady by mapUpdate.isReady.collectAsState()
        PreflightScreen(
            state = preflightScreen,
            mapVersion = version,
            update = update,
            isUpdateReady = isReady,
            onMapVersion = { action ->
                when (action) {
                    MapVersionAction.CHECK -> mapUpdate.open()
                    MapVersionAction.CANCEL -> mapUpdate.cancel()
                    MapVersionAction.APPLY -> mapUpdate.apply()
                }
            },
            onClose = { navigator.close() },
        )
    }

    @Composable
    private fun snackbarPadding(isOverMap: Boolean): Modifier {
        if (!isOverMap) return Modifier.navigationBarsPadding()
        val ui by mapScreen.ui.collectAsState()
        val mode by mapScreen.mode.collectAsState()
        val placement by mapScreen.placement.collectAsState()
        return placement?.takeUnless { ui.isSearchOpen }?.let { Modifier.outsideMapControls(it, ui, mode) }
            ?: Modifier.navigationBarsPadding()
    }

    /**
     * 深淺色在執行中改變時 Activity 不重建, 因此狀態列與導覽列的圖示顏色在此隨之更新.
     *
     * 地圖不隨深色模式改變, 其上的圖示一律為深色 (PES §11.2). 照片檢視畫面一律為黑底.
     */
    @Composable
    private fun SystemBars(screen: Screen?) {
        val isDark = Jiudge.isDarkTheme || screen is Screen.Photos
        val ui = if (screen == Screen.Map) mapScreen.ui.collectAsState().value else null
        val isMapShown = ui != null && !ui.isSearchOpen
        // 導覽列在側邊, 或按鍵列隱藏時, 其下為地圖.
        val isNavigationOverMap = isMapShown && (ui.isHidden || WindowInsets.navigationBars.getBottom(LocalDensity.current) == 0)
        val statusBar = systemBarStyle(isDark && !isMapShown)
        val navigationBar = systemBarStyle(isDark && !isNavigationOverMap)
        LaunchedEffect(isDark, isMapShown, isNavigationOverMap) {
            enableEdgeToEdge(statusBarStyle = statusBar, navigationBarStyle = navigationBar)
        }
    }

    private fun systemBarStyle(isDark: Boolean): SystemBarStyle =
        if (isDark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)

    private fun applyScreenOrientation() {
        requestedOrientation =
            when (settings.screenOrientation) {
                ScreenOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                ScreenOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                ScreenOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
    }

    private fun showMissing(permission: MissingPermission) {
        snackbars.show(
            when (permission) {
                MissingPermission.FILES -> Messages.Permission.NO_FILE_ACCESS
                MissingPermission.PRECISE_LOCATION -> Messages.Permission.NO_PRECISE_LOCATION
                MissingPermission.BACKGROUND_LOCATION -> Messages.Permission.NO_BACKGROUND_LOCATION
            },
        )
    }

    private inner class MapHost : MapScreenHost {
        override val locationAccess: LocationAccess get() = permissions.status.value.location

        override suspend fun requestLocation() {
            permissions.requestPreciseLocation()
            GpsSource.refreshPermissionState(this@MainActivity)
        }

        override suspend fun requireFiles(): Boolean = permissions.requireFiles()

        override fun openFiles() = navigator.open(Screen.Files)

        override fun openStats(target: StatsTarget) = navigator.open(Screen.Stats(target))

        override fun saveImage(file: String) = exporter.saveImage(StatsTarget.Saved(file))

        override fun askVideo(file: String) = files.askVideo(file)

        override fun openPhotos(
            file: String?,
            photos: List<PhotoKey>,
        ) = navigator.open(Screen.Photos(file, photos, photos.first()))

        override fun openLocationSettings() {
            openSettings(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        }

        override fun openNotificationSettings() {
            openSettings(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
            )
        }

        override fun copy(text: String) {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
        }

        override fun showMessage(text: String) = snackbars.show(text)
    }

    private inner class RecordingScreens : RecordingHost {
        override suspend fun requestForRecording(): Boolean = permissions.requestForRecording().also { refreshLocation() }

        override suspend fun requestForResuming(): Boolean = permissions.requestForResuming().also { refreshLocation() }

        override suspend fun requireFiles(): Boolean = permissions.requireFiles()

        override fun closeToMap() = navigator.closeToMap()

        override fun filesChanged() = files.filesChanged()

        override fun showMessage(text: String) = snackbars.show(text)

        private fun refreshLocation() = GpsSource.refreshPermissionState(this@MainActivity)
    }

    private inner class GpxImportHost : ImportHost {
        override fun hasFileAccess(): Boolean = permissions.status.value.files

        override suspend fun requireFileAccess(): Boolean = permissions.requireFiles()

        override fun leaveMapMode() {
            mapScreen.leaveMode()
            importer.setMapStatus(mapStatus())
        }

        override fun showMessage(text: String) = snackbars.show(text)
    }

    private inner class PathExportHost : ExportHost {
        override suspend fun requireFileAccess(): Boolean = permissions.requireFiles()

        override fun shareGpx(file: File) = shareGpxFile(this@MainActivity, file)

        override fun openFolder(dir: File): Boolean = openFolder(this@MainActivity, dir)

        override fun startVideo(
            file: String,
            target: String,
            lengthSec: Int,
            photos: List<PhotoKey>,
        ) = VideoService.start(this@MainActivity, file, target, lengthSec, photos)

        override fun showMessage(
            text: String,
            action: SnackbarAction?,
        ) = snackbars.show(text, action)
    }

    /** 移除地點可能於統計畫面關閉後才寫入完成, 因此另行通知檔案管理畫面. */
    private inner class StatsFiles(
        private val source: StoredStatsSource = StoredStatsSource(store, opened) { checkNotNull(mapScreen.plan.current()) },
    ) : StatsSource by source {
        override suspend fun onReplaced(
            file: String,
            saved: String,
        ) {
            source.onReplaced(file, saved)
            files.filesChanged()
        }
    }

    private class StoredAskedPermissions(
        private val settings: AppSettings,
    ) : AskedPermissions {
        override fun contains(permission: String): Boolean = permission in settings.permAsked

        override fun add(permission: String) {
            settings.permAsked += permission
        }
    }
}
