package io.github.nexgus.jiudge.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings

/** 開啟 [pages] 中第一個手機具有的設定頁. 全部沒有時開啟系統設定的首頁. 連首頁也無法開啟時為 false. */
fun Context.openSettings(vararg pages: Intent): Boolean {
    for (page in listOf(*pages, Intent(Settings.ACTION_SETTINGS))) {
        try {
            startActivity(page)
            return true
        } catch (_: ActivityNotFoundException) {
            continue
        }
    }
    return false
}
