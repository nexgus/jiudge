package io.github.nexgus.jiudge.mockup.text

import java.io.Serializable

/*
 * PIS 表 6-3 的全部訊息文字, 逐則照原文 (含全形標點) 寫成常數, 並以型別標明載體:
 * [Snack] 為限時訊息, [BannerText] 為 banner, [DialogText] 為對話框, [NotificationText] 為系統通知,
 * 其餘畫面上的文字為 String, 載體寫在各常數的說明中.
 * PES 以 {} 括住的部分以函數參數代入. 本檔由第一階段擁有, 各畫面只讀取, 不修改.
 *
 * 系統通知: 空殼 App 不宣告通知權限, 不發出系統通知; [NotificationText] 只為完整列出 PES 的文字.
 */

/** PIS 表 6-3 載體欄的各種載體. */
enum class Carrier(
    val label: String,
) {
    DIALOG("對話框"),
    SNACKBAR("限時"),
    BANNER("banner"),
    NOTIFICATION("通知"),
    DOWNLOAD_SCREEN("下載畫面"),
    FILE_MANAGER_SCREEN("檔案管理畫面"),
    STATS_SCREEN("統計畫面"),
    PREFLIGHT_SCREEN("狀態檢查畫面"),
    RECORDING_STATUS_BAR("錄製狀態列"),
    PLACE_CARD("地點卡"),
    SYMBOL_CARD("符號卡"),
    CARD("卡片"),
    PANEL("面板"),
    MAIN_MENU("主選單"),
    BUTTON_BAR("按鍵列"),
}

/** 限時訊息. 一般顯示 4 秒, 附按鍵 ([action]) 者顯示 8 秒 (PIS §6.9). */
data class Snack(
    val text: String,
    val action: String? = null,
) : Serializable {
    val carrier: Carrier get() = Carrier.SNACKBAR
}

/** banner 的文字與按鍵. */
data class BannerText(
    val text: String,
    val action: String? = null,
) : Serializable {
    val carrier: Carrier get() = Carrier.BANNER
}

/**
 * 對話框的文字. [confirm] 為主要或確認的按鍵, [dismiss] 為取消或次要的按鍵, [neutral] 為第三個按鍵.
 * [field] 為名稱欄的標籤.
 */
data class DialogText(
    val title: String? = null,
    val body: String? = null,
    val confirm: String? = null,
    val dismiss: String? = null,
    val neutral: String? = null,
    val field: String? = null,
) : Serializable {
    val carrier: Carrier get() = Carrier.DIALOG
}

/** 系統通知的文字. 空殼不發出系統通知. */
data class NotificationText(
    val title: String,
    val content: String? = null,
    val action: String? = null,
) {
    val carrier: Carrier get() = Carrier.NOTIFICATION
}

object Msg {
    /** 功能: 權限. */
    object Permission {
        /** 對話框: 所有檔案存取權的說明. */
        val allFilesAccess =
            DialogText(
                title = "需要「所有檔案存取權」",
                body =
                    "Jiudge 會把規劃路線和錄製軌跡存在「文件／Jiudge」資料夾，這樣即使解除安裝，檔案仍會保留，" +
                        "重新安裝後也能直接讀取。因此需要取得「所有檔案存取權」。Jiudge 只會讀寫這個資料夾，以及讀取錄製時拍的照片。",
                confirm = "前往設定",
                dismiss = "以後再說",
            )

        /** 限時: 未取得所有檔案存取權. */
        val noFileAccess = Snack("沒有檔案存取權，無法讀寫規劃路線和錄製軌跡。")

        /** 限時: 開始或繼續錄製時未取得精確定位. */
        val noPreciseLocationForRecording = Snack("沒有精確定位的權限，無法錄製。")

        /** 對話框: 背景定位的說明. */
        val backgroundLocation =
            DialogText(
                title = "需要在背景使用定位",
                body =
                    "為了在螢幕關閉或切換到其他 App 時繼續錄製，請把 Jiudge 的定位權限設為「一律允許」。" +
                        "按「繼續」會開啟系統設定，設定好後回到 Jiudge 即可錄製。",
                confirm = "繼續",
                dismiss = "取消",
            )

        /** 限時: 未取得背景定位. */
        val noBackgroundLocation = Snack("定位權限尚未設為「一律允許」，無法錄製。")

