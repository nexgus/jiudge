package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.paths.TrackSection
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

/**
 * 錄製軌跡沿線的取樣點 (PIS §5.12.4). 錄製區段之間的空隙以直線相連, 其取樣點不屬於任何區段.
 *
 * 有兩種距離. [along] 為推進的里程, 包含空隙. [distanceM] 為顯示的距離, 不含空隙, 與統計數據一致.
 */
internal class RouteSamples private constructor(
    /** 平滑之前的位置, 用於查詢海拔. */
    val points: List<LatLong>,
    /** 平滑後的平面座標. */
    val x: DoubleArray,
    val z: DoubleArray,
    val along: DoubleArray,
    val distanceM: DoubleArray,
    /** 各取樣點所屬的錄製區段. 空隙中的點為前一區段的編號. */
    val section: IntArray,
    /** 第 i 點與下一點之間是否屬於錄製區段. */
    val recorded: BooleanArray,
    /** 各錄製區段的起點的推進里程. */
    private val sectionStarts: DoubleArray,
) {
    val size: Int get() = along.size
    val totalM: Double get() = along.last()

    /** 錄製區段 [section] 中距其起點 [distanceM] 處的推進里程. */
    fun alongOf(
        section: Int,
        distanceM: Double,
    ): Double = sectionStarts[section] + distanceM

    companion object {
        private const val SPACING_M = 5.0
        private const val SMOOTHING_M = 10.0

        /** [parts] 為各錄製區段的點, 每段至少一點. */
        fun of(
            parts: List<List<LatLong>>,
            plane: LocalPlane,
        ): RouteSamples {
            val points = mutableListOf<LatLong>()
            val x = mutableListOf<Double>()
            val z = mutableListOf<Double>()
            val along = mutableListOf<Double>()
            val distance = mutableListOf<Double>()
            val section = mutableListOf<Int>()
            val recorded = mutableListOf<Boolean>()
            val starts = DoubleArray(parts.size)
            var start = 0.0
            var walked = 0.0
            parts.forEachIndexed { n, part ->
                val cumulative = GeoMath.cumulativeDistances(part)
                val length = cumulative.last()
                val steps = floor(length / SPACING_M).toInt().coerceAtLeast(if (length > 0) 1 else 0)
                val spacing = if (steps > 0) length / steps else 0.0
                val own = List(steps + 1) { GeoMath.pointAlong(part, cumulative, it * spacing) }
                val sigma = SMOOTHING_M / SPACING_M
                val ownX = gaussianSmooth(DoubleArray(own.size) { plane.x(own[it].longitude) }, sigma)
                val ownZ = gaussianSmooth(DoubleArray(own.size) { plane.z(own[it].latitude) }, sigma)
                if (n > 0) {
                    val from = parts[n - 1].last()
                    val gap = GeoMath.distance(from, part.first())
                    val fromX = x.last()
                    val fromZ = z.last()
                    val count = ceil(gap / SPACING_M).toInt()
                    for (i in 1 until count) {
                        val t = i.toDouble() / count
                        points += GeoMath.interpolate(from, part.first(), t)
                        x += lerp(fromX, ownX.first(), t)
                        z += lerp(fromZ, ownZ.first(), t)
                        along += start + gap * t
                        distance += walked
                        section += n - 1
                        recorded += false
                    }
                    start += gap
                }
                starts[n] = start
                for (i in own.indices) {
                    points += own[i]
                    x += ownX[i]
                    z += ownZ[i]
                    along += start + i * spacing
                    distance += walked + i * spacing
                    section += n
                    recorded += i < steps
                }
                start += length
                walked += length
            }
            return RouteSamples(
                points,
                x.toDoubleArray(),
                z.toDoubleArray(),
                along.toDoubleArray(),
                distance.toDoubleArray(),
                section.toIntArray(),
                recorded.toBooleanArray(),
                starts,
            )
        }
    }
}

