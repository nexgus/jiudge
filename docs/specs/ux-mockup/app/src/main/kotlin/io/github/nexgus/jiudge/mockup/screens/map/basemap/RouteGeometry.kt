package io.github.nexgus.jiudge.mockup.screens.map.basemap

import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.PathStats
import io.github.nexgus.jiudge.mockup.theme.SlopeGrade
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 路線各層的寬度與間距 (dp). UX §5.1 只規定層次, 數值由 PIS 以實驗決定;
 * 以下為空殼自選的一組值, 在 1:25,000 與更大的比例下可看出去程與回程各自的坡度色與方向箭頭.
 */
internal object RouteDims {
    const val CORE = 4f
    const val SEPARATOR = 1f
    const val EDGE = 1.5f
    const val OUTLINE = 1.5f

    /** 路線的左緣 (描邊外緣) 與實際位置之間的間距. */
    const val GAP = 4f

    /** 整條路線的寬度; 坡度開關關閉時分隔線的位置改畫種類色, 寬度不變. */
    const val WIDTH = CORE + 2 * (SEPARATOR + EDGE + OUTLINE)

    /** 導引光帶比路線寬出的量 (兩側合計). */
    const val BAND_EXTRA = 10f

    /** 錄製軌跡類先平滑化的視窗, 避免定位鋸齒使偏移後的線交疊. */
    const val TRACK_SMOOTH = 24f

    /** 規劃與量測的平滑化視窗, 只修圓轉角. */
    const val PLAN_SMOOTH = 8f

    /** 重取樣的間隔. */
    const val RESAMPLE = 2.5f

    /** 方向箭頭的間隔 (UX 表 5-2). */
    const val ARROW_SPACING = 64f

    /** 長虛線 (規劃路線) 與短虛線 (量測) 的線段與週期; 週期整除箭頭間隔, 箭頭因此落在線段中央. */
    const val LONG_DASH_ON = 22f
    const val LONG_DASH_PERIOD = 32f
    const val SHORT_DASH_ON = 8f
    const val SHORT_DASH_PERIOD = 16f
}

/** 重取樣的最小間隔 (公尺), 放大到極限時仍不產生過多的點. */
private const val MIN_RESAMPLE_M = 2.0

/** 同方向重疊的判定距離下限 (公尺), 涵蓋定位誤差. */
private const val MIN_OVERLAP_M = 15.0

private const val MAX_LANE = 3

/** UX §5.7 的路線順序: 已開啟, 量測, 編輯中, 錄製中, 返回起點. */
internal val OverlayRouteKind.drawOrder: Int
    get() =
        when (this) {
            OverlayRouteKind.TRACK, OverlayRouteKind.PLAN -> 0
            OverlayRouteKind.MEASURE -> 1
            OverlayRouteKind.PLAN_EDITING -> 2
            OverlayRouteKind.RECORDING -> 3
            OverlayRouteKind.RETURN_TO_START -> 4
        }

/** 由定位記錄而成的路線, 平滑化的視窗較大. */
internal val OverlayRouteKind.isRecorded: Boolean
    get() = this == OverlayRouteKind.TRACK || this == OverlayRouteKind.RECORDING || this == OverlayRouteKind.RETURN_TO_START

/** PES §7: 已開啟的路線, 編輯中的規劃路線與量測的路線有里程標記; 錄製中的錄製軌跡沒有. */
internal val OverlayRouteKind.hasMileage: Boolean
    get() =
        this == OverlayRouteKind.TRACK || this == OverlayRouteKind.PLAN ||
            this == OverlayRouteKind.PLAN_EDITING || this == OverlayRouteKind.MEASURE

/** 有各點標記的種類 (PES §7). */
internal val OverlayRouteKind.hasWaypoints: Boolean
    get() = this == OverlayRouteKind.PLAN || this == OverlayRouteKind.PLAN_EDITING || this == OverlayRouteKind.MEASURE

/** 虛線的 (線段, 週期), 單位 dp; 實線為 null. */
internal val OverlayRouteKind.dash: Pair<Float, Float>?
    get() =
        when (this) {
            OverlayRouteKind.PLAN, OverlayRouteKind.PLAN_EDITING -> RouteDims.LONG_DASH_ON to RouteDims.LONG_DASH_PERIOD
            OverlayRouteKind.MEASURE -> RouteDims.SHORT_DASH_ON to RouteDims.SHORT_DASH_PERIOD
            else -> null
        }

