package io.github.nexgus.jiudge.mockup.screens.map.basemap

import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.PathPoint
import io.github.nexgus.jiudge.mockup.data.PathStats
import io.github.nexgus.jiudge.mockup.theme.SlopeGrade
import java.util.IdentityHashMap
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * 路線各層的寬度 (dp). UX §5.1 只規定層次, 數值由 PIS 以實驗決定;
 * 以下為空殼自選的一組值. 路線畫在實際位置上, 各層皆為總寬. 坡度開關關閉時由外而內為描邊與種類色;
 * 開啟時為邊線 (種類色), 分隔線與核心 (坡度色), 兩者的總寬相同.
 */
internal object RouteDims {
    const val OUTLINE_WIDTH = 16f
    const val EDGE_WIDTH = 13f

    /** 坡度開關開啟時, 邊線佔滿總寬, 只在分隔線之外露出細線. */
    const val SLOPE_EDGE_WIDTH = 16f
    const val SEPARATOR_WIDTH = 13.5f
    const val CORE_WIDTH = 12f

    /** 坡度分段在畫面上的最短長度, 較短者併入相鄰的分段. */
    const val MIN_SLOPE_RUN = 24f

    /** 描邊在邊線之外的寬度 (單側), 也是疊圖上其他標記的描邊寬度. */
    const val OUTLINE = (OUTLINE_WIDTH - EDGE_WIDTH) / 2

    /** 整條路線的寬度; 坡度開關開啟與關閉時相同. */
    const val WIDTH = OUTLINE_WIDTH

    /** 選擇中的路線的外框的總寬; 描邊兩側各露出 2 dp, 不改變線的位置. */
    const val SELECTION_WIDTH = 20f

    /** 導引光帶的總寬. */
    const val BAND_WIDTH = 26f

    /** 所有種類路線的平滑化視窗, 只修圓轉角並壓低定位鋸齒. */
    const val SMOOTH = 8f

    /** 重取樣的間隔. */
    const val RESAMPLE = 2.5f

    /** 判定重複經過同一處的距離 (dp), 另有公尺的下限 [MIN_PASS_M]. */
    const val PASS_DP = 16f

    /** 方向箭頭的間隔 (UX 表 5-2). */
    const val ARROW_SPACING = 64f

    /** 長色帶 (規劃路線) 與短色帶 (量測) 較深一色的線段與週期; 週期整除箭頭間隔, 箭頭因此落在線段中央. */
    const val LONG_DASH_ON = 22f
    const val LONG_DASH_PERIOD = 32f
    const val SHORT_DASH_ON = 8f
    const val SHORT_DASH_PERIOD = 16f
}

/** 重取樣的最小間隔 (公尺), 放大到極限時仍不產生過多的點. */
private const val MIN_RESAMPLE_M = 2.0

/** 重複經過同一處的判定距離下限 (公尺), 涵蓋定位誤差. */
private const val MIN_PASS_M = 15.0

/** 判定重複經過時, 兩點的沿線距離須大於判定距離的此倍數, 才不視為同一次經過. */
private const val PASS_SEPARATION = 6

/** 短於判定距離此倍數的一次經過併入前一段. */
private const val PASS_MIN_RUN = 3

/** 路線卡的按鍵與縮放無關, 以此固定的距離 (公尺) 判定是否重複經過同一處. */
private const val BUTTON_PASS_M = 15.0

/** 判定按鍵有無時的取樣間隔 (公尺). */
private const val BUTTON_STEP_M = 5.0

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

/** 重複經過同一處時, 最後一次經過者在最上面的種類 (PES: 錄製中, 編輯中, 量測中, 原路返回起點); 其餘預設第 1 次在最上面. */
internal val OverlayRouteKind.lastPassOnTop: Boolean
    get() = this != OverlayRouteKind.TRACK && this != OverlayRouteKind.PLAN

/** PES §7: 已開啟的路線, 編輯中的規劃路線與量測的路線有里程標記; 錄製中的錄製軌跡沒有. */
internal val OverlayRouteKind.hasMileage: Boolean
    get() =
        this == OverlayRouteKind.TRACK || this == OverlayRouteKind.PLAN ||
            this == OverlayRouteKind.PLAN_EDITING || this == OverlayRouteKind.MEASURE

/** 有各點標記的種類 (PES §7). */
internal val OverlayRouteKind.hasWaypoints: Boolean
    get() = this == OverlayRouteKind.PLAN || this == OverlayRouteKind.PLAN_EDITING || this == OverlayRouteKind.MEASURE

