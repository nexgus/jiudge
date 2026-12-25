package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.paths.TraceCodec
import io.github.nexgus.jiudge.core.paths.TraceCodec.Header
import io.github.nexgus.jiudge.core.paths.TraceCodec.Parsed
import io.github.nexgus.jiudge.core.paths.TraceCodec.Record
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.SafeWrite
import io.github.nexgus.jiudge.core.storage.deleteFile
import java.io.IOException
import java.io.RandomAccessFile

/**
 * 錄製暫存檔的唯一讀寫者 (PIS §2.2). 寫入失敗時拋出 [JiudgeException].
 *
 * 寫入失敗的紀錄保留於記憶體, 下一次寫入時先行重寫.
 *
 * @param write 在檔案目前的位置寫入並同步. 供測試模擬寫入失敗.
 */
class RecordingJournal internal constructor(
    private val write: (RandomAccessFile, ByteArray) -> Unit,
) {
    constructor() : this({ file, bytes ->
        file.write(bytes)
        file.fd.sync()
    })

    /** [restore] 的結果. */
    sealed interface Restored {
        /** 沒有須恢復的錄製. */
        data object Nothing : Restored

        /** 無法讀取, 已改名保留. */
        data object Broken : Restored

        /**
         * 儲存已完成, 只差刪除錄製暫存檔. [file] 為儲存後的檔案.
         *
         * @property source 接續錄製的原檔, 為先前保存的指稱. 沒有原檔, 或儲存時已取代原檔時為 null.
         * @property createdAt 原檔的加入時間.
         */
        data class Saved(
            val source: String?,
            val createdAt: Long?,
            val file: String,
        ) : Restored

        /** 檔頭的 `startedAt` 必有值. */
        data class Unfinished(
            val content: Parsed,
        ) : Restored
    }

    private val unwritten = mutableListOf<Record>()
    private var startedAt: Long? = null
    private var file: RandomAccessFile? = null

    // 已確實寫入的長度. 其後的內容屬於失敗的寫入, 下一次寫入時截去.
    private var length = 0L

    /** 以 [records] 建立新的錄製暫存檔, 取代既有者. */
    fun create(
        header: Header,
        records: List<Record>,
    ) {
        close()
        SafeWrite.write(AppPaths.journal) { TraceCodec.write(it.bufferedWriter(), header, records) }
        startedAt = header.startedAt
        abandoned = null
    }

    /** 附加 [records] 並同步. */
    fun append(records: List<Record>) {
        unwritten += records
        flush(emptyList())
    }

    fun append(record: Record) = append(listOf(record))

    /** 附加照片的描述或移除 (PIS §2.2). 失敗時不保留它, 因為照片維持原狀. */
    fun changePhoto(record: Record) = flush(listOf(record))

    /** 附加一個錄製區段的開始. 失敗時不保留它, 因為錄製維持已暫停. */
    fun beginSection() = flush(listOf(Record.Section))

    /** 附加儲存的紀錄. 失敗時不保留它, 因為下一次儲存有新的版次. */
    fun commit(
        file: String,
        rev: String,
    ) = flush(listOf(Record.Commit(file, rev)))

    /** 刪除錄製暫存檔與保留的紀錄. 刪除失敗而殘留的檔案, 於本行程中不再恢復. */
    fun delete() {
        close()
        try {
            deleteFile(AppPaths.journal)
        } catch (_: JiudgeException) {
            abandoned = startedAt
        }
        startedAt = null
    }

    /**
     * 檢查上一個行程留下的錄製暫存檔. 無法恢復者改名保留.
     *
     * @param findRev 由先前保存的指稱與版次尋找儲存後的檔案, 沒有時為 null.
     */
    fun restore(findRev: (file: String, rev: String) -> String?): Restored {
        close()
        if (!AppPaths.journal.exists()) return Restored.Nothing
        val content =
            try {
                AppPaths.journal.bufferedReader().use(TraceCodec::readUnfinished)
            } catch (_: IOException) {
                null
            }
        val header = content?.header
        if (header?.startedAt == null) {
            AppPaths.journal.renameTo(AppPaths.brokenJournal)
            return Restored.Broken
        }
        if (header.startedAt == abandoned) return Restored.Nothing
        startedAt = header.startedAt
        val commit = content.records.lastOrNull() as? Record.Commit
        val saved = commit?.let { findRev(it.file, it.rev) } ?: return Restored.Unfinished(content)
        return Restored.Saved(header.source.takeIf { it != commit.file }, header.createdAt, saved)
    }

    private fun flush(extra: List<Record>) {
        val lines = (unwritten + extra).joinToString("") { TraceCodec.line(it) + "\n" }.toByteArray()
        try {
            val out = file ?: open().also { file = it }
            if (out.length() != length) out.setLength(length)
            out.seek(length)
            write(out, lines)
        } catch (e: IOException) {
            throw SafeWrite.toJiudgeException(e)
        }
        length += lines.size
        unwritten.clear()
    }

    /** 開啟既有的錄製暫存檔. 最後一行不完整時補上換行, 使它不與下一行相連. */
    private fun open(): RandomAccessFile {
        val opened = RandomAccessFile(AppPaths.journal, "rw")
        try {
            length = opened.length()
            if (length > 0) {
                opened.seek(length - 1)
                if (opened.read() != '\n'.code) {
                    opened.write('\n'.code)
                    length++
                }
            }
        } catch (e: IOException) {
            opened.close()
            throw e
        }
        return opened
    }

    private fun close() {
        runCatching { file?.close() }
        file = null
        unwritten.clear()
    }

    private companion object {
        // 已結束而無法刪除其錄製暫存檔的錄製, 以開始的時刻辨識. 屬於行程, 因為錄製服務可能於同一個行程中重新建立.
        @Volatile
        var abandoned: Long? = null
    }
}
