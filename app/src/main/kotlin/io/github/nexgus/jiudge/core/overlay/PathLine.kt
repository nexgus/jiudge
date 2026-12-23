package io.github.nexgus.jiudge.core.overlay

import io.github.nexgus.jiudge.core.geo.GeoMath
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.util.MercatorProjection

/** 麥卡托投影的平面座標, 全世界為 0 至 1. */
internal fun unitPoint(at: LatLong): Point =
    Point(MercatorProjection.longitudeToPixelX(at.longitude, 1L), MercatorProjection.latitudeToPixelY(at.latitude, 1L))

/**
 * 一條路線與縮放無關的資料. 各部分的點接續排列.
 *
 * @property x 平面座標, 全世界為 0 至 1.
 * @property meters 各點沿整條路線的距離, 不計部分之間的空隙.
 * @property starts 各部分第一點的索引, 末尾另有總點數.
 */
internal class PathLine private constructor(
    private val parts: List<List<LatLong>>,
    val x: DoubleArray,
    val y: DoubleArray,
    val meters: DoubleArray,
    val starts: IntArray,
) {
    val partCount: Int get() = parts.size
    val totalM: Double get() = meters.lastOrNull() ?: 0.0

    /** 沿整條路線 [distanceM] 處的實際位置. */
    fun positionAt(distanceM: Double): Point {
        val found = meters.binarySearch(distanceM)
        val end = if (found >= 0) found else (-found - 1).coerceIn(0, meters.lastIndex)
        if (end == 0 || meters[end] <= distanceM) return Point(x[end], y[end])
        val fraction = (distanceM - meters[end - 1]) / (meters[end] - meters[end - 1])
        return Point(x[end - 1] + (x[end] - x[end - 1]) * fraction, y[end - 1] + (y[end] - y[end - 1]) * fraction)
    }

    /** 與 [other] 由起點起相同的點數. 部分的分界不同處即停止. */
    fun commonPoints(other: PathLine): Int = commonPoints(parts, other.parts)

    /** [others] 不含空的部分. */
    fun commonPoints(others: List<List<LatLong>>): Int = commonPoints(parts, others)

    fun isSame(others: List<List<LatLong>>): Boolean = parts == others

    companion object {
        /** [previous] 為同一條路線先前的結果, 相同的前段沿用其計算. */
        fun of(
            parts: List<List<LatLong>>,
            previous: PathLine? = null,
        ): PathLine {
            val filled = parts.filter { it.isNotEmpty() }
            val starts = IntArray(filled.size + 1)
            for (i in filled.indices) starts[i + 1] = starts[i] + filled[i].size
            val total = starts.last()
            val kept = previous?.let { commonPoints(filled, it.parts) } ?: 0
            val x = previous?.x?.copyInto(DoubleArray(total), endIndex = kept) ?: DoubleArray(total)
            val y = previous?.y?.copyInto(DoubleArray(total), endIndex = kept) ?: DoubleArray(total)
            val meters = previous?.meters?.copyInto(DoubleArray(total), endIndex = kept) ?: DoubleArray(total)
            for ((p, part) in filled.withIndex()) {
                val start = starts[p]
                for (i in maxOf(kept, start) until starts[p + 1]) {
                    val at = unitPoint(part[i - start])
                    x[i] = at.x
                    y[i] = at.y
                    meters[i] =
                        when {
                            i == 0 -> 0.0
                            i == start -> meters[i - 1]
                            else -> meters[i - 1] + GeoMath.distance(part[i - start - 1], part[i - start])
                        }
                }
            }
            return PathLine(filled, x, y, meters, starts)
        }

        private fun commonPoints(
            a: List<List<LatLong>>,
            b: List<List<LatLong>>,
        ): Int {
            var count = 0
            for (p in 0 until minOf(a.size, b.size)) {
                val first = a[p]
                val second = b[p]
                if (first !== second) {
                    for (i in 0 until minOf(first.size, second.size)) {
                        if (first[i] != second[i]) return count + i
                    }
                }
                count += minOf(first.size, second.size)
                if (first.size != second.size) return count
            }
            return count
        }
    }
}
