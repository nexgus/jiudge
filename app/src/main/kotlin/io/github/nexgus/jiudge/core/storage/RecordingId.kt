package io.github.nexgus.jiudge.core.storage

import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

/** 錄製識別碼 `YYYYMMDD-HHMMSS-xxxx` 的產生 (PIS §3.2). */
object RecordingId {
    private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT)
    private val FORMAT = Regex("""\d{8}-\d{6}-[0-9a-f]{4}""")

    fun isValid(id: String): Boolean = FORMAT.matches(id)

    /** 開始時刻為 [startedAt] 的新識別碼, 不與照片子資料夾 [photos] 中既有的資料夾重複. */
    fun create(
        startedAt: Long,
        photos: File = JiudgeDirs.photos(),
        zone: ZoneId = ZoneId.systemDefault(),
        random: Random = Random.Default,
    ): String {
        val time = TIME.format(Instant.ofEpochMilli(startedAt).atZone(zone))
        return generateSequence { "$time-${randomHex(4, random)}" }.first { !File(photos, it).exists() }
    }
}