/** 把每 dp 公尺數量化為 1/8 個二倍級距, 縮放時不必每幀重算幾何. */
internal fun quantizeMetersPerDp(mpd: Double): Double = 2.0.pow((ln(mpd) / ln(2.0) * 8).roundToInt() / 8.0)

/** 一段坡度分級固定的範圍 (沿線累計公尺); [grade] 為 null 表示沒有海拔. */
internal class GradeRun(
    val from: Double,
    val to: Double,
    val grade: SlopeGrade?,
)

/** 原始點列的一個部分, 帶沿線累計公尺 (不計部分之間的距離, 與 [PathStats.profile] 相同). */
internal class RawPart(
    val x: DoubleArray,
    val y: DoubleArray,
    val a: DoubleArray,
)

/** 與縮放無關的路線資料: 點列, 累計公尺, 坡度分級與各點的位置. */
internal class RawRoute(
    val route: OverlayRoute,
) {
    val parts: List<RawPart>
    val totalM: Double

    init {
        var base = 0.0
        val out = ArrayList<RawPart>()
        for (part in route.parts) {
            if (part.isEmpty()) continue
            val n = part.size
            val x = DoubleArray(n) { part[it].x }
            val y = DoubleArray(n) { part[it].y }
            val a = DoubleArray(n)
            a[0] = base
            for (i in 1 until n) a[i] = a[i - 1] + hypot(x[i] - x[i - 1], y[i] - y[i - 1])
            base = a[n - 1]
            out += RawPart(x, y, a)
        }
        parts = out
        totalM = base
    }

    val start: MapPoint? get() = parts.firstOrNull()?.let { MapPoint(it.x[0], it.y[0]) }
    val end: MapPoint? get() = parts.lastOrNull()?.let { MapPoint(it.x.last(), it.y.last()) }

    /** 依 [PathStats.profile] 每 30 m 的坡度分級, 相鄰同級者合併. */
    val runs: List<GradeRun> =
        run {
            val samples = PathStats.profile(route.parts.filter { it.isNotEmpty() })
            val out = ArrayList<GradeRun>()
            for (k in 0 until samples.size - 1) {
                val s = samples[k]
                val e = samples[k + 1]
                if (e.dist <= s.dist) continue
                val g = s.gradeDeg?.let { SlopeGrade.of(it) }
                val last = out.lastOrNull()
                if (last != null && last.grade == g && last.to == s.dist) {
                    out[out.lastIndex] = GradeRun(last.from, e.dist, g)
                } else {
                    out += GradeRun(s.dist, e.dist, g)
                }
            }
            out
        }

    fun gradeAt(a: Double): SlopeGrade? = runs.firstOrNull { a >= it.from && a < it.to }?.grade

    /** 沿線 [a] 公尺處的實際位置. */
    fun pointAt(a: Double): MapPoint? {
        for (p in parts) {
            val n = p.a.size
            if (a < p.a[0] || a > p.a[n - 1]) continue
            for (i in 1 until n) {
                if (a <= p.a[i]) {
                    val len = p.a[i] - p.a[i - 1]
                    val f = if (len <= 0) 0.0 else (a - p.a[i - 1]) / len
                    return MapPoint(p.x[i - 1] + (p.x[i] - p.x[i - 1]) * f, p.y[i - 1] + (p.y[i] - p.y[i - 1]) * f)
                }
            }
            return MapPoint(p.x[n - 1], p.y[n - 1])
        }
        return null
    }

    /**
     * 各點在路線上的累計公尺, 依序向後搜尋最接近的頂點 (原路來回時不會對到回程); 移動中的點為 NaN.
     */
    val waypointArcs: DoubleArray =
        run {
            val xs = parts.flatMap { it.x.asList() }
            val ys = parts.flatMap { it.y.asList() }
            val arcs = parts.flatMap { it.a.asList() }
            var from = 0
            DoubleArray(route.waypoints.size) { w ->
                if (w == route.movingWaypoint || xs.isEmpty()) return@DoubleArray Double.NaN
                val at = route.waypoints[w].at
                var best = -1
                var bestD = Double.MAX_VALUE
                for (i in from until xs.size) {
                    val d = hypot(xs[i] - at.x, ys[i] - at.y)
                    if (d < bestD) {
                        bestD = d
                        best = i
                    }
                    if (d < 0.5) break
                }
                if (best < 0) {
                    Double.NaN
                } else {
                    from = best
                    arcs[best]
                }
            }
        }

    /** 移動中的點與其相連路段的範圍 (UX 表 5-2); 沒有移動中的點時為 null. */
    val movingRange: ClosedFloatingPointRange<Double>? =
        route.movingWaypoint?.let { m ->
            if (m !in route.waypoints.indices) return@let null
            val lo = (m - 1 downTo 0).firstNotNullOfOrNull { waypointArcs[it].takeIf { v -> !v.isNaN() } } ?: 0.0
            val hi = (m + 1 until route.waypoints.size).firstNotNullOfOrNull { waypointArcs[it].takeIf { v -> !v.isNaN() } } ?: totalM
            lo..hi
        }
}

