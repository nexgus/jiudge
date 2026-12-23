package io.github.nexgus.jiudge

import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import io.github.nexgus.jiudge.app.AndroidPermissionPlatform
import io.github.nexgus.jiudge.app.AskedPermissions
import io.github.nexgus.jiudge.app.LaunchCoordinator
import io.github.nexgus.jiudge.app.MissingPermission
import io.github.nexgus.jiudge.app.PermissionCoordinator
import io.github.nexgus.jiudge.app.PermissionDialogHost
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import io.github.nexgus.jiudge.core.storage.ScreenOrientation
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeSnackbarHost
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.SnackbarQueue
import kotlinx.coroutines.launch

/** 唯一的 Activity. 建立並持有各畫面的狀態持有者, 依 [ScreenNavigator] 顯示目前的畫面. */
class MainActivity : ComponentActivity() {
    private val navigator = ScreenNavigator()
    private val snackbars = SnackbarQueue()
    private lateinit var settings: AppSettings
    private lateinit var permissionPlatform: AndroidPermissionPlatform
    private lateinit var permissions: PermissionCoordinator
    private lateinit var launchCoordinator: LaunchCoordinator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = AppSettings(this)
        permissionPlatform = AndroidPermissionPlatform(this)
        permissions = PermissionCoordinator(permissionPlatform, StoredAskedPermissions(settings), ::showMissing)
        launchCoordinator = LaunchCoordinator(navigator, { ProcessStartup.convertLegacyRecording(this) })

        applyScreenOrientation()
        setContent {
            JiudgeTheme {
                SystemBars()
                Content()
            }
        }
        lifecycleScope.launch { launchCoordinator.start() }
    }

    override fun onResume() {
        super.onResume()
        permissions.refresh()
        permissionPlatform.onResume()
        val filesGranted = permissions.status.value.files
        lifecycleScope.launch { launchCoordinator.onResume(filesGranted) }
    }

    @Composable
    private fun Content() {
        // Android 11 以下的系統預設行為是結束 Activity, 因此一律在此處理.
        BackHandler { if (!navigator.close()) moveTaskToBack(true) }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Box(Modifier.fillMaxSize()) {
                JiudgeSnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            }
        }
        PermissionDialogHost(permissions)
    }

    /** 深淺色在執行中改變時 Activity 不重建, 因此狀態列與導覽列的圖示顏色在此隨之更新. */
    @Composable
    private fun SystemBars() {
        val dark = Jiudge.isDarkTheme
        LaunchedEffect(dark) {
            val style =
                if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
            enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        }
    }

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

    private class StoredAskedPermissions(
        private val settings: AppSettings,
    ) : AskedPermissions {
        override fun contains(permission: String): Boolean = permission in settings.permAsked

        override fun add(permission: String) {
            settings.permAsked += permission
        }
    }
}
