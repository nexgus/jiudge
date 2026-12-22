package io.github.nexgus.jiudge.mockup.screens.map

import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.scene.Scene
import io.github.nexgus.jiudge.mockup.state.FailureKind
import io.github.nexgus.jiudge.mockup.state.FixSource
import io.github.nexgus.jiudge.mockup.state.GuidancePhase
import io.github.nexgus.jiudge.mockup.state.ImportFailure
import io.github.nexgus.jiudge.mockup.state.LocationPermission
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.state.OrientationSetting
import io.github.nexgus.jiudge.mockup.state.PlaceIndexState
import io.github.nexgus.jiudge.mockup.state.RecordingPhase
import io.github.nexgus.jiudge.mockup.state.RouteFailure

private fun sc(
    id: String,
    title: String,
    args: Map<String, String> = emptyMap(),
    state: (MockState) -> MockState = { it },
) = Scene(id, title, listOf(Screen.Map), args, state)

private val threeRoutes = listOf("pln-diaoshan", SampleData.PHOTO_TRACK_ID, SampleData.OUT_AND_BACK_TRACK_ID)
private const val GUIDE_PLAN = "pln-teapot"

private val rec: (MockState) -> MockState = { it.copy(recording = RecordingPhase.RECORDING) }
private val recWithRoutes: (MockState) -> MockState = {
    it.copy(recording = RecordingPhase.RECORDING, openedPathIds = listOf(SampleData.PHOTO_TRACK_ID, GUIDE_PLAN))
}

private fun guiding(phase: GuidancePhase): (MockState) -> MockState = {
    it.copy(
        recording = RecordingPhase.RECORDING,
        openedPathIds = listOf(GUIDE_PLAN),
        guidance = phase,
        guidanceTarget = GUIDE_PLAN,
    )
}

/** 編輯中三點的新規劃: 準心不在點或路線上. */
private const val CAM_EMPTY = "2250,2650,1.5"

/** 準心落在中間的點上. */
private const val CAM_ON_POINT = "2017,2480,1.5"

/** 準心落在兩點之間的路線上. */
private const val CAM_ON_LEG = "2241.6,2487.3,1.5"

/** 準心在草山戰備道上, 與規劃的點與路線無關. */
private const val CAM_OTHER_ROAD = "2368,2807,2"

/** 量測: 由現在位置 (半屏山步道口附近) 經半屏山到無耳茶壺山. */
private const val MEASURE_POINTS = "2635,2820;2522,3936"
private const val CAM_MEASURE = "2640,3380,3"

/**
 * 地圖畫面的情境清單. 代號一律以 "map-" 開頭; 局部狀態參數見 [MapArgs].
 */
