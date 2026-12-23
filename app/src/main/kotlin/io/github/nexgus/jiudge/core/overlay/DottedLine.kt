package io.github.nexgus.jiudge.core.overlay

import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

/**
 * 由 [from] 起每隔 [spacing] 一點至 [to] 的各點, 依序為 x 與 y. 略去 [area] 以外者, 使放大後很長的連線不產生過多的點.
 */
internal fun dotsAlong(
    from: Point,
    to: Point,
    spacing: Double,
    area: Rectangle,
): FloatArray {
    val length = hypot(to.x - from.x, to.y - from.y)
    if (length == 0.0) return FloatArray(0)
    val stepX = (to.x - from.x) / length * spacing
    val stepY = (to.y - from.y) / length * spacing
    var first = 0.0
    var last = length / spacing

    /** 以座標位於 [low] 至 [high] 的條件縮小點的範圍. */
    fun limit(
        start: Double,
        step: Double,
        low: Double,
        high: Double,
    ) {
        if (abs(step) < 1e-9) {
            if (start < low || start > high) last = -1.0
            return
        }
        val a = (low - start) / step
        val b = (high - start) / step
        first = maxOf(first, minOf(a, b))
        last = minOf(last, maxOf(a, b))
    }
    limit(from.x, stepX, area.left, area.right)
    limit(from.y, stepY, area.top, area.bottom)
    val start = ceil(first).toInt()
    val count = floor(last).toInt() - start + 1
    if (count <= 0) return FloatArray(0)
    return FloatArray(2 * count) { i ->
        val k = start + i / 2
        (if (i % 2 == 0) from.x + stepX * k else from.y + stepY * k).toFloat()
    }
}
