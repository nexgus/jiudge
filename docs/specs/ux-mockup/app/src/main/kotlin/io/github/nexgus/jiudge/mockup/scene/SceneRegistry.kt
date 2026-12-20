package io.github.nexgus.jiudge.mockup.scene

import android.util.Log
import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.screens.download.downloadScenes
import io.github.nexgus.jiudge.mockup.screens.files.filesScenes
import io.github.nexgus.jiudge.mockup.screens.map.mapScenes
import io.github.nexgus.jiudge.mockup.screens.photo.photoScenes
import io.github.nexgus.jiudge.mockup.screens.preflight.preflightScenes
import io.github.nexgus.jiudge.mockup.screens.stats.statsScenes
import io.github.nexgus.jiudge.mockup.state.Dataset
import io.github.nexgus.jiudge.mockup.state.FixSource
import io.github.nexgus.jiudge.mockup.state.GuidancePhase
import io.github.nexgus.jiudge.mockup.state.LocationPermission
import io.github.nexgus.jiudge.mockup.state.MapUpdateProgress
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.state.PlaceIndexState
import io.github.nexgus.jiudge.mockup.state.RecordingPhase
import io.github.nexgus.jiudge.mockup.state.ThemeMode

/**
 * 情境的登錄處. 彙整全域情境與六個畫面檔各自提供的情境清單; 第二階段只改各畫面檔中的清單, 不改本檔.
 *
 * 代號的前綴: 全域情境不加前綴; 各畫面檔的情境依序以 "download-", "map-", "files-", "stats-", "photo-",
 * "preflight-" 開頭. 代號重複時只取第一個, 並記錄警告, 不使 App 異常終止.
 */
object SceneRegistry {
    private val recordingBase: (MockState) -> MockState = {
        it.copy(recording = RecordingPhase.RECORDING)
    }

