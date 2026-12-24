package io.github.nexgus.jiudge.core.storage

import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.time.ZoneId
import kotlin.random.Random

/** 先前版本放在 Jiudge 資料夾的錄製暫存檔的轉換 (PIS §3.4). */
internal object LegacyRecording {
    private const val FORMAT_VERSION = 3

    private val lock = Any()

    /**
     * 把先前版本的 `paths/` 中修改時刻最新的有效錄製暫存檔轉為 [journal], 回傳是否轉換.
     *
     * [journal] 已存在時不轉換, 舊檔留在原處. 但 [journal] 是由其中一個舊檔轉換而來時, 表示上次在刪除舊檔之前
     * 被結束, 這時補做刪除. 全部的檔頭皆無效時同樣不轉換, 也不刪除.
     * 任一檔案讀取失敗時拋出, 避免略過較新的檔案後把它刪除.
     */
    fun convert(
        jiudge: File,
        journal: File,
        zone: ZoneId = ZoneId.systemDefault(),
        random: Random = Random.Default,
    ): Boolean =
        synchronized(lock) {
            val files =
                JiudgeDirs
                    .pathsIn(jiudge)
                    .listFiles { file -> isLegacyRecording(file) }
                    .orEmpty()
                    .toList()
            if (journal.exists()) {
                files.firstOrNull { isConvertedFrom(it, journal) }?.let { deleteAll(files, last = it) }
                return false
            }
            val (source, header) =
                files
                    .map { it to it.lastModified() }
                    .sortedWith(compareByDescending<Pair<File, Long>> { it.second }.thenByDescending { it.first.name })
                    .firstNotNullOfOrNull { (file, _) -> readHeader(file)?.let { file to it } } ?: return false
            SafeWrite.write(journal) { out ->
                val writer = out.bufferedWriter()
                writer.append(newHeader(header, JiudgeDirs.photosIn(jiudge), zone, random).toString()).append('\n')
                writer.append("""{"k":"sec"}""").append('\n')
                source.useLines { lines ->
                    for (line in lines) if (isPoint(parse(line))) writer.append(line.trim()).append('\n')
                }
                writer.flush()
            }
            deleteAll(files, last = source)
            true
        }

    /** 兩者的開始時刻與名稱相同時, [journal] 即由 [file] 轉換而來. */
    private fun isConvertedFrom(
        file: File,
        journal: File,
    ): Boolean {
        val old = readHeader(file) ?: return false
        val new = journal.useLines { it.firstOrNull() }?.let(::parse) ?: return false
        return new.optLong("startedAt") == old.getLong("createdAt") && new.optString("name") == old.getString("name")
    }

    /** 轉換的來源 [last] 最後刪除, 途中被結束時才能再次判定為已轉換. */
    private fun deleteAll(
        files: List<File>,
        last: File,
    ) = (files.filter { it != last } + last).forEach { it.delete() }

    /** [file] 是否為先前版本寫完的路線檔案. 先前版本逐行寫入, 因此寫完者以換行結尾. */
    @Throws(IOException::class)
    fun isCompletePath(file: File): Boolean =
        file.length() > 0 &&
            RandomAccessFile(file, "r").use {
                it.seek(it.length() - 1)
                it.read() == '\n'.code
            } &&
            readHeader(file) != null

    private fun isLegacyRecording(file: File): Boolean = file.name.startsWith(".recording-") && file.name.endsWith(".jsonl") && file.isFile

    /** 第一個可以解析的行. 它不是有效的檔頭時為 null. */
    @Throws(IOException::class)
    private fun readHeader(file: File): JSONObject? = file.useLines { lines -> lines.firstNotNullOfOrNull(::parse) }?.takeIf(::isHeader)

    private fun isHeader(json: JSONObject): Boolean =
        json.opt("v").let { it is Int && it in 1..FORMAT_VERSION } &&
            json.opt("name") is String &&
            json.opt("createdAt").let { it is Number && it.toLong() > 0 }

    private fun isPoint(json: JSONObject?): Boolean =
        json != null && json.opt("k") == "pt" && listOf("lat", "lon", "t").all { json.opt(it) is Number }

    private fun parse(line: String): JSONObject? =
        try {
            JSONObject(line)
        } catch (_: JSONException) {
            null
        }

    private fun newHeader(
        old: JSONObject,
        photos: File,
        zone: ZoneId,
        random: Random,
    ): JSONObject {
        val startedAt = old.getLong("createdAt")
        return JSONObject()
            .put("v", FORMAT_VERSION)
            .put("name", old.getString("name"))
            .put("origin", "jiudge")
            .put("recId", RecordingId.create(startedAt, photos, zone, random))
            .put("startedAt", startedAt)
    }
}