/** 深淺相間色帶的 (線段, 週期), 單位 dp; 實線為 null. */
internal val OverlayRouteKind.dash: Pair<Float, Float>?
    get() =
        when (this) {
            OverlayRouteKind.PLAN, OverlayRouteKind.PLAN_EDITING -> RouteDims.LONG_DASH_ON to RouteDims.LONG_DASH_PERIOD
            OverlayRouteKind.MEASURE -> RouteDims.SHORT_DASH_ON to RouteDims.SHORT_DASH_PERIOD
            else -> null
        }

/** 把每 dp 公尺數量化為 1/8 個二倍級距, 縮放時不必每幀重算幾何. */
internal fun quantizeMetersPerDp(mpd: Double): Double = 2.0.pow((ln(mpd) / ln(2.0) * 8).roundToInt() / 8.0)

/** 一段坡度分級固定的範圍 (沿線累計公尺) 與兩端的海拔; 沒有海拔時 [grade] 為 null. */
internal class GradeRun(
    val from: Double,
    val to: Double,
    val eleFrom: Double,
    val eleTo: Double,
    val part: Int,
) {
    val length: Double get() = to - from

    /** 兩端之間的平均坡度 (度, 上坡為正). */
    val degrees: Double = Math.toDegrees(atan2(eleTo - eleFrom, to - from))
    val grade: SlopeGrade? = if (degrees.isNaN()) null else SlopeGrade.of(degrees)

    /** 與緊接在後的 [next] 合為一段. */
    fun join(next: GradeRun): GradeRun = GradeRun(from, next.to, eleFrom, next.eleTo, part)
}

/** 相鄰, 屬於同一部分且同級的分段合為一段. */
private fun joinSameGrade(runs: List<GradeRun>): List<GradeRun> {
    val out = ArrayList<GradeRun>()
    for (r in runs) {
        val last = out.lastOrNull()
        if (last != null && last.part == r.part && last.grade == r.grade) out[out.lastIndex] = last.join(r) else out += r
    }
    return out
}

/**
 * 把短於 [minM] 公尺的分段由最短者開始併入坡度較接近的相鄰分段, 以合併後的平均坡度重新分級.
 * 不跨越不相連的部分, 也不與沒有海拔的分段合併.
 */
private fun mergeShortGrades(
    runs: List<GradeRun>,
    minM: Double,
): List<GradeRun> {
    var list = runs
    while (true) {
        fun mergeable(
            i: Int,
            j: Int,
        ): Boolean = j in list.indices && list[j].part == list[i].part && list[j].grade != null

        val i =
            list.indices
                .filter { list[it].length < minM && list[it].grade != null && (mergeable(it, it - 1) || mergeable(it, it + 1)) }
                .minByOrNull { list[it].length } ?: return list
        val j = listOf(i - 1, i + 1).filter { mergeable(i, it) }.minBy { abs(list[it].degrees - list[i].degrees) }
        val first = min(i, j)
        list = joinSameGrade(list.subList(0, first) + list[first].join(list[first + 1]) + list.subList(first + 2, list.size))
    }
}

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
                out += GradeRun(s.dist, e.dist, s.ele ?: Double.NaN, e.ele ?: Double.NaN, s.part)
            }
            joinSameGrade(out)
        }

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

