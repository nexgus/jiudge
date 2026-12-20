package io.github.nexgus.jiudge.mockup.text

import io.github.nexgus.jiudge.mockup.data.SampleData
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** 數值與時間的寫法 (PES §8.1, §9.3). 沒有資料的項目一律顯示 [NONE]. */
object Format {
    /** 沒有資料時顯示的文字 (PES §4.2, §8.1). */
    const val NONE = "--"

    private val date = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(SampleData.ZONE)
    private val dateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(SampleData.ZONE)
    private val clock = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(SampleData.ZONE)
    private val recordName = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss").withZone(SampleData.ZONE)

    /** 距離: 小於 1 km 以公尺顯示, 1 km 以上以公里顯示 (小數 2 位). */
    fun distance(m: Double?): String =
        when {
            m == null -> NONE
            m < 1000.0 -> "${m.roundToInt()} m"
            else -> String.format(Locale.US, "%.2f km", m / 1000.0)
        }

    /** 里程標記終點的總距離: 公里, 小數 1 位, 數字後加 km (PES §7, UX 表 5-2). */
    fun totalKm(m: Double): String = String.format(Locale.US, "%.1f km", m / 1000.0)

    /** 海拔, 爬升, 下降等高度: 整數公尺. */
    fun meters(m: Double?): String = if (m == null) NONE else "${m.roundToInt()} m"

    /** 時間長度: "時:分:秒". */
    fun duration(seconds: Long?): String {
        if (seconds == null) return NONE
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    }

    /** 速度: 每小時公里, 小數 1 位. */
    fun speed(kmh: Double?): String = if (kmh == null) NONE else String.format(Locale.US, "%.1f km/h", kmh)

    /** 日期, 例 2026-12-20. */
    fun date(ms: Long?): String = if (ms == null) NONE else date.format(Instant.ofEpochMilli(ms))

    /** 日期與時刻, 例 2026-12-20 08:05. */
    fun dateTime(ms: Long?): String = if (ms == null) NONE else dateTime.format(Instant.ofEpochMilli(ms))

    /** 時刻, 例 08:05:12. */
    fun clock(ms: Long?): String = if (ms == null) NONE else clock.format(Instant.ofEpochMilli(ms))

    /** 新錄製結束時名稱欄預填的內容, 格式 YYYY-MM-DD_HHMMSS (PES §9.3). */
    fun recordingDefaultName(startMs: Long): String = recordName.format(Instant.ofEpochMilli(startMs))

    /** 坡度 (度), 小數 0 位. */
    fun grade(deg: Double?): String = if (deg == null) NONE else "${deg.roundToInt()}°"
}
