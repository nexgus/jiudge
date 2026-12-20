package io.github.nexgus.jiudge.mockup.screens.stats

import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.nav.StatsFrom
import io.github.nexgus.jiudge.mockup.nav.StatsTarget
import io.github.nexgus.jiudge.mockup.scene.Scene
import io.github.nexgus.jiudge.mockup.state.FailureKind
import io.github.nexgus.jiudge.mockup.state.RecordingPhase

private fun fromFiles(id: String) = listOf(Screen.Map, Screen.Files, Screen.Stats(StatsTarget.Saved(id), StatsFrom.FILES))

private fun fromMap(target: StatsTarget) = listOf(Screen.Map, Screen.Stats(target, StatsFrom.MAP))

private const val PLAN_ID = "pln-north-west"
private const val LOOP_TRACK_ID = "trk-loop-paused"
private const val IMPORTED_TRACK_ID = "trk-imported"
private const val IMPORTED_PLAN_ID = "pln-river-import"
private const val EDITING_PLAN_ID = "pln-shimen-main"

/**
 * 統計畫面的情境清單. 代號一律以 "stats-" 開頭; 由本檔維護, 登錄處 (scene/SceneRegistry.kt) 自動彙整.
 * 局部狀態參數見 [StatsScreen] 的說明.
 */
val statsScenes: List<Scene> =
    listOf(
        Scene("stats-track", "統計: 錄製軌跡 (有照片, 自檔案管理畫面開啟)", fromFiles(SampleData.PHOTO_TRACK_ID)),
        Scene("stats-track-out-and-back", "統計: 原路來回的錄製軌跡", fromFiles(SampleData.OUT_AND_BACK_TRACK_ID)),
        Scene("stats-track-segments", "統計: 兩個錄製區段的錄製軌跡 (暫停後繼續)", fromFiles(LOOP_TRACK_ID)),
        Scene("stats-track-imported", "統計: 匯入的錄製軌跡 (沒有區段結束時刻)", fromFiles(IMPORTED_TRACK_ID)),
        Scene("stats-track-long-name", "統計: 名稱過長的錄製軌跡 (標題完整顯示)", fromFiles(SampleData.LONG_NAME_TRACK_ID)),
        Scene("stats-plan", "統計: 規劃路線 (沒有時間與速度兩組)", fromFiles(PLAN_ID)),
        Scene("stats-plan-imported", "統計: 匯入的規劃路線 (兩個不相連的部分)", fromFiles(IMPORTED_PLAN_ID)),
        Scene("stats-current-recording", "統計: 本次錄製 (錄製面板的 \"本次統計\", \"存成圖片\" 停用)", fromMap(StatsTarget.CurrentRecording)) {
            it.copy(recording = RecordingPhase.RECORDING)
        },
        Scene(
            "stats-current-recording-continuing",
            "統計: 本次錄製 (接續錄製, 包含原錄製軌跡的部分)",
            fromMap(StatsTarget.CurrentRecording),
        ) { it.copy(recording = RecordingPhase.RECORDING, continuingPathId = SampleData.CONTINUING_TRACK_ID) },
        Scene(
            "stats-new-plan",
            "統計: 新規劃 (編輯中的 \"統計\", \"存成圖片\" 停用)",
            fromMap(StatsTarget.EditingPlan(null, SampleData.plans.first { it.id == PLAN_ID }.parts)),
        ),
        Scene(
            "stats-editing-plan",
            "統計: 編輯既有規劃路線 (標題為原名, \"存成圖片\" 停用)",
            fromMap(StatsTarget.EditingPlan(EDITING_PLAN_ID, SampleData.plans.first { it.id == EDITING_PLAN_ID }.parts)),
        ),
        Scene("stats-from-map", "統計: 自地圖畫面的路線卡開啟 (已開啟的錄製軌跡)", fromMap(StatsTarget.Saved(SampleData.PHOTO_TRACK_ID))) {
            it.copy(openedPathIds = listOf(SampleData.PHOTO_TRACK_ID))
        },
        Scene(
            "stats-cursor",
            "統計: 游標顯示中 (錄製軌跡, 資訊含時間)",
            fromFiles(SampleData.PHOTO_TRACK_ID),
            mapOf("cursor" to "0.45"),
        ),
        Scene(
            "stats-cursor-plan",
            "統計: 游標顯示中 (規劃路線, 資訊不含時間)",
            fromFiles(PLAN_ID),
            mapOf("cursor" to "0.7"),
        ),
        Scene(
            "stats-cursor-zoomed",
            "統計: 游標顯示中, 橫軸放大 (可見範圍 30% 至 50%)",
            fromFiles(SampleData.PHOTO_TRACK_ID),
            mapOf("cursor" to "0.4", "zoom" to "0.3-0.5"),
        ),
        Scene("stats-calculating", "統計: 計算中 (處理中標示, \"存成圖片\" 停用)", fromFiles(SampleData.PHOTO_TRACK_ID), mapOf("calc" to "hold")),
        Scene("stats-calc-failed", "統計: 計算失敗的對話框 (按 \"確定\" 回到上一個畫面)", fromFiles(SampleData.PHOTO_TRACK_ID)) {
            it.copy(failures = setOf(FailureKind.STATS))
        },
        Scene("stats-no-dem", "統計: 沒有高程資料 (剖面圖位置顯示說明, 依海拔計算的項目為 \"--\")", fromFiles(SampleData.PHOTO_TRACK_ID)) {
            it.copy(demAvailable = false)
        },
        Scene("stats-save-image-failed", "統計: 存成圖片失敗 (按 \"存成圖片\")", fromFiles(SampleData.PHOTO_TRACK_ID)) {
            it.copy(failures = setOf(FailureKind.EXPORT))
        },
    )
