package io.github.nexgus.jiudge.mockup.screens.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nexgus.jiudge.mockup.data.ProfileSample
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.SlopeGrade
import io.github.nexgus.jiudge.mockup.theme.Sym
import io.github.nexgus.jiudge.mockup.theme.tabular
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** 垂直誇張的上限 (PES §8.2). */
private const val MAX_EXAGGERATION = 25.0

/** 橫軸可見範圍的下限 (公尺, PES §8.2). */
private const val MIN_SPAN_M = 300.0

/** 座標軸文字與繪圖區之間的空隙. */
private val AXIS_GAP = 6.dp
private val PLOT_TOP = 10.dp
private val PLOT_RIGHT = 12.dp
private val INFO_WIDTH = 176.dp
private val INFO_LINE = 20.dp
private val INFO_MARGIN = 8.dp

/** 候選位置的水平間隔. */
private val INFO_STEP = 24.dp

/** 方塊與曲線之間至少保留的間隙, 加上線寬的一半 (1 dp). */
private val INFO_CLEARANCE = 6.dp

/** 游標圓點的外圈半徑. */
private val CURSOR_RING = 7.dp

/**
 * 高程剖面圖 (PES §8.2, UX 第 6 章).
 *
 * @param pts 有海拔的取樣點, 沿路線依距離遞增.
 * @param total 全程距離 (公尺).
 * @param isTrack 錄製軌跡; 游標資訊另列時間.
 * @param cursor 游標所在的取樣點索引; -1 為沒有游標.
 * @param viewStart 橫軸可見範圍的起點 (公尺).
 * @param viewEnd 橫軸可見範圍的終點 (公尺); 負值為全程.
 */