/** 沿地形的錄製軌跡, 高度已放大. */
internal class VideoRoute(
    val samples: RouteSamples,
    terrain: TerrainGrid,
) {
    val points: List<Vec3> =
        List(samples.size) {
            val x = samples.x[it]
            val z = samples.z[it]
            Vec3(x, terrain.height(x, z) * HEIGHT_SCALE + LIFT_M, z)
        }

    val start: Vec3 get() = points.first()
    val end: Vec3 get() = points.last()

    /** 推進全程的比例 [fraction] 處的位置. */
    fun positionAt(fraction: Double): Vec3 {
        val target = fraction * samples.totalM
        val i = samples.along.indexBefore(target)
        if (i == points.lastIndex) return points.last()
        return lerp(points[i], points[i + 1], (target - samples.along[i]) / (samples.along[i + 1] - samples.along[i]))
    }

    /** 推進全程的比例 [fraction] 處已走過的最後一個取樣點. */
    fun passedAt(fraction: Double): Int = samples.along.indexBefore(fraction * samples.totalM)

    /** 距推進全程的比例 [fraction] 處最近的取樣點. */
    fun nearestTo(fraction: Double): Int {
        val target = fraction * samples.totalM
        val i = samples.along.indexBefore(target)
        val next = i + 1
        return if (next < samples.size && samples.along[next] - target < target - samples.along[i]) next else i
    }

    private companion object {
        /** 路線高於地表的距離. */
        const val LIFT_M = 5.0
    }
}

/** 由小到大排列的數值中, 最後一個不大於 [target] 者的索引. [target] 小於全部數值時為 0. */
private fun DoubleArray.indexBefore(target: Double): Int {
    var low = 0
    var high = lastIndex
    while (low < high) {
        val middle = (low + high + 1) / 2
        if (this[middle] <= target) low = middle else high = middle - 1
    }
    return low
}

/** 錄製軌跡的外接矩形. */
internal fun boundsOf(parts: List<List<LatLong>>): BoundingBox = BoundingBox(parts.flatten())

/**
 * 推進段的鏡頭距離 (PIS §5.12.2). 一律以 30 秒推進全程計算, 不隨影片的長度改變.
 */
internal fun chaseDistance(samples: RouteSamples): Double {
    val frames = REFERENCE_ADVANCE_S * VideoFrame.FPS
    val x = DoubleArray(frames + 1)
    val z = DoubleArray(frames + 1)
    for (i in 0..frames) {
        val target = samples.totalM * i / frames
        val k = samples.along.indexBefore(target)
        val next = minOf(k + 1, samples.size - 1)
        val step = samples.along[next] - samples.along[k]
        val t = if (step > 0) (target - samples.along[k]) / step else 0.0
        x[i] = lerp(samples.x[k], samples.x[next], t)
        z[i] = lerp(samples.z[k], samples.z[next], t)
    }
    val sigma = POSITION_SMOOTHING_S * VideoFrame.FPS
    val smoothX = gaussianSmooth(x, sigma)
    val smoothZ = gaussianSmooth(z, sigma)
    val speeds = DoubleArray(frames) { hypot(smoothX[it + 1] - smoothX[it], smoothZ[it + 1] - smoothZ[it]) * VideoFrame.FPS }
    speeds.sort()
    return maxOf(MIN_DISTANCE_M, speeds[(speeds.size * SPEED_PERCENTILE).toInt()] * DISTANCE_S)
}

/** 推進的位置的平滑視窗的標準差. */
internal const val POSITION_SMOOTHING_S = 0.35

/** 鏡頭距離的下限. */
internal const val MIN_DISTANCE_M = 700.0

private const val REFERENCE_ADVANCE_S = 30
private const val SPEED_PERCENTILE = 0.9
private const val DISTANCE_S = 4.6

/**
 * 拍攝時刻 [takenAt] 在推進全程的比例. 對應的位置與 `photoPosition` 相同, 原路折返時由時刻決定落在去程或回程.
 */
internal fun photoFraction(
    sections: List<TrackSection>,
    samples: RouteSamples,
    takenAt: Long,
): Double {
    if (samples.totalM <= 0) return 0.0
    val n =
        sections.indexOfLast { part -> part.points.any { it.timeMs != null && it.timeMs <= takenAt } }.takeIf { it >= 0 }
            ?: sections.indexOfFirst { part -> part.points.any { it.timeMs != null } }.takeIf { it >= 0 }
            ?: return 0.0
    val points = sections[n].points
    val cumulative = GeoMath.cumulativeDistances(points.map { it.at })
    val before = points.indexOfLast { it.timeMs != null && it.timeMs <= takenAt }
    val distance =
        if (before < 0) {
            cumulative[points.indexOfFirst { it.timeMs != null }]
        } else {
            val next = (before + 1..points.lastIndex).firstOrNull { points[it].timeMs != null }
            if (next == null) {
                cumulative[before]
            } else {
                val from = points[before].timeMs!!
                lerp(cumulative[before], cumulative[next], (takenAt - from).toDouble() / (points[next].timeMs!! - from))
            }
        }
    return (samples.alongOf(n, distance) / samples.totalM).coerceIn(0.0, 1.0)
}
