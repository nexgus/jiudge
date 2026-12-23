package io.github.nexgus.jiudge.core.geo

import org.mapsforge.core.model.LatLong
import kotlin.math.hypot

/**
 * 以 Douglas-Peucker 法簡化 [points], 量測各點到線段 (不是直線) 的距離. 保留首末兩點與點的順序,
 * 只移除點, 不移動或新增; 少於 3 點時原樣回傳. 以堆疊迭代而非遞迴, 數萬點不會使呼叫堆疊溢位.
 */
fun simplifyPolyline(
    points: List<LatLong>,
    toleranceMeters: Double,
): List<LatLong> {
    if (points.size < 3) return points

    val frame = GeoMath.LocalFrame(points[0])
    val xs = DoubleArray(points.size) { frame.x(points[it]) }
    val ys = DoubleArray(points.size) { frame.y(points[it]) }

    val keep = BooleanArray(points.size)
    keep[0] = true
    keep[points.lastIndex] = true

    // 堆疊中是尚待處理的索引範圍, 兩端皆含.
    val stack = ArrayDeque<IntRange>()
    stack.addLast(0..points.lastIndex)

    while (stack.isNotEmpty()) {
        val range = stack.removeLast()
        val start = range.first
        val end = range.last

        var maxDistance = -1.0
        var maxIndex = -1
        for (i in start + 1 until end) {
            val t = GeoMath.segmentFraction(xs[i], ys[i], xs[start], ys[start], xs[end], ys[end])
            val distance =
                hypot(xs[i] - (xs[start] + t * (xs[end] - xs[start])), ys[i] - (ys[start] + t * (ys[end] - ys[start])))
            if (distance > maxDistance) {
                maxDistance = distance
                maxIndex = i
            }
        }

        if (maxDistance > toleranceMeters) {
            keep[maxIndex] = true
            stack.addLast(start..maxIndex)
            stack.addLast(maxIndex..end)
        }
    }

    return points.filterIndexed { index, _ -> keep[index] }
}
