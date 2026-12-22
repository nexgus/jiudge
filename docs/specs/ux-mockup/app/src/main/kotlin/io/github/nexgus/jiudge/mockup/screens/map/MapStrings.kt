package io.github.nexgus.jiudge.mockup.screens.map

/**
 * 地圖畫面使用, 而 Msg 與 Labels 沒有收錄的文字. 皆取自 PES 正文的用語 (章節註明於各常數),
 * 不另行創造名稱; 標點依中文介面以全形書寫.
 */
internal object MapStrings {
    /** 座標的五種格式 (PES 表 4-5). */
    const val FMT_WGS84_DEC = "WGS84 十進位度"
    const val FMT_WGS84_DM = "WGS84 度分"
    const val FMT_WGS84_DMS = "WGS84 度分秒"
    const val FMT_TWD97 = "TWD97 二度分帶"
    const val FMT_TWD67 = "TWD67 二度分帶"

    /** 二度分帶所用的分帶 (PES §4.4: 中央經線東經 119 度或 121 度的分帶). */
    fun zone(meridian: Int) = "東經 $meridian 度分帶"

    /** 座標結果的基準 (PES §4.5). */
    const val BASIS_WGS84 = "WGS84"
    const val BASIS_TWD97 = "TWD97"
    const val BASIS_TWD67 = "TWD67"

    /** 海拔 (PES §4.2, §4.4, 表 11-4). */
    const val ELEVATION = "海拔"
    const val ELEVATION_DEM = "海拔（高程資料）"
    const val ELEVATION_GNSS = "海拔（衛星定位）"

    /** "定位資訊" 對話框的各列 (PES §4.2). */
    const val FIX_STATUS = "定位狀態"
    const val FIX_GPS = "衛星定位"
    const val FIX_NETWORK = "網路定位"
    const val FIX_STALE = "位置過舊"
    const val FIX_SERVICE_OFF = "定位功能已關閉"
    const val SATELLITES = "衛星數（使用中／可見）"
    const val SIGNAL = "平均訊號強度"
    const val SIGNAL_GOOD = "良好"
    const val SIGNAL_FAIR = "普通"
    const val SIGNAL_WEAK = "微弱"
    const val H_ACCURACY = "水平精度"
    const val V_ACCURACY = "垂直精度"
    const val SPEED = "速度"

    /** 資訊列 (PES §5.2 的總距離與總爬升, §5.3 的總距離, 累計爬升與累計下降). */
    const val TOTAL_DISTANCE = "總距離"
    const val TOTAL_ASCENT = "總爬升"
    const val ASCENT = "累計爬升"

    /** 路線卡與錄製面板的照片張數. */
    const val PHOTOS = "照片"
    const val PHOTO_UNIT = "張"
    const val DESCENT = "累計下降"

    /** 路線卡與錄製面板的數據 (PES 表 11-4, §9.6). */
    const val DISTANCE = "距離"
    const val ELAPSED = "經過時間"

    /** 符號卡的路面種類 (PES §4.6). */
    const val SURFACE = "路面"

    /** 方位 (PIS 表 6-3 地點卡的 {方位}). */
    val DIRECTIONS = listOf("北", "東北", "東", "東南", "南", "西南", "西", "西北")

    /** "設定" 與 "導引" 對話框沒有規定按鍵, 以 UX 表 8-1 的關閉鍵名稱關閉. */
    const val CLOSE = "關閉"

    /** "關於" 對話框的內容 (PES §11.4). 版本依 PES §11.9 寫為 "版本號+提交識別碼", 此為範例值. */
    const val APP_VERSION = "0.11.0+a1b2c3d"
    const val SOURCE_MAP = "地圖：魯地圖 rudymap.tw"
    const val SOURCE_MAP_DATA = "地圖資料：© OpenStreetMap contributors（ODbL）openstreetmap.org/copyright"
    const val SOURCE_ROUTING = "路網資料：BRouter brouter.de"
    const val SOURCE_ELEVATION = "高程：內政部20公尺網格數值地形模型資料，由魯地圖轉換（政府資料開放授權條款-第1版）"
    const val SOURCE_STYLE = "樣式：Elevate by Tobias Kühn（CC BY-NC-SA 3.0）"
}
