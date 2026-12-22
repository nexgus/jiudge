package io.github.nexgus.jiudge.mockup.data

import kotlin.math.max
import kotlin.math.min

/**
 * 剖面圖的橫軸 (PES §8.2, §8.3). 距離橫軸與時間橫軸共用同一組取樣點; 兩者只在橫軸位置與曲線的頂點不同.
 *
 * @param time 橫軸為經過時間.
 * @param total 橫軸的全程 (距離為公尺, 時間為秒).
 * @param sampleX 各取樣點在橫軸上的位置, 非遞減.
 * @param vx 曲線頂點在橫軸上的位置, 非遞減. 距離橫軸的頂點為取樣點; 時間橫軸的頂點為錄製軌跡的各點, 使停留不動的期間呈水平.
 * @param vy 曲線頂點的海拔.
 * @param vGradeDeg 曲線頂點至下一頂點的坡度顏色所依的坡度 (度), 與距離橫軸同一位置相同; NaN 為沒有坡度.
 * @param junctions 錄製區段相接處在橫軸上的位置; 距離橫軸沒有.
 * @param minSpan 可見範圍的下限 (PES §8.2: 300 m, 時間為 5 分鐘).
 */
class ProfileAxis(
    val time: Boolean,
    val total: Double,
    val sampleX: DoubleArray,
    val vx: DoubleArray,
    val vy: DoubleArray,
    val vGradeDeg: DoubleArray,
    val junctions: List<Double>,
    val minSpan: Double,
)

/** 剖面圖橫軸的計算, 只依幾何與時間運算, 不依賴 Compose. */
object ProfileAxes {
    const val MIN_SPAN_M = 300.0
    const val MIN_SPAN_S = 300.0

    /** 距離橫軸: 曲線依取樣點繪製. */
    fun distance(pts: List<ProfileSample>): ProfileAxis {
        val x = DoubleArray(pts.size) { pts[it].dist }
        return ProfileAxis(
            time = false,
            total = if (pts.isEmpty()) 0.0 else pts.last().dist,
            sampleX = x,
            vx = x,
            vy = DoubleArray(pts.size) { pts[it].ele ?: 0.0 },
            vGradeDeg = DoubleArray(pts.size) { pts[it].gradeDeg ?: Double.NaN },
            junctions = emptyList(),
            minSpan = MIN_SPAN_M,
        )
    }

    /**
     * 各錄製區段的時間 (毫秒): 第一點至該區段暫停或結束的時刻, 沒有該時刻的紀錄時為最後一點 (PES §8.1).
     * 與 [PathStats.of] 的總時間同一定義.
     */
    fun segmentDurationsMs(
        parts: List<List<PathPoint>>,
        segmentEnds: List<Long?>,
    ): List<Long> =
        parts.mapIndexed { idx, part ->
            val first = part.firstOrNull()?.time
            if (first == null) {
                0L
            } else {
                val end = segmentEnds.getOrNull(idx) ?: part.last().time ?: first
                max(0L, end - first)
            }
        }

    /** 各取樣點的經過時間 (秒): 自第一點起算, 錄製區段之間的時間不計入 (PES §8.3). */
    fun elapsed(
        pts: List<ProfileSample>,
        parts: List<List<PathPoint>>,
        segmentEnds: List<Long?>,
    ): DoubleArray {
        val dur = segmentDurationsMs(parts, segmentEnds)
        val offsets = offsets(dur)
        return DoubleArray(pts.size) {
            val s = pts[it]
            val first = parts.getOrNull(s.part)?.firstOrNull()?.time
            val t = s.time
            val inPart = if (first == null || t == null) 0L else (t - first).coerceIn(0L, dur[s.part])
            (offsets[s.part] + inPart) / 1000.0
        }
    }

    /** 各錄製區段起點的經過時間 (毫秒). */
    private fun offsets(dur: List<Long>): List<Long> {
        val out = ArrayList<Long>()
        var acc = 0L
        for (d in dur) {
            out += acc
            acc += d
        }
        return out
    }

    /**
     * 時間橫軸; 總時間為零時回傳 null (PES §8.3: "時間" 停用).
     * 曲線依錄製軌跡的各點繪製, 海拔取自高程資料; 坡度顏色取該點所在位置的取樣區間, 與距離橫軸同一位置相同.
     *
     * @param route 路線上的點, 時間為各點的時間 ([ProfilePlaces.routePoints]).
     * @param elapsed 各取樣點的經過時間 ([elapsed]).
     */
    fun time(
        pts: List<ProfileSample>,
        route: List<RoutePoint>,
        parts: List<List<PathPoint>>,
        segmentEnds: List<Long?>,
        elapsed: DoubleArray,
    ): ProfileAxis? {
        val dur = segmentDurationsMs(parts, segmentEnds)
        val totalMs = dur.sum()
        if (totalMs <= 0L || pts.isEmpty()) return null
        val offsets = offsets(dur)
        val sampleDist = DoubleArray(pts.size) { pts[it].dist }
        val xs = ArrayList<Double>()
        val ys = ArrayList<Double>()
        val gs = ArrayList<Double>()
        for (rp in route) {
            val t = rp.time ?: continue
            val first = parts[rp.part].firstOrNull()?.time ?: continue
            val ele = AreaMap.elevation(rp.x, rp.y) ?: continue
            val inPart = (t - first).coerceIn(0L, dur[rp.part])
            xs += (offsets[rp.part] + inPart) / 1000.0
            ys += ele
            val si = floorIndex(sampleDist, rp.dist)
            gs += pts[si].gradeDeg ?: Double.NaN
        }
        if (xs.size < 2) return null
        return ProfileAxis(
            time = true,
            total = totalMs / 1000.0,
            sampleX = elapsed,
            vx = xs.toDoubleArray(),
            vy = ys.toDoubleArray(),
            vGradeDeg = gs.toDoubleArray(),
            junctions = offsets.drop(1).map { it / 1000.0 },
            minSpan = min(MIN_SPAN_S, totalMs / 1000.0),
        )
    }

    /** 遞增的 [xs] 中不大於 [v] 的最後一個索引; 都大於 [v] 時為 0. */
    fun floorIndex(
        xs: DoubleArray,
        v: Double,
    ): Int {
        var lo = 0
        var hi = xs.lastIndex
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (xs[mid] <= v) lo = mid else hi = mid - 1
        }
        return lo
    }

    /** 時間橫軸的刻度間隔 (秒), 由小到大. */
    private val TIME_STEPS = doubleArrayOf(60.0, 120.0, 300.0, 600.0, 900.0, 1200.0, 1800.0, 3600.0, 7200.0, 10800.0, 21600.0, 43200.0)

    /** 時間橫軸 [lo] 至 [hi] 秒之間的刻度, 最多 [count] + 1 個, 位在整分鐘. */
    fun timeTicks(
        lo: Double,
        hi: Double,
        count: Int,
    ): List<Double> {
        if (hi <= lo) return emptyList()
        val step = TIME_STEPS.firstOrNull { (hi - lo) / it <= count + 1 } ?: TIME_STEPS.last()
        val out = ArrayList<Double>()
        var t = kotlin.math.ceil(lo / step) * step
        while (t <= hi + 1e-9) {
            out += t
            t += step
        }
        return out
    }

    /** 時間橫軸的刻度文字, "時:分" (PES §8.3). */
    fun timeLabel(seconds: Double): String {
        val m = Math.round(seconds / 60.0)
        return String.format(java.util.Locale.US, "%d:%02d", m / 60, m % 60)
    }
}
