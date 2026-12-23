package io.github.nexgus.jiudge.core.profile

import androidx.compose.runtime.Immutable
import io.github.nexgus.jiudge.core.elevation.TraceStats

/** 剖面圖的橫軸 (PES §8.3). */
enum class Axis(
    /** 可見範圍的最小寬度, 單位依橫軸 (PIS §5.11). */
    internal val minSpan: Double,
) {
    /** 沿路線的距離, m. */
    DISTANCE(300.0),

    /** 經過時間, ms. 只用於錄製軌跡. */
    TIME(5 * 60_000.0),
    ;

    /** [stats] 的全程. */
    fun fullViewport(stats: TraceStats): Viewport =
        when (this) {
            DISTANCE -> Viewport(0.0, stats.distanceM)
            TIME -> Viewport(0.0, stats.time?.totalMs?.toDouble() ?: 0.0)
        }
}

/** 橫軸的可見範圍, 單位依 [Axis] 為 m 或 ms. */
data class Viewport(
    val start: Double,
    val end: Double,
) {
    val span: Double get() = end - start

    /**
     * 雙指縮放與平移之後的範圍. 原本位於畫面寬度 [from] 比例處的位置移到 [to] 比例處, 不超出 [full].
     *
     * @param zoom 大於 1 為放大.
     */
    internal fun moved(
        zoom: Float,
        from: Float,
        to: Float,
        full: Viewport,
        minSpan: Double,
    ): Viewport {
        val anchor = start + from * span
        val newSpan = (span / zoom).coerceIn(minOf(minSpan, full.span), full.span)
        val newStart = (anchor - to * newSpan).coerceIn(full.start, full.end - newSpan)
        return Viewport(newStart, newStart + newSpan)
    }
}

/**
 * 剖面圖的顏色 (UX 第 6 章), 為 ARGB 的色值.
 *
 * @property grid 格線, 外框變體色.
 * @property label 座標軸的文字與自動標示的地點, 表面變體上的文字色.
 * @property cursor 游標與自動標示的地點的名稱, 表面上的文字色.
 * @property place 自行加入的地點與其名稱, 主要色.
 * @property halo 標記的外圈與名稱的描邊, 表面色.
 * @property junction 錄製區段的相接處, 外框色.
 * @property dark 曲線是否使用深色畫面的坡度色.
 */
@Immutable
data class ChartColors(
    val grid: Int,
    val label: Int,
    val cursor: Int,
    val place: Int,
    val halo: Int,
    val junction: Int,
    val dark: Boolean,
)

/** 尺寸的倍率. [density] 為 1 dp 的像素數, [textPx] 為文字的字級 (UX 表 3-5 的標籤中) 的像素數. */
@Immutable
data class ChartScale(
    val density: Float,
    val textPx: Float,
)