        /** 對話框: 電池用量限制的建議. */
        val batteryOptimization =
            DialogText(
                title = "建議解除電池用量限制",
                body =
                    "手機長時間靜止且螢幕關閉時（例如休息時），系統的省電功能可能暫停錄製，導致軌跡出現缺口。" +
                        "按「前往允許」後，請在系統對話框中選擇「允許」。按「略過」仍會開始錄製。",
                confirm = "前往允許",
                dismiss = "略過",
            )

        /** 對話框: 權限被拒且系統不再詢問. 代入的名稱與用途見 [Permission.Kind]. */
        fun deniedForever(
            permissionName: String,
            purpose: String,
        ) = DialogText(
            title = "需要$permissionName",
            body = "$purpose。請按「前往設定」，在 Jiudge 的權限設定中開啟。",
            confirm = "前往設定",
            dismiss = "取消",
        )

        /** banner: 只允許概略位置. */
        val approximateOnly = BannerText("目前只允許概略位置，誤差可能達數百公尺。點此改為精確位置。")

        /** banner: 未允許定位. */
        val locationNotAllowed = BannerText("尚未允許 Jiudge 使用定位，點此允許。")

        /**
         * 權限被拒且系統不再詢問時代入的 {權限名稱} 與 {權限的用途}.
         * 名稱取自 PES 表 2-2; 用途的句子為空殼代入的範例, PES 未規定其文字.
         */
        enum class Kind(
            val title: String,
            val purpose: String,
        ) {
            PRECISE_LOCATION("精確定位", "Jiudge 需要精確定位才能顯示現在位置和錄製軌跡"),
            NOTIFICATIONS("通知", "Jiudge 需要通知才能顯示下載和錄製的狀態"),
        }
    }

    /** 功能: 下載 (載體為下載畫面, 原因另用於對話框). */
    object Download {
        /** 下載畫面: 標題. */
        const val TITLE = "下載離線地圖"

        /** 下載畫面: 說明. */
        fun description(total: String) =
            "第一次使用前，需要下載台灣地形圖、地形陰影和路線規劃資料，共約 $total。建議使用 Wi-Fi。下載期間可以關閉螢幕或切換到其他 App。"

        /** 下載畫面: 開始下載的按鍵. */
        fun startButton(total: String) = "開始下載（約 $total）"

        /** 下載畫面: 下載中. [percent] 例 "42%". */
        fun downloading(
            item: String,
            percent: String,
            n: Int,
            count: Int,
        ) = "正在下載$item　$percent（第 $n／$count 項）"

        /** 下載畫面: 安裝中. */
        fun installing(
            item: String,
            percent: String,
            n: Int,
            count: Int,
        ) = "正在安裝$item　$percent（第 $n／$count 項）"

        /** 下載畫面: 空間不足. */
        fun noSpace(
            need: String,
            left: String,
        ) = "儲存空間不足：需要約 $need，目前只剩 $left。"

        /** 下載畫面: 失敗. [reason] 取自 [Reason]. */
        fun failed(reason: String) = "下載失敗：$reason。已下載的部分會保留，重試時會接續下載。"

        /** 下載畫面與對話框: 失敗的原因. 代入其他訊息的 {原因}, 因此不帶句號. */
        object Reason {
            const val CANNOT_CONNECT = "無法連上地圖網站，請檢查網路連線"

            fun serverError(code: Int) = "地圖網站暫時無法下載（錯誤代碼 $code）"

            const val INTERRUPTED = "下載中斷，請檢查網路連線"

            fun corrupted(item: String) = "${item}下載不完整，重試時會重新下載"

            const val NO_SPACE = "儲存空間不足，請清出空間後再試"
        }

        /** 通知: 下載的通知. */
        fun notification(
            item: String,
            percent: String,
        ) = NotificationText("下載地圖資料", "正在下載$item（$percent）", "取消")

        /** 限時: 地圖就緒前收到 GPX 檔. */
        val gpxBeforeReady = Snack("地圖下載完成後，會接著匯入這個 GPX 檔。")
    }

    /** 功能: 地圖更新. */
    object MapUpdate {
        /** 對話框: 標題. */
        const val TITLE = "地圖更新"

        /** 對話框: 首行的版本. */
        fun currentVersion(version: String) = "目前版本：$version"

        /** 對話框: 讀不到版本時的首行. */
        const val CURRENT_VERSION_UNREADABLE = "目前版本：無法讀取"

        /** 對話框: 檢查中. */
        const val CHECKING = "正在檢查是否有新版…"

        /** 對話框: 項目的狀態, 已是最新版. */
        fun itemLatest(item: String) = "$item：已是最新版"

