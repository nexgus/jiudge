package io.github.nexgus.jiudge.core.overlay

import io.github.nexgus.jiudge.core.geo.GeoMath
import org.mapsforge.core.model.Rectangle
import org.mapsforge.core.util.LatLongUtils
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 路線的形狀的計算條件.
 *
 * @property worldSize 全世界的寬度. 決定形狀的座標單位, 地圖上為 dp.
 * @property stepM 重取樣的間隔.
 * @property smoothing 每次移動平均的半寬, 點數.
 * @property reach 重複經過同一處的判定距離, 單位同 [worldSize].
 */
internal class Sampling(
    val worldSize: Double,
    val stepM: Double,
    val smoothing: Int,
    val reach: Double,
) {
    companion object {
        private const val STEP_DP = 2.5
        private const val MIN_STEP_M = 2.0
        private const val SMOOTHING_DP = 8.0

        /** 路線的總寬, dp. */
        private const val WIDTH_DP = 16.0

        /** 涵蓋兩次定位的誤差. */
        private const val MIN_REACH_M = 15.0
        private const val GROUND_STEP_M = 5.0

        /** 地圖上的畫法 (PIS §5.10). [worldDp] 為目前縮放下全世界的寬度. */
        fun onScreen(
            worldDp: Double,
            metersPerDp: Double,
        ): Sampling {
            val stepM = maxOf(STEP_DP * metersPerDp, MIN_STEP_M)
            return Sampling(
                worldSize = worldDp,
                stepM = stepM,
                smoothing = (SMOOTHING_DP / 4 * metersPerDp / stepM).roundToInt(),
                reach = maxOf(WIDTH_DP, MIN_REACH_M / metersPerDp),
            )
        }

        /** 不隨縮放改變的判定. 單位為 m. */
        fun onGround(latitude: Double): Sampling =
            Sampling(
                worldSize = 2 * PI * LatLongUtils.EQUATORIAL_RADIUS * cos(Math.toRadians(latitude)),
                stepM = GROUND_STEP_M,
                smoothing = 0,
                reach = MIN_REACH_M,
            )
    }
}

/** 部分 [part] 上沿畫出的線 [from] 至 [to] 的一段. */
internal class LineSpan(
    val part: Int,
    val from: Double,
    val to: Double,
)

/** 畫面範圍內的各段, 與包住它們的矩形. 沒有任何一段時 [bounds] 為 null. */
internal class VisibleLine(
    val spans: List<LineSpan>,
    val bounds: Rectangle?,
)

/**
 * 一條路線在某一縮放下畫出的線, 即重取樣並平滑後的各點. 各部分接續排列.
 *
 * @property x 平面座標, 單位由 [sampling] 決定, 北方在上.
 * @property meters 各點沿整條路線的實際距離.
 * @property length 各點沿畫出的線的距離, 單位同 [x], 不計部分之間的空隙.
 * @property starts 各部分第一點的索引, 末尾另有總點數.
 */
