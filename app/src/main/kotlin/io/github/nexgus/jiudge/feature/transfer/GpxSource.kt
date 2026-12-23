package io.github.nexgus.jiudge.feature.transfer

import android.content.ContentResolver
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.IntentCompat
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

/** 匯入的檔案大小的上限 (PES §6.4), 位元組. */
internal const val MAX_GPX_BYTES = 50L * 1024 * 1024

/** 待匯入的 GPX 檔. 皆會讀取來源, 不可在主執行緒呼叫. */
interface GpxSource {
    /** 來源提供的檔名. 沒有提供時為 null. */
    fun displayName(): String?

    /** 位元組數. 來源沒有提供時為 null. */
    fun size(): Long?

    fun open(): InputStream
}

/** 檔案挑選器或其他 App 提供的 [uri]. */
class UriGpxSource(
    private val resolver: ContentResolver,
    private val uri: Uri,
) : GpxSource {
    override fun displayName(): String? =
        query(OpenableColumns.DISPLAY_NAME) { getString(it) }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.endsWith(".gpx", ignoreCase = true) }

    override fun size(): Long? = query(OpenableColumns.SIZE) { getLong(it) }

    override fun open(): InputStream = resolver.openInputStream(uri) ?: throw IOException("no content")

    private fun <T : Any> query(
        column: String,
        read: Cursor.(Int) -> T?,
    ): T? =
        try {
            resolver.query(uri, arrayOf(column), null, null, null)?.use {
                if (it.moveToFirst() && !it.isNull(0)) it.read(0) else null
            }
        } catch (_: RuntimeException) {
            // 來源 App 的內容提供者不一定支援查詢, 而它的例外會原樣傳來.
            null
        }
}

/** 其他 App 以開啟或分享傳來的 GPX 檔 (PIS 表 4-5). 不是這類 intent 時為 null. */
fun gpxUriOf(intent: Intent): Uri? =
    when {
        // 由最近使用的 App 清單返回時, 系統重送上次的 intent, 該檔案已處理過.
        intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0 -> null
        intent.action == Intent.ACTION_VIEW -> intent.data
        intent.action == Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        else -> null
    }

/**
 * 開啟來源供讀取, 超過 [MAX_GPX_BYTES] 時為 `FILE_TOO_LARGE`, 無法開啟或讀取時為 `SOURCE_UNREADABLE`.
 * [ensureActive] 於每次讀取時呼叫, 使取消後不再繼續讀取.
 */
internal fun GpxSource.openLimited(ensureActive: () -> Unit): InputStream {
    val size = size()
    if (size != null && size > MAX_GPX_BYTES) throw JiudgeException(ErrorCode.FILE_TOO_LARGE)
    return LimitedStream(readable { open() }, ensureActive)
}

/** 來源 App 的例外不限於 [IOException], 例如讀取權限已收回時為 SecurityException. */
private inline fun <T> readable(read: () -> T): T =
    try {
        read()
    } catch (e: IOException) {
        throw JiudgeException(ErrorCode.SOURCE_UNREADABLE, e)
    } catch (e: RuntimeException) {
        throw JiudgeException(ErrorCode.SOURCE_UNREADABLE, e)
    }

private class LimitedStream(
    input: InputStream,
    private val ensureActive: () -> Unit,
) : FilterInputStream(input) {
    private var count = 0L

    override fun read(): Int {
        ensureActive()
        return readable { super.read() }.also { if (it >= 0) counted(1) }
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        ensureActive()
        return readable { super.read(buffer, offset, length) }.also { if (it > 0) counted(it) }
    }

    private fun counted(read: Int) {
        count += read
        if (count > MAX_GPX_BYTES) throw JiudgeException(ErrorCode.FILE_TOO_LARGE)
    }
}

/** 副本與以檔案存放的來源. */
internal class FileGpxSource(
    private val file: File,
    private val name: String?,
) : GpxSource {
    override fun displayName(): String? = name

    override fun size(): Long = file.length()

    override fun open(): InputStream = file.inputStream()
}