        /** 對話框: 項目的狀態, 有新版. */
        fun itemNewer(
            item: String,
            date: String,
        ) = "$item：有新版（$date）"

        /** 對話框: 項目的狀態, 無法確認版本. */
        fun itemUnknown(item: String) = "$item：無法確認版本"

        /** 對話框: 項目的狀態, 檢查失敗. */
        fun itemCheckFailed(item: String) = "$item：檢查失敗"

        /** 對話框: 全部最新. */
        const val ALL_LATEST = "所有地圖資料都是最新版。"

        /** 對話框: 檢查失敗, 按鍵 "重試". */
        val checkFailed = DialogText(body = "無法連上地圖網站，請檢查網路連線。", confirm = "重試")

        /** 對話框: 更新的按鍵. */
        fun updateButton(size: String) = "更新（約 $size）"

        /** 對話框: 只有無法確認版本的項目時的按鍵. */
        fun redownloadButton(size: String) = "重新下載（約 $size）"

        /** 對話框: 關閉的按鍵. */
        const val CLOSE = "關閉"

        /** 對話框: 空間不足. */
        fun noSpace(
            need: String,
            left: String,
        ) = "儲存空間不足：更新需要約 $need，目前只剩 $left。"

        /** 對話框與狀態檢查畫面: 更新進行中. */
        fun downloading(
            item: String,
            percent: String,
        ) = "正在下載$item（$percent）"

        /** 對話框: 更新進行中的按鍵. */
        const val CANCEL_UPDATE = "取消更新"

        /** 對話框與狀態檢查畫面: 下載完成而尚未套用. */
        const val READY_NOT_APPLIED = "新版地圖已下載完成。"

        /** 對話框與狀態檢查畫面: 套用的按鍵. */
        const val APPLY = "套用"

        /** banner: 進度, 按鍵 "取消". */
        fun progress(
            item: String,
            percent: String,
        ) = BannerText("正在更新地圖：下載$item（$percent）", "取消")

        /** banner: 下載完成. */
        val downloaded = BannerText("新版地圖已下載完成，點此套用。")

        /** 限時: 已套用. */
        val applied = Snack("已改用新版地圖。")

        /** 對話框: 失敗. */
        fun failed(reason: String) =
            DialogText(
                title = "地圖更新失敗",
                body = "$reason。已下載的部分會保留，重試時會接續下載。目前的地圖不受影響。",
                confirm = "確定",
            )

        /** 通知: 更新的通知. */
        fun notification(
            item: String,
            percent: String,
        ) = NotificationText("更新地圖資料", downloading(item, percent), "取消")
    }

    /** 功能: 現在位置. */
    object Location {
        /** 限時: 按定位鍵時尚未取得定位. */
        val locating = Snack("定位中，取得位置後地圖會自動移到現在位置。")

        /** 對話框: 定位資訊. */
        val info = DialogText(title = "定位資訊", confirm = "關閉")
    }

    /** 功能: 地點搜尋. */
    object Search {
        /** banner: 準備地點搜尋. [percent] 例 "37%". */
        fun preparing(percent: String) = BannerText("正在準備地點搜尋…$percent")

        /** banner: 準備失敗. */
        val prepareFailed = BannerText("地點搜尋準備失敗，下次開啟 Jiudge 時會再試一次。")

        /** 對話框 (搜尋對話框內): 準備中而輸入不是座標. */
        const val NOT_READY_COORDINATES_ONLY = "地點搜尋還在準備中，目前只能輸入座標。"

        /** 對話框 (搜尋對話框內): 準備失敗而輸入不是座標. */
        const val FAILED_COORDINATES_ONLY = "地點搜尋無法使用，目前只能輸入座標。"

        /** 對話框: 搜尋地點. [DialogText.field] 為輸入欄的提示. */
        val dialog = DialogText(title = "搜尋地點", field = "地點名稱或座標", dismiss = "關閉")

        /** 對話框: 輸入欄空白. */
        const val EMPTY_HINT = "輸入地點名稱或座標，例如「玉山」或「23.47, 120.957」"

        /** 對話框: 沒有結果. */
        const val NO_RESULT = "找不到符合的地點"

        /** 對話框: 超過 50 個結果. */
        const val TOO_MANY = "符合的地點超過 50 個，請輸入更完整的名稱。"

        /** 地點卡: 與現在位置的距離與方位. */
        fun placeCardDistance(
            distance: String,
            direction: String,
        ) = "距離現在位置 $distance，在${direction}方"
    }

