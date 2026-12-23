package io.github.nexgus.jiudge.ui

/** 畫面與通知的逐字文字 (PIS 表 6-3). */
object Messages {
    object Common {
        const val NAME_TAKEN = "已經有同名的規劃路線或錄製軌跡，請換一個名稱。"
        const val SAVE_FAILED_TITLE = "儲存失敗"
        const val OK = "確定"
        const val CANCEL = "取消"
        const val NAME_FIELD = "名稱"

        /** 沒有資料的項目. */
        const val NO_DATA = "--"

        fun saveFailedBody(reason: String): String = reason
    }

    object Permission {
        const val ALL_FILES_TITLE = "需要「所有檔案存取權」"
        const val ALL_FILES_BODY =
            "Jiudge 會把規劃路線和錄製軌跡存在「文件／Jiudge」資料夾，這樣即使解除安裝，檔案仍會保留，" +
                "重新安裝後也能直接讀取。因此需要取得「所有檔案存取權」。" +
                "Jiudge 只會讀寫這個資料夾，以及讀取錄製時拍的照片。"
        const val GO_TO_SETTINGS = "前往設定"
        const val LATER = "以後再說"
        const val NO_FILE_ACCESS = "沒有檔案存取權，無法讀寫規劃路線和錄製軌跡。"
        const val NO_PRECISE_LOCATION = "沒有精確定位的權限，無法錄製。"
        const val BACKGROUND_TITLE = "需要在背景使用定位"
        const val BACKGROUND_BODY =
            "為了在螢幕關閉或切換到其他 App 時繼續錄製，請把 Jiudge 的定位權限設為「一律允許」。" +
                "按「繼續」會開啟系統設定，設定好後回到 Jiudge 即可錄製。"
        const val CONTINUE = "繼續"
        const val NO_BACKGROUND_LOCATION = "定位權限尚未設為「一律允許」，無法錄製。"
        const val BATTERY_TITLE = "建議解除電池用量限制"
        const val BATTERY_BODY =
            "手機長時間靜止且螢幕關閉時（例如休息時），系統的省電功能可能暫停錄製，導致軌跡出現缺口。" +
                "按「前往允許」後，請在系統對話框中選擇「允許」。按「略過」仍會開始錄製。"
        const val BATTERY_ALLOW = "前往允許"
        const val SKIP = "略過"
        const val APPROXIMATE_ONLY_BANNER = "目前只允許概略位置，誤差可能達數百公尺。點此改為精確位置。"
        const val NOT_ALLOWED_BANNER = "尚未允許 Jiudge 使用定位，點此允許。"

        const val STORAGE_NAME = "檔案存取權"
        const val STORAGE_PURPOSE = "Jiudge 需要檔案存取權，才能讀寫規劃路線、錄製軌跡和照片"
        const val PRECISE_NAME = "精確定位"
        const val PRECISE_PURPOSE = "Jiudge 需要精確定位，才能顯示現在位置和錄製軌跡"
        const val BACKGROUND_NAME = "背景定位"
        const val BACKGROUND_PURPOSE = "Jiudge 需要在背景使用定位，才能在螢幕關閉或切換到其他 App 時繼續錄製"
        const val NOTIFICATIONS_NAME = "通知"
        const val NOTIFICATIONS_PURPOSE = "Jiudge 需要通知權限，才能顯示下載、錄製和製作影片的狀態"

        fun deniedTitle(permissionName: String): String = "需要$permissionName"

        fun deniedBody(purpose: String): String = "$purpose。請按「前往設定」，在 Jiudge 的權限設定中開啟。"
    }

    /** 地圖資料四項的名稱 (PES 表 3-1), 代入各訊息的項目. */
    object MapDataItem {
        const val BASEMAP = "底圖"
        const val STYLE = "地圖樣式"
        const val DEM = "高程資料"
        const val ROUTING = "路網資料"
    }

    object Download {
        const val TITLE = "下載離線地圖"
        const val CANCEL = "取消"
        const val RETRY = "重試"
        const val NOTIFICATION_TITLE = "下載地圖資料"
        const val GPX_BEFORE_READY = "地圖下載完成後，會接著匯入這個 GPX 檔。"