@Composable
fun ElevationProfile(
    pts: List<ProfileSample>,
    total: Double,
    isTrack: Boolean,
    cursor: Int,
    onCursor: (Int) -> Unit,
    viewStart: Float,
    viewEnd: Float,
    onView: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    onInfoExternal: (Boolean) -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val slope = Jiudge.slope
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = Jiudge.type.label.copy(color = cs.onSurfaceVariant)
    val gridColor = cs.outlineVariant
    val cursorColor = cs.onSurface
    val surfaceColor = cs.surface

    BoxWithConstraints(modifier) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val yLabelSample = remember(labelStyle, density) { measurer.measure("0000 m", labelStyle, maxLines = 1) }
        val gap = with(density) { AXIS_GAP.toPx() }
        val left = yLabelSample.size.width + gap * 2
        val top = with(density) { PLOT_TOP.toPx() }
        val right = wPx - with(density) { PLOT_RIGHT.toPx() }
        val bottom = hPx - yLabelSample.size.height - gap * 2
        val plotW = max(1f, right - left)
        val plotH = max(1f, bottom - top)

        val minSpan = min(MIN_SPAN_M, total)
        val x1 = if (viewEnd < 0f) total else viewEnd.toDouble()
        val x0 = viewStart.toDouble().coerceIn(0.0, max(0.0, x1 - minSpan))
        val span = max(1.0, x1 - x0)
        val yr = yRange(pts, x0, x1, plotW.toDouble(), plotH.toDouble())
        val yLo = yr.first
        val yHi = yr.second

        fun px(d: Double): Float = (left + (d - x0) / span * plotW).toFloat()

        fun py(e: Double): Float = (bottom - (e - yLo) / (yHi - yLo) * plotH).toFloat()

        val nowPts by rememberUpdatedState(pts)
        val nowStart by rememberUpdatedState(x0)
        val nowEnd by rememberUpdatedState(x1)
        val nowTotal by rememberUpdatedState(total)
        val nowOnCursor by rememberUpdatedState(onCursor)
        val nowOnView by rememberUpdatedState(onView)
        val nowCursor by rememberUpdatedState(cursor)

        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(left, plotW) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var multi = false
                        val cursorBefore = nowCursor

                        fun setCursor(x: Float) {
                            val s = nowStart
                            val e = nowEnd
                            val d = s + (x - left) / plotW * (e - s)
                            nowOnCursor(nearest(nowPts, d))
                        }
                        setCursor(down.position.x)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) {
                                if (!multi) nowOnCursor(cursorBefore)
                                multi = true
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val s = nowStart
                                val e = nowEnd
                                val oldSpan = e - s
                                val newSpan = (oldSpan / zoom).coerceIn(min(MIN_SPAN_M, nowTotal), nowTotal)
                                val frac = ((centroid.x - left) / plotW).coerceIn(0f, 1f)
                                val anchor = s + frac * oldSpan
                                var ns = anchor - frac * newSpan - pan.x / plotW * newSpan
                                ns = ns.coerceIn(0.0, max(0.0, nowTotal - newSpan))
                                nowOnView(ns.toFloat(), (ns + newSpan).toFloat())
                                event.changes.forEach { it.consume() }
                            } else if (pressed.size == 1 && !multi) {
                                setCursor(pressed[0].position.x)
                                pressed[0].consume()
                            } else {
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            val strokePx = 2.dp.toPx()
            val gridPx = 1.dp.toPx()

            // 縱軸格線與文字.
            for (t in niceTicks(yLo, yHi, 4)) {
                val y = py(t)
                drawLine(gridColor, Offset(left, y), Offset(right, y), strokeWidth = gridPx)
                drawAxisText(measurer, "${t.roundToInt()} m", labelStyle, Offset(left - gap, y), alignRight = true, centerY = true)
            }
            // 橫軸格線與文字.
            val xTicks = niceTicks(x0, x1, 4)
            val kmUnit = x1 - x0 >= 3000.0
            for (t in xTicks) {
                val x = px(t)
                drawLine(gridColor, Offset(x, top), Offset(x, bottom), strokeWidth = gridPx)
                drawAxisText(measurer, distLabel(t, kmUnit), labelStyle, Offset(x, bottom + gap), alignRight = false, centerY = false)
            }

            clipRect(left, top, right, bottom) {
                // 曲線下方依坡度分級填色, 35% 不透明. 相鄰且分級相同的線段合為一塊, 避免邊緣重疊使顏色加深.
                var i = 0
                while (i < pts.size - 1) {
                    if (pts[i + 1].dist < x0 || pts[i].dist > x1) {
                        i++
                        continue
                    }
                    val grade = gradeOf(pts[i])
                    var j = i
                    while (j + 1 < pts.size - 1 && gradeOf(pts[j + 1]) == grade && pts[j + 2].dist >= x0 && pts[j + 1].dist <= x1) j++
                    val path = Path()
                    path.moveTo(px(pts[i].dist), bottom)
                    for (k in i..j + 1) path.lineTo(px(pts[k].dist), py(pts[k].ele!!))
                    path.lineTo(px(pts[j + 1].dist), bottom)
                    path.close()
                    drawPath(path, slope.of(grade).copy(alpha = 0.35f))
                    i = j + 1
                }
                // 曲線 2 dp, 依坡度分級以完全不透明的同一色值顯示.
                for (i in 0 until pts.size - 1) {
                    val a = pts[i]
                    val b = pts[i + 1]
                    if (b.dist < x0 || a.dist > x1) continue
                    drawLine(
                        slope.of(gradeOf(a)),
                        Offset(px(a.dist), py(a.ele!!)),
                        Offset(px(b.dist), py(b.ele!!)),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                    )
                }
            }

            // 十字游標: 1 dp 直線, 直徑 10 dp 的實心圓加 2 dp 的表面色外圈.
            val c = pts.getOrNull(cursor)
            if (c != null && c.dist >= x0 && c.dist <= x1) {
                val x = px(c.dist)
                val y = py(c.ele!!)
                drawLine(cursorColor, Offset(x, top), Offset(x, bottom), strokeWidth = 1.dp.toPx())
                drawCircle(surfaceColor, radius = 7.dp.toPx(), center = Offset(x, y))
                drawCircle(cursorColor, radius = 5.dp.toPx(), center = Offset(x, y))
            }
        }

        val c = pts.getOrNull(cursor)
        var placed: Rect? = null
        if (c != null && c.ele != null) {
            val lines = if (isTrack && c.time != null) 4 else 3
            val boxW = with(density) { INFO_WIDTH.toPx() }
            val boxH = with(density) { (INFO_LINE * lines + 24.dp).toPx() }.let { max(it, with(density) { 48.dp.toPx() }) }
            val curve = pts.map { PlotPoint(px(it.dist), py(it.ele!!)) }
            val box =
                InfoPlacement.place(
                    curve = curve,
                    plot = PlotBox(left, top, right, bottom),
                    boxW = boxW,
                    boxH = boxH,
                    margin = with(density) { INFO_MARGIN.toPx() },
                    step = with(density) { INFO_STEP.toPx() },
                    clearance = with(density) { INFO_CLEARANCE.toPx() },
                    cursor = PlotPoint(px(c.dist), py(c.ele)),
                    cursorRadius = with(density) { CURSOR_RING.toPx() },
                )
            if (box != null) placed = Rect(box.left, box.top, box.right, box.bottom)
        }
        val external = c != null && placed == null
        SideEffect { onInfoExternal(external) }
        DisposableEffect(Unit) { onDispose { onInfoExternal(false) } }

        if (c != null && placed != null) {
            val ox = with(density) { placed.left.toDp() }
            val oy = with(density) { placed.top.toDp() }
            Surface(
                modifier = Modifier.offset(ox, oy).width(INFO_WIDTH),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 2.dp,
            ) {
                Row {
                    Column(Modifier.weight(1f).padding(start = 12.dp, top = 12.dp, bottom = 12.dp)) {
                        for ((label, value) in cursorFields(pts, cursor, isTrack)) InfoLine(label, value)
                    }
                    IconButton(onClick = { onCursor(-1) }, Modifier.size(48.dp)) {
                        JIcon(Sym.CLOSE, Labels.A11y.CLOSE_CURSOR)
                    }
                }
            }
        }
    }
}

