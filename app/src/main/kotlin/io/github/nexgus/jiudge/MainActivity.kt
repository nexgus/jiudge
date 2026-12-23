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
import io.github.nexgus.jiudge.core.location.GpsSource
import io.github.nexgus.jiudge.core.places.PlaceIndex
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import io.github.nexgus.jiudge.core.storage.ScreenOrientation
import io.github.nexgus.jiudge.feature.download.DownloadScreen
import io.github.nexgus.jiudge.feature.download.DownloadScreenState
import io.github.nexgus.jiudge.feature.download.ServiceDownloadCommands
import io.github.nexgus.jiudge.feature.map.DownloadedMapUpdate
import io.github.nexgus.jiudge.feature.map.InstalledMapQueries
import io.github.nexgus.jiudge.feature.map.MapScreen
import io.github.nexgus.jiudge.feature.map.MapScreenHost
import io.github.nexgus.jiudge.feature.map.MapScreenState
import io.github.nexgus.jiudge.feature.map.MapUpdateDialogs
import io.github.nexgus.jiudge.feature.map.MapUpdateState
import io.github.nexgus.jiudge.feature.map.PhoneMapDevice
import io.github.nexgus.jiudge.feature.map.PlaceSearchState
import io.github.nexgus.jiudge.feature.map.outsideMapControls
import io.github.nexgus.jiudge.feature.preflight.PreflightScreen
import io.github.nexgus.jiudge.feature.preflight.PreflightState
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeSnackbarHost
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.SnackbarQueue
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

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
            MapScreenState(lifecycleScope, settings, mapDevice, mapQueries, MapHost(), resources.displayMetrics.xdpi)
        }
    private val mapScreen by mapScreenHolder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = AppSettings(this)
        permissionPlatform = AndroidPermissionPlatform(this)
        permissions = PermissionCoordinator(permissionPlatform, StoredAskedPermissions(settings), ::showMissing)
        launchCoordinator = LaunchCoordinator(navigator, settings, { ProcessStartup.convertLegacyRecording(this) })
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
                .collect { PlaceIndex.ensureUpToDate() }
        }
        lifecycleScope.launch { navigator.stack.collect { updateMapVisibility() } }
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
                    else -> Unit
                }
                JiudgeSnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter).then(snackbarPadding(current == Screen.Map)))
            }
        }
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
        PreflightScreen(preflightScreen, version, onCheckUpdate = mapUpdate::open, onClose = { navigator.close() })
    }

    @Composable
    private fun snackbarPadding(isOverMap: Boolean): Modifier {
        if (!isOverMap) return Modifier.navigationBarsPadding()
        val ui by mapScreen.ui.collectAsState()
        val placement by mapScreen.placement.collectAsState()
        return placement?.takeUnless { ui.isSearchOpen }?.let { Modifier.outsideMapControls(it, ui) }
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

    private class StoredAskedPermissions(
        private val settings: AppSettings,
    ) : AskedPermissions {
        override fun contains(permission: String): Boolean = permission in settings.permAsked

        override fun add(permission: String) {
            settings.permAsked += permission
        }
    }
}
