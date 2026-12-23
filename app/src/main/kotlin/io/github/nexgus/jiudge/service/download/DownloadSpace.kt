package io.github.nexgus.jiudge.service.download

import android.os.StatFs
import io.github.nexgus.jiudge.core.storage.AppPaths
import java.util.Locale

/** 下載所需的空間與剩餘的空間 (PIS §8.3). */
object DownloadSpace {
    private const val MEGABYTE = 1_000_000L
    private const val GIGABYTE = 1_000 * MEGABYTE

    /** 各項的下載量與解壓縮後的大小之和的 1.1 倍. */
    fun required(items: List<ItemCheck>): Long = ceilDiv(items.sumOf { it.downloadBytes + it.unpackedBytes } * 11, 10)

    /** 專屬空間所在的儲存裝置的可用空間. */
    fun available(): Long = StatFs(AppPaths.root.path).availableBytes

    /** 下載量與所需空間的文字, 例如 "298 MB" 與 "1.1 GB". 無條件進位, 不低報所需的大小. */
    fun format(bytes: Long): String = format(bytes) { value, unit -> ceilDiv(value, unit) }

    /** 剩餘空間的文字. 無條件捨去, 避免顯示的剩餘空間不小於所需空間而仍無法下載. */
    fun formatAvailable(bytes: Long): String = format(bytes) { value, unit -> value / unit }

    private fun format(
        bytes: Long,
        divide: (Long, Long) -> Long,
    ): String {
        val megabytes = divide(bytes, MEGABYTE)
        if (megabytes < GIGABYTE / MEGABYTE) return "$megabytes MB"
        val tenths = divide(bytes, GIGABYTE / 10)
        return String.format(Locale.ROOT, "%d.%d GB", tenths / 10, tenths % 10)
    }

    private fun ceilDiv(
        value: Long,
        unit: Long,
    ): Long = (value + unit - 1) / unit
}
