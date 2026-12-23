package io.github.nexgus.jiudge.core.storage

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** 把分享的檔案交給接收的 App 讀取 (PIS §4.3.3). 可分享的位置由 res/xml/share_paths.xml 規定. */
class ShareProvider : FileProvider() {
    companion object {
        private const val AUTHORITY = "io.github.nexgus.jiudge.share"

        /** 接收的 App 用於讀取 [file] 的 URI. [file] 須位於 `{app}/share/` 或匯出子資料夾. */
        fun uriOf(
            context: Context,
            file: File,
        ): Uri = getUriForFile(context, AUTHORITY, file)
    }
}
