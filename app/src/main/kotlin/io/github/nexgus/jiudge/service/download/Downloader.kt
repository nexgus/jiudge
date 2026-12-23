package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeDirs
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.SafeWrite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection

/** 位元組數的進度. 網站沒有提供大小時 [onProgress] 的 total 為 0. */
fun interface Progress {
    fun onProgress(
        done: Long,
        total: Long,
    )
}

/** 下載完成的檔案的驗證. 不合格時拋出 `FILE_CORRUPT`. */
fun interface Verifier {
    fun verify(file: File)
}

/** 下載完成的檔案的版本與大小. 網站沒有回應版本時刻時 [lastModified] 為 null. */
data class Completed(
    val lastModified: Long?,
    val size: Long,
)

/** 下載單一檔案, 可續傳並依序改用鏡像站 (PIS §2.10, §8.2). */
class Downloader(
    private val timeoutMs: Int = 30_000,
    private val retryDelayMs: Long = 5_000,
) {
    /**
     * 自 [urls] 下載到 [target] 旁的 `.part`, 通過 [verifier] 後改名為 [target], 已存在時取代.
     *
     * 下載途中連線中斷時, 先在同一個鏡像站續傳, 仍無法繼續才改用下一個.
     * 失敗與取消時保留已下載的部分, 只有 `FILE_CORRUPT` 時刪除. 有可以續傳的部分時, 先嘗試它的鏡像站,
     * 否則前面的鏡像站恢復後會捨棄已下載的部分.
     */
    suspend fun download(
        urls: List<String>,
        target: File,
        progress: Progress,
        verifier: Verifier,
    ): Completed =
        withContext(Dispatchers.IO) {
            JiudgeDirs.ensure(checkNotNull(target.absoluteFile.parentFile))
            val partial = PartialFile(target)
            val source = partial.source()
            if (source == null) partial.delete()
            firstMirror(urls.sortedByDescending { it == source?.url }) { url ->
                try {
                    val lastModified = fetchResuming(url, partial, progress)
                    verifier.verify(partial.part)
                    val size = partial.part.length()
                    SafeWrite.publish(partial.part, target)
                    partial.delete()
                    Completed(lastModified, size)
                } catch (e: JiudgeException) {
                    if (e.code == ErrorCode.FILE_CORRUPT) partial.delete()
                    throw e
                }
            }
        }

    /** 中斷後在 [url] 續傳. 連續 [MAX_RETRIES] 次沒有收到新的內容時, 拋出中斷的錯誤. */
    private suspend fun fetchResuming(
        url: String,
        partial: PartialFile,
        progress: Progress,
    ): Long? {
        var interrupted: JiudgeException? = null
        var retries = 0
        while (true) {
            val before = partial.part.length()
            try {
                return fetch(url, partial, progress)
            } catch (e: JiudgeException) {
                if (e.code == ErrorCode.NET_INTERRUPTED) {
                    interrupted = e
                } else if (interrupted == null || e.code != ErrorCode.NET_UNREACHABLE) {
                    throw e
                }
            }
            if (partial.source()?.url != url || partial.part.length() == 0L) throw checkNotNull(interrupted)
            retries = if (partial.part.length() > before) 1 else retries + 1
            if (retries > MAX_RETRIES) throw checkNotNull(interrupted)
            delay(retryDelayMs)
        }
    }

    /** 回傳檔案的版本時刻. */
    private suspend fun fetch(
        url: String,
        partial: PartialFile,
        progress: Progress,
    ): Long? {
        val validator = partial.source()?.takeIf { it.url == url }?.validator
        val have = partial.part.length()
        if (validator == null || have == 0L) return fetchWhole(url, partial, progress)
        val headers = mapOf("Range" to "bytes=$have-", "If-Range" to validator)
        val resumed =
            httpRequest(url, timeoutMs, headers = headers, accepted = setOf(RANGE_NOT_SATISFIABLE)) { connection ->
                when {
                    connection.responseCode == HttpURLConnection.HTTP_PARTIAL && connection.rangeStart() == have -> {
                        receive(connection, partial, have, progress)
                        Resumed(connection.versionTime)
                    }

                    // 檔案已改變, 網站回傳完整的檔案.
                    connection.responseCode == HttpURLConnection.HTTP_OK -> {
                        restart(url, connection, partial, progress)
                        Resumed(connection.versionTime)
                    }

                    else -> null
                }
            }
        return if (resumed != null) resumed.lastModified else fetchWhole(url, partial, progress)
    }

    private class Resumed(
        val lastModified: Long?,
    )

    private suspend fun fetchWhole(
        url: String,
        partial: PartialFile,
        progress: Progress,
    ): Long? =
        httpRequest(url, timeoutMs) { connection ->
            restart(url, connection, partial, progress)
            connection.versionTime
        }

    /** 網站已回應完整的檔案, 這時才捨棄先前下載的部分, 使無法連線時仍可續傳. */
    private suspend fun restart(
        url: String,
        connection: HttpURLConnection,
        partial: PartialFile,
        progress: Progress,
    ) {
        partial.delete()
        partial.begin(url, connection.validator)
        receive(connection, partial, 0, progress)
    }

    private suspend fun receive(
        connection: HttpURLConnection,
        partial: PartialFile,
        have: Long,
        progress: Progress,
    ) {
        val context = currentCoroutineContext()
        val length = connection.contentLengthLong
        val total = if (length >= 0) have + length else 0
        var written = have
        progress.onProgress(written, total)
        connection.inputStream.use { input ->
            writing { FileOutputStream(partial.part, have > 0) }.use { output ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    context.ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    writing { output.write(buffer, 0, count) }
                    written += count
                    progress.onProgress(written, total)
                }
                writing { output.fd.sync() }
            }
        }
        if (length >= 0 && written != total) throw JiudgeException(ErrorCode.FILE_CORRUPT)
    }

    private fun HttpURLConnection.rangeStart(): Long? =
        getHeaderField("Content-Range")
            ?.removePrefix("bytes ")
            ?.substringBefore('-')
            ?.trim()
            ?.toLongOrNull()

    /** 寫入檔案的失敗, 與讀取網路的失敗分開. */
    private inline fun <T> writing(block: () -> T): T =
        try {
            block()
        } catch (e: IOException) {
            throw SafeWrite.toJiudgeException(e)
        }

    companion object {
        private const val BUFFER_SIZE = 64 * 1024
        private const val MAX_RETRIES = 3
        private const val RANGE_NOT_SATISFIABLE = 416

        /** 下載 [remote] 為 [target] 時可以續傳的位元組數. 無法確認與網站的檔案相同時為 0. */
        internal fun resumableBytes(
            target: File,
            remote: RemoteFile,
        ): Long {
            val partial = PartialFile(target)
            val source = partial.source() ?: return 0
            return if (source.url == remote.url && source.validator == remote.validator) partial.part.length() else 0
        }
    }
}

/** [target] 已下載的部分, 以及旁邊記錄其來源的檔案 (PIS §2.10). */
private class PartialFile(
    target: File,
) {
    val part = File(target.path + ".part")
    private val meta = File(target.path + ".part.meta")

    class Source(
        val url: String,
        val validator: String,
    )

    /** 已下載的部分的來源. 沒有已下載的部分, 或無法確認其來源時為 null. */
    fun source(): Source? {
        if (!part.isFile || !meta.isFile) return null
        val lines =
            try {
                meta.readLines()
            } catch (_: IOException) {
                return null
            }
        val url = lines.getOrNull(0).orEmpty()
        val validator = lines.getOrNull(1).orEmpty()
        return if (url.isEmpty() || validator.isEmpty()) null else Source(url, validator)
    }

    /** 記錄即將寫入的部分的來源. 須早於寫入第一個位元組. */
    fun begin(
        url: String,
        validator: String?,
    ) = SafeWrite.write(meta) { it.write("$url\n${validator.orEmpty()}\n".toByteArray()) }

    fun delete() {
        part.delete()
        meta.delete()
    }
}
