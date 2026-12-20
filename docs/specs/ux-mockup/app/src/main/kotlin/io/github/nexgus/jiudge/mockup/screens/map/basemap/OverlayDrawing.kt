package io.github.nexgus.jiudge.mockup.screens.map.basemap

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.SlopeGrade
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** 疊圖上以 [Sym] 繪製的圖示 (取自 composition, 於 Canvas 內繪製). */
internal class OverlayIcons(
    val flag: Painter,
    val camera: Painter,
    val pin: Painter,
)

/** 地點圖釘字形在檢視框中的上緣與尖端 (Material Symbols 的 location_on, 檢視框高 960). */
private const val PIN_GLYPH_TOP = 80f / 960f
private const val PIN_GLYPH_TIP = 853f / 960f

/** 指定地點圖釘的高度 (UX §5.6). */
private const val PIN_HEIGHT_DP = 36f

/** 起終點合一的判定: 兩者在畫面上的距離小於終點標記的直徑. */
private const val MERGE_START_END_DP = 22f

/** 里程標記之間至少相隔的距離 (沿線換算到畫面). */
private const val MILEAGE_MIN_SPACING_DP = 44f

private const val DIMMED_ALPHA = 0.4f

/** UX 表 5-1 的種類顏色. */
internal fun OverlayRouteKind.color(): Color =
    when (this) {
        OverlayRouteKind.RECORDING, OverlayRouteKind.RETURN_TO_START -> Jiudge.overlay.recordingTrack
        OverlayRouteKind.TRACK -> Jiudge.overlay.trackBlue
        OverlayRouteKind.PLAN, OverlayRouteKind.PLAN_EDITING -> Jiudge.overlay.planPurple
        OverlayRouteKind.MEASURE -> Jiudge.overlay.overlayBlack
    }

/**
 * 依 UX 第 5 章畫出一次的全部疊圖. 上下順序依 UX §5.7, 各層跨路線畫完再畫下一層.
 */
