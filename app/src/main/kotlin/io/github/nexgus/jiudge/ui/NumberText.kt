package io.github.nexgus.jiudge.ui

import java.util.Locale
import kotlin.math.roundToInt

// 畫面與通知共用的數值寫法.

/** 公尺, 取整數. */
internal fun metersText(meters: Number?): String = meters?.let { "${it.toDouble().roundToInt()} m" } ?: Messages.Common.NO_DATA

/** 未滿 1 km 以公尺, 其餘以公里顯示 (PES §8.1). */
internal fun distanceText(meters: Double): String {
    val rounded = meters.roundToInt()
    return if (rounded < 1_000) "$rounded m" else String.format(Locale.ROOT, "%.2f km", meters / 1_000)
}

/** "時:分:秒", 不足一秒者捨去. */
internal fun durationText(ms: Long): String {
    val seconds = ms / 1_000
    return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
}