        const val REASON_CANNOT_CONNECT = "無法連上地圖網站，請檢查網路連線"
        const val REASON_INTERRUPTED = "下載中斷，請檢查網路連線"
        const val REASON_NO_SPACE = "儲存空間不足，請清出空間後再試"

        fun reasonServerError(code: Int): String = "地圖網站暫時無法下載（錯誤代碼 $code）"

        fun reasonCorrupted(item: String): String = "${item}下載不完整，重試時會重新下載"

        fun description(total: String): String =
            "第一次使用前，需要下載台灣地形圖、地形陰影和路線規劃資料，共約 $total。" +
                "建議使用 Wi-Fi。下載期間可以關閉螢幕或切換到其他 App。"

        fun start(total: String): String = "開始下載（約 $total）"

        /** [percent] 含百分比符號. */
        fun downloading(
            item: String,
            percent: String,
            index: Int,
            count: Int,
        ): String = "正在下載$item　$percent（第 $index／$count 項）"

        fun installing(
            item: String,
            percent: String,
            index: Int,
            count: Int,
        ): String = "正在安裝$item　$percent（第 $index／$count 項）"

        fun noSpace(
            required: String,
            available: String,
        ): String = "儲存空間不足：需要約 $required，目前只剩 $available。"

        fun failed(reason: String): String = "下載失敗：$reason。已下載的部分會保留，重試時會接續下載。"

        /** 下載與地圖更新的通知, 以及其他畫面顯示的更新進度共用. */
        fun downloading(
            item: String,
            percent: String,
        ): String = "正在下載$item（$percent）"
    }

    object MapUpdate {
        const val TITLE = "地圖更新"
        const val VERSION_UNREADABLE = "目前版本：無法讀取"
        const val CHECKING = "正在檢查是否有新版…"
        const val ALL_LATEST = "所有地圖資料都是最新版。"
        const val CHECK_FAILED = "無法連上地圖網站，請檢查網路連線。"
        const val RETRY = "重試"
        const val CLOSE = "關閉"
        const val READY = "新版地圖已下載完成。"
        const val DOWNLOADED_BANNER = "新版地圖已下載完成，點此套用。"
        const val APPLIED = "已改用新版地圖。"
        const val CANCEL = "取消"

        /** 用於對話框, 避免與關閉對話框混淆. */
        const val CANCEL_UPDATE = "取消更新"
        const val APPLY = "套用"
        const val FAILED_TITLE = "地圖更新失敗"
        const val NOTIFICATION_TITLE = "更新地圖資料"

        fun currentVersion(version: String): String = "目前版本：$version"

        fun itemLatest(item: String): String = "$item：已是最新版"

        fun itemNewer(
            item: String,
            date: String,
        ): String = "$item：有新版（$date）"

        fun itemUnknown(item: String): String = "$item：無法確認版本"

        fun itemCheckFailed(item: String): String = "$item：檢查失敗"

        fun update(size: String): String = "更新（約 $size）"

        fun redownload(size: String): String = "重新下載（約 $size）"

        fun noSpace(
            required: String,
            available: String,
        ): String = "儲存空間不足：更新需要約 $required，目前只剩 $available。"

        fun progressBanner(
            item: String,
            percent: String,
        ): String = "正在更新地圖：下載$item（$percent）"

        fun failedBody(reason: String): String = "$reason。已下載的部分會保留，重試時會接續下載。目前的地圖不受影響。"
    }

    object MapData {
        const val UNREADABLE_TITLE = "無法讀取地圖"
        const val UNREADABLE_BODY = "請重新開啟 Jiudge，再依畫面指示重新下載地圖資料。"
    }

    object Location {
        const val LOCATING = "定位中，取得位置後地圖會自動移到現在位置。"
        const val INFO_TITLE = "定位資訊"
        const val SIGNAL_GOOD = "良好"
        const val SIGNAL_FAIR = "普通"
        const val SIGNAL_WEAK = "微弱"
        const val CLOSE = "關閉"