internal class OverlayPainter(
    private val scope: DrawScope,
    private val xf: ScreenTransform,
    private val scene: OverlayScene,
    private val shapes: List<RouteShape>,
    private val icons: OverlayIcons,
    private val textMeasurer: TextMeasurer,
    private val labelStyle: TextStyle,
    private val bearingDeg: Float,
) {
    private val dp = scope.density
    private val white = Jiudge.overlay.stroke
    private val black = Jiudge.overlay.overlayBlack
    private val tmp = DoubleArray(2)

    private fun dp(v: Float): Float = v * dp

    private fun screen(p: MapPoint): Offset = Offset(xf.x(p.x, p.y), xf.y(p.x, p.y))

    fun draw() {
        drawBands()
        for (s in shapes) drawRouteBody(s)
        drawProvisional()
        drawArrowsAndMileage()
        drawRouteMarkers()
        drawLocation()
        drawPicks()
        drawCrosshair()
    }

    /** 在 [dimmed] 為 true 時以 40% 不透明的圖層合成 [block], 各層不互相透出. */
    private inline fun layer(
        dimmed: Boolean,
        block: () -> Unit,
    ) {
        if (!dimmed) {
            block()
            return
        }
        val canvas = scope.drawContext.canvas
        canvas.saveLayer(Rect(Offset.Zero, scope.size), Paint().apply { alpha = DIMMED_ALPHA })
        block()
        canvas.restore()
    }

    private fun stroke(
        width: Float,
        cap: StrokeCap = StrokeCap.Butt,
    ) = Stroke(width = width, cap = cap, join = StrokeJoin.Round)

    /** 把 [part] 沿線 [s0] 至 [s1] 公尺的一段加入 [path]; 超出端點時沿端點方向外推. */
    private fun appendRange(
        path: Path,
        part: ShapePart,
        s0: Double,
        s1: Double,
    ) {
        if (s1 <= s0 || part.size < 2) return
        part.positionAt(s0, tmp)
        path.moveTo(xf.x(tmp[0], tmp[1]), xf.y(tmp[0], tmp[1]))
        var i = part.upperBound(s0)
        while (i < part.size && part.a[i] < s1) {
            path.lineTo(xf.x(part.x[i], part.y[i]), xf.y(part.x[i], part.y[i]))
            i++
        }
        part.positionAt(s1, tmp)
        path.lineTo(xf.x(tmp[0], tmp[1]), xf.y(tmp[0], tmp[1]))
    }

    /** 一個部分的線段 (虛線為各段, 實線為整段), 沿線公尺. */
    private fun dashIntervals(
        shape: RouteShape,
        part: ShapePart,
    ): List<Pair<Double, Double>> {
        val dash = shape.raw.route.kind.dash ?: return listOf(part.startA to part.endA)
        val on = dash.first * shape.mpd
        val period = dash.second * shape.mpd
        // 線段的中心落在每個方向箭頭的位置.
        val center0 = RouteDims.ARROW_SPACING / 2 * shape.mpd
        val out = ArrayList<Pair<Double, Double>>()
        var k = floor((part.startA - center0) / period).toLong() - 1
        while (true) {
            val c = center0 + k * period
            val s0 = c - on / 2
            val s1 = c + on / 2
            if (s0 >= part.endA) break
            if (s1 > part.startA) out += max(s0, part.startA) to min(s1, part.endA)
            k++
        }
        return out
    }

    private fun drawBands() {
        for (s in shapes) {
            val r = s.raw.route
            if (!r.guided && r.kind != OverlayRouteKind.RETURN_TO_START) continue
            val path = Path()
            for (part in s.parts) appendRange(path, part, part.startA, part.endA)
            layer(r.dimmed) {
                scope.drawPath(path, Jiudge.overlay.guideBand, style = stroke(dp(RouteDims.WIDTH + RouteDims.BAND_EXTRA), StrokeCap.Round))
            }
        }
    }

    private fun drawRouteBody(shape: RouteShape) {
        val r = shape.raw.route
        val total = shape.raw.totalM
        val moving = shape.raw.movingRange
        when {
            r.dimmed -> layer(true) { drawRouteLayers(shape, 0.0, total) }
            moving != null -> {
                drawRouteLayers(shape, 0.0, moving.start)
                drawRouteLayers(shape, moving.endInclusive, total)
                layer(true) { drawRouteLayers(shape, moving.start, moving.endInclusive) }
            }
            else -> drawRouteLayers(shape, 0.0, total)
        }
    }

    /** UX 圖 5-1 的三層 (加坡度時的分隔線), 只畫沿線 [lo] 至 [hi] 公尺. */
    private fun drawRouteLayers(
        shape: RouteShape,
        lo: Double,
        hi: Double,
    ) {
        if (hi <= lo && shape.raw.totalM > 0) return
        val r = shape.raw.route
        val o = RouteDims.OUTLINE * shape.mpd
        val clipLo = if (lo > 0.0) lo else Double.NEGATIVE_INFINITY
        val clipHi = if (hi < shape.raw.totalM) hi else Double.POSITIVE_INFINITY
        val outline = Path()
        val edge = Path()
        val sep = Path()
        val cores = Array(SlopeGrade.entries.size) { Path() }
        val graded = scene.slopeOn && r.slopeReady
        for (part in shape.parts) {
            if (part.size < 2) continue
            for ((d0, d1) in dashIntervals(shape, part)) {
                val s0 = max(d0, lo)
                val s1 = min(d1, hi)
                if (s1 <= s0) continue
                // 描邊的兩端各加長一個描邊寬, 白邊才包住線段的端點.
                appendRange(outline, part, max(s0 - o, clipLo), min(s1 + o, clipHi))
                appendRange(edge, part, s0, s1)
                if (!graded) continue
                for (run in shape.raw.runs) {
                    val g = run.grade ?: continue
                    val g0 = max(run.from, s0)
                    val g1 = min(run.to, s1)
                    if (g1 <= g0) continue
                    appendRange(sep, part, g0, g1)
                    appendRange(cores[g.ordinal], part, g0, g1)
                }
            }
        }
        scope.drawPath(outline, white, style = stroke(dp(RouteDims.WIDTH)))
        scope.drawPath(edge, r.kind.color(), style = stroke(dp(RouteDims.WIDTH - 2 * RouteDims.OUTLINE)))
        if (graded) {
            scope.drawPath(sep, white, style = stroke(dp(RouteDims.CORE + 2 * RouteDims.SEPARATOR)))
            for (g in SlopeGrade.entries) {
                scope.drawPath(cores[g.ordinal], Jiudge.slopeOnMap.of(g), style = stroke(dp(RouteDims.CORE)))
            }
        }
    }

    /** UX §5.4: 錄製軌跡色的點線, 點直徑 2 dp, 間隔 4 dp, 加描邊; 不偏移. */
    private fun drawProvisional() {
        val from = scene.provisionalFrom ?: return
        val to = scene.location?.at ?: return
        val a = screen(from)
        val b = screen(to)
        val len = (b - a).getDistance()
        val spacing = dp(2f + 4f)
        val count = floor(len / spacing).toInt()
        if (count < 1) return
        val ux = (b.x - a.x) / len
        val uy = (b.y - a.y) / len
        for (pass in 0..1) {
            for (k in 0..count) {
                val c = Offset(a.x + ux * spacing * k, a.y + uy * spacing * k)
                if (pass == 0) {
                    scope.drawCircle(white, dp(1f + RouteDims.OUTLINE), c)
                } else {
                    scope.drawCircle(Jiudge.overlay.recordingTrack, dp(1f), c)
                }
            }
        }
    }

    /** 方向箭頭 (UX 表 5-2) 與里程標記 (PES §7), 依路線順序. */
    private fun drawArrowsAndMileage() {
        val normal = Path()
        val dim = Path()
        for (s in shapes) {
            val r = s.raw.route
            val spacing = RouteDims.ARROW_SPACING * s.mpd
            val margin = 14f * s.mpd
            val moving = s.raw.movingRange
            var a = spacing / 2
            while (a < s.raw.totalM - margin) {
                if (a > margin) {
                    val part = s.parts.firstOrNull { a > it.startA + margin && a < it.endA - margin && it.size >= 2 }
                    if (part != null) {
                        val steep =
                            scene.slopeOn && r.slopeReady &&
                                s.raw.gradeAt(a).let { it == SlopeGrade.STEEP_UP || it == SlopeGrade.STEEP_DOWN }
                        val target = if (r.dimmed || (moving != null && a in moving)) dim else normal
                        addArrow(target, part, a, s.mpd, steep)
                    }
                }
                a += spacing
            }
        }
        for ((path, dimmed) in listOf(normal to false, dim to true)) {
            layer(dimmed) {
                scope.drawPath(path, black, style = stroke(dp(2.8f), StrokeCap.Round))
                scope.drawPath(path, white, style = stroke(dp(1.5f), StrokeCap.Round))
            }
        }
        drawMileage()
    }

    /** 白色的 V 形箭頭, 寬 5 dp (與核心相近); 陡坡為兩個相連的 V 形. */
    private fun addArrow(
        path: Path,
        part: ShapePart,
        a: Double,
        mpd: Double,
        double: Boolean,
    ) {
        val d = 3.0 * mpd
        part.positionAt(a - d, tmp)
        val x0 = xf.x(tmp[0], tmp[1])
        val y0 = xf.y(tmp[0], tmp[1])
        part.positionAt(a + d, tmp)
        val x1 = xf.x(tmp[0], tmp[1])
        val y1 = xf.y(tmp[0], tmp[1])
        val l = hypot(x1 - x0, y1 - y0)
        if (l < 0.01f) return
        val ux = (x1 - x0) / l
        val uy = (y1 - y0) / l
        part.positionAt(a, tmp)
        val cx = xf.x(tmp[0], tmp[1])
        val cy = xf.y(tmp[0], tmp[1])
        val half = dp(2.5f)
        val depth = dp(2.6f)
        val shifts = if (double) listOf(-dp(1.7f), dp(1.7f)) else listOf(0f)
        for (sh in shifts) {
            val tx = cx + ux * (depth / 2 + sh)
            val ty = cy + uy * (depth / 2 + sh)
            val bx = cx - ux * (depth / 2 - sh)
            val by = cy - uy * (depth / 2 - sh)
            path.moveTo(bx - uy * half, by + ux * half)
            path.lineTo(tx, ty)
            path.lineTo(bx + uy * half, by - ux * half)
        }
    }

    /**
     * 里程標記: 間隔依縮放在 1, 2, 5, 10 公里中選擇; 終點的總距離優先, 互相重疊者不畫.
     */
    private fun drawMileage() {
        if (!scene.mileageOn) return
        val placed = ArrayList<Rect>()
        val fill = labelStyle.copy(color = black)
        val items = ArrayList<Triple<RouteShape, Offset, String>>()
        val totals = ArrayList<Triple<RouteShape, Offset, String>>()
        for (s in shapes) {
            if (!s.raw.route.kind.hasMileage || s.raw.totalM <= 0) continue
            val end = s.raw.end ?: continue
            totals += Triple(s, screen(end), Format.totalKm(s.raw.totalM))
            val intervalKm = listOf(1, 2, 5, 10).firstOrNull { it * 1000 / s.mpd >= MILEAGE_MIN_SPACING_DP } ?: continue
            var km = intervalKm
            while (km * 1000.0 < s.raw.totalM) {
                val p = s.raw.pointAt(km * 1000.0)
                if (p != null) items += Triple(s, screen(p), km.toString())
                km += intervalKm
            }
        }

        fun box(
            s: RouteShape,
            anchor: Offset,
            text: String,
            atEnd: Boolean,
        ) {
            val layout = textMeasurer.measure(text, fill)
            val w = layout.size.width + dp(8f)
            val h = layout.size.height + dp(2f)
            // 總距離放在終點標記的右側, 不遮住終點標記; 公里數置中於實際位置.
            val left = if (atEnd) anchor.x + dp(15f) else anchor.x - w / 2
            val rect = Rect(left, anchor.y - h / 2, left + w, anchor.y + h / 2)
            if (placed.any { it.overlaps(rect) }) return
            placed += rect
            layer(s.raw.route.dimmed) {
                val radius = CornerRadius(min(dp(8f), h / 2))
                scope.drawRoundRect(white, rect.topLeft, rect.size, radius)
                scope.drawRoundRect(s.raw.route.kind.color(), rect.topLeft, rect.size, radius, style = Stroke(dp(1.5f)))
                scope.drawText(layout, topLeft = Offset(rect.left + dp(4f), rect.top + dp(1f)))
            }
        }
        for ((s, p, t) in totals) box(s, p, t, true)
        for ((s, p, t) in items) box(s, p, t, false)
    }

    private fun ring(
        c: Offset,
        radius: Float,
        fillColor: Color,
        ringWidth: Float,
        ringColor: Color,
    ) {
        scope.drawCircle(ringColor, radius + ringWidth, c)
        scope.drawCircle(fillColor, radius, c)
    }

    private fun icon(
        painter: Painter,
        center: Offset,
        sizeDp: Float,
        tint: Color,
    ) {
        val s = dp(sizeDp)
        scope.translate(center.x - s / 2, center.y - s / 2) {
            with(painter) { draw(Size(s, s), colorFilter = ColorFilter.tint(tint)) }
        }
    }

    /** UX 表 5-2 的起點, 終點, 各點與照片標記. */
    private fun drawRouteMarkers() {
        for (s in shapes) {
            val r = s.raw.route
            val color = r.kind.color()
            layer(r.dimmed) {
                for (photo in r.photos) {
                    val c = screen(photo.at)
                    ring(c, dp(14f), white, dp(2f), color)
                    icon(icons.camera, c, 16f, black)
                }
                if (r.kind.hasWaypoints) drawWaypoints(r, color)
                val start = s.raw.start
                val end = s.raw.end
                if (start != null && end != null) {
                    val a = screen(start)
                    val b = screen(end)
                    val merged = (a - b).getDistance() < dp(MERGE_START_END_DP)
                    if (merged) {
                        ring(b, dp(11f), color, dp(2f), white)
                        icon(icons.flag, b, 14f, white)
                    } else {
                        // 原路返回起點的路線起於現在位置附近, 與錄製中的錄製軌跡的終點重合, 只畫終點.
                        if (r.kind != OverlayRouteKind.RETURN_TO_START) ring(a, dp(7f), color, dp(2f), white)
                        ring(b, dp(11f), white, dp(2f), color)
                        icon(icons.flag, b, 14f, black)
                    }
                }
            }
        }
    }

    private fun drawWaypoints(
        r: OverlayRoute,
        color: Color,
    ) {
        val editing = r.kind == OverlayRouteKind.PLAN_EDITING
        val measure = r.kind == OverlayRouteKind.MEASURE
        val last = r.waypoints.lastIndex
        r.waypoints.forEachIndexed { i, w ->
            if (i == r.movingWaypoint) return@forEachIndexed
            // 第一點與最後一點以起點與終點標記顯示.
            if (i == 0 || i == last) return@forEachIndexed
            val c = screen(w.at)
            when {
                editing && w.fixed -> {
                    val half = dp(5f)
                    val ring = dp(2f)
                    scope.drawRect(color, Offset(c.x - half - ring, c.y - half - ring), Size(2 * (half + ring), 2 * (half + ring)))
                    scope.drawRect(if (w.selected) color else white, Offset(c.x - half, c.y - half), Size(2 * half, 2 * half))
                }
                else -> {
                    val radius = dp(if (measure) 5f else if (editing) 6f else 4f)
                    ring(c, radius, if (w.selected) color else white, dp(2f), color)
                }
            }
        }
        val m = r.movingWaypoint
        if (m != null && m in r.waypoints.indices) {
            ring(screen(r.waypoints[m].at), dp(7f), color, dp(2f), white)
        }
    }

    /** UX 表 5-3 與 §5.5 的現在位置. */
    private fun drawLocation() {
        val loc = scene.location ?: return
        val c = screen(loc.at)
        val stale = loc.fix == OverlayFix.STALE
        val blue = Jiudge.overlay.locationBlue
        val tint = if (stale) Jiudge.overlay.staleGray else blue
        if (!stale) {
            val r = loc.accuracyM * xf.ppm.toFloat()
            if (r > dp(8f)) {
                scope.drawCircle(blue.copy(alpha = 0.12f), r, c)
                scope.drawCircle(blue.copy(alpha = 0.4f), r, c, style = Stroke(dp(1f)))
            }
        }
        val heading = loc.headingDeg
        if (heading != null) {
            val radius = dp(48f)
            val brush = Brush.radialGradient(listOf(tint.copy(alpha = 0.6f), tint.copy(alpha = 0.15f)), c, radius)
            // drawArc 的 0 度朝右, 順時針為正; 方位角 0 度朝上.
            val start = heading - bearingDeg - 90f - 30f
            scope.drawArc(brush, start, 60f, true, Offset(c.x - radius, c.y - radius), Size(2 * radius, 2 * radius))
            // 兩側的邊線使扇形在淺色的地圖上仍有清楚的輪廓.
            for (a in listOf(start, start + 60f)) {
                val rad = Math.toRadians(a.toDouble())
                val end = c + Offset((cos(rad) * radius).toFloat(), (sin(rad) * radius).toFloat())
                scope.drawLine(tint.copy(alpha = 0.7f), c, end, strokeWidth = dp(1.5f), cap = StrokeCap.Round)
            }
        }
        // M3 高度等級 1 的陰影.
        val shadowR = dp(13f)
        scope.drawCircle(
            Brush.radialGradient(
                0.75f to black.copy(alpha = 0.28f),
                1f to black.copy(alpha = 0f),
                center = c + Offset(0f, dp(1f)),
                radius = shadowR,
            ),
            shadowR,
            c + Offset(0f, dp(1f)),
        )
        when (loc.fix) {
            OverlayFix.GPS -> ring(c, dp(8f), blue, dp(3f), white)
            OverlayFix.NETWORK -> {
                ring(c, dp(8f), blue, dp(2f), white)
                scope.drawCircle(white, dp(4f), c)
            }
            OverlayFix.STALE -> ring(c, dp(8f), Jiudge.overlay.staleGray, dp(3f), white)
        }
    }

    /** UX §5.6 的指定地點圖釘與其名稱, 辨識到的符號與候選點. */
    private fun drawPicks() {
        for (cand in scene.candidates) ring(screen(cand), dp(5f), black, dp(2f), white)
        scene.identified?.let {
            val c = screen(it)
            val radius = dp(16f - 1.5f)
            scope.drawCircle(white, radius, c, style = Stroke(dp(3f + 2 * RouteDims.OUTLINE)))
            scope.drawCircle(black, radius, c, style = Stroke(dp(3f)))
        }
        val pin = scene.pin ?: return
        val tip = screen(pin)
        val s = dp(PIN_HEIGHT_DP) / (PIN_GLYPH_TIP - PIN_GLYPH_TOP)
        val left = tip.x - s / 2
        val top = tip.y - s * PIN_GLYPH_TIP
        val o = dp(1.5f)
        val offsets = listOf(-o to 0f, o to 0f, 0f to -o, 0f to o, -o * 0.7f to -o * 0.7f, o * 0.7f to -o * 0.7f, -o * 0.7f to o * 0.7f, o * 0.7f to o * 0.7f)
        for ((dx, dy) in offsets) {
            scope.translate(left + dx, top + dy) { with(icons.pin) { draw(Size(s, s), colorFilter = ColorFilter.tint(white)) } }
        }
        scope.translate(left, top) { with(icons.pin) { draw(Size(s, s), colorFilter = ColorFilter.tint(Jiudge.overlay.pickedPlace)) } }
        val label = scene.pinLabel ?: return
        // 名稱放在圖釘頭部的右側.
        val headY = tip.y - s * (PIN_GLYPH_TIP - 400f / 960f)
        val strokeStyle = labelStyle.copy(color = white, drawStyle = Stroke(dp(2 * 1.5f)))
        val fillStyle = labelStyle.copy(color = black)
        val layout = textMeasurer.measure(label, fillStyle)
        val topLeft = Offset(tip.x + s * (320f / 960f) + dp(4f), headY - layout.size.height / 2f)
        scope.drawText(textMeasurer.measure(label, strokeStyle), topLeft = topLeft)
        scope.drawText(layout, topLeft = topLeft)
    }

    /** UX §5.6 的準心, 畫在地圖元件的中央. */
    private fun drawCrosshair() {
        val ch = scene.crosshair ?: return
        val c = scope.center
        val w = dp(if (ch.snapped) 3f else 2f)
        val inner = dp(3f)
        val outer = dp(13f)
        val o = dp(RouteDims.OUTLINE)
        val dirs = listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)
        if (ch.snapped) scope.drawCircle(white, dp(14f), c, style = Stroke(dp(2f) + 2 * o))
        for ((dx, dy) in dirs) {
            scope.drawLine(white, Offset(c.x + dx * (inner - o), c.y + dy * (inner - o)), Offset(c.x + dx * (outer + o), c.y + dy * (outer + o)), w + 2 * o)
        }
        if (ch.snapped) scope.drawCircle(black, dp(14f), c, style = Stroke(dp(2f)))
        for ((dx, dy) in dirs) {
            scope.drawLine(black, Offset(c.x + dx * inner, c.y + dy * inner), Offset(c.x + dx * outer, c.y + dy * outer), w)
        }
    }
}

