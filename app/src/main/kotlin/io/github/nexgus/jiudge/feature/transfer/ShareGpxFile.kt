package io.github.nexgus.jiudge.feature.transfer

import android.content.ClipData
import android.content.Context
import android.content.Intent
import io.github.nexgus.jiudge.core.storage.ShareProvider
import java.io.File

/** 以 Android 的分享選單分享 [file] (PIS §4.3.3). [context] 須為 Activity. */
fun shareGpxFile(
    context: Context,
    file: File,
) {
    val uri = ShareProvider.uriOf(context, file)
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("application/gpx+xml")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // 分享選單由 ClipData 取得檔名, 並把讀取權限轉交給接收的 App.
    send.clipData = ClipData.newUri(context.contentResolver, null, uri)
    context.startActivity(Intent.createChooser(send, null))
}
