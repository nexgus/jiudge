package io.github.nexgus.jiudge.mockup

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.flows.GlobalDialogHost
import io.github.nexgus.jiudge.mockup.nav.NavEntry
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.panel.ControlPanelOverlay
import io.github.nexgus.jiudge.mockup.screens.download.DownloadScreen
import io.github.nexgus.jiudge.mockup.screens.files.FilesScreen
import io.github.nexgus.jiudge.mockup.screens.map.MapScreen
import io.github.nexgus.jiudge.mockup.screens.photo.PhotoScreen
import io.github.nexgus.jiudge.mockup.screens.preflight.PreflightScreen
import io.github.nexgus.jiudge.mockup.screens.stats.StatsScreen
import io.github.nexgus.jiudge.mockup.state.LocalMock
import io.github.nexgus.jiudge.mockup.state.MockController
import io.github.nexgus.jiudge.mockup.state.OrientationSetting
import io.github.nexgus.jiudge.mockup.state.ThemeMode
import io.github.nexgus.jiudge.mockup.theme.JiudgeTheme

/**
 * 空殼 App 的根畫面: 佈景, 畫面堆疊, 返回鍵, 限時訊息, 全域對話框與狀態面板.
 * 各畫面的局部狀態以畫面堆疊每層的 id 保存, 返回上一層時恢復, 該層關閉時丟棄.
 */
@Composable
fun MockupApp(mock: MockController) {
    val s = mock.state
    val dark =
        when (s.themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    // 不顯示狀態面板即為截圖模式, 螢幕保持開啟, 使逐一截圖的途中不會鎖定.
    SystemSettingsEffects(dark, s.orientation, (s.keepScreenOn && s.recording.isRecording) || !mock.panelEnabled)
    JiudgeTheme(dark = dark) {
        CompositionLocalProvider(LocalMock provides mock) {
            val scope = rememberCoroutineScope()
            SideEffect { mock.scope = scope }
            // 返回鍵: 關閉目前的畫面; 已在最底層時交由系統離開 App. 各畫面內的 BackHandler 優先.
            BackHandler(enabled = mock.stack.size > 1) { mock.back() }

            val holder = rememberSaveableStateHolder()
            val known = remember { mutableSetOf<Int>() }
            LaunchedEffect(mock.stack) {
                val ids = mock.stack.map { it.id }.toSet()
                (known - ids).forEach { holder.removeState(it) }
                known.clear()
                known.addAll(ids)
            }

            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize()) {
                    val entry = mock.top
                    holder.SaveableStateProvider(entry.id) { ScreenContent(entry) }
                    SnackbarHost(
                        hostState = mock.snackbarHostState,
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = mock.snackbarBottomOffset),
                    )
                    GlobalDialogHost(mock)
                    ControlPanelOverlay(mock)
                }
            }
        }
    }
}

@Composable
private fun ScreenContent(entry: NavEntry) {
    when (val sc = entry.screen) {
        Screen.Download -> DownloadScreen(entry.args)
        Screen.Map -> MapScreen(entry.args)
        Screen.Files -> FilesScreen(entry.args)
        is Screen.Stats -> StatsScreen(sc, entry.args)
        is Screen.Photo -> PhotoScreen(sc, entry.args)
        Screen.Preflight -> PreflightScreen(entry.args)
    }
}

/**
 * 設定限時訊息距畫面底部的額外距離 (例如地圖畫面的按鍵列高度), 離開組合時恢復為 0.
 * 畫面在需要時呼叫, 例如 `SnackbarOffset(88.dp)`.
 */
@Composable
fun SnackbarOffset(bottom: Dp) {
    val mock = LocalMock.current
    DisposableEffect(bottom) {
        mock.snackbarBottomOffset = bottom
        onDispose { mock.snackbarBottomOffset = 0.dp }
    }
}

/** 系統列的深淺色, 設定的 "畫面方向" 與錄製時螢幕保持開啟 (PES §11.2). */
@Composable
private fun SystemSettingsEffects(
    dark: Boolean,
    orientation: OrientationSetting,
    keepOn: Boolean,
) {
    val activity = LocalContext.current as? Activity ?: return
    LaunchedEffect(dark) {
        val style =
            if (dark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            }
        (activity as? ComponentActivity)?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
    LaunchedEffect(orientation) {
        activity.requestedOrientation =
            when (orientation) {
                OrientationSetting.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                OrientationSetting.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
                OrientationSetting.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE
            }
    }
    DisposableEffect(keepOn) {
        if (keepOn) activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}
