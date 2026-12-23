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

    /** 各取樣點在橫軸上的位置, 遞增. */
    val xs: DoubleArray =
        DoubleArray(samples.size) {
            when (axis) {
                Axis.DISTANCE -> samples[it].distanceM
                Axis.TIME -> samples[it].elapsedMs?.toDouble() ?: 0.0
            }
        }

    /** 錄製區段的相接處, 只在以時間為橫軸時標示 (PES §8.3). */
    val junctions: List<Double> = if (axis == Axis.TIME) profile.breaks.map { xs[it] } else emptyList()

    val runs: List<CurveRun> =
        buildList {
            val starts = listOf(0) + profile.breaks + samples.size
            starts.zipWithNext().forEachIndexed { part, (from, until) ->
                val recorded = if (axis == Axis.TIME) profile.recorded.getOrNull(part) else null
                addPart(from, until, if (until < samples.size) xs[until] else end, recorded.orEmpty())
            }
        }

    /** 距 [x] 最近的取樣點的索引. 至少須有一個取樣點. */
    fun nearestSample(x: Double): Int {
        val after = firstIndex(xs.size) { xs[it] > x }
        if (after == 0) return 0
        if (after == xs.size) return xs.lastIndex
        return if (x - xs[after - 1] <= xs[after] - x) after - 1 else after
    }

    /**
     * 每個取樣點的分級涵蓋到與相鄰取樣點的距離中點 (PIS §5.2). 沒有海拔的取樣點與相鄰者之間不畫線,
     * 不相連的部分之間亦同.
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
            val at = pointAt(i)
            if (at == null) {
                finish()
                continue
            }
            // 只有一點的部分沒有坡度.
            val next = sample.slopeDeg?.let(SlopeScale::classOf) ?: SlopeClass.GENTLE
            if (points.isNotEmpty()) {
                val leg = Leg(i, between)
                if (next == slope) {
                    points += leg.points.drop(1)
                } else {
                    val (before, after) = leg.splitHalfway()
                    points += before.drop(1)
                    finish()
                    points += after
                }
            } else {
                points += at
            }
            slope = next
        }
        val last = points.lastOrNull()
        // 最後一點至暫停的時刻之間停留不動, 曲線呈水平 (PES §8.3).
        if (axis == Axis.TIME && last != null && nextX > last.x) points += last.copy(x = nextX)
        finish()
    }

    private fun pointAt(i: Int): CurvePoint? = samples[i].elevationM?.let { CurvePoint(xs[i], it.toDouble()) }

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
        private val start = pointAt(to - 1)!!
        private val end = pointAt(to)!!
        private val distances = listOf(startM) + between.map { it.distanceM } + samples[to].distanceM

        val points: List<CurvePoint> =
            buildList(between.size + 2) {
                add(start)
                between.mapTo(this) { CurvePoint(it.elapsedMs.toDouble(), elevationAt(it.distanceM)) }
                add(end)
            }

        /** 於距離的中點分為前後兩段. 不可取時間的中點, 否則兩種橫軸在同一位置的顏色不同 (PES §8.3). */
        fun splitHalfway(): Pair<List<CurvePoint>, List<CurvePoint>> {
            val halfM = startM + lengthM / 2
            val after = distances.indexOfFirst { it >= halfM }.coerceAtLeast(1)
            val gapM = distances[after] - distances[after - 1]
            val fraction = if (gapM > 0) (halfM - distances[after - 1]) / gapM else 0.0
            val x = points[after - 1].x + (points[after].x - points[after - 1].x) * fraction
            val middle = CurvePoint(x, (start.elevationM + end.elevationM) / 2)
            return points.subList(0, after) + middle to listOf(middle) + points.subList(after, points.size)
        }

        private fun elevationAt(distanceM: Double): Double =
            if (lengthM > 0) {
                start.elevationM + (end.elevationM - start.elevationM) * ((distanceM - startM) / lengthM).coerceIn(0.0, 1.0)
            } else {
                start.elevationM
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
