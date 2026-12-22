package io.github.nexgus.jiudge.mockup.screens.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.data.ProfileAxes
import io.github.nexgus.jiudge.mockup.data.ProfileAxis
import io.github.nexgus.jiudge.mockup.data.ProfileMark
import io.github.nexgus.jiudge.mockup.data.ProfilePlaces
import io.github.nexgus.jiudge.mockup.data.ProfileSample
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.SlopeGrade
import io.github.nexgus.jiudge.mockup.theme.Sym
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** 垂直誇張的上限 (PES §8.2). */
private const val MAX_EXAGGERATION = 25.0

/** 座標軸文字與繪圖區之間的空隙. */
private val AXIS_GAP = 6.dp

/** 曲線的線寬. */
private val CURVE_WIDTH = 4.dp
private val PLOT_TOP = 10.dp
private val PLOT_RIGHT = 12.dp
private val INFO_WIDTH = 200.dp
private val INFO_LINE = 20.dp
private val INFO_MARGIN = 8.dp

/** 游標資訊方塊的按鍵列高度 (文字按鍵的點選範圍 48 dp). */
private val INFO_ACTION_ROW = 48.dp

/** 候選位置的水平間隔. */
private val INFO_STEP = 24.dp

/** 方塊與曲線之間至少保留的間隙, 加上線寬的一半 (1 dp). */
private val INFO_CLEARANCE = 6.dp

/** 游標圓點的外圈半徑. */
private val CURSOR_RING = 7.dp

/** 自動標示的地點: 圓點半徑 3 dp (直徑 6 dp), 外圈 1.5 dp (UX 第 6 章). */
private val DOT_RADIUS = 3.dp
private val MARK_RING = 1.5.dp

/**
 * 自行加入的地點的圖釘 (UX 第 6 章): `location_on` 實心, 圖釘本身高 20 dp, 尖端在曲線上.
 * 向量檔的圖形在 24 dp 的圖示框內只佔高度的 80.5% (尖端距圖示框頂端 88.9%), 因此以 [PIN_ICON] 繪製使圖形高 20 dp.
 */
private val PIN_HEIGHT = 20.dp
private val PIN_ICON = 24.84.dp
private val PIN_TIP = 22.07.dp

/** 地點標記的點選範圍為標記中心的 48 x 48 dp (UX 第 6 章, §4.10). */
private val HIT_HALF = 24.dp

/** 名稱與標記之間的空隙. */
private val LABEL_GAP = 2.dp

/** 名稱最多顯示的字數, 超過時只顯示前 8 字並加刪節號 (UX 第 6 章). */
private const val LABEL_MAX_CHARS = 8

/** 同一次排版中, 地點名稱的位置. [label] 為 null 時名稱被優先的名稱擠掉, 只顯示標記. */
private class MarkDraw(
    val mark: ProfileMark,
    val x: Float,
    val y: Float,
    val label: TextLayoutResult?,
    val labelAt: Offset,
)

/**
 * 高程剖面圖 (PES §8.2, §8.3, §8.4, UX 第 6 章).
 *
 * @param pts 有海拔的取樣點, 沿路線依距離遞增.
 * @param axis 橫軸: 距離或時間.
 * @param marks 標示的地點, 依優先順序排列 ([io.github.nexgus.jiudge.mockup.data.ProfilePlaces.marks]).
 * @param elapsed 各取樣點的經過時間 (秒).
 * @param isTrack 錄製軌跡; 游標資訊另列時刻與經過時間.
 * @param cursor 游標所在的取樣點索引; -1 為沒有游標.
 * @param cursorMark 游標所在的地點; 沒有為 null.
 * @param onCursor 游標移動. 第二個參數為游標移到的地點的識別 ([ProfileMark.key]), 不在地點上為 null.
 * @param viewStart 橫軸可見範圍的起點 (橫軸的單位); 負的 [viewEnd] 為全程.
 */