/** 游標所在取樣點的資訊項目 (名稱與值); 時間只用於錄製軌跡. */
private fun cursorFields(
    pts: List<ProfileSample>,
    cursor: Int,
    isTrack: Boolean,
): List<Pair<String, String>> {
    val c = pts.getOrNull(cursor) ?: return emptyList()
    val out = ArrayList<Pair<String, String>>()
    out += StatsText.CURSOR_DISTANCE to Format.distance(c.dist)
    out += StatsText.CURSOR_ELEVATION to Format.meters(c.ele)
    out += StatsText.CURSOR_GRADE to Format.grade(c.gradeDeg ?: pts.getOrNull(cursor - 1)?.gradeDeg)
    if (isTrack && c.time != null) out += StatsText.CURSOR_TIME to Format.clock(c.time)
    return out
}

/**
 * 游標資訊的一列版本: 繪圖區內沒有不遮住曲線的位置時, 由統計畫面疊在摘要列上顯示, 剖面圖不改變大小.
 */
@Composable
fun CursorInfoRow(
    pts: List<ProfileSample>,
    cursor: Int,
    isTrack: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier, color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // 各欄依內容寬度排列, 數值取標題小的等寬數字, 使 360 dp 寬時四欄皆完整顯示.
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
                for ((label, value) in cursorFields(pts, cursor, isTrack)) {
                    Column {
                        Text(label, style = Jiudge.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, style = Jiudge.type.numberCompact, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
                    }
                }
            }
            IconButton(onClick = onClose, Modifier.size(48.dp)) {
                JIcon(Sym.CLOSE, Labels.A11y.CLOSE_CURSOR)
            }
        }
    }
}