val mapScenes: List<Scene> =
    listOf(
        // 地圖狀態.
        sc("map-empty", "地圖狀態: 沒有路線"),
        sc("map-basemap", "底圖: 步道, 階梯, 健行路線與道路的標示 (約 1:10,000)", mapOf("cam" to "4497.6,5507.6,1.5556")),
        sc("map-routes", "地圖狀態: 三條已開啟的路線 (規劃路線, 有照片, 原路來回)", mapOf("frame" to "all")) { it.copy(openedPathIds = threeRoutes) },
        sc("map-routes-overlap", "兩條路線重疊: 規劃路線與錄製軌跡共用一段路", mapOf("frame" to SampleData.PHOTO_TRACK_ID)) {
            it.copy(openedPathIds = listOf("pln-diaoshan", SampleData.PHOTO_TRACK_ID))
        },
        sc("map-plan-slope", "規劃路線, 坡度開啟", mapOf("frame" to "pln-teapot")) {
            it.copy(openedPathIds = listOf("pln-teapot"), slopeOn = true)
        },
        sc("map-out-and-back-slope", "原路來回的錄製軌跡, 坡度開啟, 約 1:7,500", mapOf("cam" to "4537,5510,1.2")) {
            it.copy(openedPathIds = listOf(SampleData.OUT_AND_BACK_TRACK_ID), slopeOn = true)
        },
        sc("map-mileage-on", "里程開關開啟", mapOf("frame" to SampleData.PHOTO_TRACK_ID)) { it.copy(openedPathIds = SampleData.REAL_TRACK_IDS, mileageOn = true) },
        sc("map-mileage-off", "里程開關關閉", mapOf("frame" to SampleData.PHOTO_TRACK_ID)) { it.copy(openedPathIds = SampleData.REAL_TRACK_IDS, mileageOn = false) },
        sc("map-slope-no-dem", "沒有高程資料而開啟坡度 (限時訊息)", mapOf("frame" to SampleData.PHOTO_TRACK_ID, "action" to "slope")) {
            it.copy(openedPathIds = SampleData.REAL_TRACK_IDS, demAvailable = false)
        },
        sc("map-slope-tip", "第一次開啟路線時的坡度提示 (限時訊息)", mapOf("action" to "open:${SampleData.PHOTO_TRACK_ID}")),
        sc("map-hidden", "按鍵隱藏", mapOf("frame" to SampleData.PHOTO_TRACK_ID, "hidden" to "1")) { it.copy(openedPathIds = SampleData.REAL_TRACK_IDS, hideTipShown = true) },
        sc("map-hide-tip", "第一次隱藏按鍵 (限時訊息)", mapOf("frame" to SampleData.PHOTO_TRACK_ID, "action" to "hide")) { it.copy(openedPathIds = SampleData.REAL_TRACK_IDS) },
        sc("map-hidden-recording", "錄製中按鍵隱藏 (只顯示小型標示)", mapOf("hidden" to "1"), rec),
        sc("map-photo-markers", "照片開關開啟: 錄製軌跡上顯示照片的縮圖", mapOf("frame" to SampleData.PHOTO_TRACK_ID)) { it.copy(openedPathIds = SampleData.REAL_TRACK_IDS, photosOn = true) },
        sc("map-photo-markers-grouped", "照片開關開啟: 相近的照片合為一個標記 (南子吝步道)", mapOf("frame" to SampleData.OUT_AND_BACK_TRACK_ID)) {
            it.copy(openedPathIds = SampleData.REAL_TRACK_IDS, photosOn = true)
        },
        sc("map-photo-markers-card", "照片開關開啟: 路線卡", mapOf("frame" to SampleData.PHOTO_TRACK_ID, "card" to "route", "path" to SampleData.PHOTO_TRACK_ID)) {
            it.copy(openedPathIds = SampleData.REAL_TRACK_IDS, photosOn = true)
        },
        sc("map-photo-markers-recording", "照片開關開啟: 錄製中 (示意照片)") { it.copy(recording = RecordingPhase.RECORDING, photosOn = true) },
        sc("map-photo-markers-hidden", "照片開關開啟: 按鍵隱藏", mapOf("frame" to SampleData.PHOTO_TRACK_ID, "hidden" to "1")) {
            it.copy(openedPathIds = SampleData.REAL_TRACK_IDS, photosOn = true, hideTipShown = true)
        },
        sc("map-photo-markers-measure", "照片開關開啟: 量測中不顯示照片標記與照片鍵", mapOf("frame" to SampleData.PHOTO_TRACK_ID, "mode" to "measure")) {
            it.copy(openedPathIds = SampleData.REAL_TRACK_IDS, photosOn = true)
        },
        // 定位鍵與方向鍵.
        sc("map-loc-searching", "定位鍵: 尚未取得定位 (定位中圖示)") { it.copy(fix = FixSource.NONE) },
        sc("map-loc-disabled", "定位鍵: 定位功能關閉 (無法定位, 位置過舊)") { it.copy(locationService = false) },
        sc("map-loc-denied", "定位鍵: 沒有位置權限") { it.copy(locationPermission = LocationPermission.DENIED, fix = FixSource.NONE) },
        sc("map-loc-network", "網路定位") { it.copy(fix = FixSource.NETWORK) },
        sc("map-loc-stale", "位置過舊") { it.copy(fix = FixSource.STALE) },
        sc("map-rec-walking", "錄製中: 以 10 倍速度走動, 現在位置走近邊緣時地圖把它移回中央", mapOf("cam" to "0,0,0.5", "speed" to "10")) {
            it.copy(recording = RecordingPhase.RECORDING)
        },
        sc("map-heading-up", "行進方向朝上, 錄製中") {
            it.copy(recording = RecordingPhase.RECORDING, headingUp = true, hasCompass = false)
        },
        // 卡片與面板.
        sc("map-route-card", "路線卡: 錄製軌跡, 未錄製", mapOf("frame" to SampleData.OUT_AND_BACK_TRACK_ID, "card" to "route", "path" to SampleData.OUT_AND_BACK_TRACK_ID)) {
            it.copy(openedPathIds = SampleData.REAL_TRACK_IDS)
        },
        sc("map-route-card-plan", "路線卡: 規劃路線", mapOf("frame" to "pln-diaoshan", "card" to "route", "path" to "pln-diaoshan")) {
            it.copy(openedPathIds = threeRoutes)
        },
        sc("map-route-card-recording", "路線卡: 錄製期間的規劃路線 (導引, 編輯)", mapOf("card" to "route", "path" to GUIDE_PLAN), recWithRoutes),
        sc("map-route-card-guided", "路線卡: 選擇中的路線同時為導引的對象", mapOf("card" to "route", "path" to GUIDE_PLAN)) {
            guiding(GuidancePhase.GUIDING)(it).copy(openedPathIds = listOf(SampleData.PHOTO_TRACK_ID, GUIDE_PLAN))
        },
        sc("map-route-card-slope", "路線卡: 選擇中的路線, 坡度開啟", mapOf("frame" to SampleData.OUT_AND_BACK_TRACK_ID, "card" to "route", "path" to SampleData.OUT_AND_BACK_TRACK_ID)) {
            it.copy(openedPathIds = SampleData.REAL_TRACK_IDS, slopeOn = true)
        },
        sc(
            "map-route-card-swapped",
            "路線卡: 原路來回的錄製軌跡, 坡度開啟, 切換去回程後第 2 次經過者在上",
            mapOf("frame" to SampleData.OUT_AND_BACK_TRACK_ID, "card" to "route", "path" to SampleData.OUT_AND_BACK_TRACK_ID),
        ) {
            it.copy(openedPathIds = SampleData.REAL_TRACK_IDS, slopeOn = true, routeSwaps = mapOf(SampleData.OUT_AND_BACK_TRACK_ID to 1))
        },
        sc("map-route-card-photos", "路線卡: 有照片的錄製軌跡 (列出張數)", mapOf("frame" to SampleData.PHOTO_TRACK_ID, "card" to "route", "path" to SampleData.PHOTO_TRACK_ID)) {
            it.copy(openedPathIds = SampleData.REAL_TRACK_IDS)
        },
        sc("map-route-card-long", "路線卡: 50 字的長名稱", mapOf("frame" to SampleData.LONG_NAME_TRACK_ID, "card" to "route", "path" to SampleData.LONG_NAME_TRACK_ID)) {
            it.copy(openedPathIds = listOf(SampleData.LONG_NAME_TRACK_ID))
        },
        sc("map-route-choose", "點選處有數條路線: 選擇路線", mapOf("frame" to SampleData.PHOTO_TRACK_ID, "dialog" to "choose")) {
            it.copy(openedPathIds = listOf("pln-diaoshan", SampleData.CONTINUING_TRACK_ID, SampleData.PHOTO_TRACK_ID))
        },
        sc("map-route-list", "路線清單", mapOf("frame" to "all", "card" to "routes")) { it.copy(openedPathIds = SampleData.REAL_TRACK_IDS) },
        sc("map-route-card-from-list", "由路線清單開啟的路線卡 (返回鍵回到清單)", mapOf("frame" to SampleData.PHOTO_TRACK_ID, "card" to "route", "path" to SampleData.PHOTO_TRACK_ID, "fromList" to "1")) {
            it.copy(openedPathIds = SampleData.REAL_TRACK_IDS)
        },
        sc("map-place-card", "地點卡: 搜尋結果 (基隆山)", mapOf("card" to "place", "place" to "基隆山")),
        sc("map-place-card-coord", "地點卡: 座標結果", mapOf("card" to "place", "place" to "337311 2776358")),
        sc("map-place-card-nofix", "地點卡: 位置過舊 (不顯示距離, 量測到此停用)", mapOf("card" to "place", "place" to "燦光寮山")) { it.copy(fix = FixSource.STALE) },
        sc("map-coord-card", "座標卡 (長按地圖)", mapOf("card" to "coord", "at" to "2300,3300")),
        // 主選單與對話框.
        sc("map-menu", "主選單", mapOf("dialog" to "menu")),
        sc("map-settings", "設定", mapOf("dialog" to "settings")),
        sc("map-settings-landscape", "設定: 畫面方向為橫式", mapOf("dialog" to "settings")) { it.copy(orientation = OrientationSetting.LANDSCAPE) },
        sc("map-about", "關於 Jiudge", mapOf("dialog" to "about")),
        sc("map-locinfo", "定位資訊: 衛星定位", mapOf("dialog" to "locinfo")),
        sc("map-locinfo-network", "定位資訊: 網路定位", mapOf("dialog" to "locinfo")) { it.copy(fix = FixSource.NETWORK) },
        sc("map-locinfo-stale", "定位資訊: 位置過舊", mapOf("dialog" to "locinfo")) { it.copy(fix = FixSource.STALE) },
        sc("map-locinfo-off", "定位資訊: 定位功能已關閉", mapOf("dialog" to "locinfo")) { it.copy(locationService = false) },
        sc("map-locinfo-no-dem", "定位資訊: 沒有高程資料", mapOf("dialog" to "locinfo")) { it.copy(demAvailable = false) },
        // 搜尋.
        sc("map-search-empty", "搜尋地點: 輸入欄空白", mapOf("dialog" to "search")),
        sc("map-search-results", "搜尋地點: 黃金", mapOf("dialog" to "search", "query" to "黃金")),
        sc("map-search-coord", "搜尋地點: 二度分帶座標 (TWD97 與 TWD67 兩種解讀)", mapOf("dialog" to "search", "query" to "337311 2776358")),
        sc("map-search-wgs84", "搜尋地點: WGS84 十進位度", mapOf("dialog" to "search", "query" to "25.092998, 121.865611")),
        sc("map-search-dms", "搜尋地點: WGS84 度分秒 (省略符號)", mapOf("dialog" to "search", "query" to "25 05 34.79 N 121 51 56.20 E")),
        sc("map-search-many", "搜尋地點: 超過 50 個結果", mapOf("dialog" to "search", "query" to "山")),
        sc("map-search-none", "搜尋地點: 找不到符合的地點", mapOf("dialog" to "search", "query" to "玉山")),
        sc("map-search-building", "搜尋地點: 地點搜尋準備中", mapOf("dialog" to "search", "query" to "黃金")) { it.copy(placeIndex = PlaceIndexState.BUILDING) },
        sc("map-search-failed", "搜尋地點: 地點搜尋準備失敗", mapOf("dialog" to "search", "query" to "黃金")) { it.copy(placeIndex = PlaceIndexState.FAILED) },
        sc("map-search-building-coord", "搜尋地點: 準備中仍可輸入座標", mapOf("dialog" to "search", "query" to "25.1, 121.87")) {
            it.copy(placeIndex = PlaceIndexState.BUILDING)
        },
        // 錄製.
        sc("map-rec", "錄製中", state = rec),
        sc("map-rec-locating", "定位中 (精度 48 公尺)") { it.copy(recording = RecordingPhase.LOCATING) },
        sc("map-rec-locating-none", "定位中 (尚未收到定位)") { it.copy(recording = RecordingPhase.LOCATING, locatingAccuracyM = null) },
        sc("map-rec-paused", "已暫停") { it.copy(recording = RecordingPhase.PAUSED) },
        sc("map-rec-gps-off", "錄製中定位功能關閉 (錯誤圖示與 banner)") { it.copy(recording = RecordingPhase.RECORDING, locationService = false) },
        sc("map-rec-signal-lost", "錄製中定位訊號中斷") { it.copy(recording = RecordingPhase.RECORDING, signalLost = true, fix = FixSource.STALE) },
        sc("map-rec-notifications-off", "錄製期間通知未授予") { it.copy(recording = RecordingPhase.RECORDING, notifications = false) },
        sc("map-rec-continuing", "接續錄製中") { it.copy(recording = RecordingPhase.RECORDING, continuingPathId = SampleData.CONTINUING_TRACK_ID) },
        sc("map-rec-routes", "錄製中顯示其他路線", mapOf("frame" to "all"), recWithRoutes),
        sc("map-rec-panel", "錄製面板: 錄製中", mapOf("card" to "panel"), rec),
        sc("map-rec-panel-paused", "錄製面板: 已暫停", mapOf("card" to "panel")) { it.copy(recording = RecordingPhase.PAUSED) },
        sc("map-rec-panel-locating", "錄製面板: 定位中 (本次統計停用)", mapOf("card" to "panel")) { it.copy(recording = RecordingPhase.LOCATING) },
        sc("map-rec-resume-nopermission", "繼續錄製: 沒有定位權限, 先要求", mapOf("card" to "panel", "action" to "resume")) {
            it.copy(recording = RecordingPhase.PAUSED, locationPermission = LocationPermission.DENIED, backgroundLocation = false)
        },
        sc("map-rec-pause-confirm", "暫停錄製的確認", mapOf("card" to "panel", "dialog" to "pause"), rec),
        sc("map-rec-end", "結束錄製: 新錄製", mapOf("dialog" to "end"), rec),
        sc("map-rec-end-continuing", "結束錄製: 接續錄製 (預填原名)", mapOf("dialog" to "end")) {
            it.copy(recording = RecordingPhase.RECORDING, continuingPathId = SampleData.CONTINUING_TRACK_ID)
        },
        sc("map-rec-end-dup", "結束錄製: 名稱重複後重新顯示", mapOf("dialog" to "end-error"), rec),
        sc("map-rec-end-few", "結束錄製: 點少於 2 點 (儲存停用)", mapOf("dialog" to "end")) { it.copy(recording = RecordingPhase.LOCATING) },
        sc("map-rec-discard", "不儲存的確認: 新錄製", mapOf("dialog" to "discard"), rec),
        sc("map-rec-discard-continuing", "不儲存的確認: 接續錄製", mapOf("dialog" to "discard")) {
            it.copy(recording = RecordingPhase.RECORDING, continuingPathId = SampleData.CONTINUING_TRACK_ID)
        },
        // 導引.
        sc("map-guide-dialog", "導引對話框: 尚未導引", mapOf("dialog" to "guide"), recWithRoutes),
        sc("map-guide-dialog-guiding", "導引對話框: 導引中 (反向導引, 結束導引)", mapOf("dialog" to "guide")) {
            guiding(GuidancePhase.GUIDING)(it).copy(openedPathIds = listOf(SampleData.PHOTO_TRACK_ID, GUIDE_PLAN))
        },
        sc("map-guide-dialog-return", "導引對話框: 原路返回起點中 (反向導引停用)", mapOf("dialog" to "guide")) {
            it.copy(
                recording = RecordingPhase.RECORDING,
                openedPathIds = listOf(GUIDE_PLAN),
                guidance = GuidancePhase.GUIDING,
                guidanceTarget = MockState.RETURN_TO_START,
            )
        },
        sc("map-guide-dialog-locating", "導引對話框: 本次錄製少於 2 點 (原路返回起點停用)", mapOf("dialog" to "guide")) {
            it.copy(recording = RecordingPhase.LOCATING, openedPathIds = listOf(GUIDE_PLAN))
        },
        sc("map-guide-direction", "詢問導引方向", mapOf("dialog" to "guide-dir", "path" to "pln-nanya")) {
            it.copy(recording = RecordingPhase.RECORDING, openedPathIds = listOf("pln-nanya"))
        },
        sc("map-guiding", "導引中", mapOf("frame" to "all"), guiding(GuidancePhase.GUIDING)),
        sc("map-guiding-panel", "導引中的錄製面板", mapOf("card" to "panel"), guiding(GuidancePhase.GUIDING)),
        sc("map-guiding-paused", "導引中, 已暫停") { guiding(GuidancePhase.GUIDING)(it).copy(recording = RecordingPhase.PAUSED) },
        sc("map-off-route", "導引中而偏離路線", state = guiding(GuidancePhase.OFF_ROUTE)),
        sc("map-arrived", "導引中而已抵達", state = guiding(GuidancePhase.ARRIVED)),
        sc("map-return", "原路返回起點", mapOf("frame" to "all")) {
            it.copy(
                recording = RecordingPhase.RECORDING,
                guidance = GuidancePhase.GUIDING,
                guidanceTarget = MockState.RETURN_TO_START,
                guidanceRemainingM = 1240,
            )
        },
        // 規劃路線的編輯.
        sc("map-edit-new", "規劃: 新規劃 (沒有任何點)", mapOf("mode" to "edit", "edit" to "new", "cam" to "3400,2550,2")),
        sc("map-edit-draft", "規劃: 新規劃已有三點", mapOf("mode" to "edit", "edit" to "draft", "cam" to CAM_EMPTY)),
        sc("map-edit-on-point", "規劃: 準心落在點上 (移動此點, 移除此點)", mapOf("mode" to "edit", "edit" to "draft", "cam" to CAM_ON_POINT)),
        sc("map-edit-on-leg", "規劃: 準心落在路線上 (插入點)", mapOf("mode" to "edit", "edit" to "draft", "cam" to CAM_ON_LEG)),
        sc("map-edit-moving", "規劃: 移動一點 (確定, 取消移動)", mapOf("mode" to "edit", "edit" to "draft", "cam" to "2080,2540,1.5", "moving" to "0,1")),
        sc("map-edit-busy", "規劃: 路線計算中", mapOf("mode" to "edit", "edit" to "draft", "cam" to CAM_OTHER_ROAD, "busy" to "1")),
        sc("map-edit-existing", "規劃: 編輯既有的規劃路線", mapOf("mode" to "edit", "edit" to "pln-nanya")) { it.copy(openedPathIds = listOf("pln-nanya")) },
        sc("map-edit-import", "規劃: 編輯含匯入路段的規劃路線", mapOf("mode" to "edit", "edit" to "pln-river-import")) { it.copy(openedPathIds = listOf("pln-river-import")) },
        sc("map-edit-import-fixed", "規劃: 準心落在匯入路段兩端的點 (停用)", mapOf("mode" to "edit", "edit" to "pln-river-import", "cam" to "2790,3421,2")) {
            it.copy(openedPathIds = listOf("pln-river-import"))
        },
        sc("map-edit-import-leg", "規劃: 準心落在匯入的路段內 (插入點停用)", mapOf("mode" to "edit", "edit" to "pln-river-import", "cam" to "2940,3700,2")) {
            it.copy(openedPathIds = listOf("pln-river-import"))
        },
        sc("map-edit-fail-noroad", "規劃: 準心附近沒有步道或道路", mapOf("mode" to "edit", "edit" to "draft", "cam" to "3200,7000,2", "action" to "add")),
        sc("map-edit-fail-notfound", "規劃: 找不到路線", mapOf("mode" to "edit", "edit" to "draft", "cam" to CAM_OTHER_ROAD, "action" to "add")) {
            it.copy(routeFailure = RouteFailure.NOT_FOUND)
        },
        sc("map-edit-fail-timeout", "規劃: 計算時間過長", mapOf("mode" to "edit", "edit" to "draft", "cam" to CAM_OTHER_ROAD, "action" to "add")) {
            it.copy(routeFailure = RouteFailure.TIMEOUT)
        },
        sc("map-edit-fail-tooclose", "規劃: 移到相鄰的點旁邊", mapOf("mode" to "edit", "edit" to "draft", "cam" to "2019,2482,1.5", "moving" to "0,2", "action" to "confirm-move")),
        sc("map-edit-save", "規劃: 儲存規劃路線", mapOf("mode" to "edit", "edit" to "draft", "cam" to CAM_EMPTY, "dialog" to "plan-save")),
        sc("map-edit-save-dup", "規劃: 名稱重複", mapOf("mode" to "edit", "edit" to "draft", "cam" to CAM_EMPTY, "action" to "save-dup")),
        sc("map-edit-save-fail", "規劃: 儲存失敗", mapOf("mode" to "edit", "edit" to "draft", "cam" to CAM_EMPTY, "action" to "save")) {
            it.copy(failures = setOf(FailureKind.SAVE))
        },
        sc("map-edit-discard", "規劃: 放棄未儲存的變更", mapOf("mode" to "edit", "edit" to "draft", "cam" to CAM_EMPTY, "dialog" to "plan-discard")),
        sc("map-edit-routing-unreadable", "規劃: 路網資料無法讀取", mapOf("action" to "plan")) { it.copy(routingDataReadable = false) },
        sc("map-edit-search", "規劃: 編輯中選擇搜尋結果 (準心對準該點)", mapOf("mode" to "edit", "edit" to "draft", "action" to "pick", "place" to "牡丹山")),
        sc("map-edit-recording", "規劃: 錄製期間 (小型標示)", mapOf("mode" to "edit", "edit" to "draft", "cam" to CAM_EMPTY), rec),
        // 量測.
        sc("map-measure", "量測: 由現在位置到無耳茶壺山", mapOf("mode" to "measure", "points" to MEASURE_POINTS, "cam" to CAM_MEASURE)),
        sc("map-measure-empty", "量測: 沒有定位時從沒有任何點開始", mapOf("mode" to "measure", "cam" to "3400,2550,2")) { it.copy(fix = FixSource.NONE) },
        sc("map-measure-noroad", "量測: 現在位置附近沒有步道或道路 (不放第一點)", mapOf("mode" to "measure", "cam" to "3400,2550,2")) {
            it.copy(routeFailure = RouteFailure.NO_ROAD_NEARBY)
        },
        sc("map-measure-to-noroad", "量測到此: 該地點附近沒有步道或道路 (維持座標卡)", mapOf("card" to "coord", "at" to "3200,7000", "action" to "measure-to")),
        sc("map-measure-on-point", "量測: 準心落在點上", mapOf("mode" to "measure", "points" to MEASURE_POINTS, "cam" to "2522,3936,2")),
        sc("map-measure-busy", "量測: 量測到此的路線計算中", mapOf("mode" to "measure", "cam" to "2522,3936,3", "busy" to "1")),
        sc("map-measure-recording", "量測: 錄製期間", mapOf("mode" to "measure", "points" to MEASURE_POINTS, "cam" to CAM_MEASURE), rec),
        // 符號說明模式.
        sc("map-identify", "符號說明模式: 提示", mapOf("mode" to "identify", "cam" to "1370,2960,1")),
        sc("map-identify-card", "符號說明模式: 符號卡", mapOf("mode" to "identify", "cam" to "1290,3400,1", "symbol" to "single")),
        sc("map-identify-unknown", "符號說明模式: 未知的符號", mapOf("mode" to "identify", "cam" to "2600,2600,1", "symbol" to "unknown")),
        sc("map-identify-candidates", "符號說明模式: 候選清單", mapOf("mode" to "identify", "cam" to "1370,2960,1", "symbol" to "multi")),
        sc("map-identify-none", "符號說明模式: 沒有可查詢的符號 (限時訊息)", mapOf("mode" to "identify", "cam" to "5000,4200,1", "action" to "identify-blank")),
        sc("map-identify-recording", "符號說明模式: 錄製期間", mapOf("mode" to "identify", "cam" to "1370,2960,1"), rec),
        // 匯入 GPX.
        sc("map-import", "其他 App 開啟 GPX 檔: 匯入的名稱對話框") { it.copy(incomingGpx = true) },
        sc("map-import-dup", "匯入: 名稱重複後重新顯示", mapOf("dialog" to "import-error")),
        sc("map-import-fail", "匯入: 檔案格式錯誤") { it.copy(incomingGpx = true, importFailure = ImportFailure.INVALID) },
        sc("map-import-editing", "匯入: 編輯中收到 GPX 檔 (限時訊息)", mapOf("mode" to "edit", "edit" to "draft", "cam" to CAM_EMPTY)) { it.copy(incomingGpx = true) },
        sc("map-import-measuring", "匯入: 量測中收到 GPX 檔 (結束量測後匯入)", mapOf("mode" to "measure", "points" to MEASURE_POINTS)) { it.copy(incomingGpx = true) },
        // 未儲存的錄製與規劃.
        sc("map-unsaved-recording", "未儲存的錄製") { it.copy(recording = RecordingPhase.UNSAVED) },
        sc("map-unsaved-plan", "未儲存的規劃 (新規劃)") { it.copy(planDraftPending = true) },
        sc("map-unsaved-plan-existing", "未儲存的規劃 (編輯既有規劃路線)") { it.copy(planDraftPending = true, planDraftOriginalId = "pln-nanya") },
        sc("map-unsaved-both", "未儲存的錄製與規劃 (依序顯示)") { it.copy(recording = RecordingPhase.UNSAVED, planDraftPending = true) },
        sc("map-plan-draft-unreadable", "規劃草稿無法讀取 (限時訊息, 不顯示未儲存的規劃對話框)") { it.copy(planDraftUnreadable = true) },
        // 底圖或地圖樣式無法讀取.
        sc("map-data-unreadable", "底圖或地圖樣式在使用中無法讀取 (對話框)") { it.copy(mapDataUnreadable = true) },
        // 橫式.
        sc("map-landscape-card", "橫式: 路線卡", mapOf("frame" to SampleData.PHOTO_TRACK_ID, "card" to "route", "path" to SampleData.PHOTO_TRACK_ID)) {
            it.copy(orientation = OrientationSetting.LANDSCAPE, openedPathIds = SampleData.REAL_TRACK_IDS)
        },
        sc("map-landscape-photo-markers", "橫式: 路線卡, 顯示照片標記", mapOf("frame" to SampleData.PHOTO_TRACK_ID, "card" to "route", "path" to SampleData.PHOTO_TRACK_ID)) {
            it.copy(orientation = OrientationSetting.LANDSCAPE, openedPathIds = SampleData.REAL_TRACK_IDS, photosOn = true)
        },
        sc("map-landscape-rec-panel", "橫式: 錄製面板 (導引中)", mapOf("card" to "panel")) {
            guiding(GuidancePhase.GUIDING)(it).copy(orientation = OrientationSetting.LANDSCAPE)
        },
        sc("map-landscape-edit", "橫式: 規劃路線的編輯", mapOf("mode" to "edit", "edit" to "draft", "cam" to CAM_ON_POINT)) {
            it.copy(orientation = OrientationSetting.LANDSCAPE)
        },
        sc("map-landscape-measure", "橫式: 量測", mapOf("mode" to "measure", "points" to MEASURE_POINTS, "cam" to CAM_MEASURE)) {
            it.copy(orientation = OrientationSetting.LANDSCAPE)
        },
    )