    /** 功能: 座標. */
    object Coordinate {
        /** 限時: 座標已複製. */
        val copied = Snack("已複製座標。")
    }

    /** 功能: 符號說明. */
    object Identify {
        /** banner: 符號說明模式的提示. */
        val hint = BannerText("點一下地圖上的符號，或把符號移到中央的準心後按「查詢」。")

        /** 限時: 沒有符號. */
        val noSymbol = Snack("這裡沒有可查詢的符號。")

        /** 對話框: 候選清單. */
        fun candidates(count: Int) = DialogText(title = "選擇符號（$count）", dismiss = "取消")

        /** 符號卡: 沒有中文名稱. */
        const val UNKNOWN_SYMBOL = "未知的符號"

        /** 符號卡: 按鍵. */
        const val CLOSE = "關閉"
    }

    /** 功能: 規劃與量測. */
    object Routing {
        /** 限時: 準心附近沒有步道或道路. */
        val noRoadNearby = Snack("準心附近沒有步道或道路。")

        /** 限時: 按 "量測" 時, 現在位置附近沒有步道或道路. */
        val measureStartNoRoad = Snack("現在位置附近沒有步道或道路，請自行選擇起點。")

        /** 限時: 按 "量測到此" 時, 現在位置附近沒有步道或道路. */
        val measureToHereNoRoad = Snack("現在位置附近沒有步道或道路，無法量測。")

        /** 限時: 按 "量測到此" 時, 該地點附近沒有步道或道路. */
        val measureToPlaceNoRoad = Snack("這個地點附近沒有步道或道路，無法量測。")

        /** 限時: 找不到路線. */
        val notFound = Snack("找不到通往這裡的步道或道路。")

        /** 限時: 計算時間過長. */
        val timeout = Snack("路線計算太久，請在近一點的地方加點。")

        /** 限時: 移到相鄰的點旁邊. */
        val tooClose = Snack("這裡和相鄰的點太近了。")

        /** 對話框: 路網資料無法讀取. */
        val routingDataUnreadable =
            DialogText(
                title = "無法讀取路網資料",
                body = "請重新開啟 Jiudge，再依畫面指示重新下載路網資料。",
                confirm = "確定",
            )

        /** 按鍵列: 依準心改變的按鍵. */
        const val MOVE_POINT = "移動此點"
        const val REMOVE_POINT = "移除此點"
        const val INSERT_POINT = "插入點"
        const val CONFIRM_MOVE = "確定"
        const val CANCEL_MOVE = "取消移動"
    }

    /** 功能: 地圖資料. */
    object MapData {
        /** 對話框: 底圖或地圖樣式在使用中無法讀取. */
        val mapUnreadable =
            DialogText(
                title = "無法讀取地圖",
                body = "請重新開啟 Jiudge，再依畫面指示重新下載地圖資料。",
                confirm = "確定",
            )
    }

    /** 功能: 規劃. */
    object Plan {
        /** 對話框: 放棄未儲存的變更. [DialogText.confirm] "放棄" 為危險操作. */
        val discardChanges =
            DialogText(title = "放棄規劃", body = "有變更尚未儲存，確定要放棄嗎？", confirm = "放棄", dismiss = "繼續編輯")

        /** 對話框: 儲存對話框. */
        val saveDialog = DialogText(title = "儲存規劃路線", field = "名稱", confirm = "儲存", dismiss = "取消")

        /** 限時: 已儲存. */
        fun saved(name: String) = Snack("已儲存「$name」。")

        /** 限時: 規劃草稿無法讀取. */
        val draftUnreadable = Snack("上次未儲存的規劃無法讀取，已捨棄。")

        /** 對話框: 未儲存的規劃. [DialogText.confirm] "繼續編輯" 為主要操作. */
        val unsavedPlan =
            DialogText(title = "未儲存的規劃", body = "上次的規劃還沒有儲存，要繼續編輯嗎？", confirm = "繼續編輯", dismiss = "放棄")
    }

    /** 功能: 共通. */
    object Common {
        /** 名稱欄下方: 名稱重複. */
        const val DUPLICATE_NAME = "已經有同名的規劃路線或錄製軌跡，請換一個名稱。"

        /** 對話框: 儲存失敗. */
        fun saveFailed(reason: String) = DialogText(title = "儲存失敗", body = reason, confirm = "確定")
    }

