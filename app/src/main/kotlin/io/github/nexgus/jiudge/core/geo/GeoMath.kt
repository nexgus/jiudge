package io.github.nexgus.jiudge.core.geo

import org.mapsforge.core.model.LatLong
import org.mapsforge.core.util.LatLongUtils
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 點投影到線段或折線上的結果.
 *
 * @property segment 最近點所在線段的起點索引.
 * @property fraction 最近點在該線段上的比例, 0 至 1.
 * @property distanceM 原點與最近點的距離.
 * @property alongM 最近點沿折線自起點起的距離.
 */
data class LineProjection(
    val segment: Int,
    val fraction: Double,
    val point: LatLong,
    val distanceM: Double,
    val alongM: Double,
)

/**
 * 距離, 方位與折線的共用計算. 距離一律為 WGS84 橢球上的 Vincenty 距離, 單位 m. 最近點在以
 * 查詢點緯度建立的局部平面上求得, 適用於台灣範圍內的尺度.
 */
object GeoMath {
    private const val WGS84_A = 6_378_137.0
    private const val WGS84_E2 = 0.00669437999014

    fun distance(
        a: LatLong,
        b: LatLong,
    ): Double = LatLongUtils.vincentyDistance(a, b)

    /** 由 [from] 朝向 [to] 的初始方位, 自正北順時針, 0 (含) 至 360 度; 兩點重合時為 0. */
    fun bearing(
        from: LatLong,
        to: LatLong,
    ): Double {
        val phi1 = Math.toRadians(from.latitude)
        val phi2 = Math.toRadians(to.latitude)
        val delta = Math.toRadians(to.longitude - from.longitude)
        val y = sin(delta) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(delta)
        return (Math.toDegrees(atan2(y, x)) + 360) % 360
    }

    /** [a] 與 [b] 之間比例 [fraction] 處的點, 經緯度各自線性內插. */
    fun interpolate(
        a: LatLong,
        b: LatLong,
        fraction: Double,
    ): LatLong =
        LatLong(
            a.latitude + (b.latitude - a.latitude) * fraction,
            a.longitude + (b.longitude - a.longitude) * fraction,
        )

    /** 折線各點自起點起的沿線距離; 供其他函數重複使用, 避免逐次重算. */
    fun cumulativeDistances(line: List<LatLong>): DoubleArray {
        val result = DoubleArray(line.size)
        for (i in 1 until line.size) result[i] = result[i - 1] + distance(line[i - 1], line[i])
        return result
    }

    fun length(line: List<LatLong>): Double {
        var total = 0.0
        for (i in 1 until line.size) total += distance(line[i - 1], line[i])
        return total
    }

    /**
     * 沿 [line] 距起點 [distanceM] 處的點, 超出兩端時取端點.
     *
     * @param cumulative [cumulativeDistances] 對同一折線的結果.
     */
    fun pointAlong(
        line: List<LatLong>,
        cumulative: DoubleArray,
        distanceM: Double,
    ): LatLong {
        require(line.isNotEmpty() && line.size == cumulative.size)
        if (distanceM <= 0) return line.first()
        if (distanceM >= cumulative.last()) return line.last()
        val found = cumulative.binarySearch(distanceM)
        if (found >= 0) return line[found]
        val end = -found - 1
        val fraction = (distanceM - cumulative[end - 1]) / (cumulative[end] - cumulative[end - 1])
        return interpolate(line[end - 1], line[end], fraction)
    }

    /** 線段 [a] [b] 上距 [p] 最近的點; [LineProjection.alongM] 為自 [a] 起的距離. */
    fun nearestOnSegment(
        p: LatLong,
        a: LatLong,
        b: LatLong,
    ): LineProjection {
        val frame = LocalFrame(p)
        val t = segmentFraction(0.0, 0.0, frame.x(a), frame.y(a), frame.x(b), frame.y(b))
        val point = interpolate(a, b, t)
        return LineProjection(0, t, point, distance(p, point), t * distance(a, b))
    }

    /**
     * [line] 上距 [p] 最近的點, 只在沿線距離 [fromM] 至 [toM] 的範圍內搜尋; 同樣近時取沿線較前者.
     * 折線為空或範圍內沒有任何部分時為 null.
     *
     * @param cumulative [cumulativeDistances] 對同一折線的結果; 重複查詢同一折線時應傳入.
     */
    fun nearestOnLine(
        line: List<LatLong>,
        p: LatLong,
        cumulative: DoubleArray = cumulativeDistances(line),
        fromM: Double = 0.0,
        toM: Double = Double.POSITIVE_INFINITY,
    ): LineProjection? {
        require(line.size == cumulative.size)
        if (line.isEmpty() || fromM > toM || toM < 0 || fromM > cumulative.last()) return null
        if (line.size == 1) return LineProjection(0, 0.0, line[0], distance(p, line[0]), 0.0)

        val frame = LocalFrame(p)
        var bestSquared = Double.POSITIVE_INFINITY
        var bestSegment = -1
        var bestFraction = 0.0
        var ax = frame.x(line[0])
        var ay = frame.y(line[0])
        for (i in 0 until line.size - 1) {
            val bx = frame.x(line[i + 1])
            val by = frame.y(line[i + 1])
            val start = cumulative[i]
            val end = cumulative[i + 1]
            if (end >= fromM && start <= toM) {
                var t = segmentFraction(0.0, 0.0, ax, ay, bx, by)
                val segmentLength = end - start
                if (segmentLength > 0) {
                    t =
                        t.coerceIn(
                            ((fromM - start) / segmentLength).coerceIn(0.0, 1.0),
                            ((toM - start) / segmentLength).coerceIn(0.0, 1.0),
                        )
                }
                val x = ax + t * (bx - ax)
                val y = ay + t * (by - ay)
                val squared = x * x + y * y
                if (squared < bestSquared) {
                    bestSquared = squared
                    bestSegment = i
                    bestFraction = t
                }
            }
            ax = bx
            ay = by
        }
        if (bestSegment < 0) return null
        val point = interpolate(line[bestSegment], line[bestSegment + 1], bestFraction)
        val along = cumulative[bestSegment] + bestFraction * (cumulative[bestSegment + 1] - cumulative[bestSegment])
        return LineProjection(bestSegment, bestFraction, point, distance(p, point), along)
    }

