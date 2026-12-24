package io.github.nexgus.jiudge.core.profile

import io.github.nexgus.jiudge.core.elevation.Profile
import io.github.nexgus.jiudge.core.elevation.ProfileSample
import io.github.nexgus.jiudge.core.elevation.RecordedPoint
import io.github.nexgus.jiudge.core.elevation.SlopeClass
import io.github.nexgus.jiudge.core.elevation.SlopeScale

/** 曲線上的一點. [x] 的單位依橫軸. */
internal data class CurvePoint(
    val x: Double,
    val elevationM: Double,
)

/** 坡度分級相同的一段連續的曲線. */
internal data class CurveRun(
    val slope: SlopeClass,
    val points: List<CurvePoint>,
)

/**
 * 沿橫軸排列的取樣點與曲線.
 *
 * @param end 橫軸的終點. 以時間為橫軸時, 最後一點之後的停留畫到此處.
 */
internal class ChartSeries(
    private val profile: Profile,
    val axis: Axis,
    end: Double,
) {
    val samples: List<ProfileSample> get() = profile.samples

    // 以時間為橫軸時, 沒有時刻的取樣點不在橫軸上.
    private val placed: List<Int> =
        if (axis ==
            Axis.TIME
        ) {
            samples.indices.filter { samples[it].elapsedMs != null }
        } else {
            samples.indices.toList()
        }

    // 各不相連的部分的第一個取樣點, 末尾另加取樣點數.
    private val starts: List<Int> = listOf(0) + profile.breaks + samples.size

    // 各不相連的部分在橫軸上的起點. 沒有時刻的部分為 null.
    private val startXs: List<Double?> =
        starts.dropLast(1).mapIndexed { part, sample ->
            recorded(part).firstOrNull()?.elapsedMs?.toDouble() ?: samples.getOrNull(sample)?.let { xOf(sample) }
        }

    /** 錄製區段的相接處, 只在以時間為橫軸時標示 (PES §8.3). */
    val junctions: List<Double> = if (axis == Axis.TIME) startXs.filterNotNull().drop(1) else emptyList()

    val runs: List<CurveRun> =
        buildList {
            starts.zipWithNext().forEachIndexed { part, (from, until) ->
                addPart(from, until, startXs.drop(part + 1).firstNotNullOfOrNull { it } ?: end, recorded(part))
            }
        }

    /** 取樣點 [sample] 在橫軸上的位置, 沿取樣點遞增. 不在橫軸上時為 null. */
    fun xOf(sample: Int): Double? =
        when (axis) {
            Axis.DISTANCE -> samples[sample].distanceM
            Axis.TIME -> samples[sample].elapsedMs?.toDouble()
        }

    /** 距 [x] 最近的取樣點的索引. 橫軸上沒有取樣點時為 null. */
    fun nearestSample(x: Double): Int? {
        val after = firstIndex(placed.size) { xOf(placed[it])!! > x }
        if (after == 0) return placed.firstOrNull()
        if (after == placed.size) return placed.last()
        val left = placed[after - 1]
        val right = placed[after]
        return if (x - xOf(left)!! <= xOf(right)!! - x) left else right
    }

    private fun recorded(part: Int): List<RecordedPoint> =
        if (axis ==
            Axis.TIME
        ) {
            profile.recorded.getOrNull(part).orEmpty()
        } else {
            emptyList()
        }

    /**
     * 每個取樣點的分級涵蓋到與相鄰取樣點的距離中點 (PIS §5.2). 沒有海拔的取樣點與相鄰者之間不畫線,
     * 不相連的部分之間亦同. 以時間為橫軸時只畫有時刻的範圍, 它的兩端可能位於兩個取樣點之間.
     *
     * @param nextX 下一部分開始之處.
     * @param recorded 曲線除取樣點之外經過的錄製點.
     */
    private fun MutableList<CurveRun>.addPart(
        from: Int,
        until: Int,
        nextX: Double,
        recorded: List<RecordedPoint>,
    ) {
        var points = mutableListOf<CurvePoint>()
        var slope = SlopeClass.GENTLE
        var unused = 0
        // 前一個取樣點是否有海拔.
        var isConnected = false

        fun finish() {
            if (points.size > 1) add(CurveRun(slope, points))
            points = mutableListOf()
        }
        for (i in from until until) {
            val sample = samples[i]
            val firstUnused = unused
            while (unused < recorded.size && recorded[unused].isBefore(sample)) unused++
            val between = recorded.subList(firstUnused, unused)
            // 與取樣點重合的錄製點不重複加入.
            while (unused < recorded.size && recorded[unused].isAt(sample)) unused++
            if (sample.elevationM == null) {
                finish()
                isConnected = false
                continue
            }
            // 只有一點的部分沒有坡度.
            val next = sample.slopeDeg?.let(SlopeScale::classOf) ?: SlopeClass.GENTLE
            if (isConnected) {
                val leg = Leg(i, between)
                // 前一個取樣點在橫軸上時, 已是目前這一段的最後一點.
                val known = if (xOf(i - 1) != null) 1 else 0
                if (next == slope) {
                    points += leg.points.drop(known)
                } else {
                    val (before, after) = leg.splitHalfway()
                    points += before.drop(known)
                    finish()
                    points += after
                }
            } else {
                xOf(i)?.let { points += CurvePoint(it, sample.elevationM.toDouble()) }
            }
            slope = next
            isConnected = true
        }
        val last = points.lastOrNull()
        // 最後一點至暫停的時刻之間停留不動, 曲線呈水平 (PES §8.3).
        if (axis == Axis.TIME && last != null && nextX > last.x) points += last.copy(x = nextX)
        finish()
    }

    private fun RecordedPoint.isBefore(sample: ProfileSample): Boolean =
        distanceM < sample.distanceM || (distanceM == sample.distanceM && elapsedMs < (sample.elapsedMs ?: 0))

    private fun RecordedPoint.isAt(sample: ProfileSample): Boolean = distanceM == sample.distanceM && elapsedMs == sample.elapsedMs

    /** 取樣點 [to] 與前一個取樣點之間的曲線, 兩者皆有海拔. 其間各點的海拔依距離內插. */
    private inner class Leg(
        to: Int,
        between: List<RecordedPoint>,
    ) {
        private val startM = samples[to - 1].distanceM
        private val lengthM = samples[to].distanceM - startM
        private val startElevationM = samples[to - 1].elevationM!!.toDouble()
        private val endElevationM = samples[to].elevationM!!.toDouble()
        private val distances: List<Double>

        /** 不在橫軸上的取樣點不列入. */
        val points: List<CurvePoint>

        init {
            val startX = xOf(to - 1)
            val endX = xOf(to)
            distances =
                buildList(between.size + 2) {
                    if (startX != null) add(startM)
                    between.mapTo(this) { it.distanceM }
                    if (endX != null) add(samples[to].distanceM)
                }
            points =
                buildList(between.size + 2) {
                    if (startX != null) add(CurvePoint(startX, startElevationM))
                    between.mapTo(this) { CurvePoint(it.elapsedMs.toDouble(), elevationAt(it.distanceM)) }
                    if (endX != null) add(CurvePoint(endX, endElevationM))
                }
        }

        /** 於距離的中點分為前後兩段. 不可取時間的中點, 否則兩種橫軸在同一位置的顏色不同 (PES §8.3). */
        fun splitHalfway(): Pair<List<CurvePoint>, List<CurvePoint>> {
            val halfM = startM + lengthM / 2
            // 有時刻的範圍的一端位於這兩個取樣點之間時, 中點可能在範圍之外.
            if (distances.isEmpty() || distances.last() < halfM) return points to emptyList()
            if (distances.first() > halfM) return emptyList<CurvePoint>() to points
            val after = distances.indexOfFirst { it >= halfM }.coerceAtLeast(1)
            if (after == distances.size) return points to points
            val gapM = distances[after] - distances[after - 1]
            val fraction = if (gapM > 0) (halfM - distances[after - 1]) / gapM else 0.0
            val x = points[after - 1].x + (points[after].x - points[after - 1].x) * fraction
            val middle = CurvePoint(x, (startElevationM + endElevationM) / 2)
            return points.subList(0, after) + middle to listOf(middle) + points.subList(after, points.size)
        }

        private fun elevationAt(distanceM: Double): Double =
            if (lengthM > 0) {
                startElevationM + (endElevationM - startElevationM) * ((distanceM - startM) / lengthM).coerceIn(0.0, 1.0)
            } else {
                startElevationM
            }
    }
}

/** 0 至 [size] 中第一個符合 [matches] 的索引. 符合者皆在不符合者之後. */
internal inline fun firstIndex(
    size: Int,
    matches: (Int) -> Boolean,
): Int {
    var low = 0
    var high = size
    while (low < high) {
        val middle = (low + high) / 2
        if (matches(middle)) high = middle else low = middle + 1
    }
    return low
}