internal class PathShape private constructor(
    val line: PathLine,
    val sampling: Sampling,
    val x: DoubleArray,
    val y: DoubleArray,
    val meters: DoubleArray,
    val length: DoubleArray,
    val starts: IntArray,
) {
    val size: Int get() = x.size
    val partCount: Int get() = starts.size - 1

    /** 每 [CHUNK] 段為一塊, 依序為左, 上, 右, 下. 用於略去畫面外的部分. */
    private val boxes: Array<DoubleArray> = Array(partCount, ::boxesOf)

    fun startOf(part: Int): Double = length[starts[part]]

    fun endOf(part: Int): Double = length[starts[part + 1] - 1]

    /** 部分 [part] 上沿畫出的線 [at] 處的位置, 寫入 [out]. 超出兩端時沿端點的方向延長. */
    fun positionAt(
        part: Int,
        at: Double,
        out: DoubleArray,
    ) {
        val last = starts[part + 1] - 1
        if (last == starts[part]) {
            out[0] = x[last]
            out[1] = y[last]
            return
        }
        val i = firstAfter(part, at).coerceIn(starts[part] + 1, last)
        val step = length[i] - length[i - 1]
        val fraction = if (step > 0) (at - length[i - 1]) / step else 0.0
        out[0] = x[i - 1] + (x[i] - x[i - 1]) * fraction
        out[1] = y[i - 1] + (y[i] - y[i - 1]) * fraction
    }

    /** 部分 [part] 中第一個位於 [at] 之後的點的索引. 沒有時為該部分的末尾. */
    fun firstAfter(
        part: Int,
        at: Double,
    ): Int {
        var low = starts[part]
        var high = starts[part + 1]
        while (low < high) {
            val middle = (low + high) ushr 1
            if (length[middle] <= at) low = middle + 1 else high = middle
        }
        return low
    }

    /** 實際距離 [distanceM] 在畫出的線上的位置. [distanceM] 限於部分 [part] 之內. */
    fun lengthAt(
        part: Int,
        distanceM: Double,
    ): Double {
        val first = starts[part]
        val last = starts[part + 1] - 1
        if (first == last) return length[first]
        val i = (first + ((distanceM - meters[first]) / sampling.stepM).toInt()).coerceIn(first, last - 1)
        val step = meters[i + 1] - meters[i]
        val fraction = if (step > 0) ((distanceM - meters[i]) / step).coerceIn(0.0, 1.0) else 0.0
        return length[i] + (length[i + 1] - length[i]) * fraction
    }

    /** 畫出的線上 [at] 處沿整條路線的實際距離. [at] 限於部分 [part] 之內. */
    fun metersAt(
        part: Int,
        at: Double,
    ): Double {
        val last = starts[part + 1] - 1
        if (last == starts[part]) return meters[last]
        val i = firstAfter(part, at).coerceIn(starts[part] + 1, last)
        val step = length[i] - length[i - 1]
        val fraction = if (step > 0) ((at - length[i - 1]) / step).coerceIn(0.0, 1.0) else 0.0
        return meters[i - 1] + (meters[i] - meters[i - 1]) * fraction
    }

    /** 與 [area] 相交的各段. 以塊為單位, 因此略大於 [area]. */
    fun visibleIn(area: Rectangle): VisibleLine {
        val spans = mutableListOf<LineSpan>()
        var left = Double.POSITIVE_INFINITY
        var top = Double.POSITIVE_INFINITY
        var right = Double.NEGATIVE_INFINITY
        var bottom = Double.NEGATIVE_INFINITY
        for (part in 0 until partCount) {
            var open = -1
            val box = boxes[part]
            val count = box.size / 4
            for (c in 0..count) {
                val isVisible = c < count && box.isNear(c, area.left, area.top, area.right, area.bottom)
                if (isVisible) {
                    if (open < 0) open = c
                    left = minOf(left, box[4 * c])
                    top = minOf(top, box[4 * c + 1])
                    right = maxOf(right, box[4 * c + 2])
                    bottom = maxOf(bottom, box[4 * c + 3])
                } else if (open >= 0) {
                    val last = minOf(starts[part] + c * CHUNK, starts[part + 1] - 1)
                    spans += LineSpan(part, length[starts[part] + open * CHUNK], length[last])
                    open = -1
                }
            }
        }
        return VisibleLine(spans, if (spans.isEmpty()) null else Rectangle(left, top, right, bottom))
    }

    /** 畫出的線與 ([px], [py]) 的距離是否在 [limit] 以內. */
    fun isWithin(
        px: Double,
        py: Double,
        limit: Double,
    ): Boolean {
        for (part in 0 until partCount) {
            val box = boxes[part]
            for (c in 0 until box.size / 4) {
                if (!box.isNear(c, px - limit, py - limit, px + limit, py + limit)) continue
                val first = starts[part] + c * CHUNK
                for (i in first until minOf(first + CHUNK, starts[part + 1] - 1)) if (segmentDistance(i, px, py) <= limit) return true
            }
        }
        return false
    }

    /** 第 [i] 點至下一點的線段與 ([px], [py]) 的距離. */
    fun segmentDistance(
        i: Int,
        px: Double,
        py: Double,
    ): Double {
        val t = GeoMath.segmentFraction(px, py, x[i], y[i], x[i + 1], y[i + 1])
        return hypot(x[i] + (x[i + 1] - x[i]) * t - px, y[i] + (y[i + 1] - y[i]) * t - py)
    }

    private fun DoubleArray.isNear(
        chunk: Int,
        left: Double,
        top: Double,
        right: Double,
        bottom: Double,
    ) = this[4 * chunk] <= right && this[4 * chunk + 1] <= bottom && this[4 * chunk + 2] >= left && this[4 * chunk + 3] >= top

    private fun boxesOf(part: Int): DoubleArray {
        val first = starts[part]
        val segments = starts[part + 1] - 1 - first
        val result = DoubleArray((segments + CHUNK - 1) / CHUNK * 4)
        for (c in 0 until result.size / 4) {
            val from = first + c * CHUNK
            var left = x[from]
            var top = y[from]
            var right = left
            var bottom = top
            for (i in from + 1..minOf(from + CHUNK, starts[part + 1] - 1)) {
                left = minOf(left, x[i])
                top = minOf(top, y[i])
                right = maxOf(right, x[i])
                bottom = maxOf(bottom, y[i])
            }
            result[4 * c] = left
            result[4 * c + 1] = top
            result[4 * c + 2] = right
            result[4 * c + 3] = bottom
        }
        return result
    }

    companion object {
        private const val CHUNK = 32

        /**
         * [previous] 為同一條路線在相同縮放下先前的結果. 只重新計算改變之處與平滑的視窗所及的部分 (PIS §5.10).
         */
        fun of(
            line: PathLine,
            sampling: Sampling,
            previous: PathShape? = null,
        ): PathShape {
            val starts = IntArray(line.partCount + 1)
            for (p in 0 until line.partCount) starts[p + 1] = starts[p] + sampleCount(line, p, sampling)
            val total = starts.last()
            val kept = previous?.let { keptSamples(line, sampling, starts, it) } ?: 0

            fun carried(values: DoubleArray?) = values?.copyInto(DoubleArray(total), endIndex = kept) ?: DoubleArray(total)
            val x = carried(previous?.x)
            val y = carried(previous?.y)
            val meters = carried(previous?.meters)
            val length = carried(previous?.length)
            for (p in 0 until line.partCount) {
                val from = maxOf(kept, starts[p])
                if (from >= starts[p + 1]) continue
                fill(line, p, sampling, starts, from, x, y, meters)
                for (i in from until starts[p + 1]) {
                    length[i] =
                        when {
                            i == 0 -> 0.0
                            i == starts[p] -> length[i - 1]
                            else -> length[i - 1] + hypot(x[i] - x[i - 1], y[i] - y[i - 1])
                        }
                }
            }
            return PathShape(line, sampling, x, y, meters, length, starts)
        }

        /** 新的結果與 [previous] 由起點起必定相同的點數. */
        fun keptSamples(
            shape: PathShape,
            previous: PathShape,
        ): Int = keptSamples(shape.line, shape.sampling, shape.starts, previous)

        private fun keptSamples(
            line: PathLine,
            sampling: Sampling,
            starts: IntArray,
            previous: PathShape,
        ): Int {
            val common = line.commonPoints(previous.line)
            for (p in 0 until minOf(line.partCount, previous.partCount)) {
                val isWhole = common >= line.starts[p + 1] && common >= previous.line.starts[p + 1]
                if (isWhole && line.starts[p + 1] == previous.line.starts[p + 1]) continue
                if (common <= line.starts[p]) return starts[p]
                val first = line.starts[p]
                val fixed = floor((line.meters[common - 1] - line.meters[first]) / sampling.stepM).toInt() + 1
                // 部分的最後一個取樣點為其終點, 終點改變後不再沿用.
                val lastShared = minOf(starts[p + 1] - starts[p], previous.starts[p + 1] - previous.starts[p]) - 1
                return starts[p] + (minOf(fixed, lastShared) - 2 * sampling.smoothing).coerceAtLeast(0)
            }
            return minOf(starts.last(), previous.starts.last())
        }

        private fun sampleCount(
            line: PathLine,
            part: Int,
            sampling: Sampling,
        ): Int {
            val lengthM = line.meters[line.starts[part + 1] - 1] - line.meters[line.starts[part]]
            return if (lengthM > 0) ceil(lengthM / sampling.stepM).toInt() + 1 else 1
        }

        /** 計算部分 [part] 自索引 [from] 起的各點. */
        private fun fill(
            line: PathLine,
            part: Int,
            sampling: Sampling,
            starts: IntArray,
            from: Int,
            x: DoubleArray,
            y: DoubleArray,
            meters: DoubleArray,
        ) {
            val first = starts[part]
            val count = starts[part + 1] - first
            val lineFirst = line.starts[part]
            val lineLast = line.starts[part + 1] - 1
            // 平滑兩次, 因此另取前方兩個半寬的點.
            val low = (from - first - 2 * sampling.smoothing).coerceAtLeast(0)
            var rawX = DoubleArray(count - low)
            var rawY = DoubleArray(count - low)
            var j = lineFirst + 1
            if (low > 0) {
                val found = line.meters.binarySearch(line.meters[lineFirst] + low * sampling.stepM, lineFirst, lineLast + 1)
                j = maxOf(if (found >= 0) found else -found - 1, j)
            }
            for (k in low until count) {
                val at = line.meters[lineFirst] + k * sampling.stepM
                val isLast = k == count - 1
                while (j < lineLast && line.meters[j] < at) j++
                val i = k - low
                if (isLast || j > lineLast) {
                    val source = if (k == 0) lineFirst else lineLast
                    rawX[i] = line.x[source] * sampling.worldSize
                    rawY[i] = line.y[source] * sampling.worldSize
                } else {
                    val span = line.meters[j] - line.meters[j - 1]
                    val fraction = if (span > 0) ((at - line.meters[j - 1]) / span).coerceIn(0.0, 1.0) else 0.0
                    rawX[i] = (line.x[j - 1] + (line.x[j] - line.x[j - 1]) * fraction) * sampling.worldSize
                    rawY[i] = (line.y[j - 1] + (line.y[j] - line.y[j - 1]) * fraction) * sampling.worldSize
                }
                if (first + k >= from) meters[first + k] = if (isLast) line.meters[lineLast] else at
            }
            if (sampling.smoothing > 0) {
                repeat(2) {
                    rawX = averaged(rawX, sampling.smoothing)
                    rawY = averaged(rawY, sampling.smoothing)
                }
            }
            rawX.copyInto(x, from, from - first - low)
            rawY.copyInto(y, from, from - first - low)
        }

        /** 移動平均. 兩端的視窗依剩餘的點數縮小, 因此端點不動. */
        private fun averaged(
            values: DoubleArray,
            half: Int,
        ): DoubleArray =
            DoubleArray(values.size) { i ->
                val radius = minOf(half, i, values.size - 1 - i)
                // 直接相加而不用累計和, 使結果只取決於視窗內的值, 續算與整條重新計算相同.
                var sum = 0.0
                for (k in i - radius..i + radius) sum += values[k]
                sum / (2 * radius + 1)
            }
    }
}