@Composable
internal fun ElevationProfile(
    pts: List<ProfileSample>,
    axis: ProfileAxis,
    marks: List<ProfileMark>,
    elapsed: DoubleArray,
    isTrack: Boolean,
    cursor: Int,
    cursorMark: ProfileMark?,
    onCursor: (Int, String?) -> Unit,
    viewStart: Float,
    viewEnd: Float,
    onView: (Float, Float) -> Unit,
    actions: PlaceActions,
    modifier: Modifier = Modifier,
    onInfoExternal: (Boolean) -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val slope = Jiudge.slope
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = Jiudge.type.label.copy(color = cs.onSurfaceVariant)
    val autoNameStyle = Jiudge.type.label.copy(color = cs.onSurface)
    val customNameStyle = Jiudge.type.label.copy(color = cs.primary)
    val gridColor = cs.outlineVariant
    val junctionColor = cs.outline
    val cursorColor = cs.onSurface
    val surfaceColor = cs.surface
    val dotColor = cs.onSurfaceVariant
    val pinColor = cs.primary
    val pinPainter = painterResource(Sym.LOCATION_ON.resId(filled = true, small = false, dark = Jiudge.isDark))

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

        val total = axis.total
        val minSpan = min(axis.minSpan, total)
        val x1 = if (viewEnd < 0f) total else viewEnd.toDouble()
        val x0 = viewStart.toDouble().coerceIn(0.0, max(0.0, x1 - minSpan))
        val span = max(1.0, x1 - x0)
        val yr = yRange(axis, x0, x1, visibleDistance(pts, axis, x0, x1), plotW.toDouble(), plotH.toDouble())
        val yLo = yr.lo
        val yHi = yr.hi

        fun px(d: Double): Float = (left + (d - x0) / span * plotW).toFloat()

        fun py(e: Double): Float = (bottom - (e - yLo) / (yHi - yLo) * plotH).toFloat()

        val markDraws =
            layoutMarks(
                marks = marks,
                pts = pts,
                axis = axis,
                x0 = x0,
                x1 = x1,
                px = ::px,
                py = ::py,
                measurer = measurer,
                autoStyle = autoNameStyle,
                customStyle = customNameStyle,
                plotLeft = left,
                plotRight = right,
                plotTop = top,
                dotOuter = with(density) { (DOT_RADIUS + MARK_RING).toPx() },
                pinHeight = with(density) { PIN_HEIGHT.toPx() },
                ring = with(density) { MARK_RING.toPx() },
                gap = with(density) { LABEL_GAP.toPx() },
            )

        val nowPts by rememberUpdatedState(pts)
        val nowAxis by rememberUpdatedState(axis)
        val nowStart by rememberUpdatedState(x0)
        val nowEnd by rememberUpdatedState(x1)
        val nowOnCursor by rememberUpdatedState(onCursor)
        val nowOnView by rememberUpdatedState(onView)
        val nowCursor by rememberUpdatedState(cursor)
        val nowCursorMark by rememberUpdatedState(cursorMark)
        val nowMarkDraws by rememberUpdatedState(markDraws)

        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(left, plotW) {
                    val hitHalf = HIT_HALF.toPx()
                    val pinHalf = (PIN_HEIGHT / 2).toPx()
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var multi = false
                        val cursorBefore = nowCursor
                        val markBefore = nowCursorMark?.key

                        fun setCursor(x: Float) {
                            val s = nowStart
                            val e = nowEnd
                            val d = s + (x - left) / plotW * (e - s)
                            nowOnCursor(ProfilePlaces.nearestIndex(nowAxis.sampleX, d), null)
                        }

                        // 點選處在地點的標記上時, 游標移到該地點; 相鄰標記的點選範圍重疊時取最近者.
                        var hit: MarkDraw? = null
                        var hitD = Float.MAX_VALUE
                        for (m in nowMarkDraws) {
                            val cy = if (m.mark.custom) m.y - pinHalf else m.y
                            val dx = abs(down.position.x - m.x)
                            val dy = abs(down.position.y - cy)
                            if (dx <= hitHalf && dy <= hitHalf && dx * dx + dy * dy < hitD) {
                                hit = m
                                hitD = dx * dx + dy * dy
                            }
                        }
                        val hitMark = hit
                        if (hitMark != null) nowOnCursor(hitMark.mark.sampleIdx, hitMark.mark.key) else setCursor(down.position.x)
                        var dragged = false
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) {
                                if (!multi) nowOnCursor(cursorBefore, markBefore)
                                multi = true
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val s = nowStart
                                val e = nowEnd
                                val oldSpan = e - s
                                val axisTotal = nowAxis.total
                                val newSpan = (oldSpan / zoom).coerceIn(min(nowAxis.minSpan, axisTotal), axisTotal)
                                val frac = ((centroid.x - left) / plotW).coerceIn(0f, 1f)
                                val anchor = s + frac * oldSpan
                                var ns = anchor - frac * newSpan - pan.x / plotW * newSpan
                                ns = ns.coerceIn(0.0, max(0.0, axisTotal - newSpan))
                                nowOnView(ns.toFloat(), (ns + newSpan).toFloat())
                                event.changes.forEach { it.consume() }
                            } else if (pressed.size == 1 && !multi) {
                                val p = pressed[0]
                                if (hitMark != null && !dragged && (p.position - down.position).getDistance() > slop) dragged = true
                                if (hitMark == null || dragged) setCursor(p.position.x)
                                p.consume()
                            } else {
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            val gridPx = 1.dp.toPx()

            // 縱軸格線與文字.
            for (t in ticksOf(yLo, yHi, yr.step)) {
                val y = py(t)
                drawLine(gridColor, Offset(left, y), Offset(right, y), strokeWidth = gridPx)
                drawAxisText(measurer, "${t.roundToInt()} m", labelStyle, Offset(left - gap, y), alignRight = true, centerY = true)
            }
            // 橫軸格線與文字.
            val kmUnit = x1 - x0 >= 3000.0
            val xTicks = if (axis.time) ProfileAxes.timeTicks(x0, x1, 4) else niceTicks(x0, x1, 4)
            for (t in xTicks) {
                val x = px(t)
                drawLine(gridColor, Offset(x, top), Offset(x, bottom), strokeWidth = gridPx)
                val text = if (axis.time) ProfileAxes.timeLabel(t) else distLabel(t, kmUnit)
                drawAxisText(measurer, text, labelStyle, Offset(x, bottom + gap), alignRight = false, centerY = false)
            }

            val n = axis.vx.size
            clipRect(left, top, right, bottom) {
                // 曲線依坡度分級著色, 相鄰且分級相同的線段合為一條. 先以圓端畫一次補滿轉折處的缺口, 再以平端畫一次, 使換色處落在實際的位置.
                val curves = ArrayList<Pair<SlopeGrade, Path>>()
                var i = 0
                while (i < n - 1) {
                    if (axis.vx[i + 1] < x0 || axis.vx[i] > x1) {
                        i++
                        continue
                    }
                    val grade = gradeOf(axis.vGradeDeg[i])
                    var j = i
                    while (j + 1 < n - 1 && gradeOf(axis.vGradeDeg[j + 1]) == grade && axis.vx[j + 1] <= x1) j++
                    val path = Path()
                    path.moveTo(px(axis.vx[i]), py(axis.vy[i]))
                    for (k in i + 1..j + 1) path.lineTo(px(axis.vx[k]), py(axis.vy[k]))
                    curves += grade to path
                    i = j + 1
                }
                for (cap in listOf(StrokeCap.Round, StrokeCap.Butt)) {
                    for ((grade, path) in curves) {
                        drawPath(path, slope.of(grade), style = Stroke(width = CURVE_WIDTH.toPx(), cap = cap, join = StrokeJoin.Round))
                    }
                }
                // 錄製區段的相接處: 1 dp 外框色垂直虛線, 由繪圖區頂端畫到底端 (UX 第 6 章).
                for (jx in axis.junctions) {
                    if (jx < x0 || jx > x1) continue
                    val x = px(jx)
                    drawLine(
                        junctionColor,
                        Offset(x, top),
                        Offset(x, bottom),
                        strokeWidth = gridPx,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                    )
                }
            }

            // 地點的標記與名稱; 優先的名稱畫在上層.
            val ring = MARK_RING.toPx()
            val pinIcon = PIN_ICON.toPx()
            val pinTip = PIN_TIP.toPx()
            for (m in markDraws.asReversed()) {
                if (m.mark.custom) {
                    // 圖釘: 先以表面色在各方向偏移 1.5 dp 繪製成描邊, 再以主要色繪製.
                    with(pinPainter) {
                        for (a in 0 until 8) {
                            val ang = a * Math.PI / 4
                            translate(m.x - pinIcon / 2 + (cos(ang) * ring).toFloat(), m.y - pinTip + (sin(ang) * ring).toFloat()) {
                                draw(Size(pinIcon, pinIcon), colorFilter = ColorFilter.tint(surfaceColor))
                            }
                        }
                        translate(m.x - pinIcon / 2, m.y - pinTip) {
                            draw(Size(pinIcon, pinIcon), colorFilter = ColorFilter.tint(pinColor))
                        }
                    }
                } else {
                    drawCircle(surfaceColor, radius = DOT_RADIUS.toPx() + ring, center = Offset(m.x, m.y))
                    drawCircle(dotColor, radius = DOT_RADIUS.toPx(), center = Offset(m.x, m.y))
                }
                val label = m.label
                if (label != null) {
                    drawText(label, color = surfaceColor, topLeft = m.labelAt, drawStyle = Stroke(width = ring * 2, join = StrokeJoin.Round))
                    // 描邊之後須明示填色與原色: 省略時沿用上一次的描邊樣式與顏色, 文字會被畫成粗筆畫.
                    drawText(label, color = label.layoutInput.style.color, topLeft = m.labelAt, drawStyle = Fill)
                }
            }

            // 十字游標: 1 dp 直線, 直徑 10 dp 的實心圓加 2 dp 的表面色外圈, 畫在地點的標記之上.
            val c = pts.getOrNull(cursor)
            val cx = axis.sampleX.getOrNull(cursor)
            if (c != null && cx != null && cx >= x0 && cx <= x1) {
                val x = px(cx)
                val y = py(c.ele!!)
                drawLine(cursorColor, Offset(x, top), Offset(x, bottom), strokeWidth = 1.dp.toPx())
                drawCircle(surfaceColor, radius = 7.dp.toPx(), center = Offset(x, y))
                drawCircle(cursorColor, radius = 5.dp.toPx(), center = Offset(x, y))
            }
        }

        // 地點標記的無障礙名稱 (UX 表 8-1); 不處理指標事件, 點選由剖面圖的手勢處理.
        for (m in markDraws) {
            val cy = if (m.mark.custom) m.y - with(density) { (PIN_HEIGHT / 2).toPx() } else m.y
            Box(
                Modifier
                    .offset(with(density) { (m.x - HIT_HALF.toPx()).toDp() }, with(density) { (cy - HIT_HALF.toPx()).toDp() })
                    .size(HIT_HALF * 2)
                    .semantics {
                        contentDescription = Labels.A11y.placeMarker(m.mark.name)
                        role = Role.Button
                        onClick {
                            onCursor(m.mark.sampleIdx, m.mark.key)
                            true
                        }
                    },
            )
        }

        val c = pts.getOrNull(cursor)
        val cursorX = axis.sampleX.getOrNull(cursor)
        var placed: Rect? = null
        val fields = cursorFields(pts, cursor, isTrack, elapsed)
        if (c != null && c.ele != null && cursorX != null) {
            val nameLines = if (cursorMark == null) 0 else ceil(cursorMark.name.length * 14f / (INFO_WIDTH - 48.dp - 12.dp - INFO_LABEL_WIDTH).value).toInt()
            val lines = fields.size + if (cursorMark == null) 0 else max(1, nameLines) + 1
            val boxW = with(density) { INFO_WIDTH.toPx() }
            val boxH = with(density) { (INFO_LINE * lines + 16.dp + INFO_ACTION_ROW).toPx() }
            val curve = List(axis.vx.size) { PlotPoint(px(axis.vx[it]), py(axis.vy[it])) }
            val box =
                InfoPlacement.place(
                    curve = curve,
                    plot = PlotBox(left, top, right, bottom),
                    boxW = boxW,
                    boxH = boxH,
                    margin = with(density) { INFO_MARGIN.toPx() },
                    step = with(density) { INFO_STEP.toPx() },
                    clearance = with(density) { INFO_CLEARANCE.toPx() },
                    cursor = PlotPoint(px(cursorX), py(c.ele)),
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
                    Column(Modifier.weight(1f).padding(start = 12.dp, top = 8.dp, bottom = 8.dp)) {
                        for ((label, value) in fields) InfoLine(label, value)
                        if (cursorMark != null) {
                            InfoLine(StatsText.CURSOR_PLACE_NAME, cursorMark.name)
                            InfoLine(StatsText.CURSOR_PLACE_CATEGORY, cursorMark.category)
                        }
                        PlaceActionRow(cursorMark, actions)
                    }
                    IconButton(onClick = { onCursor(-1, null) }, Modifier.size(48.dp)) {
                        JIcon(Sym.CLOSE, Labels.A11y.CLOSE_CURSOR)
                    }
                }
            }
        }
    }
}