        const val ELEVATION_DEM = "海拔（高程資料）"
        const val ELEVATION_GNSS = "海拔（衛星定位）"
        const val STATUS = "定位狀態"
        const val STATUS_SATELLITE = "衛星定位"
        const val STATUS_NETWORK = "網路定位"
        const val STATUS_STALE = "位置過舊"
        const val STATUS_SERVICE_OFF = "定位功能已關閉"
        const val SATELLITES = "衛星數（使用中／可見）"
        const val SIGNAL = "平均訊號強度"
        const val HORIZONTAL_ACCURACY = "水平精度"
        const val VERTICAL_ACCURACY = "垂直精度"
        const val SPEED = "速度"
    }

    object Search {
        const val TITLE = "搜尋地點"
        const val FIELD_HINT = "地點名稱或座標"
        const val CLOSE = "關閉"
        const val PREPARE_FAILED_BANNER = "地點搜尋準備失敗，下次開啟 Jiudge 時會再試一次。"
        const val PREPARING_COORDINATES_ONLY = "地點搜尋還在準備中，目前只能輸入座標。"
        const val FAILED_COORDINATES_ONLY = "地點搜尋無法使用，目前只能輸入座標。"
        const val EMPTY = "輸入地點名稱或座標，例如「玉山」或「23.47, 120.957」"
        const val NO_RESULT = "找不到符合的地點"
        const val TOO_MANY = "符合的地點超過 50 個，請輸入更完整的名稱。"

        fun preparingBanner(percent: String): String = "正在準備地點搜尋…$percent"

        fun distance(
            distance: String,
            direction: String,
        ): String = "距離現在位置 $distance，在${direction}方"
    }

    /** 地點類別 (PES 表 4-6) 的名稱. 索引值為地點索引中的類別代碼 (PIS §2.6). */
    val PLACE_KINDS =
        mapOf(
            "summit" to "山頭",
            "volcano" to "泥火山",
            "valley" to "谷",
            "pass" to "鞍部",
            "waterfall" to "瀑布",
            "spring" to "湧泉",
            "hot_spring" to "溫泉",
            "trailhead" to "登山口",
            "attraction" to "景點",
            "viewpoint" to "觀景點",
            "ruins" to "遺址",
        )

    object Coordinate {
        const val COPIED = "已複製座標。"

        const val WGS84_DECIMAL = "WGS84 十進位度"
        const val WGS84_DEGREE_MINUTE = "WGS84 度分"
        const val WGS84_DEGREE_MINUTE_SECOND = "WGS84 度分秒"
        const val TWD97_GRID = "TWD97 二度分帶"
        const val TWD67_GRID = "TWD67 二度分帶"

        const val DATUM_WGS84 = "WGS84"
        const val DATUM_TWD97 = "TWD97"
        const val DATUM_TWD67 = "TWD67"

        const val ELEVATION = "海拔"

        /** [meridian] 為中央經線的度數. */
        fun zone(meridian: Int): String = "東經 $meridian 度分帶"
    }

    /** 八個方位的名稱 (PES §11.9), 由正北起順時針. */
    val DIRECTIONS = listOf("北", "東北", "東", "東南", "南", "西南", "西", "西北")

    object Identify {
        const val HINT = "點一下地圖上的符號，或把符號移到中央的準心後按「查詢」。"
        const val NO_SYMBOL = "這裡沒有可查詢的符號。"
        const val CANCEL = "取消"
        const val UNKNOWN_SYMBOL = "未知的符號"
        const val SURFACE = "路面"
        const val CLOSE = "關閉"

        fun candidates(count: Int): String = "選擇符號（$count）"
    }

