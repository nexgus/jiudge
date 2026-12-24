package io.github.nexgus.jiudge.core.storage

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Environment
import android.provider.DocumentsContract
import java.io.File

/** 系統的檔案管理程式存取共用儲存空間的內容提供者. */
private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

/**
 * 以手機的檔案管理程式開啟共用儲存空間中的資料夾 [dir] (PIS §4.3.1).
 *
 * 沒有程式可以開啟, 或系統不允許時為 false.
 */
fun openFolder(
    activity: Activity,
    dir: File,
): Boolean {
    val id = primaryDocumentId(Environment.getExternalStorageDirectory(), dir)
    val uri = DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, id)
    return try {
        activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

/** [dir] 在 [EXTERNAL_STORAGE_AUTHORITY] 中的識別碼. [storage] 為共用儲存空間的根目錄. */
internal fun primaryDocumentId(
    storage: File,
    dir: File,
): String = "primary:${dir.relativeTo(storage).invariantSeparatorsPath}"