/**
 * 地點名稱的排版 (PES §8.4, UX 第 6 章). 依優先順序逐一放置名稱, 與已放置的名稱重疊者只顯示標記.
 * 名稱在標記的正上方, 超出繪圖區頂端時改置於標記的正下方.
 */
private fun layoutMarks(
    marks: List<ProfileMark>,
    pts: List<ProfileSample>,
    axis: ProfileAxis,
    x0: Double,
    x1: Double,
    px: (Double) -> Float,
    py: (Double) -> Float,
    measurer: TextMeasurer,
    autoStyle: androidx.compose.ui.text.TextStyle,
    customStyle: androidx.compose.ui.text.TextStyle,
    plotLeft: Float,
    plotRight: Float,
    plotTop: Float,
    dotOuter: Float,
    pinHeight: Float,
    ring: Float,
    gap: Float,
): List<MarkDraw> {
    val shown = ArrayList<Rect>()
    val out = ArrayList<MarkDraw>()
    // 先算出可見標記的位置與範圍: 名稱除了不與其他名稱重疊, 也不壓在其他標記上.
    val visible =
        marks.mapNotNull { m ->
            val sx = axis.sampleX.getOrNull(m.sampleIdx) ?: return@mapNotNull null
            val ele = pts.getOrNull(m.sampleIdx)?.ele ?: return@mapNotNull null
            if (sx < x0 || sx > x1) return@mapNotNull null
            val x = px(sx)
            val y = py(ele)
            val half = if (m.custom) pinHeight / 2f else dotOuter
            val markRect =
                if (m.custom) Rect(x - half, y - pinHeight - ring, x + half, y + ring) else Rect(x - half, y - half, x + half, y + half)
            Triple(m, Offset(x, y), markRect)
        }
    for ((i, v) in visible.withIndex()) {
        val (m, at, _) = v
        val x = at.x
        val y = at.y
        val text = if (m.name.length > LABEL_MAX_CHARS) m.name.take(LABEL_MAX_CHARS) + "…" else m.name
        val r = measurer.measure(text, if (m.custom) customStyle else autoStyle, maxLines = 1)
        val w = r.size.width.toFloat()
        val h = r.size.height.toFloat()
        val markTop = if (m.custom) y - pinHeight - ring else y - dotOuter
        val markBottom = if (m.custom) y + ring else y + dotOuter
        val halfMark = if (m.custom) pinHeight / 2f else dotOuter
        val maxLeft = (plotRight - w).coerceAtLeast(plotLeft)
        val centered = (x - w / 2f).coerceIn(plotLeft, maxLeft)
        val middle = (markTop + markBottom - h) / 2f
        // 依上, 下, 右, 左的順序取第一個不重疊的位置. 名稱限制在繪圖區之內, 不伸入縱軸的文字, 也不超出畫面.
        val spots =
            listOf(
                Offset(centered, markTop - gap - h),
                Offset(centered, markBottom + gap),
                Offset(x + halfMark + gap, middle),
                Offset(x - halfMark - gap - w, middle),
            ).filter { it.y >= plotTop && it.x >= plotLeft && it.x <= maxLeft }
        val spot =
            spots.firstOrNull { p ->
                val rect = Rect(p.x, p.y, p.x + w, p.y + h)
                shown.none { it.inflate(gap).overlaps(rect) } &&
                    visible.withIndex().none { (j, o) -> j != i && o.third.overlaps(rect) }
            }
        if (spot != null) shown += Rect(spot.x, spot.y, spot.x + w, spot.y + h)
        out += MarkDraw(m, x, y, if (spot == null) null else r, spot ?: Offset.Zero)
    }
    return out
}