@Composable
private fun InfoLine(
    label: String,
    value: String,
) {
    Row(Modifier.width(120.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Jiudge.type.secondary.copy(lineHeight = 20.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(44.dp))
        Text(value, style = Jiudge.type.secondary.copy(lineHeight = 20.sp).copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun gradeOf(s: ProfileSample): SlopeGrade = s.gradeDeg?.let { SlopeGrade.of(it) } ?: SlopeGrade.FLAT

/** 以距離 [d] 找最近的取樣點索引. */
private fun nearest(
    pts: List<ProfileSample>,
    d: Double,
): Int {
    if (pts.isEmpty()) return -1
    var lo = 0
    var hi = pts.lastIndex
    while (lo < hi) {
        val mid = (lo + hi) / 2
        if (pts[mid].dist < d) lo = mid + 1 else hi = mid
    }
    val a = lo
    val b = max(0, lo - 1)
    return if (abs(pts[a].dist - d) < abs(pts[b].dist - d)) a else b
}

/**
 * 縱軸範圍: 涵蓋可見範圍內的海拔並留 10% 的邊, 且垂直誇張不超過 [MAX_EXAGGERATION] 倍 (PES §8.2).
 * 縱軸隨可見範圍自動調整.
 */
private fun yRange(
    pts: List<ProfileSample>,
    x0: Double,
    x1: Double,
    plotW: Double,
    plotH: Double,
): Pair<Double, Double> {
    var lo = Double.MAX_VALUE
    var hi = -Double.MAX_VALUE
    for (i in pts.indices) {
        val inView = pts[i].dist in x0..x1
        val nearView = (pts.getOrNull(i + 1)?.dist ?: -1.0) >= x0 && pts[i].dist <= x1
        if (inView || nearView) {
            val e = pts[i].ele!!
            lo = min(lo, e)
            hi = max(hi, e)
        }
    }
    if (lo > hi) {
        lo = 0.0
        hi = 1.0
    }
    val range = max(hi - lo, 1.0)
    lo -= range * 0.1
    hi += range * 0.1
    val minRange = plotH * (x1 - x0) / (MAX_EXAGGERATION * plotW)
    if (hi - lo < minRange) {
        val c = (hi + lo) / 2
        lo = c - minRange / 2
        hi = c + minRange / 2
    }
    return lo to hi
}

/** 取整齊的刻度, 約 [count] 個. */
private fun niceTicks(
    lo: Double,
    hi: Double,
    count: Int,
): List<Double> {
    val raw = (hi - lo) / count
    if (raw <= 0.0) return emptyList()
    val mag = 10.0.pow(floor(kotlin.math.log10(raw)))
    val norm = raw / mag
    val step = (if (norm < 1.5) 1.0 else if (norm < 3.5) 2.0 else if (norm < 7.5) 5.0 else 10.0) * mag
    val out = ArrayList<Double>()
    var t = ceil(lo / step) * step
    while (t <= hi + 1e-9) {
        out += t
        t += step
    }
    return out
}

private fun distLabel(
    m: Double,
    km: Boolean,
): String =
    if (km) {
        val v = m / 1000.0
        if (abs(v - v.roundToInt()) < 0.01) "${v.roundToInt()} km" else String.format(java.util.Locale.US, "%.1f km", v)
    } else {
        "${m.roundToInt()} m"
    }

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAxisText(
    measurer: TextMeasurer,
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    at: Offset,
    alignRight: Boolean,
    centerY: Boolean,
) {
    val r = measurer.measure(text, style, maxLines = 1)
    val x = if (alignRight) at.x - r.size.width else (at.x - r.size.width / 2f).coerceIn(0f, size.width - r.size.width)
    val y = if (centerY) at.y - r.size.height / 2f else at.y
    drawText(r, topLeft = Offset(x, y))
}