    /** 功能: 地圖上的路線. */
    object MapRoutes {
        /** 限時: 沒有高程資料而開啟坡度. */
        val noDemForSlope = Snack("沒有高程資料，無法顯示坡度。")

        /** 限時: 第一次開啟路線時的坡度提示. */
        val slopeTip = Snack("打開坡度開關，路線會依坡度顯示不同的顏色。")

        /** 限時: 第一次隱藏按鍵. */
        val firstHide = Snack("再點一下地圖，即可恢復顯示按鍵。")

        /** 對話框: 點選處有數條路線. */
        val chooseRoute = DialogText(title = "選擇路線", dismiss = "取消")

        /** 面板: 路線清單的標題. */
        const val ROUTE_LIST_TITLE = "地圖上的路線"

        /** 面板: 路線清單的末列. */
        const val CLOSE_ALL = "全部關閉"
    }

    /** 功能: 管理 (檔案管理畫面). */
    object Manage {
        /** 檔案管理畫面: 檔案位置. */
        const val FILE_LOCATION = "檔案位置：文件／Jiudge"

        /** 檔案管理畫面: 無法讀取的檔案. */
        fun unreadable(count: Int) = "有 $count 個檔案無法讀取。"

        /** 檔案管理畫面: 搜尋欄的提示. */
        const val SEARCH_HINT = "搜尋名稱"

        /** 檔案管理畫面: 排序的選項. */
        const val SORT_BY_ADDED = "依加入時間"
        const val SORT_BY_ACTIVITY = "依活動日期"

        /** 檔案管理畫面: 清單沒有項目. */
        const val NO_TRACKS = "還沒有錄製軌跡。"
        const val NO_PLANS = "還沒有規劃路線。"
        const val NO_MATCH = "找不到符合的名稱。"

        /** 檔案管理畫面: 列的註明. */
        const val TAG_IMPORTED = "匯入"
        const val TAG_RECORDING = "錄製中"

        /** 限時: 點選接續錄製中的列. */
        val continuingRowTapped = Snack("這條軌跡正在接續錄製，已經顯示在地圖上。")

        /** 對話框: 開啟失敗. */
        fun openFailed(reason: String) = DialogText(title = "無法開啟", body = reason, confirm = "確定")

        /** 對話框: 改名對話框. */
        val renameDialog = DialogText(title = "改名", field = "名稱", confirm = "確定", dismiss = "取消")

        /** 限時: 已改名. */
        fun renamed(name: String) = Snack("已改名為「$name」。")

        /** 對話框: 改名失敗. */
        fun renameFailed(reason: String) = DialogText(title = "改名失敗", body = reason, confirm = "確定")

        /** 對話框: 刪除的確認. [opened] 為已開啟者, [hasPhotos] 為有照片的錄製軌跡. "刪除" 為危險操作. */
        fun deleteConfirm(
            name: String,
            opened: Boolean,
            hasPhotos: Boolean,
        ) = DialogText(
            title = "刪除",
            body =
                "確定要刪除「$name」嗎？刪除後無法復原。" +
                    (if (opened) "它會從地圖上移除。" else "") +
                    (if (hasPhotos) "它的照片也會一併刪除。" else ""),
            confirm = "刪除",
            dismiss = "取消",
        )

        /** 限時: 已刪除. */
        fun deleted(name: String) = Snack("已刪除「$name」。")

        /** 對話框: 刪除失敗. */
        fun deleteFailed(reason: String) = DialogText(title = "刪除失敗", body = reason, confirm = "確定")
    }

    /** 功能: 匯入. */
    object Import {
        /** 對話框: 名稱對話框. */
        val nameDialog = DialogText(title = "匯入 GPX", field = "名稱", confirm = "匯入", dismiss = "取消")

        /** 限時: 已匯入. */
        fun imported(name: String) = Snack("已匯入「$name」。")

        /** 對話框: 匯入失敗. [reason] 取自 [Reason] 或寫入失敗的原因. */
        fun failed(reason: String) = DialogText(title = "無法匯入", body = reason, confirm = "確定")

        /** 匯入失敗的原因. */
        object Reason {
            const val TOO_LARGE = "檔案超過 50 MB。"
            const val INVALID = "這不是有效的 GPX 檔。"
            const val TOO_FEW_POINTS = "檔案裡的點少於 2 個。"
            const val UNREADABLE = "無法讀取這個檔案。"
        }

        /** 限時: 編輯中收到 GPX 檔. */
        val whileEditing = Snack("正在編輯規劃路線，無法匯入 GPX。請先儲存或取消編輯。")
    }