private fun gradeOf(deg: Double): SlopeGrade = if (deg.isNaN()) SlopeGrade.FLAT else SlopeGrade.of(deg)

/**
 * 橫軸可見範圍 [x0] 至 [x1] 涵蓋的路線距離 (公尺); 距離橫軸即範圍本身.
 * 時間橫軸的可見範圍落在停留不動的期間時, 涵蓋的距離趨近於零, 以 [ProfileAxes.MIN_SPAN_M] 為下限, 使縱軸不致縮成一個點.
 */
private fun visibleDistance(
    pts: List<ProfileSample>,
    axis: ProfileAxis,
    x0: Double,
    x1: Double,
): Double {
    if (!axis.time) return x1 - x0
    if (pts.isEmpty()) return 1.0
    val a = pts[ProfileAxes.floorIndex(axis.sampleX, x0)].dist
    val b = pts[ProfileAxes.floorIndex(axis.sampleX, x1)].dist
    return max(ProfileAxes.MIN_SPAN_M, b - a)
}

/**
 * 縱軸範圍: 涵蓋可見範圍內的海拔, 且垂直誇張不超過 [MAX_EXAGGERATION] 倍; 上下限再向外取到刻度的整數倍,
 * 使最高與最低海拔皆落在兩條刻度之間, 可由刻度估計 (PES §8.2).
 * 縱軸隨可見範圍自動調整. 垂直誇張依可見範圍涵蓋的路線距離 [distSpan] 計算, 橫軸為時間時亦同.
 */
