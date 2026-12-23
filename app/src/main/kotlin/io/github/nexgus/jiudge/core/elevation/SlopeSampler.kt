package io.github.nexgus.jiudge.core.elevation

import io.github.nexgus.jiudge.core.geo.GeoMath
import org.mapsforge.core.model.LatLong
import kotlin.math.atan2

/** 一點的海拔的查詢, 參數為緯度與經度. */
internal typealias ElevationLookup = (Double, Double) -> Elevation

/** 沿路線取樣海拔與坡度 (PIS §5.2). 高程資料無法讀取時, 取樣點的海拔與坡度為 null. */
object SlopeSampler {
    const val SPACING_M = 30.0

    // 終點與最後一個取樣點相距在此以內時視為重合. 兩點過近時, 坡度只反映海拔的捨入誤差.
    private const val END_TOLERANCE_M = 0.01

    /** 取樣一個不相連的部分. */
    fun sample(
        part: List<LatLong>,
        dem: DemElevation,
    ): SlopeProfile = sample(part, dem::elevationAt)

    /**
     * 結果與 [sample] 相同, 但只查詢 [previous] 之後新增的取樣點的海拔.
     *
     * @param previous 對 [part] 的前段取樣的結果. [part] 的前段已改變時, 整條重新取樣.
     */
    fun extend(
        previous: SlopeProfile,
        part: List<LatLong>,
        dem: DemElevation,
    ): SlopeProfile = extend(previous, part, dem::elevationAt)

    internal fun sample(
        part: List<LatLong>,
        elevationAt: ElevationLookup,
    ): SlopeProfile = SlopeProfile(SampledPart(part.toList(), null, elevationAt))

    internal fun extend(
        previous: SlopeProfile,
        part: List<LatLong>,
        elevationAt: ElevationLookup,
    ): SlopeProfile {
        val base = previous.samples as? SampledPart
        return SlopeProfile(SampledPart(part.toList(), base?.takeIf { it.isPrefixOf(part) }, elevationAt))
    }

    /** 長 [totalM] 的部分, 位於間距整數倍處的取樣點數. */
    internal fun gridCount(totalM: Double): Int {
        var last = (totalM / SPACING_M).toInt()
        // 以乘法判定, 使某個取樣點是否存在不受除法的捨入影響, 續算與重新計算的結果因此相同.
        while (last * SPACING_M > totalM) last--
        while ((last + 1) * SPACING_M <= totalM) last++
        return last + 1
    }

    /** 終點是否另為一個取樣點. */
    internal fun hasEndSample(totalM: Double): Boolean = totalM - (gridCount(totalM) - 1) * SPACING_M > END_TOLERANCE_M
}

/**
 * 一個部分的取樣點. 作為 [SlopeProfile.samples] 傳遞時保留計算的依據, 供續算與統計使用.
 *
 * @param base 對 [points] 的前段取樣的結果, 沿用其中的距離與海拔.
 */
internal class SampledPart(
    val points: List<LatLong>,
    base: SampledPart?,
    elevationAt: ElevationLookup,
) : AbstractList<SlopeSample>() {
    /** 各點自起點起的沿線距離. */
    val cumulative: DoubleArray = base?.cumulative?.copyOf(points.size) ?: DoubleArray(points.size)

    val totalM: Double

    /** 各取樣點的海拔的查詢結果. */
    val elevations: List<Elevation>

    private val gridCount: Int
    private val samples: List<SlopeSample>

    init {
        for (i in maxOf(base?.points?.size ?: 0, 1) until points.size) {
            cumulative[i] = cumulative[i - 1] + GeoMath.distance(points[i - 1], points[i])
        }
        totalM = if (points.isEmpty()) 0.0 else cumulative.last()
        // 取樣點數由長度決定, 長度不是有限值時無從取樣.
        require(totalM.isFinite()) { "路線含無效的座標" }
        gridCount = if (points.isEmpty()) 0 else SlopeSampler.gridCount(totalM)
        val hasEnd = points.isNotEmpty() && SlopeSampler.hasEndSample(totalM)
        val distances = DoubleArray(gridCount + if (hasEnd) 1 else 0) { if (it < gridCount) it * SlopeSampler.SPACING_M else totalM }
        elevations =
            distances.mapIndexed { i, distance ->
                // 終點的取樣點在路線變長後不再存在, 因此只沿用間距整數倍處者.
                if (base != null && i < base.gridCount) {
                    base.elevations[i]
                } else {
                    val at = GeoMath.pointAlong(points, cumulative, distance)
                    elevationAt(at.latitude, at.longitude)
                }
            }
        samples = slopes(distances, elevations.map { (it as? Elevation.Value)?.meters })
    }

    override val size: Int get() = samples.size

    override fun get(index: Int): SlopeSample = samples[index]

    fun isPrefixOf(part: List<LatLong>): Boolean = points.size <= part.size && points.indices.all { points[it] == part[it] }

    private fun slopes(
        distances: DoubleArray,
        meters: List<Float?>,
    ): List<SlopeSample> {
        val filled = fillFromNearest(meters)
        return distances.indices.map { i ->
            val from = maxOf(i - 1, 0)
            val to = minOf(i + 1, distances.lastIndex)
            val slope =
                if (meters[i] == null || from == to) {
                    null
                } else {
                    val rise = filled[to]!!.toDouble() - filled[from]!!
                    Math.toDegrees(atan2(rise, distances[to] - distances[from])).toFloat()
                }
            SlopeSample(distances[i], meters[i], slope)
        }
    }

    /** 沒有海拔者取最近一個有海拔者的值, 前後同樣近時取前者. 全部沒有海拔時維持 null. */
    private fun fillFromNearest(meters: List<Float?>): List<Float?> {
        val next = IntArray(meters.size)
        var valid = -1
        for (i in meters.indices.reversed()) {
            if (meters[i] != null) valid = i
            next[i] = valid
        }
        valid = -1
        return meters.indices.map { i ->
            if (meters[i] != null) valid = i
            val after = next[i]
            when {
                valid < 0 -> meters.getOrNull(after)
                after < 0 || i - valid <= after - i -> meters[valid]
                else -> meters[after]
            }
        }
    }
}