    /** 功能: 統計. */
    object Stats {
        /** 統計畫面: 本次錄製的標題. */
        const val TITLE_CURRENT_RECORDING = "本次錄製"

        /** 統計畫面: 新規劃的標題. */
        const val TITLE_NEW_PLAN = "新規劃"

        /** 統計畫面: 沒有高程資料. */
        const val NO_DEM = "沒有高程資料，無法顯示高程剖面圖。"

        /** 對話框: 計算失敗. */
        fun calcFailed(reason: String) = DialogText(title = "無法計算統計資料", body = reason, confirm = "確定")

        /** 對話框: 加入地點 (PES §8.4). */
        val addPlace = DialogText(title = "加入地點", field = "名稱", confirm = "加入", dismiss = "取消")

        /** 對話框: 地點改名 (PES §8.4). */
        val renamePlace = DialogText(title = "地點改名", field = "名稱", confirm = "確定", dismiss = "取消")

        /** 限時: 已移除地點, 附 "復原" 鍵 (PES §8.4). */
        fun placeRemoved(name: String) = Snack("已移除「$name」。", action = "復原")

        /** 對話框: 地點寫入失敗. */
        fun placeWriteFailed(reason: String) = DialogText(title = "無法儲存地點", body = reason, confirm = "確定")
    }

    /** 功能: 錄製. */
    object Recording {
        /** 錄製狀態列: 錄製的狀態. */
        const val STATUS_RECORDING = "錄製中"
        const val STATUS_PAUSED = "已暫停"

        fun statusLocating(accuracyM: Int) = "定位中（精度 $accuracyM 公尺）"

        const val STATUS_LOCATING = "定位中"

        /** 錄製狀態列: 錄製的資訊 (三項以全形空白分隔). */
        fun info(
            distance: String,
            elapsed: String,
            ascent: String,
        ) = "$distance　$elapsed　爬升 $ascent"

        /** 錄製狀態列: 導引中的剩餘距離. */
        fun remaining(distance: String) = "剩餘 $distance"

        /** 錄製狀態列: 偏離時的距離. */
        fun offRoute(distance: String) = "偏離路線 $distance"

        /** 錄製狀態列: 抵達時取代剩餘距離. */
        const val ARRIVED = "已抵達"

        /** 錄製狀態列: 爬升的前綴. */
        const val ASCENT_PREFIX = "爬升"

        /** 對話框: 接續錄製的確認. */
        fun continueConfirm(name: String) =
            DialogText(
                title = "接續錄製",
                body = "新的軌跡會接在「$name」的最後面，儲存後會取代原本的檔案。",
                confirm = "開始接續",
                dismiss = "取消",
            )

        /** 對話框: 暫停的確認. */
        val pauseConfirm = DialogText(title = "暫停錄製", body = "暫停期間不會記錄位置。", confirm = "暫停", dismiss = "取消")

        /** 對話框: 結束錄製. [DialogText.neutral] 為 "不儲存". */
        val endDialog =
            DialogText(title = "結束錄製", field = "名稱", confirm = "儲存", neutral = "不儲存", dismiss = "取消")

        /** 限時: 已儲存. */
        fun saved(name: String) = Snack("已儲存「$name」。")

        /** 對話框: 不儲存的確認, 新錄製. "不儲存" 為危險操作. */
        val discardNew =
            DialogText(
                title = "不儲存這次錄製",
                body = "這次錄製的軌跡和照片都會刪除，而且無法復原。",
                confirm = "不儲存",
                dismiss = "取消",
            )

        /** 對話框: 不儲存的確認, 接續錄製. */
        fun discardContinuing(name: String) =
            DialogText(
                title = "不儲存這次錄製",
                body = "這次新增的軌跡和照片會刪除，「$name」原本的內容不受影響。",
                confirm = "不儲存",
                dismiss = "取消",
            )

        /** 對話框: 未儲存的錄製. */
        fun unsaved(
            startTime: String,
            distance: String,
        ) = DialogText(
            title = "有尚未儲存的錄製",
            body = "上次的錄製（${startTime}開始，已走 $distance）還沒有儲存。",
            confirm = "繼續錄製",
            dismiss = "結束錄製",
        )

        /** 通知: 錄製的通知. [remaining] 為錄製中且導引中的剩餘距離. */
        fun notification(
            paused: Boolean,
            elapsed: String,
            distance: String,
            remaining: String? = null,
        ) = NotificationText(
            title = if (paused) "已暫停" else "錄製中",
            content = "$elapsed・$distance" + (if (remaining != null) "・剩餘 $remaining" else ""),
            action = if (paused) "繼續錄製" else null,
        )