private fun yRange(
    axis: ProfileAxis,
    x0: Double,
    x1: Double,
    distSpan: Double,
    plotW: Double,
    plotH: Double,
): YRange {
    var lo = Double.MAX_VALUE
    var hi = -Double.MAX_VALUE
    val n = axis.vx.size
    for (i in 0 until n) {
        val inView = axis.vx[i] in x0..x1
        val nearView = (if (i + 1 < n) axis.vx[i + 1] else -1.0) >= x0 && axis.vx[i] <= x1
        if (inView || nearView) {
            lo = min(lo, axis.vy[i])
            hi = max(hi, axis.vy[i])
        }
    }
    if (lo > hi) {
        lo = 0.0
        hi = 1.0
    }
    val minRange = plotH * distSpan / (MAX_EXAGGERATION * plotW)
    if (hi - lo < minRange) {
        val c = (hi + lo) / 2
        lo = c - minRange / 2
        hi = c + minRange / 2
    }
    if (hi - lo < 1.0) {
        lo -= 0.5
        hi += 0.5
    }
    val step = niceStep(lo, hi, Y_TICK_COUNT)
    return YRange(floor(lo / step) * step, ceil(hi / step) * step, step)
}

/** 縱軸的範圍與刻度間距; [lo] 與 [hi] 皆為 [step] 的整數倍. */
private class YRange(
    val lo: Double,
    val hi: Double,
    val step: Double,
)

private const val Y_TICK_COUNT = 4

/** 取整齊的刻度間距, 使 [lo] 至 [hi] 約分為 [count] 格. */
private fun niceStep(
    lo: Double,
    hi: Double,
    count: Int,
): Double {
    val raw = (hi - lo) / count
    val mag = 10.0.pow(floor(kotlin.math.log10(raw)))
    val norm = raw / mag
    return (if (norm < 1.5) 1.0 else if (norm < 3.5) 2.0 else if (norm < 7.5) 5.0 else 10.0) * mag
}

/** [lo] 至 [hi] 之間 (含兩端) 間距為 [step] 的刻度. */
private fun ticksOf(
    lo: Double,
    hi: Double,
    step: Double,
): List<Double> {
    val out = ArrayList<Double>()
    var t = ceil(lo / step - 1e-9) * step
    while (t <= hi + step * 1e-6) {
        out += t
        t += step
    }
    return out
}

/** 取整齊的刻度, 約 [count] 個. */
private fun niceTicks(
    lo: Double,
    hi: Double,
    count: Int,
): List<Double> {
    if (hi <= lo) return emptyList()
    return ticksOf(lo, hi, niceStep(lo, hi, count))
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
