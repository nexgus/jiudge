package io.github.nexgus.jiudge.mockup.screens.stats

import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.nav.StatsFrom
import io.github.nexgus.jiudge.mockup.nav.StatsTarget
import io.github.nexgus.jiudge.mockup.scene.Scene
import io.github.nexgus.jiudge.mockup.state.FailureKind
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.state.PlaceIndexState
import io.github.nexgus.jiudge.mockup.state.RecordingPhase

private fun fromFiles(id: String) = listOf(Screen.Map, Screen.Files, Screen.Stats(StatsTarget.Saved(id), StatsFrom.FILES))

private fun fromMap(target: StatsTarget) = listOf(Screen.Map, Screen.Stats(target, StatsFrom.MAP))

private const val PLAN_ID = "pln-north-west"
private const val LOOP_TRACK_ID = "trk-loop-paused"
private const val IMPORTED_TRACK_ID = "trk-imported"
private const val IMPORTED_PLAN_ID = "pln-river-import"
private const val EDITING_PLAN_ID = "pln-shimen-main"

/** 經過數個不同類別的地點 (登山口, 鞍部, 觀景點, 景點, 遺址, 山頭) 的錄製軌跡. */
private const val PLACES_TRACK_ID = SampleData.CONTINUING_TRACK_ID

private val timeAxis: (MockState) -> MockState = { it.copy(profileAxisTime = true) }

private val withEdits: (MockState) -> MockState = { it.copy(placeEdits = SampleData.sampleEdits) }

/**
 * 統計畫面的情境清單. 代號一律以 "stats-" 開頭; 由本檔維護, 登錄處 (scene/SceneRegistry.kt) 自動彙整.
 * 局部狀態參數見 [StatsScreen] 的說明.
 */