        /** banner: 定位功能關閉. */
        val locationOff = BannerText("手機的定位功能已關閉，目前無法記錄位置。點此開啟。")

        /** 通知: 定位功能關閉時錄製通知的內容. */
        const val LOCATION_OFF_NOTIFICATION = "定位功能已關閉"

        /** banner: 定位訊號中斷. */
        fun signalLost(minutes: Int) = BannerText("已經 $minutes 分鐘收不到定位訊號。")

        /** 通知: 定位訊號中斷時錄製通知的內容. */
        fun signalLostNotification(minutes: Int) = "$minutes 分鐘收不到定位訊號"

        /** 通知: 異常通知. */
        val anomalyLocationOff = NotificationText("錄製異常", "手機的定位功能已關閉")
        val anomalySignalLost = NotificationText("錄製異常", "已經 5 分鐘收不到定位訊號")
        val anomalyWriteFailed = NotificationText("錄製異常", "無法寫入軌跡，錄製已暫停")

        /** banner: 通知未授予. */
        val notificationsOff = BannerText("通知已關閉，螢幕關閉時無法得知錄製狀態。點此開啟通知。")

        /** 對話框: 寫入失敗. */
        fun writeFailed(reason: String) =
            DialogText(
                title = "錄製已暫停",
                body = "無法寫入軌跡（$reason），錄製已暫停。已記錄的位置都已保存。",
                confirm = "確定",
            )
    }

    /** 功能: 導引. */
    object Guidance {
        /** 對話框: 選擇導引的對象. */
        const val DIALOG_TITLE = "導引"
        const val RETURN_TO_START = "原路返回起點"
        const val REVERSE = "反向導引"
        const val END = "結束導引"
        const val CURRENT_SUFFIX = "（導引中）"
        const val OFF_ROUTE_ALERT = "偏離時提醒"

        /** 對話框: 詢問導引方向. */
        fun directionAsk(name: String) =
            DialogText(
                title = "導引方向",
                body = "現在位置比較靠近「$name」的終點，要從終點往起點導引嗎？",
                confirm = "反向導引",
                dismiss = "依原方向",
            )

        /** 通知: 偏離通知. */
        fun offRouteNotification(
            name: String,
            distance: String,
        ) = NotificationText("偏離路線", "已偏離「$name」$distance")

        /** 通知: 回到路線. */
        fun backOnRouteNotification(name: String) = NotificationText("已回到路線上", name)

        /** 通知中原路返回起點的路線名稱 (PES §9.8). */
        const val RETURN_NAME_IN_NOTIFICATION = "原路返回"

        /** 限時: 導引因其他原因結束. */
        val ended = Snack("導引已結束。")
    }

    /** 功能: 照片. */
    object Photo {
        /** 限時: 照片未能加入. */
        fun notAdded(
            count: Int,
            reason: String,
        ) = Snack("有 $count 張照片沒有加入軌跡（$reason）。")

        /** 對話框: 移除的確認. "移除" 為危險操作. */
        val removeConfirm =
            DialogText(
                title = "移除照片",
                body = "要把這張照片從軌跡中移除嗎？相簿裡的原始照片不受影響。",
                confirm = "移除",
                dismiss = "取消",
            )
    }

    /** 功能: 匯出. */
    object Export {
        /** 限時: 已匯出. 存成圖片時 [withShare] 為 true, 另有按鍵 "分享". */
        fun exported(
            location: String,
            withShare: Boolean = false,
        ) = Snack("已存到 $location。", if (withShare) "分享" else null)

        /** 對話框: 匯出失敗. */
        fun failed(reason: String) = DialogText(title = "匯出失敗", body = reason, confirm = "確定")
    }

    /** 功能: 影片. */
    object Video {
        /** 對話框: 設定長度與選擇照片. */
        const val CHOOSE_TITLE = "製作影片"
        const val LENGTH = "影片長度"

        fun seconds(value: Int) = "$value 秒"

        const val CHOOSE_GUIDE = "選擇要放進影片的照片。"
        const val SELECT_ALL = "全選"
        const val SELECT_NONE = "全部不選"
        const val START = "開始製作"
        const val CANCEL = "取消"

