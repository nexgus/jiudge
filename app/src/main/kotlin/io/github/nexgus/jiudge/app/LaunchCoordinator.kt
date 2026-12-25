package io.github.nexgus.jiudge.app

import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MapDataHealth
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 主 Activity 建立時決定第一個畫面 (PIS §7.1), 並依序進行進入地圖畫面時的事項 (PIS §6.5).
 *
 * @param offerRecovered 沒有其他對話框時顯示 "未儲存的錄製" 對話框, 使用者處理完畢後返回. 沒有未儲存的錄製時立即返回.
 * @param tellVideoResult 有尚未告知的影片製作結果時告知.
 * @param convertLegacyRecording 為 [ProcessStartup.convertLegacyRecording].
 * @param deletePhotoCopies 為 [ProcessStartup.deletePhotoCopies].
 * @param restorePaths 恢復上次已開啟的路線.
 * @param offerDraft 詢問未儲存的規劃, 使用者選擇後返回. 沒有草稿時立即返回.
 * @param importPending 匯入保留的 GPX 檔, 使用者處理完畢後返回. 沒有時立即返回.
 */
class LaunchCoordinator(
    private val navigator: ScreenNavigator,
    private val settings: AppSettings,
    private val recording: RecordingLauncher,
    private val offerRecovered: suspend () -> Unit,
    private val tellVideoResult: () -> Unit,
    private val convertLegacyRecording: suspend () -> Boolean,
    private val deletePhotoCopies: suspend () -> Unit,
    private val restorePaths: suspend () -> Unit,
    private val offerDraft: suspend () -> Unit,
    private val importPending: suspend () -> Unit,
    private val awaitStartup: suspend () -> Unit = { ProcessStartup.await() },
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** 第一次進入地圖畫面時的各項已處理完. */
    private var hasEntered = false
    private var hasOfferedRecovered = false

    /** 前一次 [onResume] 時的權限. */
    private var lastPermissions: PermissionStatus? = null

    /**
     * 套用待套用的地圖資料, 再依四項地圖資料是否齊全顯示下載畫面或地圖畫面.
     *
     * 首次下載於下載畫面已關閉後才完成時, 在此開啟狀態檢查畫面.
     */
    suspend fun start() {
        awaitStartup()
        recording.recover()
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
     * 第一次進入地圖畫面時, 依序處理未儲存的錄製, 未儲存的規劃, 匯入保留的檔案與影片製作的結果.
     * 每次建立主 Activity 後呼叫一次, 不會返回.
     *
     * 路網資料無法讀取時草稿仍保留, 因此地圖資料改變後再詢問一次.
     */
    suspend fun followMap() {
        awaitMap()
        awaitRecoveryCheck()
        offerRecovered()
        hasOfferedRecovered = true
        var asked = MapDataManifest.generation.value
        offerDraft()
        importPending()
        tellVideoResult()
        hasEntered = true
        MapDataManifest.generation.collect {
            if (it == asked) return@collect
            awaitMap()
            asked = MapDataManifest.generation.value
            offerDraft()
        }
    }

    /**
     * 第一次進入地圖畫面之後才恢復的錄製 (PIS §3.4), 於回到地圖畫面時詢問. 主 Activity 建立後呼叫一次, 不會返回.
     */
    suspend fun followRecovered() {
        RecordingStatus.recovered.filterNotNull().collect {
            if (!hasOfferedRecovered) return@collect
            awaitMap()
            offerRecovered()
        }
    }

    /** 維持尚未成為前景服務的錄製服務 (PIS §7.3). 主 Activity 建立後呼叫一次, 不會返回. */
    suspend fun holdRecording() {
        combine(RecordingStatus.state, RecordingStatus.foreground) { state, foreground -> state != RecState.IDLE && !foreground }
            .collect(recording::setBound)
    }

    /** 主 Activity 進入 `onStart` 時呼叫. 第一次進入地圖畫面時的各項尚未處理完時, 不告知影片的結果. */
    fun onStart() {
        if (RecordingStatus.state.value != RecState.IDLE) recording.checkPhotos()
        if (hasEntered) tellVideoResult()
    }

    /** 影片製作完成或失敗而主 Activity 在螢幕上時呼叫. 尚未輪到告知結果時沒有作用. */
    fun onVideoFinished() {
        if (hasEntered) tellVideoResult()
    }

    /** 檢查完成之前, 錄製的狀態一律為未錄製. */
    private suspend fun awaitRecoveryCheck() {
        RecordingStatus.recoveryChecked.first { it }
    }

    private suspend fun awaitMap() {
        navigator.stack.first { it.lastOrNull() == Screen.Map }
    }

    /**
     * 主 Activity 進入 `onResume` 時呼叫. 行程啟動時沒有檔案存取權而略過的轉換, 恢復與照片複本的刪除, 於取得權限後在此補做 (PIS §3.1, §3.4).
     * 錄製服務因沒有位置權限而尚未成為前景服務者, 於取得權限後再試一次 (PIS §7.3). 已是前景服務而權限改變時,
     * 使它重新發出通知 (PIS §4.3.2).
     *
     * 主 Activity 同時進入背景時, 系統不允許啟動錄製服務而不進行檢查, 因此檢查完成之前每次重新要求.
     */
    suspend fun onResume(permissions: PermissionStatus) {
        val isChanged = permissions != lastPermissions
        lastPermissions = permissions
        // 啟動的工作可能轉換出錄製暫存檔, 因此其後才檢查.
        awaitStartup()
        val hasNews = if (RecordingStatus.foreground.value) isChanged else permissions.location != LocationAccess.DENIED
        val isRecording = RecordingStatus.state.value != RecState.IDLE
        if (isRecording && hasNews || !RecordingStatus.recoveryChecked.value) recording.recover()
        if (!permissions.files) return
        coroutineScope {
            // 照片複本可能很多, 刪除的期間其餘的工作照常進行.
            launch { deletePhotoCopies() }
            awaitRecoveryCheck()
            if (RecordingStatus.state.value == RecState.IDLE && convertLegacyRecording()) recording.recover()
            restorePaths()
        }
    }
}