    /** 規劃路線的編輯與量測. */
    object Planning {
        const val NO_ROAD_NEARBY = "準心附近沒有步道或道路。"
        const val NO_ROAD_AT_START = "現在位置附近沒有步道或道路，請自行選擇起點。"
        const val NO_ROAD_AT_LOCATION = "現在位置附近沒有步道或道路，無法量測。"
        const val NO_ROAD_AT_PLACE = "這個地點附近沒有步道或道路，無法量測。"
        const val ROUTE_NOT_FOUND = "找不到通往這裡的步道或道路。"
        const val ROUTE_TIMEOUT = "路線計算太久，請在近一點的地方加點。"
        const val TOO_CLOSE = "這裡和相鄰的點太近了。"
        const val ROUTING_UNREADABLE_TITLE = "無法讀取路網資料"
        const val ROUTING_UNREADABLE_BODY = "請重新開啟 Jiudge，再依畫面指示重新下載路網資料。"

        const val ADD_POINT = "+"
        const val REMOVE_LAST = "−"
        const val MOVE_POINT = "移動此點"
        const val REMOVE_POINT = "移除此點"
        const val INSERT_POINT = "插入點"
        const val CONFIRM_MOVE = "確定"
        const val CANCEL_MOVE = "取消移動"
        const val STATS = "統計"
        const val SAVE = "儲存"
        const val CANCEL = "取消"
        const val END_MEASURE = "結束"

        const val TOTAL_DISTANCE = "總距離"
        const val TOTAL_ASCENT = "總爬升"
        const val ASCENT = "累計爬升"
        const val DESCENT = "累計下降"

        const val DISCARD_TITLE = "放棄規劃"
        const val DISCARD_BODY = "有變更尚未儲存，確定要放棄嗎？"
        const val DISCARD = "放棄"
        const val KEEP_EDITING = "繼續編輯"

        const val SAVE_TITLE = "儲存規劃路線"
        const val DRAFT_TITLE = "未儲存的規劃"
        const val DRAFT_BODY = "上次的規劃還沒有儲存，要繼續編輯嗎？"
        const val DRAFT_UNREADABLE = "上次未儲存的規劃無法讀取，已捨棄。"

        fun saved(name: String): String = "已儲存「$name」。"
    }

    /** 地圖上已開啟的路線, 路線卡與路線清單 (PES §11.4). */
    object MapRoutes {
        const val TRACK = "錄製軌跡"
        const val PLAN = "規劃路線"
        const val DISTANCE = "距離"
        const val ASCENT = "累計爬升"
        const val PHOTOS = "照片"

        const val STATS = "統計"
        const val SWITCH_PASS = "切換去回程"
        const val EDIT = "編輯"
        const val CONTINUE_RECORDING = "接續錄製"
        const val CLOSE = "關閉"

        const val LIST_TITLE = "地圖上的路線"
        const val CLOSE_ALL = "全部關閉"
        const val CHOOSE_TITLE = "選擇路線"
        const val CANCEL = "取消"
        const val SLOPE_HINT = "打開坡度開關，路線會依坡度顯示不同的顏色。"

        fun photoCount(count: Int): String = "$count 張"

        const val NO_DEM_FOR_SLOPE = "沒有高程資料，無法顯示坡度。"
        const val BUTTONS_HIDDEN = "再點一下地圖，即可恢復顯示按鍵。"
    }

    object MainMenu {
        const val PREFLIGHT = "狀態檢查"
        const val SETTINGS = "設定"
        const val MAP_UPDATE = "地圖更新"
        const val ABOUT = "關於"

        const val SETTINGS_TITLE = "設定"
        const val ORIENTATION = "畫面方向"
        const val ORIENTATION_AUTO = "自動旋轉"
        const val ORIENTATION_PORTRAIT = "直式"
        const val ORIENTATION_LANDSCAPE = "橫式"
        const val KEEP_SCREEN_ON = "錄製時螢幕保持開啟"

        const val ABOUT_TITLE = "關於 Jiudge"
        const val ABOUT_VERSION = "版本"
        const val ABOUT_MAP_VERSION = "地圖版本"
        const val ABOUT_SOURCES = "資料來源"
        const val SOURCE_MAP = "地圖：魯地圖 rudymap.tw"
        const val SOURCE_MAP_DATA = "地圖資料：© OpenStreetMap contributors（ODbL）openstreetmap.org/copyright"
        const val SOURCE_ROUTING = "路網資料：BRouter brouter.de"
        const val SOURCE_ELEVATION = "高程：內政部20公尺網格數值地形模型資料，由魯地圖轉換（政府資料開放授權條款-第1版）"
        const val SOURCE_STYLE = "樣式：Elevate by Tobias Kühn（CC BY-NC-SA 3.0）"
        const val CLOSE = "關閉"
    }