    /**
     * [line] 上與 [p] 相距 [radiusM] 以內的各段, 以沿線距離的區間表示, 由起點往終點排列, 相連的
     * 部分合為一個區間. 用於找出路線經過某處的各次, 各次之中最接近的點再以 [nearestOnLine] 查詢.
     *
     * @param cumulative [cumulativeDistances] 對同一折線的結果.
     */
    fun rangesWithin(
        line: List<LatLong>,
        p: LatLong,
        radiusM: Double,
        cumulative: DoubleArray = cumulativeDistances(line),
    ): List<ClosedFloatingPointRange<Double>> {
        require(line.size == cumulative.size)
        if (line.isEmpty()) return emptyList()
        if (line.size == 1) return if (distance(p, line[0]) <= radiusM) listOf(0.0..0.0) else emptyList()

        val frame = LocalFrame(p)
        val result = mutableListOf<ClosedFloatingPointRange<Double>>()
        var openStart = Double.NaN
        var openEnd = Double.NaN
        var ax = frame.x(line[0])
        var ay = frame.y(line[0])
        for (i in 0 until line.size - 1) {
            val bx = frame.x(line[i + 1])
            val by = frame.y(line[i + 1])
            val dx = bx - ax
            val dy = by - ay
            // 解 |a + t (b - a)| = radiusM, 取與 0 至 1 重疊的部分.
            val qa = dx * dx + dy * dy
            val qb = 2 * (ax * dx + ay * dy)
            val qc = ax * ax + ay * ay - radiusM * radiusM
            var t0 = 0.0
            var t1 = -1.0
            if (qa == 0.0) {
                if (qc <= 0) t1 = 1.0
            } else {
                val discriminant = qb * qb - 4 * qa * qc
                if (discriminant >= 0) {
                    val root = sqrt(discriminant)
                    t0 = maxOf((-qb - root) / (2 * qa), 0.0)
                    t1 = minOf((-qb + root) / (2 * qa), 1.0)
                }
            }
            if (t0 <= t1) {
                val length = cumulative[i + 1] - cumulative[i]
                // 線段的端點在範圍內時取該點的累計值, 避免浮點誤差使相鄰兩段接不起來.
                val start = if (t0 == 0.0) cumulative[i] else cumulative[i] + t0 * length
                val end = if (t1 == 1.0) cumulative[i + 1] else cumulative[i] + t1 * length
                if (start <= openEnd) {
                    openEnd = end
                } else {
                    if (!openStart.isNaN()) result += openStart..openEnd
                    openStart = start
                    openEnd = end
                }
            }
            ax = bx
            ay = by
        }
        if (!openStart.isNaN()) result += openStart..openEnd
        return result
    }

    /** 平面上點 p 投影到線段 ab 的比例, 限制在 0 至 1; 線段兩端重合時為 0. */
    internal fun segmentFraction(
        px: Double,
        py: Double,
        ax: Double,
        ay: Double,
        bx: Double,
        by: Double,
    ): Double {
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared == 0.0) return 0.0
        return (((px - ax) * dx + (py - ay) * dy) / lengthSquared).coerceIn(0.0, 1.0)
    }

    /** 以 [origin] 為原點的局部平面座標, 單位 m. */
    internal class LocalFrame(
        origin: LatLong,
    ) {
        private val originLatitude = origin.latitude
        private val originLongitude = origin.longitude
        private val metersPerDegreeLatitude: Double
        private val metersPerDegreeLongitude: Double

        init {
            val phi = Math.toRadians(originLatitude)
            val w = 1 - WGS84_E2 * sin(phi) * sin(phi)
            metersPerDegreeLatitude = Math.toRadians(WGS84_A * (1 - WGS84_E2) / (w * sqrt(w)))
            metersPerDegreeLongitude = Math.toRadians(WGS84_A / sqrt(w) * cos(phi))
        }

        fun x(p: LatLong): Double = (p.longitude - originLongitude) * metersPerDegreeLongitude

        fun y(p: LatLong): Double = (p.latitude - originLatitude) * metersPerDegreeLatitude
    }
}
