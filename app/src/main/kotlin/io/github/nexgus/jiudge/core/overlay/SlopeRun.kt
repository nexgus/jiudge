package io.github.nexgus.jiudge.core.overlay

import io.github.nexgus.jiudge.core.elevation.SlopeClass
import io.github.nexgus.jiudge.core.elevation.SlopeProfile
import io.github.nexgus.jiudge.core.elevation.SlopeScale
import kotlin.math.abs
import kotlin.math.atan2

/** 地圖上坡度分段的最短長度, dp. */
private const val MIN_LENGTH_DP = 24.0

/**
 * 坡度分級相同的一段. 距離為沿整條路線的實際距離.
 *
 * @property slope 沒有海拔時為 null.
 * @property from 沿畫出的線的位置, 單位同 [PathShape.length].
 */
internal class SlopeRun(
    val part: Int,
    val fromM: Double,
    val toM: Double,
    val from: Double,
    val to: Double,
    private val fromElevationM: Double,
    private val toElevationM: Double,
    slope: SlopeClass?,
    isRegraded: Boolean = false,
) {
    val length: Double get() = to - from

    /** 兩端之間的平均坡度, 上坡為正. */
    val degrees: Double = Math.toDegrees(atan2(toElevationM - fromElevationM, toM - fromM))
    val slope: SlopeClass? = if (isRegraded) SlopeScale.classOf(degrees.toFloat()) else slope

    /** 與緊接在後的 [next] 合為一段. */
    fun joined(
        next: SlopeRun,
        isRegraded: Boolean,
    ) = SlopeRun(part, fromM, next.toM, from, next.to, fromElevationM, next.toElevationM, slope, isRegraded)
}

/** 部分 [part] 依取樣點的分級分成的各段. 每個取樣點涵蓋到與相鄰取樣點的中點 (PIS §5.2). */
internal fun slopeRunsOf(
    shape: PathShape,
    part: Int,
    profile: SlopeProfile,
): List<SlopeRun> {
    val samples = profile.samples
    val startM = shape.meters[shape.starts[part]]
    val endM = shape.meters[shape.starts[part + 1] - 1]
    val result = mutableListOf<SlopeRun>()
    for ((i, sample) in samples.withIndex()) {
        val before = samples.getOrNull(i - 1)
        val after = samples.getOrNull(i + 1)
        val fromM = if (before == null) startM else startM + (before.distanceM + sample.distanceM) / 2
        val toM = if (after == null) endM else startM + (sample.distanceM + after.distanceM) / 2
        if (toM <= fromM) continue
        val elevation = sample.elevationM?.toDouble()
        val slope = if (elevation == null) null else sample.slopeDeg?.let(SlopeScale::classOf)
        val run =
            SlopeRun(
                part = part,
                fromM = fromM,
                toM = toM,
                from = shape.lengthAt(part, fromM),
                to = shape.lengthAt(part, toM),
                fromElevationM = middle(elevation, before?.elevationM),
                toElevationM = middle(elevation, after?.elevationM),
                slope = slope,
            )
        result.append(run)
    }
    return result
}

/** 兩個取樣點之間的中點的海拔. 相鄰者沒有海拔時取自己的海拔. */
private fun middle(
    own: Double?,
    neighbor: Float?,
): Double = if (own == null || neighbor == null) own ?: 0.0 else (own + neighbor) / 2

/** 加在最後. 與最後一段同級時合為一段. */
private fun MutableList<SlopeRun>.append(run: SlopeRun) {
    val last = lastOrNull()
    if (last != null && last.slope == run.slope) this[lastIndex] = last.joined(run, isRegraded = false) else add(run)
}

/**
 * 把一個部分中短於 [minLength] 的分段, 由最短者開始併入坡度較接近的相鄰分段, 並以平均坡度重新分級 (PIS §5.10).
 * [runs] 為 [slopeRunsOf] 的結果, 不傳入先前合併的結果.
 */
internal fun mergeShortRuns(
    runs: List<SlopeRun>,
    minLength: Double = MIN_LENGTH_DP,
): List<SlopeRun> {
    val merged = runs.toMutableList()

    fun canJoin(i: Int) = merged.getOrNull(i)?.slope != null

    fun joinAt(
        first: Int,
        isRegraded: Boolean,
    ) {
        merged[first] = merged[first].joined(merged[first + 1], isRegraded)
        merged.removeAt(first + 1)
    }
    while (true) {
        var shortest = -1
        for (i in merged.indices) {
            val run = merged[i]
            if (run.slope == null || run.length >= minLength) continue
            if (shortest >= 0 && run.length >= merged[shortest].length) continue
            if (canJoin(i - 1) || canJoin(i + 1)) shortest = i
        }
        if (shortest < 0) return merged
        val into =
            listOf(shortest - 1, shortest + 1)
                .filter(::canJoin)
                .minBy { abs(merged[it].degrees - merged[shortest].degrees) }
        val first = minOf(shortest, into)
        joinAt(first, isRegraded = true)
        if (canJoin(first + 1) && merged[first + 1].slope == merged[first].slope) joinAt(first, isRegraded = false)
        if (canJoin(first - 1) && merged[first - 1].slope == merged[first].slope) joinAt(first - 1, isRegraded = false)
    }
}