    /** 不依賴畫面局部狀態的全域情境. */
    val globalScenes: List<Scene> =
        listOf(
            Scene("default", "預設: 地圖畫面, 未錄製", listOf(Screen.Map)),
            Scene("light", "淺色: 地圖畫面", listOf(Screen.Map)) { it.copy(themeMode = ThemeMode.LIGHT) },
            Scene("dark", "深色: 地圖畫面", listOf(Screen.Map)) { it.copy(themeMode = ThemeMode.DARK) },
            Scene("first-launch", "首次啟動: 下載畫面尚未開始", listOf(Screen.Download)) {
                it.copy(mapDataInstalled = false, firstDownload = true)
            },
            Scene("opened-routes", "地圖上有三條已開啟的路線 (原路來回, 有照片, 規劃路線)", listOf(Screen.Map)) {
                it.copy(openedPathIds = listOf("pln-north-west", SampleData.PHOTO_TRACK_ID, SampleData.OUT_AND_BACK_TRACK_ID))
            },
            Scene("opened-routes-slope", "已開啟的路線, 坡度開啟", listOf(Screen.Map)) {
                it.copy(
                    openedPathIds = listOf("pln-north-west", SampleData.PHOTO_TRACK_ID, SampleData.OUT_AND_BACK_TRACK_ID),
                    slopeOn = true,
                )
            },
            Scene("recording-locating", "錄製: 定位中 (精度 48 公尺)", listOf(Screen.Map)) {
                it.copy(recording = RecordingPhase.LOCATING)
            },
            Scene("recording", "錄製: 錄製中", listOf(Screen.Map), state = recordingBase),
            Scene("recording-paused", "錄製: 已暫停", listOf(Screen.Map)) { it.copy(recording = RecordingPhase.PAUSED) },
            Scene("recording-continuing", "錄製: 接續錄製中", listOf(Screen.Map)) {
                it.copy(recording = RecordingPhase.RECORDING, continuingPathId = SampleData.CONTINUING_TRACK_ID)
            },
            Scene("recording-guiding", "錄製: 導引中 (規劃路線)", listOf(Screen.Map)) {
                it.copy(
                    recording = RecordingPhase.RECORDING,
                    openedPathIds = listOf("pln-small-qilai"),
                    guidance = GuidancePhase.GUIDING,
                    guidanceTarget = "pln-small-qilai",
                )
            },
            Scene("recording-off-route", "錄製: 導引中而偏離路線", listOf(Screen.Map)) {
                it.copy(
                    recording = RecordingPhase.RECORDING,
                    openedPathIds = listOf("pln-small-qilai"),
                    guidance = GuidancePhase.OFF_ROUTE,
                    guidanceTarget = "pln-small-qilai",
                )
            },
            Scene("recording-arrived", "錄製: 導引中而已抵達", listOf(Screen.Map)) {
                it.copy(
                    recording = RecordingPhase.RECORDING,
                    openedPathIds = listOf("pln-small-qilai"),
                    guidance = GuidancePhase.ARRIVED,
                    guidanceTarget = "pln-small-qilai",
                )
            },
            Scene("recording-return", "錄製: 原路返回起點", listOf(Screen.Map)) {
                it.copy(
                    recording = RecordingPhase.RECORDING,
                    guidance = GuidancePhase.GUIDING,
                    guidanceTarget = MockState.RETURN_TO_START,
                    guidanceRemainingM = 1240,
                )
            },
            Scene("gps-off-recording", "錄製中定位功能關閉", listOf(Screen.Map)) {
                it.copy(recording = RecordingPhase.RECORDING, locationService = false)
            },
            Scene("signal-lost-recording", "錄製中定位訊號中斷", listOf(Screen.Map)) {
                it.copy(recording = RecordingPhase.RECORDING, signalLost = true, fix = FixSource.STALE)
            },
            Scene("notifications-off-recording", "錄製期間通知未授予", listOf(Screen.Map)) {
                it.copy(recording = RecordingPhase.RECORDING, notifications = false)
            },
            Scene("unsaved-recording", "啟動時有未儲存的錄製", listOf(Screen.Map)) {
                it.copy(recording = RecordingPhase.UNSAVED)
            },
            Scene("unsaved-plan", "啟動時有未儲存的規劃 (編輯既有規劃路線時被結束)", listOf(Screen.Map)) {
                it.copy(planDraftPending = true, planDraftOriginalId = "pln-shimen-main")
            },
            Scene("unsaved-recording-and-plan", "啟動時同時有未儲存的錄製與規劃", listOf(Screen.Map)) {
                it.copy(recording = RecordingPhase.UNSAVED, planDraftPending = true)
            },
            Scene("approximate-location", "只允許概略位置", listOf(Screen.Map)) {
                it.copy(locationPermission = LocationPermission.APPROXIMATE, fix = FixSource.NETWORK)
            },
            Scene("location-denied", "未允許定位", listOf(Screen.Map)) {
                it.copy(locationPermission = LocationPermission.DENIED, fix = FixSource.NONE)
            },
            Scene("location-stale", "位置過舊", listOf(Screen.Map)) { it.copy(fix = FixSource.STALE) },
            Scene("location-network", "網路定位", listOf(Screen.Map)) { it.copy(fix = FixSource.NETWORK) },
            Scene("no-fix-yet", "尚未取得定位", listOf(Screen.Map)) { it.copy(fix = FixSource.NONE) },
            Scene("place-index-building", "地點搜尋準備中", listOf(Screen.Map)) { it.copy(placeIndex = PlaceIndexState.BUILDING) },
            Scene("place-index-failed", "地點搜尋準備失敗", listOf(Screen.Map)) { it.copy(placeIndex = PlaceIndexState.FAILED) },
            Scene("update-downloading", "地圖更新下載中", listOf(Screen.Map)) {
                it.copy(mapUpdateProgress = MapUpdateProgress.DOWNLOADING)
            },
            Scene("update-ready", "新版地圖已下載完成", listOf(Screen.Map)) {
                it.copy(mapUpdateProgress = MapUpdateProgress.READY_TO_APPLY)
            },
            Scene("video-making", "影片製作中", listOf(Screen.Map)) {
                it.copy(videoMaking = true, videoPathId = SampleData.PHOTO_TRACK_ID)
            },
            Scene("many-banners", "多則 banner 同時存在", listOf(Screen.Map)) {
                it.copy(
                    recording = RecordingPhase.RECORDING,
                    locationService = false,
                    notifications = false,
                    placeIndex = PlaceIndexState.BUILDING,
                    mapUpdateProgress = MapUpdateProgress.DOWNLOADING,
                    videoMaking = true,
                    videoPathId = SampleData.PHOTO_TRACK_ID,
                )
            },
            Scene("no-dem", "高程資料無法讀取", listOf(Screen.Map)) {
                it.copy(demAvailable = false, openedPathIds = listOf(SampleData.OUT_AND_BACK_TRACK_ID))
            },
            Scene("empty-data", "檔案管理畫面: 沒有任何路線", listOf(Screen.Map, Screen.Files)) { it.copy(dataset = Dataset.EMPTY) },
            Scene("unreadable-files", "檔案管理畫面: 有無法讀取的檔案", listOf(Screen.Map, Screen.Files)) {
                it.copy(dataset = Dataset.WITH_UNREADABLE)
            },
            Scene("continuing-in-files", "檔案管理畫面: 接續錄製中的列", listOf(Screen.Map, Screen.Files)) {
                it.copy(recording = RecordingPhase.RECORDING, continuingPathId = SampleData.CONTINUING_TRACK_ID)
            },
        )

    /** 全部情境: 全域情境在前, 其後依畫面. */
    val all: List<Scene> by lazy {
        val merged = globalScenes + downloadScenes + mapScenes + filesScenes + statsScenes + photoScenes + preflightScenes
        val seen = HashSet<String>()
        merged.filter { s ->
            val first = seen.add(s.id)
            if (!first) Log.w("SceneRegistry", "情境代號重複, 已略過: ${s.id}")
            first
        }
    }

    fun find(id: String): Scene? = all.firstOrNull { it.id == id }
}
