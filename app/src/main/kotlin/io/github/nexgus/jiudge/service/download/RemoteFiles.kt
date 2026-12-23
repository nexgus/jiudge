package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.JiudgeException
import java.io.DataInputStream
import java.net.HttpURLConnection
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** 網站上的一個檔案. 網站沒有回應的欄位為 null. */
internal data class RemoteFile(
    val url: String,
    val size: Long?,
    val lastModified: Long?,
    val validator: String?,
)

/** 不下載整個檔案, 只向網站查詢 (PIS §8.3, §8.4). */
internal class RemoteFiles(
    private val timeoutMs: Int = 15_000,
) {
    /** 第一個成功回應的鏡像站上的檔案. 全部失敗時拋出. */
    suspend fun head(urls: List<String>): RemoteFile =
        firstMirror(urls) { url ->
            httpRequest(url, timeoutMs, method = "HEAD") { connection ->
                RemoteFile(
                    url = url,
                    size = connection.contentLengthLong.takeIf { it >= 0 },
                    lastModified = connection.versionTime,
                    validator = connection.validator,
                )
            }
        }

    /** 壓縮檔 [remote] 中 [keep] 選取的項目解壓縮後的大小. 網站不支援 `Range` 或無法解析時為 null. */
    suspend fun unpackedSize(
        remote: RemoteFile,
        keep: (String) -> Boolean,
    ): Long? {
        val size = remote.size ?: return null
        return try {
            val start = (size - TAIL_BYTES).coerceAtLeast(0)
            val tail = range(remote.url, start, size) ?: return null
            val end = ZipDirectory.find(tail) ?: return null
            if (end.offset + end.size > size || end.size > MAX_DIRECTORY_BYTES) return null
            val directory =
                if (end.offset >= start) {
                    val from = (end.offset - start).toInt()
                    tail.copyOfRange(from, from + end.size.toInt())
                } else {
                    range(remote.url, end.offset, end.offset + end.size) ?: return null
                }
            ZipDirectory.unpackedSize(directory, keep)
        } catch (_: JiudgeException) {
            null
        }
    }

    /** [start] 至 [end] (不含) 的內容. 網站不支援 `Range` 時為 null. */
    private suspend fun range(
        url: String,
        start: Long,
        end: Long,
    ): ByteArray? =
        httpRequest(url, timeoutMs, headers = mapOf("Range" to "bytes=$start-${end - 1}")) { connection ->
            if (connection.responseCode != HttpURLConnection.HTTP_PARTIAL) return@httpRequest null
            ByteArray((end - start).toInt()).also { DataInputStream(connection.inputStream).readFully(it) }
        }

    private companion object {
        const val TAIL_BYTES = 64 * 1024L

        /** 中央目錄的上限, 避免依損毀的內容配置過大的記憶體. */
        const val MAX_DIRECTORY_BYTES = 4 * 1024 * 1024L
    }
}

/** ZIP 結尾的中央目錄. 不支援 ZIP64, 這時視為無法解析. */
internal object ZipDirectory {
    private const val END_SIGNATURE = 0x06054b50
    private const val END_BYTES = 22
    private const val ENTRY_SIGNATURE = 0x02014b50
    private const val ENTRY_BYTES = 46
    private const val ZIP64 = 0xFFFFFFFFL

    /** 中央目錄在壓縮檔中的位置. */
    class Location(
        val offset: Long,
        val size: Long,
    )

    /** 自壓縮檔的結尾 [tail] 找出中央目錄. */
    fun find(tail: ByteArray): Location? {
        val buffer = ByteBuffer.wrap(tail).order(ByteOrder.LITTLE_ENDIAN)
        val at =
            (tail.size - END_BYTES downTo 0).firstOrNull {
                buffer.getInt(it) == END_SIGNATURE && it + END_BYTES + buffer.unsignedShort(it + 20) == tail.size
            } ?: return null
        val size = buffer.unsignedInt(at + 12)
        val offset = buffer.unsignedInt(at + 16)
        return if (size == ZIP64 || offset == ZIP64) null else Location(offset, size)
    }

    /** [directory] 中 [keep] 選取的項目的未壓縮大小之和. */
    fun unpackedSize(
        directory: ByteArray,
        keep: (String) -> Boolean,
    ): Long? {
        val buffer = ByteBuffer.wrap(directory).order(ByteOrder.LITTLE_ENDIAN)
        var total = 0L
        var at = 0
        while (at < directory.size) {
            if (at + ENTRY_BYTES > directory.size || buffer.getInt(at) != ENTRY_SIGNATURE) return null
            val size = buffer.unsignedInt(at + 24)
            val nameLength = buffer.unsignedShort(at + 28)
            if (size == ZIP64 || at + ENTRY_BYTES + nameLength > directory.size) return null
            if (keep(String(directory, at + ENTRY_BYTES, nameLength, Charsets.UTF_8))) total += size
            at += ENTRY_BYTES + nameLength + buffer.unsignedShort(at + 30) + buffer.unsignedShort(at + 32)
        }
        return total
    }

    private fun ByteBuffer.unsignedShort(at: Int): Int = getShort(at).toInt() and 0xFFFF

    private fun ByteBuffer.unsignedInt(at: Int): Long = getInt(at).toLong() and 0xFFFFFFFFL
}