/** 偏移後的折線 (地圖公尺), 每點帶原始的沿線累計公尺 [a] (非遞減). */
internal class ShapePart(
    val x: DoubleArray,
    val y: DoubleArray,
    val a: DoubleArray,
) {
    val size: Int get() = a.size
    val startA: Double get() = a[0]
    val endA: Double get() = a[a.size - 1]

    /** 第一個累計公尺大於 [v] 的索引. */
    fun upperBound(v: Double): Int {
        var lo = 0
        var hi = a.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (a[mid] <= v) lo = mid + 1 else hi = mid
        }
        return lo
    }

    /** 沿線 [v] 公尺處的位置; 超出兩端時沿端點的方向外推. 結果寫入 [out] (x, y). */
    fun positionAt(
        v: Double,
        out: DoubleArray,
    ) {
        val n = a.size
        if (n == 1) {
            out[0] = x[0]
            out[1] = y[0]
            return
        }
        val i =
            when {
                v <= a[0] -> 1
                v >= a[n - 1] -> n - 1
                else -> upperBound(v).coerceIn(1, n - 1)
            }
        val len = a[i] - a[i - 1]
        if (len < 1e-9) {
            out[0] = x[i]
            out[1] = y[i]
            return
        }
        val f = (v - a[i - 1]) / len
        out[0] = x[i - 1] + (x[i] - x[i - 1]) * f
        out[1] = y[i - 1] + (y[i] - y[i - 1]) * f
    }
}

/** 一條路線在某一比例下的幾何. */
internal class RouteShape(
    val raw: RawRoute,
    val parts: List<ShapePart>,
    /** 建立幾何時的每 dp 公尺數 (已量化). */
    val mpd: Double,
)

/** 平滑化後, 偏移前的一個部分. */
private class SmoothPart(
    val x: DoubleArray,
    val y: DoubleArray,
    val a: DoubleArray,
    val tx: DoubleArray,
    val ty: DoubleArray,
    val lane: DoubleArray,
)

/**
 * 依 UX §5.1 的規則 1 建立各路線的幾何: 等距重取樣, 平滑化, 判定同方向重疊的車道, 向行進方向的右側偏移.
 * [raws] 須已依繪製順序排列; 後畫的路線在同方向重疊處向外偏移.
 */
internal fun buildShapes(
    raws: List<RawRoute>,
    mpd: Double,
): List<RouteShape> {
    val step = max(RouteDims.RESAMPLE * mpd, MIN_RESAMPLE_M)
    val smoothed =
        raws.map { raw ->
            val window = if (raw.route.kind.isRecorded) RouteDims.TRACK_SMOOTH else RouteDims.PLAN_SMOOTH
            raw.parts.map { smoothPart(it, step, window * mpd) }
        }
    assignLanes(smoothed, step, mpd)
    return raws.mapIndexed { r, raw ->
        val parts =
            smoothed[r].map { sp ->
                val offsets = DoubleArray(sp.a.size) { (RouteDims.GAP + RouteDims.WIDTH / 2 + sp.lane[it] * RouteDims.WIDTH) * mpd }
                offsetPart(sp, offsets)
            }
        RouteShape(raw, parts, mpd)
    }
}

