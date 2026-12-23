package io.github.nexgus.jiudge.app

import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MapDataHealth
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * 主 Activity 建立時決定第一個畫面 (PIS §7.1), 並依序進行進入地圖畫面時的事項 (PIS §6.5).
 *
 * @param convertLegacyRecording 為 [ProcessStartup.convertLegacyRecording].
 * @param restorePaths 恢復上次已開啟的路線.
 * @param offerDraft 詢問未儲存的規劃, 使用者選擇後返回. 沒有草稿時立即返回.
 * @param importPending 匯入保留的 GPX 檔, 使用者處理完畢後返回. 沒有時立即返回.
 */
class LaunchCoordinator(
    private val navigator: ScreenNavigator,
    private val settings: AppSettings,
    private val convertLegacyRecording: suspend () -> Boolean,
    private val restorePaths: suspend () -> Unit,
    private val offerDraft: suspend () -> Unit,
    private val importPending: suspend () -> Unit,
    private val awaitStartup: suspend () -> Unit = { ProcessStartup.await() },
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * 套用待套用的地圖資料, 再依四項地圖資料是否齊全顯示下載畫面或地圖畫面.
     *
     * 首次下載於下載畫面已關閉後才完成時, 在此開啟狀態檢查畫面.
     */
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
        if (missing.isNotEmpty()) {
            navigator.reset(Screen.Download)
            return
        }
        val showPreflight = !settings.preflightAutoShown
        if (showPreflight) settings.preflightAutoShown = true
        navigator.downloadCompleted(showPreflight)
    }

    /**
     * 第一次進入地圖畫面時, 依序詢問未儲存的規劃與匯入保留的檔案. 每次建立主 Activity 後呼叫一次, 不會返回.
     *
     * 路網資料無法讀取時草稿仍保留, 因此地圖資料改變後再詢問一次.
     */
    suspend fun followMap() {
        awaitMap()
        var asked = MapDataManifest.generation.value
        offerDraft()
        importPending()
        MapDataManifest.generation.collect {
            if (it == asked) return@collect
            awaitMap()
            asked = MapDataManifest.generation.value
            offerDraft()
        }
    }

    private suspend fun awaitMap() {
        navigator.stack.first { it.lastOrNull() == Screen.Map }
    }

    /**
     * 主 Activity 進入 `onResume` 時呼叫. 行程啟動時沒有檔案存取權而略過的轉換與恢復, 於取得權限後在此補做 (PIS §3.4).
     */
    suspend fun onResume(filesGranted: Boolean) {
        if (!filesGranted) return
        convertLegacyRecording()
        restorePaths()
    }
}
