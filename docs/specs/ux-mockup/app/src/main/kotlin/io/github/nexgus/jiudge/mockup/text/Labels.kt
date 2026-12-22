package io.github.nexgus.jiudge.mockup.text

/**
 * PIS 表 6-3 以外, PES 規定的按鍵與項目名稱, 以及 UX 規格書表 8-1 的控制項名稱.
 * 本檔由第一階段擁有, 各畫面只讀取, 不修改.
 */
object Labels {
    /** 地圖畫面的按鍵列 (PES 表 11-3). "−" 為 U+2212. */
    object Bar {
        const val RECORD = "錄製"
        const val PLAN = "規劃"
        const val MEASURE = "量測"
        const val FILES = "檔案"
        const val ROUTES = "路線"
        const val ADD = "+"
        const val REMOVE_LAST = "−"
        const val STATS = "統計"
        const val SAVE = "儲存"
        const val CANCEL = "取消"
        const val END_MEASURE = "結束"
        const val QUERY = "查詢"
    }

    /** 下載畫面的按鍵 (PES §3.2, 表 11-2). "開始下載" 的文字見 Msg.Download.startButton. */
    object Download {
        const val CANCEL = "取消"
        const val RETRY = "重試"
    }

    /** 地圖資料的四項 (PES 表 3-1), 代入下載與地圖更新的 {項目}. */
    object MapData {
        const val BASEMAP = "底圖"
        const val STYLE = "地圖樣式"
        const val DEM = "高程資料"
        const val ROUTING = "路網資料"
        val ALL = listOf(BASEMAP, STYLE, DEM, ROUTING)
    }

    /** 檔案管理畫面 (PES §11.5, 表 11-7). */
    object Files {
        const val TITLE = "檔案"
        const val IMPORT_GPX = "匯入 GPX"
        const val TAB_TRACKS = "錄製軌跡"
        const val TAB_PLANS = "規劃路線"

        /** "更多" 選單的項目. */
        const val MENU_STATS = "統計"
        const val MENU_CONTINUE = "接續錄製"
        const val MENU_RENAME = "改名"
        const val MENU_EXPORT_GPX = "匯出 GPX"
        const val MENU_SHARE_GPX = "分享 GPX"
        const val MENU_SAVE_IMAGE = "存成圖片"
        const val MENU_MAKE_VIDEO = "製作影片"
        const val MENU_DELETE = "刪除"
    }

    /** 統計畫面 (PES §11.6). */
    object Stats {
        const val SAVE_IMAGE = "存成圖片"

        /** 剖面圖橫軸的分段按鍵 (PES §8.3). */
        const val AXIS_DISTANCE = "距離"
        const val AXIS_TIME = "時間"

        /** 游標資訊的按鍵 (PES §8.4, PIS 表 6-3), 文字按鍵, 不加圖示. */
        const val ADD_PLACE = "加入地點"
        const val RENAME_PLACE = "改名"
        const val REMOVE_PLACE = "移除"

        /** 統計畫面 "更多" 選單的項目, 以及它開啟的對話框 (PES §8.4, PIS 表 6-3). */
        const val REMOVED_PLACES = "已移除的地點"
        const val RESTORE_PLACE = "恢復"
        const val CLOSE = "關閉"
        const val GROUP_DISTANCE = "距離與高程"
        const val GROUP_TIME = "時間"
        const val GROUP_SPEED = "速度"
        const val DISTANCE = "距離"
        const val ASCENT = "累計爬升"
        const val DESCENT = "累計下降"
        const val UPHILL = "上坡里程"
        const val DOWNHILL = "下坡里程"
        const val MAX_ELE = "最高海拔"
        const val MIN_ELE = "最低海拔"
        const val RANGE = "高低差"
        const val START = "開始時刻"
        const val END = "結束時刻"
        const val TOTAL = "總時間"
        const val MOVING = "移動時間"
        const val STILL = "靜止時間"
        const val AVG = "平均速率"
        const val MOVING_AVG = "移動均速"
        const val MAX_SPEED = "最高速率"
    }

    /** 照片檢視畫面 (PES §11.7). */
    object Photo {
        const val REMOVE = "從軌跡移除"
    }

    /** 路線的種類 (PES 表 7-1), 用於路線卡, 路線清單與 "導引" 對話框的種類文字. */
    object RouteKind {
        const val TRACK = "錄製軌跡"
        const val PLAN = "規劃路線"
    }

    /** UX 規格書表 8-1 的控制項名稱 (無障礙名稱). */
    object A11y {
        const val MAIN_MENU = "主選單"
        const val IDENTIFY = "符號說明"
        const val SEARCH = "搜尋地點"
        const val ORIENTATION_NORTH_UP = "地圖方向, 北方朝上"
        const val ORIENTATION_HEADING_UP = "地圖方向, 行進方向朝上"
        const val MY_LOCATION = "回到現在位置"
        const val SLOPE = "坡度"
        const val MILEAGE = "里程"
        const val PHOTOS = "照片"
        const val CLOSE = "關閉"
        const val MORE = "更多"
        const val CLOSE_CURSOR = "關閉游標"

        /** 剖面圖橫軸的分段按鍵 (UX 表 8-1). */
        const val PROFILE_AXIS = "剖面圖的橫軸"

        /** 剖面圖上的地點標記, 代入地點的名稱 (UX 表 8-1). */
        fun placeMarker(name: String) = "地點, $name"
        const val RECORDING_STATUS = "錄製狀態, 點選開啟錄製面板"
        const val BADGE_RECORDING = "錄製中"
        const val BADGE_PAUSED = "已暫停"
        const val CURRENT_LOCATION = "現在位置"

        /** 照片標記, 代入拍攝時刻. */
        fun photoMarker(time: String) = "照片, $time"

        /** 代表數張照片的標記, 代入張數與最早一張的拍攝時刻. */
        fun photoGroup(
            count: Int,
            time: String,
        ) = "照片 $count 張, $time"

        /** "製作影片" 對話框的照片是否選取 (另行朗讀). */
        const val SELECTED = "已選取"
        const val UNSELECTED = "未選取"

        /** 開關的開啟與關閉狀態 (另行朗讀). */
        const val ON = "開啟"
        const val OFF = "關閉"
    }

    /** 失敗對話框的 {原因}. PES 未規定原因的文字, 以下為空殼代入的範例. */
    object SampleReason {
        const val STORAGE_FULL = "儲存空間已滿"
        const val FILE_DAMAGED = "檔案內容已損毀"
        const val PHOTO_STORAGE_FULL = "儲存空間不足"
    }
}