private fun smoothPart(
    p: RawPart,
    step: Double,
    windowM: Double,
): SmoothPart {
    val n0 = p.a.size
    val len = p.a[n0 - 1] - p.a[0]
    val count = if (len <= 0) 1 else max(2, ceil(len / step).toInt() + 1)
    val h = if (count > 1) len / (count - 1) else 0.0
    val x = DoubleArray(count)
    val y = DoubleArray(count)
    val a = DoubleArray(count)
    var j = 1
    for (k in 0 until count) {
        val v = p.a[0] + k * h
        while (j < n0 - 1 && p.a[j] < v) j++
        val seg = if (n0 > 1) p.a[j] - p.a[j - 1] else 0.0
        val f = if (seg <= 0) 0.0 else ((v - p.a[j - 1]) / seg).coerceIn(0.0, 1.0)
        if (n0 == 1) {
            x[k] = p.x[0]
            y[k] = p.y[0]
        } else {
            x[k] = p.x[j - 1] + (p.x[j] - p.x[j - 1]) * f
            y[k] = p.y[j - 1] + (p.y[j] - p.y[j - 1]) * f
        }
        a[k] = v
    }
    if (count > 1) {
        x[count - 1] = p.x[n0 - 1]
        y[count - 1] = p.y[n0 - 1]
        a[count - 1] = p.a[n0 - 1]
    }
    // 兩次移動平均, 合計約為 [windowM] 的視窗; 兩端縮小視窗, 端點不動.
    val half = if (h > 0) (windowM / 4 / h).roundToInt() else 0
    if (half > 0) {
        repeat(2) {
            boxFilter(x, half)
            boxFilter(y, half)
        }
    }
    val tx = DoubleArray(count)
    val ty = DoubleArray(count)
    val reach = max(1, half)
    var lastX = 1.0
    var lastY = 0.0
    var found = false
    for (k in 0 until count) {
        val i0 = max(0, k - reach)
        val i1 = min(count - 1, k + reach)
        val dx = x[i1] - x[i0]
        val dy = y[i1] - y[i0]
        val l = hypot(dx, dy)
        if (l > 1e-6) {
            lastX = dx / l
            lastY = dy / l
            if (!found) {
                for (b in 0 until k) {
                    tx[b] = lastX
                    ty[b] = lastY
                }
                found = true
            }
        }
        tx[k] = lastX
        ty[k] = lastY
    }
    return SmoothPart(x, y, a, tx, ty, DoubleArray(count))
}

private fun boxFilter(
    v: DoubleArray,
    half: Int,
) {
    val n = v.size
    if (n < 3) return
    val prefix = DoubleArray(n + 1)
    for (i in 0 until n) prefix[i + 1] = prefix[i] + v[i]
    val out = DoubleArray(n)
    for (i in 0 until n) {
        val r = min(half, min(i, n - 1 - i))
        out[i] = (prefix[i + r + 1] - prefix[i - r]) / (2 * r + 1)
    }
    System.arraycopy(out, 0, v, 0, n)
}

/**
 * 同方向的重疊: 某點附近有較早繪製的路線 (或同一路線較早經過之處) 且方向相近時, 車道為該處的車道加一.
 * 車道先擴張再平均, 使車道變換處漸變.
 */
private fun assignLanes(
    routes: List<List<SmoothPart>>,
    step: Double,
    mpd: Double,
) {
    val thr = max(RouteDims.WIDTH * mpd, MIN_OVERLAP_M)
    val selfSeparation = 6 * thr
    val grid = HashMap<Long, MutableList<Long>>()

    fun cellKey(
        cx: Long,
        cy: Long,
    ): Long = (cx shl 32) xor (cy and 0xFFFFFFFFL)

    fun key(
        r: Int,
        p: Int,
        i: Int,
    ): Long = (r.toLong() shl 48) or (p.toLong() shl 32) or i.toLong()

    for ((r, parts) in routes.withIndex()) {
        for ((pi, sp) in parts.withIndex()) {
            val lanes = IntArray(sp.a.size)
            for (i in sp.a.indices) {
                val x = sp.x[i]
                val y = sp.y[i]
                var lane = 0
                val cx = floor(x / thr).toLong()
                val cy = floor(y / thr).toLong()
                for (dx in -1L..1L) {
                    for (dy in -1L..1L) {
                        val list = grid[cellKey(cx + dx, cy + dy)] ?: continue
                        for (k in list) {
                            val ori = (k ushr 48).toInt()
                            val op = ((k ushr 32) and 0xFFFF).toInt()
                            val oi = (k and 0xFFFFFFFFL).toInt()
                            val o = routes[ori][op]
                            if (hypot(o.x[oi] - x, o.y[oi] - y) > thr) continue
                            if (ori == r && abs(o.a[oi] - sp.a[i]) < selfSeparation) continue
                            if (o.tx[oi] * sp.tx[i] + o.ty[oi] * sp.ty[i] < 0.7) continue
                            lane = max(lane, o.lane[oi].roundToInt() + 1)
                        }
                    }
                }
                lanes[i] = min(lane, MAX_LANE)
                sp.lane[i] = lanes[i].toDouble()
                grid.getOrPut(cellKey(cx, cy)) { ArrayList() } += key(r, pi, i)
            }
            // 擴張再平均, 視窗約 24 dp.
            val k = max(1, (12 * mpd / step).roundToInt())
            val dil = DoubleArray(lanes.size) { i -> (max(0, i - k)..min(lanes.size - 1, i + k)).maxOf { lanes[it] }.toDouble() }
            boxFilter(dil, k)
            System.arraycopy(dil, 0, sp.lane, 0, dil.size)
        }
    }
}

