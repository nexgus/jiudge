package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.geo.GeoMath
import org.mapsforge.core.model.LatLong
import kotlin.math.abs

// 與最近的點相差在此距離以內的各處, 以定位的誤差無法分辨, 視為同樣接近.
private const val SAME_NEARNESS_M = 10.0

/**
 * 依導引方向排列的路線, 位置以自起點起的沿線距離表示 (PIS §5.4). 各部分之間的空隙不計入沿線距離.
 *
 * @property parts 各部分皆至少有一點.
 */
internal class GuidanceRoute(
    val parts: List<List<LatLong>>,
) {
    /** 路線經過現在位置附近的一處, 取其中最接近現在位置的點. */
    data class Pass(
        val alongM: Double,
        val distanceM: Double,
    )

    /** 路線的一部分中的連續幾點. [cumulative] 為各點自該部分起點起的沿線距離. */
    private class Slice(
        val offsetM: Double,
        val line: List<LatLong>,
        val cumulative: DoubleArray,
    )

    private val slices: List<Slice>
    val lengthM: Double

    init {
        var offset = 0.0
        slices =
            parts.map { part ->
                val cumulative = GeoMath.cumulativeDistances(part)
                Slice(offset, part, cumulative).also { offset += cumulative.last() }
            }
        lengthM = offset
    }

    fun reversed() = GuidanceRoute(parts.asReversed().map { it.reversed() })

    /** 與 [p] 相距 [radiusM] 以內的點之中最接近起點者. 沒有時為 null. */
    fun firstWithin(
        p: LatLong,
        radiusM: Double,
    ): Double? =
        slices.firstNotNullOfOrNull { slice ->
            GeoMath
                .rangesWithin(slice.line, p, radiusM, slice.cumulative)
                .firstOrNull()
                ?.let { slice.offsetM + it.start }
        }

    /** 沿線距離 [fromM] 至 [toM] 之間最接近 [p] 的一處, 以及同樣接近的其他各處, 由起點往終點排列. */
    fun nearestPasses(
        p: LatLong,
        fromM: Double = 0.0,
        toM: Double = lengthM,
    ): List<Pass> {
        val searched = slices.mapNotNull { it.cut(fromM, toM) }
        val nearest = searched.mapNotNull { it.nearest(p, fromM, toM) }.minBy { it.distanceM }
        return searched
            .flatMap { slice ->
                GeoMath
                    .rangesWithin(slice.line, p, nearest.distanceM + SAME_NEARNESS_M, slice.cumulative)
                    .mapNotNull { slice.nearest(p, maxOf(fromM, slice.offsetM + it.start), minOf(toM, slice.offsetM + it.endInclusive)) }
            }
            // 相距極遠時, 兩種計算距離的方式相差可能超過上述的距離.
            .ifEmpty { listOf(nearest) }
    }

    private fun Slice.nearest(
        p: LatLong,
        fromM: Double,
        toM: Double,
    ): Pass? =
        GeoMath
            .nearestOnLine(line, p, cumulative, fromM - offsetM, toM - offsetM)
            ?.let { Pass(offsetM + it.alongM, it.distanceM) }

    /** 只留下涵蓋 [fromM] 至 [toM] 的點, 使每個定位不必計算整條路線. 沒有重疊時為 null. */
    private fun Slice.cut(
        fromM: Double,
        toM: Double,
    ): Slice? {
        val from = fromM - offsetM
        val to = toM - offsetM
        if (to < 0 || from > cumulative.last()) return null
        if (line.size < 2) return this
        val first = cumulative.binarySearch(from).let { if (it >= 0) it else -it - 2 }.coerceIn(0, line.size - 2)
        val last = cumulative.binarySearch(to).let { if (it >= 0) it else -it - 1 }.coerceIn(first + 1, line.size - 1)
        return Slice(offsetM, line.subList(first, last + 1), cumulative.copyOfRange(first, last + 1))
    }
}

/**
 * 同樣接近的各處之中, 尚未走過的部分的第一處. 皆已走過時, 取其中最後一處.
 *
 * @param walkedM 視為已走過的沿線距離.
 */
internal fun List<GuidanceRoute.Pass>.firstUnwalked(walkedM: Double): GuidanceRoute.Pass = firstOrNull { it.alongM >= walkedM } ?: last()

/** 同樣接近的各處之中, 沿線距離與 [alongM] 相差最少者. */
internal fun List<GuidanceRoute.Pass>.closestTo(alongM: Double): GuidanceRoute.Pass = minBy { abs(it.alongM - alongM) }
