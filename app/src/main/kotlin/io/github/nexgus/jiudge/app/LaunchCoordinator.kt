package io.github.nexgus.jiudge.app

import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MapDataHealth
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 主 Activity 建立時決定第一個畫面 (PIS §7.1).
 *
 * [convertLegacyRecording] 為 [ProcessStartup.convertLegacyRecording].
 */
class LaunchCoordinator(
    private val navigator: ScreenNavigator,
    private val convertLegacyRecording: suspend () -> Boolean,
    private val awaitStartup: suspend () -> Unit = { ProcessStartup.await() },
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** 套用待套用的地圖資料, 再依四項地圖資料是否齊全顯示下載畫面或地圖畫面. */
    suspend fun start() {
        awaitStartup()
        val missing =
            withContext(io) {
                try {
                    MapDataManifest.applyPending()
                } catch (_: JiudgeException) {
                    // 清單維持舊版, 待套用的清單保留到下次啟動.
                }
                MapDataManifest.missingItems(MapDataHealth)
            }
        navigator.reset(if (missing.isEmpty()) Screen.Map else Screen.Download)
    }

    /**
     * 主 Activity 進入 `onResume` 時呼叫. 行程啟動時沒有檔案存取權而略過的轉換, 於取得權限後在此補做 (PIS §3.4).
     */
    suspend fun onResume(filesGranted: Boolean) {
        if (filesGranted) convertLegacyRecording()
    }
}
