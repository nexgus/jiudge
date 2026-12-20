package io.github.nexgus.jiudge.mockup

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.nexgus.jiudge.mockup.scene.SceneRegistry
import io.github.nexgus.jiudge.mockup.state.MockController
import io.github.nexgus.jiudge.mockup.state.ThemeMode

/**
 * 空殼 App 的唯一 Activity. 啟動參數:
 * - `--es scene <情境代號>`: 套用情境 (scene/SceneRegistry.kt).
 * - `--es theme light|dark`: 覆蓋深淺色; 未指定時跟隨系統.
 * - `--ez panel false`: 完全隱藏狀態面板的把手, 供截圖.
 *
 * 首次建立時套用啟動參數; 旋轉後重建時不再套用, 以免狀態被重設. Activity 已在執行時以 [onNewIntent] 套用.
 */
class MainActivity : ComponentActivity() {
    private val pendingIntent = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val launchIntent = if (savedInstanceState == null) intent else null
        setContent {
            val mock =
                rememberSaveable(saver = MockController.saver) {
                    MockController.initial().also { c -> launchIntent?.let { applyIntent(c, it) } }
                }
            val pending by pendingIntent
            LaunchedEffect(pending) {
                pending?.let {
                    applyIntent(mock, it)
                    pendingIntent.value = null
                }
            }
            MockupApp(mock)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIntent.value = intent
    }

    private fun applyIntent(
        mock: MockController,
        intent: Intent,
    ) {
        val theme =
            when (intent.getStringExtra(EXTRA_THEME)?.lowercase()) {
                "light" -> ThemeMode.LIGHT
                "dark" -> ThemeMode.DARK
                else -> null
            }
        if (intent.hasExtra(EXTRA_PANEL)) mock.panelEnabled = intent.getBooleanExtra(EXTRA_PANEL, true)
        // 供截圖腳本取得全部情境代號: --ez list_scenes true 時逐行寫入系統記錄 (標籤 SceneList).
        if (intent.getBooleanExtra("list_scenes", false)) {
            SceneRegistry.all.forEach { Log.i("SceneList", it.id) }
        }
        val sceneId = intent.getStringExtra(EXTRA_SCENE)
        if (sceneId != null) {
            val scene = SceneRegistry.find(sceneId)
            if (scene == null) {
                Log.w(TAG, "找不到情境: $sceneId")
            } else {
                mock.applyScene(scene, theme = theme, fromIntent = true)
                mock.panelOpen = false
                return
            }
        }
        if (theme != null) mock.update { it.copy(themeMode = theme) }
    }

    companion object {
        private const val TAG = "JiudgeMockup"
        const val EXTRA_SCENE = "scene"
        const val EXTRA_THEME = "theme"
        const val EXTRA_PANEL = "panel"
    }
}