/** 平滑化後的折線 (地圖公尺), 每點帶原始的沿線累計公尺 [a] (非遞減), 第幾次經過 [pass] 與重疊的其他次數 [overlap]. */
internal class ShapePart(
    val x: DoubleArray,
    val y: DoubleArray,
    val a: DoubleArray,
) {
    /** 每點是第幾次經過 (1 起算), 已併入過短的段. */
    val pass: IntArray = IntArray(a.size) { 1 }

    /** 每點附近還有哪幾次經過 (位元遮罩, 第 n 次為第 n 位), 不含該點自己的次數. */
    val overlap: IntArray = IntArray(a.size)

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

/** 同一次經過的一段: [part] 的沿線 [from] 至 [to] 公尺, 第 [pass] 次. */
internal class PassRun(
    val part: Int,
    val from: Double,
    val to: Double,
    val pass: Int,
)

/** 一條路線在某一比例下的幾何. */
internal class RouteShape(
    val raw: RawRoute,
    val parts: List<ShapePart>,
    /** 依行進順序的各次經過, 各部分的段首尾相接. */
    val runs: List<PassRun>,
    /** 建立幾何時的每 dp 公尺數 (已量化). */
    val mpd: Double,
) {
    val maxPass: Int = runs.maxOfOrNull { it.pass } ?: 1

    /** 重複經過同一處的路線 (在此比例下). */
    val repeats: Boolean get() = maxPass > 1

    /**
     * 最上面的次數: 錄製中, 編輯中, 量測中與原路返回起點為最後一次; 已開啟的路線為第 1 次, 每按一次 "切換去回程" 往後一次,
     * 超過在此比例下的最大次數時回到第 1 次.
     */
    val topPass: Int =
        if (raw.route.kind.lastPassOnTop) maxPass else Math.floorMod(raw.route.swapTurn, maxPass) + 1

    /** 次數 [pass] 的上下順序, 愈大者愈上層: 最上面的次數最大, 其餘次數小者較上層. */
    fun rank(pass: Int): Int = if (pass == topPass) Int.MAX_VALUE else -pass

    /** 由下而上的繪製順序. */
    val drawRuns: List<PassRun> = runs.sortedBy { rank(it.pass) }

    /** 在此比例下的坡度分段, 過短者已合併. */
    val gradeRuns: List<GradeRun> by lazy { mergeShortGrades(raw.runs, RouteDims.MIN_SLOPE_RUN * mpd) }
}

/**
 * 依 UX §5.1 建立各路線的幾何: 等距重取樣, 平滑化, 判定每點是第幾次經過並切成各次經過的段.
 * 路線畫在實際位置上, 不偏移.
 */
internal fun buildShapes(
    raws: List<RawRoute>,
    mpd: Double,
): List<RouteShape> {
    val step = max(RouteDims.RESAMPLE * mpd, MIN_RESAMPLE_M)
    val thr = max(RouteDims.PASS_DP * mpd, MIN_PASS_M)
    return raws.map { raw ->
        val parts = raw.parts.map { smoothPart(it, step, RouteDims.SMOOTH * mpd) }
        RouteShape(raw, parts, classifyPasses(parts, thr), mpd)
    }
}

private fun smoothPart(
    p: RawPart,
    step: Double,
    windowM: Double,
): ShapePart {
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
    return ShapePart(x, y, a)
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

private fun cellKey(
    cx: Long,
    cy: Long,
): Long = (cx shl 32) xor (cy and 0xFFFFFFFFL)

/**
 * 沿行進順序判定每點是第幾次經過: 與較早的點相距在 [thr] 以內, 且沿線距離大於 [thr] 的 [PASS_SEPARATION] 倍者,
 * 次數為那些點的最大次數加一, 否則為第 1 次. 點依各部分接續排列, 結果以 (部分, 索引) 的扁平順序回傳.
 */
private fun passesOf(
    parts: List<ShapePart>,
    thr: Double,
): IntArray {
    val total = parts.sumOf { it.size }
    val xs = DoubleArray(total)
    val ys = DoubleArray(total)
    val arcs = DoubleArray(total)
    var k = 0
    for (p in parts) {
        for (i in 0 until p.size) {
            xs[k] = p.x[i]
            ys[k] = p.y[i]
            arcs[k] = p.a[i]
            k++
        }
    }
    val pass = IntArray(total)
    val grid = HashMap<Long, MutableList<Int>>()
    for (i in 0 until total) {
        val cx = floor(xs[i] / thr).toLong()
        val cy = floor(ys[i] / thr).toLong()
        var best = 0
        for (dx in -1L..1L) {
            for (dy in -1L..1L) {
                val list = grid[cellKey(cx + dx, cy + dy)] ?: continue
                for (j in list) {
                    if (arcs[i] - arcs[j] <= PASS_SEPARATION * thr) continue
                    if (hypot(xs[j] - xs[i], ys[j] - ys[i]) > thr) continue
                    best = max(best, pass[j])
                }
            }
        }
        pass[i] = best + 1
        grid.getOrPut(cellKey(cx, cy)) { ArrayList() } += i
    }
    return pass
}

/** 一個部分內連續同次的點 [i0, i1]. */
private class IndexRun(
    val i0: Int,
    var i1: Int,
    var pass: Int,
)

/** 把 [pass] 切成連續同次的段, 短於 [PASS_MIN_RUN] 倍 [thr] 的段併入前一段 (第一段除外), 併入後同次的相鄰段合為一段. */
private fun mergeRuns(
    pass: IntArray,
    a: DoubleArray,
    thr: Double,
): List<IndexRun> {
    val raw = ArrayList<IndexRun>()
    for (i in pass.indices) {
        val last = raw.lastOrNull()
        if (last != null && last.pass == pass[i]) last.i1 = i else raw += IndexRun(i, i, pass[i])
    }
    val out = ArrayList<IndexRun>()
    for (r in raw) {
        val last = out.lastOrNull()
        if (last != null && (last.pass == r.pass || a[r.i1] - a[r.i0] < PASS_MIN_RUN * thr)) {
            last.i1 = r.i1
        } else {
            out += IndexRun(r.i0, r.i1, r.pass)
        }
    }
    return out
}

/** 判定各點的次數, 切成段 (寫回各部分的 [ShapePart.pass]), 並記錄每點附近重疊的其他次數 ([ShapePart.overlap]). */
private fun classifyPasses(
    parts: List<ShapePart>,
    thr: Double,
): List<PassRun> {
    val flat = passesOf(parts, thr)
    val runs = ArrayList<PassRun>()
    var base = 0
    for ((pi, p) in parts.withIndex()) {
        val local = flat.copyOfRange(base, base + p.size)
        base += p.size
        val merged = mergeRuns(local, p.a, thr)
        for ((k, r) in merged.withIndex()) {
            for (i in r.i0..r.i1) p.pass[i] = r.pass
            val to = if (k + 1 < merged.size) p.a[merged[k + 1].i0] else p.a[p.size - 1]
            runs += PassRun(pi, p.a[r.i0], to, r.pass)
        }
    }
    markOverlaps(parts, thr)
    return runs
}

/** 每點附近 (相距 [thr] 以內, 沿線距離大於 [thr] 的 [PASS_SEPARATION] 倍) 其他點的次數, 供判定方向箭頭是否被蓋住. */
private fun markOverlaps(
    parts: List<ShapePart>,
    thr: Double,
) {
    if (parts.all { p -> p.pass.all { it == 1 } }) return
    val grid = HashMap<Long, MutableList<Pair<Int, Int>>>()
    for ((pi, p) in parts.withIndex()) {
        for (i in 0 until p.size) {
            grid.getOrPut(cellKey(floor(p.x[i] / thr).toLong(), floor(p.y[i] / thr).toLong())) { ArrayList() } += pi to i
        }
    }
    for (p in parts) {
        for (i in 0 until p.size) {
            val cx = floor(p.x[i] / thr).toLong()
            val cy = floor(p.y[i] / thr).toLong()
            var mask = 0
            for (dx in -1L..1L) {
                for (dy in -1L..1L) {
                    val list = grid[cellKey(cx + dx, cy + dy)] ?: continue
                    for ((oj, j) in list) {
                        val o = parts[oj]
                        if (o.pass[j] == p.pass[i]) continue
                        if (abs(o.a[j] - p.a[i]) <= PASS_SEPARATION * thr) continue
                        if (hypot(o.x[j] - p.x[i], o.y[j] - p.y[i]) > thr) continue
                        mask = mask or (1 shl min(o.pass[j], 30))
                    }
                }
            }
            p.overlap[i] = mask
        }
    }
}

/** 記憶 [repeatsPlace] 的結果, 以點列的同一性為索引 (範例路線的點列在整個執行期間不變). */
private val repeatCache = IdentityHashMap<List<List<PathPoint>>, Boolean>()

/**
 * 路線是否重複經過同一處, 與縮放無關: 以固定的 15 m 判定, 路線卡的 "切換去回程" 按鍵的有無不隨縮放閃動.
 * 規則與地圖上的相同: 與較早的點相距 15 m 以內且沿線距離大於 15 m 的 6 倍, 短於 45 m 的段併入前一段.
 */
internal fun repeatsPlace(parts: List<List<PathPoint>>): Boolean =
    repeatCache.getOrPut(parts) {
        val shaped =
            parts.filter { it.isNotEmpty() }.let { list ->
                var base = 0.0
                list.map { part ->
                    val x = DoubleArray(part.size) { part[it].x }
                    val y = DoubleArray(part.size) { part[it].y }
                    val a = DoubleArray(part.size)
                    a[0] = base
                    for (i in 1 until part.size) a[i] = a[i - 1] + hypot(x[i] - x[i - 1], y[i] - y[i - 1])
                    base = a[part.size - 1]
                    smoothPart(RawPart(x, y, a), BUTTON_STEP_M, 0.0)
                }
            }
        classifyPasses(shaped, BUTTON_PASS_M).any { it.pass > 1 }
    }