        /** 對話框: 已選取的張數與加上照片後的影片全長. */
        fun chosen(
            count: Int,
            total: Int,
            length: String,
        ) = "已選 $count／$total 張，加上照片後全長 $length"

        /** 限時: 開始製作. */
        val started = Snack("已開始製作影片，進度顯示在地圖上方。")

        /** banner: 製作中, 按鍵 "取消". */
        fun making(percent: String) = BannerText("正在製作影片…$percent", "取消")

        /** 通知: 製作中. */
        fun makingNotification(percent: String) = NotificationText("製作影片", percent)

        /** 通知: 製作完成. */
        fun doneNotification(location: String) = NotificationText("影片已完成", location)

        /** 限時: 製作完成, 按鍵 "分享". */
        fun done(location: String) = Snack("影片已存到 $location。", "分享")

        /** 通知: 製作失敗. */
        val failedNotification = NotificationText("影片製作失敗")

        /** 對話框: 製作失敗. */
        fun failed(reason: String) = DialogText(title = "影片製作失敗", body = reason, confirm = "確定")
    }

    /** 功能: 主選單. */
    object MainMenu {
        /** 主選單: 項目. */
        const val PREFLIGHT = "狀態檢查"
        const val SETTINGS = "設定"
        const val MAP_UPDATE = "地圖更新"
        const val ABOUT = "關於"

        /** 對話框: 設定. */
        const val SETTINGS_TITLE = "設定"
        const val ORIENTATION = "畫面方向"
        const val ORIENTATION_AUTO = "自動旋轉"
        const val ORIENTATION_PORTRAIT = "直式"
        const val ORIENTATION_LANDSCAPE = "橫式"
        const val KEEP_SCREEN_ON = "錄製時螢幕保持開啟"

        /** 對話框: 關於. */
        const val ABOUT_TITLE = "關於 Jiudge"
        const val ABOUT_VERSION = "版本"
        const val ABOUT_MAP_VERSION = "地圖版本"
        const val ABOUT_SOURCES = "資料來源"
        const val ABOUT_CLOSE = "關閉"
    }

    /** 功能: 狀態檢查 (狀態檢查畫面). */
    object Preflight {
        const val TITLE = "狀態檢查"

        /** 項目. */
        const val ITEM_FILE_ACCESS = "檔案存取"
        const val ITEM_PRECISE_LOCATION = "精確定位"
        const val ITEM_BACKGROUND_LOCATION = "背景定位"
        const val ITEM_NOTIFICATIONS = "通知"
        const val ITEM_BATTERY = "電池用量限制"
        const val ITEM_LOCATION_SERVICE = "手機的定位功能"
        const val ITEM_MAP_VERSION = "地圖版本"

        /** 項目的狀態. */
        const val ALLOWED = "已允許"
        const val NOT_ALLOWED = "未允許"
        const val APPROXIMATE_ONLY = "只允許概略位置"
        const val UNRESTRICTED = "已解除"
        const val RESTRICTED = "未解除（建議解除）"
        const val ON = "已開啟"
        const val OFF = "已關閉"

        /** 項目的按鍵. */
        const val BTN_ALLOW = "允許"
        const val BTN_UNRESTRICT = "解除"
        const val BTN_TURN_ON = "開啟"
        const val BTN_CHECK_UPDATE = "檢查更新"
        const val BTN_CANCEL_UPDATE = "取消"

        /** 必要項目已完成. */
        const val REQUIRED_DONE = "錄製必要的項目都已完成。"
    }

    /** 功能: 卡片與面板的按鍵. */
    object Cards {
        /** 卡片: 路線卡. */
        const val ROUTE_STATS = "統計"
        const val ROUTE_SWAP = "切換去回程"
        const val ROUTE_GUIDE = "導引"
        const val ROUTE_EDIT = "編輯"
        const val ROUTE_CONTINUE = "接續錄製"
        const val ROUTE_CLOSE = "關閉"

        /** 面板: 錄製面板. */
        const val REC_PAUSE = "暫停"
        const val REC_RESUME = "繼續錄製"
        const val REC_END = "結束"
        const val REC_GUIDE = "導引"
        const val REC_STATS = "本次統計"

        /** 卡片: 地點卡. */
        const val PLACE_MEASURE = "量測到此"
        const val PLACE_BACK_TO_RESULTS = "回到搜尋結果"
        const val PLACE_CLOSE = "關閉"

        /** 卡片: 座標卡. */
        const val COORD_MEASURE = "量測到此"
        const val COORD_CLOSE = "關閉"
    }
}
