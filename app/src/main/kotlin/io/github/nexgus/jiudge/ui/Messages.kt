package io.github.nexgus.jiudge.ui

/** 畫面與通知的逐字文字 (PIS 表 6-3). */
object Messages {
    object Common {
        const val NAME_TAKEN = "已經有同名的規劃路線或錄製軌跡，請換一個名稱。"
        const val SAVE_FAILED_TITLE = "儲存失敗"
        const val OK = "確定"
        const val CANCEL = "取消"

        fun saveFailedBody(reason: String): String = reason
    }

    object Permission {
        const val ALL_FILES_TITLE = "需要『所有檔案存取權』"
        const val ALL_FILES_BODY =
            "Jiudge 會把規劃路線和錄製軌跡存在『文件／Jiudge』資料夾，這樣即使解除安裝，檔案仍會保留，" +
                "重新安裝後也能直接讀取。因此需要取得『所有檔案存取權』。" +
                "Jiudge 只會讀寫這個資料夾，以及讀取錄製時拍的照片。"
        const val GO_TO_SETTINGS = "前往設定"
        const val LATER = "以後再說"
        const val NO_FILE_ACCESS = "沒有檔案存取權，無法讀寫規劃路線和錄製軌跡。"
        const val NO_PRECISE_LOCATION = "沒有精確定位的權限，無法錄製。"
        const val BACKGROUND_TITLE = "需要在背景使用定位"
        const val BACKGROUND_BODY =
            "為了在螢幕關閉或切換到其他 App 時繼續錄製，請把 Jiudge 的定位權限設為『一律允許』。" +
                "按『繼續』會開啟系統設定，設定好後回到 Jiudge 即可錄製。"
        const val CONTINUE = "繼續"
        const val NO_BACKGROUND_LOCATION = "定位權限尚未設為『一律允許』，無法錄製。"
        const val BATTERY_TITLE = "建議解除電池用量限制"
        const val BATTERY_BODY =
            "手機長時間靜止且螢幕關閉時（例如休息時），系統的省電功能可能暫停錄製，導致軌跡出現缺口。" +
                "按『前往允許』後，請在系統對話框中選擇『允許』。按『略過』仍會開始錄製。"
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

        fun deniedBody(purpose: String): String = "$purpose。請按『前往設定』，在 Jiudge 的權限設定中開啟。"
    }
}
