package io.github.nexgus.jiudge.core.storage

import android.content.Context
import android.media.MediaScannerConnection
import java.io.File

/** 使寫入 Jiudge 資料夾的檔案在媒體資料庫與以 USB 連接的電腦上立即可見 (PIS §3.5). */
object MediaScan {
    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /** 通知 [path] 已寫入, 改名或刪除. 不等待結果, 失敗時沒有作用. 以句點開頭的檔案不通知. */
    fun notify(path: File) {
        val context = appContext ?: return
        if (path.name.startsWith(".")) return
        runCatching { MediaScannerConnection.scanFile(context, arrayOf(path.path), null, null) }
    }
}