/**
 * 向行進方向的右側偏移 [offsets] 公尺. 左轉處 (外側) 以圓弧接合; 折返處以半圓繞過端點;
 * 右轉處 (內側) 自交而倒退的點剔除.
 */
private fun offsetPart(
    sp: SmoothPart,
    offsets: DoubleArray,
): ShapePart {
    val n = sp.a.size
    val ox = ArrayList<Double>(n + 16)
    val oy = ArrayList<Double>(n + 16)
    val oa = ArrayList<Double>(n + 16)
    var lastPx = Double.NaN
    var lastPy = Double.NaN

    fun emit(
        qx: Double,
        qy: Double,
        a: Double,
        px: Double,
        py: Double,
    ) {
        if (ox.isNotEmpty() && (px != lastPx || py != lastPy)) {
            val dot = (qx - ox.last()) * (px - lastPx) + (qy - oy.last()) * (py - lastPy)
            if (dot < 0) return
        }
        ox += qx
        oy += qy
        oa += a
        lastPx = px
        lastPy = py
    }

    if (n == 1) return ShapePart(doubleArrayOf(sp.x[0]), doubleArrayOf(sp.y[0]), doubleArrayOf(sp.a[0]))
    // 去除重合的點, 方向才有定義.
    val idx = ArrayList<Int>(n)
    for (i in 0 until n) {
        if (idx.isEmpty() || hypot(sp.x[i] - sp.x[idx.last()], sp.y[i] - sp.y[idx.last()]) > 0.05) idx += i
    }
    if (idx.size == 1) return ShapePart(doubleArrayOf(sp.x[0]), doubleArrayOf(sp.y[0]), doubleArrayOf(sp.a[0]))
    val m = idx.size

    fun dir(
        i0: Int,
        i1: Int,
    ): Pair<Double, Double> {
        val dx = sp.x[i1] - sp.x[i0]
        val dy = sp.y[i1] - sp.y[i0]
        val l = sqrt(dx * dx + dy * dy)
        return dx / l to dy / l
    }
    for (k in 0 until m) {
        val i = idx[k]
        val px = sp.x[i]
        val py = sp.y[i]
        val off = offsets[i]
        val dPrev = if (k > 0) dir(idx[k - 1], i) else null
        val dNext = if (k < m - 1) dir(i, idx[k + 1]) else null
        if (dPrev == null || dNext == null) {
            val d = dPrev ?: dNext!!
            emit(px + d.second * off, py - d.first * off, sp.a[i], px, py)
            continue
        }
        val cross = dPrev.first * dNext.second - dPrev.second * dNext.first
        val dot = dPrev.first * dNext.first + dPrev.second * dNext.second
        val theta = atan2(cross, dot)
        // 右側法向量 (地圖座標 y 向北): (dy, -dx).
        val n0x = dPrev.second
        val n0y = -dPrev.first
        if (theta > 0.35 || theta < -2.6) {
            val sweep = if (theta > 0) theta else 2 * PI + theta
            val steps = ceil(sweep / 0.3).toInt()
            val phi0 = atan2(n0y, n0x)
            for (s in 0..steps) {
                val phi = phi0 + sweep * s / steps
                emit(px + cos(phi) * off, py + sin(phi) * off, sp.a[i], px, py)
            }
        } else {
            val n1x = dNext.second
            val n1y = -dNext.first
            var bx = n0x + n1x
            var by = n0y + n1y
            val bl = hypot(bx, by)
            if (bl < 1e-9) {
                bx = n0x
                by = n0y
            } else {
                bx /= bl
                by /= bl
            }
            val miter = 1.0 / max(cos(theta / 2), 0.5)
            emit(px + bx * off * miter, py + by * off * miter, sp.a[i], px, py)
        }
    }
    return ShapePart(ox.toDoubleArray(), oy.toDoubleArray(), oa.toDoubleArray())
}