val statsScenes: List<Scene> =
    listOf(
        Scene("stats-track", "統計: 錄製軌跡 (有照片, 自檔案管理畫面開啟)", fromFiles(SampleData.PHOTO_TRACK_ID)),
        Scene(
            "stats-track-out-and-back",
            "統計: 原路來回的錄製軌跡 (登山口在起點與終點各標示一次, 觀景點與山頭的名稱重疊)",
            fromFiles(SampleData.OUT_AND_BACK_TRACK_ID),
        ),
        Scene("stats-track-segments", "統計: 兩個錄製區段的錄製軌跡 (暫停後繼續, 距離橫軸)", fromFiles(LOOP_TRACK_ID)),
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
            "統計: 游標顯示中 (錄製軌跡, 資訊含時刻與經過時間, 游標不在地點上為 \"加入地點\")",
            fromFiles(SampleData.PHOTO_TRACK_ID),
            mapOf("cursor" to "0.45"),
        ),
        Scene(
            "stats-cursor-plan",
            "統計: 游標顯示中 (規劃路線, 資訊不含時刻與經過時間)",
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
        Scene(
            "stats-places",
            "統計: 剖面圖上自動標示的地點 (登山口, 鞍部, 觀景點, 景點, 遺址, 山頭; 名稱重疊時只顯示優先者) §8.4",
            fromFiles(PLACES_TRACK_ID),
        ),
        Scene(
            "stats-places-zoomed",
            "統計: 放大剖面圖後, 原本被擠掉的名稱顯示 (原路來回的錄製軌跡, 山頭一帶) §8.4",
            fromFiles(SampleData.OUT_AND_BACK_TRACK_ID),
            mapOf("zoom" to "0.42-0.58"),
        ),
        Scene(
            "stats-places-edited",
            "統計: 已有自行加入的地點 (名稱超過 8 字只顯示前 8 字) 與已移除的自動標示的地點 (北峰水源) §8.4",
            fromFiles(SampleData.OUT_AND_BACK_TRACK_ID),
            state = withEdits,
        ),
        Scene(
            "stats-place-cursor-auto",
            "統計: 游標在自動標示的地點上 (資訊含名稱與類別, 按鍵為 \"移除\") §8.2, §8.4",
            fromFiles(PLACES_TRACK_ID),
            mapOf("mark" to "合歡東峰"),
        ),
        Scene(
            "stats-place-cursor-custom",
            "統計: 游標在自行加入的地點上 (類別為 \"自行加入\", 名稱完整顯示, 按鍵為 \"改名\" 與 \"移除\") §8.2, §8.4",
            fromFiles(SampleData.OUT_AND_BACK_TRACK_ID),
            mapOf("mark" to "北峰山屋預定地營區"),
            withEdits,
        ),
        Scene(
            "stats-place-add-dialog",
            "統計: \"加入地點\" 對話框 (游標不在地點上按 \"加入地點\") §8.4",
            fromFiles(SampleData.PHOTO_TRACK_ID),
            mapOf("cursor" to "0.3", "dialog" to "add"),
        ),
        Scene(
            "stats-place-rename-dialog",
            "統計: \"地點改名\" 對話框 (名稱欄預填原名) §8.4",
            fromFiles(SampleData.OUT_AND_BACK_TRACK_ID),
            mapOf("mark" to "岩壁下的休息點", "dialog" to "rename"),
            withEdits,
        ),
        Scene(
            "stats-place-removed",
            "統計: 移除地點後的限時訊息 (附 \"復原\" 鍵; 移除自動標示的地點時, 該地點的每一處皆移除) §8.4",
            fromFiles(SampleData.OUT_AND_BACK_TRACK_ID),
            mapOf("mark" to "北峰觀景點", "do" to "remove"),
        ),
        Scene(
            "stats-place-write-failed",
            "統計: 地點寫入失敗的對話框 (地點維持原狀; 之後加入, 改名, 移除地點亦失敗) §8.4",
            fromFiles(SampleData.PHOTO_TRACK_ID),
            mapOf("cursor" to "0.3", "dialog" to "write-failed"),
        ) { it.copy(failures = setOf(FailureKind.PLACE_WRITE)) },
        Scene(
            "stats-place-index-building",
            "統計: 地點索引準備中 (只標示自行加入的地點) §8.4",
            fromFiles(SampleData.OUT_AND_BACK_TRACK_ID),
        ) { withEdits(it).copy(placeIndex = PlaceIndexState.BUILDING) },
        Scene(
            "stats-place-index-failed",
            "統計: 地點索引準備失敗 (只標示自行加入的地點) §8.4",
            fromFiles(SampleData.OUT_AND_BACK_TRACK_ID),
        ) { withEdits(it).copy(placeIndex = PlaceIndexState.FAILED) },
        Scene(
            "stats-current-recording-cursor",
            "統計: 本次錄製的游標資訊 (\"加入地點\" 停用) §8.4",
            fromMap(StatsTarget.CurrentRecording),
            mapOf("cursor" to "0.5"),
        ) { it.copy(recording = RecordingPhase.RECORDING) },
        Scene(
            "stats-current-recording-place",
            "統計: 本次錄製, 游標在自動標示的地點上 (\"移除\" 停用) §8.4",
            fromMap(StatsTarget.CurrentRecording),
            mapOf("mark" to "武嶺"),
        ) { it.copy(recording = RecordingPhase.RECORDING) },
        Scene(
            "stats-editing-plan-place",
            "統計: 編輯中的規劃路線, 游標在自行加入的地點上 (\"改名\" 與 \"移除\" 停用, 既有的增減照常標示) §8.4",
            fromMap(StatsTarget.EditingPlan(EDITING_PLAN_ID, SampleData.plans.first { it.id == EDITING_PLAN_ID }.parts)),
            mapOf("mark" to "午餐點"),
            withEdits,
        ),
        Scene(
            "stats-continuing-track",
            "統計: 接續錄製中的錄製軌跡 (自檔案管理畫面開啟, 三個按鍵皆停用) §8.4",
            fromFiles(SampleData.CONTINUING_TRACK_ID),
            mapOf("mark" to "第一晚紮營地"),
        ) { withEdits(it).copy(recording = RecordingPhase.RECORDING, continuingPathId = SampleData.CONTINUING_TRACK_ID) },
        Scene(
            "stats-time-axis",
            "統計: 以時間為橫軸 (錄製軌跡, 山頭停留期間曲線呈水平, 地點標示於經過的時刻) §8.3",
            fromFiles(SampleData.PHOTO_TRACK_ID),
            state = timeAxis,
        ),
        Scene(
            "stats-time-axis-segments",
            "統計: 以時間為橫軸, 兩個錄製區段相接處以垂直虛線標示 (暫停期間的時間不計入) §8.3",
            fromFiles(LOOP_TRACK_ID),
            state = timeAxis,
        ),
        Scene(
            "stats-time-axis-cursor",
            "統計: 以時間為橫軸, 游標在地點上 (資訊含時刻與經過時間) §8.3",
            fromFiles(SampleData.OUT_AND_BACK_TRACK_ID),
            mapOf("mark" to "合歡北峰"),
            timeAxis,
        ),
        Scene(
            "stats-time-axis-zoomed",
            "統計: 以時間為橫軸, 放大橫軸 (可見範圍 20% 至 45%, 含上坡與抵達山頭) §8.2, §8.3",
            fromFiles(SampleData.OUT_AND_BACK_TRACK_ID),
            mapOf("cursor" to "0.5", "zoom" to "0.2-0.45"),
            timeAxis,
        ),
        Scene(
            "stats-zero-time",
            "統計: 總時間為零的錄製軌跡 (橫軸的 \"時間\" 停用, 以距離為橫軸) §8.3",
            fromFiles(SampleData.ZERO_TIME_TRACK_ID),
        ) { it.copy(addedPaths = listOf(SampleData.zeroTimeTrack), profileAxisTime = true) },
    )
