package io.github.nexgus.jiudge.mockup.state

/*
 * 全域狀態模型使用的列舉. 每個值的 label 為狀態面板上顯示的名稱, 以 PES 的用語為準.
 */

/** 深淺色 (UX 技能 H.5 的覆蓋). */
enum class ThemeMode(
    val label: String,
) {
    SYSTEM("跟隨系統"),
    LIGHT("淺色"),
    DARK("深色"),
}

/**
 * 錄製的狀態 (PES 表 9-1). 定位中為錄製中而尚未寫入第一點 (PES §9.2, 表 9-3),
 * 錄製狀態列以不同的外觀表示 (UX 表 4-2), 因此另列一個值.
 */
enum class RecordingPhase(
    val label: String,
) {
    IDLE("未錄製"),
    LOCATING("定位中"),
    RECORDING("錄製中"),
    PAUSED("已暫停"),
    UNSAVED("未儲存的錄製"),
    ;

    /** 錄製中 (含定位中): Jiudge 持續取得定位. */
    val isRecording: Boolean get() = this == LOCATING || this == RECORDING

    /** 錄製期間 (錄製中與已暫停, PES §9). */
    val isRecordingPeriod: Boolean get() = isRecording || this == PAUSED
}

/** 導引的情形 (PES §9.8). */
enum class GuidancePhase(
    val label: String,
) {
    NONE("無"),
    GUIDING("導引中"),
    OFF_ROUTE("偏離路線"),
    ARRIVED("已抵達"),
}

/**
 * 最近一次定位的來源 (PES 表 4-1). NONE 為尚未取得任何定位 (PES 表 4-2).
 * 手機的定位功能關閉時, 現在位置標記一律為位置過舊, 由 [MockState.effectiveFix] 判定.
 */
enum class FixSource(
    val label: String,
) {
    GPS("衛星定位"),
    NETWORK("網路定位"),
    STALE("位置過舊"),
    NONE("尚未取得定位"),
}

/** 位置權限 (PES 表 11-8 的精確定位). */
enum class LocationPermission(
    val label: String,
) {
    GRANTED("已允許"),
    APPROXIMATE("只允許概略位置"),
    DENIED("未允許"),
}

/** 地點索引 (PES §4.5). */
enum class PlaceIndexState(
    val label: String,
) {
    READY("可使用"),
    BUILDING("準備中"),
    FAILED("準備失敗"),
}

/** 背景中的地圖更新 (PES 表 3-3 的步驟 3 至 5). */
enum class MapUpdateProgress(
    val label: String,
) {
    NONE("未進行"),
    DOWNLOADING("下載中"),
    READY_TO_APPLY("已下載, 尚未套用"),
}

/** 下次開啟 "地圖更新" 對話框時, 檢查的結果 (PES 表 3-4 與 §3.3 的規則). */
enum class MapUpdateCheck(
    val label: String,
) {
    HAS_UPDATE("有新版"),
    UNKNOWN_ONLY("只有無法確認版本"),
    ALL_LATEST("全部最新"),
    CHECK_FAILED("檢查失敗 (無法連線)"),
    PARTIAL_FAILED("部分項目檢查失敗"),
    NO_SPACE("有新版, 空間不足"),
}

/** 下載畫面的時機 (PES 表 11-2). */
enum class DownloadPhase(
    val label: String,
) {
    NOT_STARTED("尚未開始"),
    NO_SPACE("空間不足"),
    DOWNLOADING("下載中"),
    FAILED("失敗"),
}

/** 下載失敗的原因 (PES §3.2 的五種). */
enum class DownloadFailure(
    val label: String,
) {
    CANNOT_CONNECT("無法連線"),
    SERVER_ERROR("網站回應錯誤"),
    INTERRUPTED("下載中斷"),
    CORRUPTED("檔案損毀"),
    NO_SPACE("儲存空間不足"),
}

/** 檔案管理畫面的範例資料變化. */
enum class Dataset(
    val label: String,
) {
    NORMAL("正常"),
    EMPTY("無資料"),
    WITH_UNREADABLE("有無法讀取的檔案"),
}

/** 設定的 "畫面方向" (PES §11.2). */
enum class OrientationSetting(
    val label: String,
) {
    AUTO("自動旋轉"),
    PORTRAIT("直式"),
    LANDSCAPE("橫式"),
}

/**
 * 操作失敗的模擬 (PES 第 12 章與 §11.9 中以對話框或限時訊息告知的失敗).
 * 開啟時, 對應的操作改為失敗; 名稱重複可由輸入既有名稱自然觸發, 不在此列.
 */
enum class FailureKind(
    val label: String,
) {
    SAVE("儲存失敗 (規劃路線, 結束錄製)"),
    RENAME("改名失敗"),
    DELETE("刪除失敗"),
    OPEN("無法開啟"),
    EXPORT("匯出失敗 (匯出 GPX, 分享 GPX, 存成圖片)"),
    STATS("統計計算失敗"),
    PLACE_WRITE("地點寫入失敗 (剖面圖上加入, 改名, 移除地點)"),
    VIDEO("影片製作失敗"),
    MAP_UPDATE("地圖更新失敗"),
}

/** 匯入失敗的原因 (PES §6.4); null 表示匯入成功. */
enum class ImportFailure(
    val label: String,
) {
    TOO_LARGE("檔案過大"),
    INVALID("格式錯誤"),
    TOO_FEW_POINTS("點數不足"),
    UNREADABLE("無法讀取檔案"),
    WRITE("寫入失敗"),
}

/** 路線計算的失敗 (PES §5.1); null 表示計算成功. */
enum class RouteFailure(
    val label: String,
) {
    NO_ROAD_NEARBY("準心附近沒有步道或道路"),
    NOT_FOUND("找不到路線"),
    TIMEOUT("計算時間過長"),
    TOO_CLOSE("移到相鄰的點旁邊"),
}
