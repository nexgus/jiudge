package io.github.nexgus.jiudge

import android.content.ActivityNotFoundException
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
import io.github.nexgus.jiudge.app.AndroidPermissionPlatform
import io.github.nexgus.jiudge.app.AskedPermissions
import io.github.nexgus.jiudge.app.LaunchCoordinator
import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.app.MissingPermission
import io.github.nexgus.jiudge.app.PermissionCoordinator
import io.github.nexgus.jiudge.app.PermissionDialogHost
import io.github.nexgus.jiudge.app.Screen
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.location.GpsSource
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.places.PlaceIndex
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import io.github.nexgus.jiudge.core.storage.ScreenOrientation
import io.github.nexgus.jiudge.feature.download.DownloadScreen
import io.github.nexgus.jiudge.feature.download.DownloadScreenState
import io.github.nexgus.jiudge.feature.download.ServiceDownloadCommands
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
import io.github.nexgus.jiudge.feature.map.PlaceSearchState
import io.github.nexgus.jiudge.feature.map.outsideMapControls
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
import io.github.nexgus.jiudge.feature.transfer.UriGpxSource
import io.github.nexgus.jiudge.feature.transfer.gpxUriOf
import io.github.nexgus.jiudge.feature.transfer.shareGpxFile
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeSnackbarHost
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.SnackbarQueue
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import java.io.File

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
    private var isMapConnected = false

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
                MapHost(),
                resources.displayMetrics.xdpi,
            )
        }
    private val mapScreen by mapScreenHolder

    // 路線檔案的各個模組, 共用同一個 PathStore 與 OpenedPaths.
    private val store = PathStore()
    private val opened by lazy { OpenedPaths(lifecycleScope, settings, store, { permissions.status.value.files }) }
    private val files by lazy { FileManagerState(lifecycleScope, navigator, settings, store, opened, snackbars::show) }
    private val stats by lazy { StatsScreenState(lifecycleScope, settings, StatsFiles(), snackbars::show) }
    private val importer by lazy { ImportCoordinator(lifecycleScope, navigator, store, opened, GpxImportHost()) }
    private val exporter by lazy { ExportCoordinator(lifecycleScope, store, GpxExportHost()) }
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
                convertLegacyRecording = { ProcessStartup.convertLegacyRecording(this) },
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
                    PlaceIndex.ensureUpToDate()
                }
        }
        lifecycleScope.launch { launchCoordinator.followMap() }
        lifecycleScope.launch { navigator.stack.collect { updateMapVisibility() } }
        // 重建時 intent 與先前相同, 其中的檔案已處理過.
        if (savedInstanceState == null) receiveGpx(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveGpx(intent)
    }

    private fun receiveGpx(intent: Intent) {
        gpxUriOf(intent)?.let { importer.receive(UriGpxSource(contentResolver, it)) }
    }

    /** 建立地圖畫面與由它開啟的各畫面的狀態持有者, 並使它們互相得知改變. 地圖資料再次下載後不重複進行. */
    private fun connectMap() {
        if (isMapConnected) return
        isMapConnected = true
        val plan = mapScreen.plan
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
                stats.placeFailure,
            ).collect { importer.setMapStatus(mapStatus()) }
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
                stats.placeFailure.value != null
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
    }

    override fun onResume() {
        super.onResume()
        permissions.refresh()
        GpsSource.refreshPermissionState(this)
        permissionPlatform.onResume()
        val filesGranted = permissions.status.value.files
        lifecycleScope.launch { launchCoordinator.onResume(filesGranted) }
    }

    override fun onStop() {
        super.onStop()
        isStarted = false
        updateMapVisibility()
        if (mapScreenHolder.isInitialized()) mapScreen.savePosition()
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
        SystemBars(isOverMap = current == Screen.Map)
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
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
                            onClose = { navigator.close() },
                        )
                    is Screen.Stats -> StatsScreen(stats, onClose = { navigator.close() })
                    else -> Unit
                }
                JiudgeSnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter).then(snackbarPadding(current == Screen.Map)))
            }
        }
        // 首次下載完成前沒有這些操作, 因此不建立它們的狀態持有者.
        if (Screen.Map in stack) {
            PlanDialogHost(mapScreen.plan)
            FileManagerDialogs(files)
            ExportDialogs(exporter)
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
            onScreenOrientation = ::applyScreenOrientation,
            onOpenPreflight = { navigator.open(Screen.Preflight) },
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
     * 地圖不隨深色模式改變, 其上的圖示一律為深色 (PES §11.2).
     */
    @Composable
    private fun SystemBars(isOverMap: Boolean) {
        val isDark = Jiudge.isDarkTheme
        val ui = if (isOverMap) mapScreen.ui.collectAsState().value else null
        val isMapShown = ui != null && !ui.isSearchOpen
        // 導覽列在側邊, 或按鍵列隱藏時, 其下為地圖.
        val isNavigationOverMap = isMapShown && (ui?.isHidden == true || WindowInsets.navigationBars.getBottom(LocalDensity.current) == 0)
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

        override fun openLocationSettings() {
            try {
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                // 手機沒有該設定頁時不進行任何操作.
            }
        }

        override fun copy(text: String) {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
        }

        override fun showMessage(text: String) = snackbars.show(text)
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

    private inner class GpxExportHost : ExportHost {
        override suspend fun requireFileAccess(): Boolean = permissions.requireFiles()

        override fun shareGpx(file: File) = shareGpxFile(this@MainActivity, file)

        override fun showMessage(text: String) = snackbars.show(text)
    }

    /** 增減地點可能於統計畫面關閉後才寫入完成, 因此另行通知檔案管理畫面. */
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