    /** 檔案管理畫面 (PES §11.5). */
    object Files {
        const val TITLE = "檔案"
        const val IMPORT = "匯入 GPX"
        const val SEARCH_HINT = "搜尋名稱"
        const val BY_ADDED = "依加入時間"
        const val BY_ACTIVITY = "依活動日期"
        const val TRACKS = "錄製軌跡"
        const val PLANS = "規劃路線"
        const val NO_TRACKS = "還沒有錄製軌跡。"
        const val NO_PLANS = "還沒有規劃路線。"
        const val NO_MATCH = "找不到符合的名稱。"
        const val IMPORTED_TAG = "匯入"
        const val RECORDING_TAG = "錄製中"
        const val ALREADY_ON_MAP = "這條軌跡正在接續錄製，已經顯示在地圖上。"

        const val STATS = "統計"
        const val CONTINUE_RECORDING = "接續錄製"
        const val RENAME = "改名"
        const val EXPORT_GPX = "匯出 GPX"
        const val SHARE_GPX = "分享 GPX"
        const val SAVE_IMAGE = "存成圖片"
        const val MAKE_VIDEO = "製作影片"
        const val DELETE = "刪除"

        const val OPEN_FAILED_TITLE = "無法開啟"
        const val RENAME_TITLE = "改名"
        const val RENAME_FAILED_TITLE = "改名失敗"
        const val DELETE_TITLE = "刪除"
        const val DELETE_ON_MAP = "它會從地圖上移除。"
        const val DELETE_PHOTOS = "它的照片也會一併刪除。"
        const val DELETE_FAILED_TITLE = "刪除失敗"

        fun location(path: String): String = "檔案位置：$path"

        fun unreadable(count: Int): String = "有 $count 個檔案無法讀取。"

        fun renamed(name: String): String = "已改名為「$name」。"

        fun deleteBody(name: String): String = "確定要刪除「$name」嗎？刪除後無法復原。"

        fun deleted(name: String): String = "已刪除「$name」。"
    }

    object Import {
        const val TITLE = "匯入 GPX"
        const val CONFIRM = "匯入"
        const val FAILED_TITLE = "無法匯入"
        const val TOO_LARGE = "檔案超過 50 MB。"
        const val INVALID = "這不是有效的 GPX 檔。"
        const val TOO_FEW_POINTS = "檔案裡的點少於 2 個。"
        const val UNREADABLE = "無法讀取這個檔案。"
        const val WHILE_EDITING = "正在編輯規劃路線，無法匯入 GPX。請先儲存或取消編輯。"

        fun imported(name: String): String = "已匯入「$name」。"
    }

    object Export {
        const val FAILED_TITLE = "匯出失敗"
        const val SHARE = "分享"

        fun saved(location: String): String = "已存到 $location。"
    }

    /** 統計畫面 (PES 第 8 章, §11.6). */
    object Stats {
        const val RECORDING_TITLE = "本次錄製"
        const val NEW_PLAN_TITLE = "新規劃"
        const val NO_DEM = "沒有高程資料，無法顯示高程剖面圖。"
        const val FAILED_TITLE = "無法計算統計資料"
        const val AXIS_DISTANCE = "距離"
        const val AXIS_TIME = "時間"

        const val GROUP_DISTANCE = "距離與高程"
        const val GROUP_TIME = "時間"
        const val GROUP_SPEED = "速度"
        const val DISTANCE = "距離"
        const val ASCENT = "累計爬升"
        const val DESCENT = "累計下降"
        const val UPHILL = "上坡里程"
        const val DOWNHILL = "下坡里程"
        const val MAX_ELEVATION = "最高海拔"
        const val MIN_ELEVATION = "最低海拔"
        const val ELEVATION_RANGE = "高低差"
        const val STARTED_AT = "開始時刻"
        const val ENDED_AT = "結束時刻"
        const val TOTAL_TIME = "總時間"
        const val MOVING_TIME = "移動時間"
        const val STILL_TIME = "靜止時間"
        const val AVERAGE_SPEED = "平均速率"
        const val MOVING_SPEED = "移動均速"
        const val MAX_SPEED = "最高速率"

        const val CURSOR_DISTANCE = "距離"
        const val CURSOR_ELEVATION = "海拔"
        const val CURSOR_SLOPE = "坡度"
        const val CURSOR_TIME = "時刻"
        const val CURSOR_ELAPSED = "經過時間"
        const val ADDED_KIND = "自行加入"

        const val ADD_PLACE = "加入地點"
        const val RENAME_PLACE = "改名"
        const val REMOVE_PLACE = "移除"
        const val ADD = "加入"
        const val RENAME_PLACE_TITLE = "地點改名"
        const val HIDDEN_PLACES = "已移除的地點"
        const val RESTORE = "恢復"
        const val CLOSE = "關閉"
        const val UNDO = "復原"
        const val PLACE_FAILED_TITLE = "無法儲存地點"

        fun placeRemoved(name: String): String = "已移除「$name」。"
    }

    object Preflight {
        const val TITLE = "狀態檢查"

        const val GROUP_REQUIRED = "必要項目"
        const val GROUP_RECOMMENDED = "建議項目"
        const val GROUP_MAP = "地圖資料"

        const val FILE_ACCESS = "檔案存取"
        const val PRECISE_LOCATION = "精確定位"
        const val BACKGROUND_LOCATION = "背景定位"
        const val NOTIFICATIONS = "通知"
        const val BATTERY = "電池用量限制"
        const val LOCATION_SERVICE = "手機的定位功能"
        const val MAP_VERSION = "地圖版本"

        const val ALLOWED = "已允許"
        const val NOT_ALLOWED = "未允許"
        const val APPROXIMATE_ONLY = "只允許概略位置"
        const val UNRESTRICTED = "已解除"
        const val RESTRICTED = "未解除（建議解除）"
        const val ON = "已開啟"
        const val OFF = "已關閉"

        const val ALLOW = "允許"
        const val UNRESTRICT = "解除"
        const val TURN_ON = "開啟"
        const val CHECK_UPDATE = "檢查更新"

        const val REQUIRED_DONE = "錄製必要的項目都已完成。"
    }

    /** 地圖畫面的按鍵列 (PES 表 11-3). */
    object Bar {
        const val RECORD = "錄製"
        const val PLAN = "規劃"
        const val MEASURE = "量測"
        const val FILES = "檔案"
        const val ROUTES = "路線"
        const val QUERY = "查詢"
        const val CANCEL = "取消"
    }

    object Cards {
        const val MEASURE_TO = "量測到此"
        const val BACK_TO_RESULTS = "回到搜尋結果"
        const val CLOSE = "關閉"
    }

    /** 無障礙名稱與朗讀的狀態 (UX 表 8-1). */
    object Accessibility {
        const val MAIN_MENU = "主選單"
        const val IDENTIFY = "符號說明"
        const val SEARCH = "搜尋地點"
        const val NORTH_UP = "地圖方向, 北方朝上"
        const val HEADING_UP = "地圖方向, 行進方向朝上"
        const val MY_LOCATION = "回到現在位置"
        const val PHOTOS = "照片"
        const val SLOPE = "坡度"
        const val MILEAGE = "里程"
        const val ADD_POINT = "加入一點"
        const val REMOVE_LAST_POINT = "移除最後一點"
        const val CLOSE = "關閉"
        const val CLEAR = "清除文字"
        const val MORE = "更多"
        const val CLOSE_CURSOR = "關閉游標"
        const val PROFILE_AXIS = "剖面圖的橫軸"
        const val CURRENT_LOCATION = "現在位置"
        const val MAP_LATEST = "已是最新版"
        const val MAP_NEWER = "有新版"
        const val ON = "開啟"
        const val OFF = "關閉"

        fun placeMark(name: String): String = "地點, $name"
    }
}
