package io.github.nexgus.jiudge.mockup.screens.map.basemap

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.SlopeGrade
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** 疊圖上以 [Sym] 繪製的圖示 (取自 composition, 於 Canvas 內繪製). */
internal class OverlayIcons(
    val pin: Painter,
)

/** 地點圖釘字形在檢視框中的上緣與尖端 (Material Symbols 的 location_on, 檢視框高 960). */
private const val PIN_GLYPH_TOP = 80f / 960f
private const val PIN_GLYPH_TIP = 853f / 960f

/** 指定地點圖釘的高度 (UX §5.6). */
private const val PIN_HEIGHT_DP = 36f

/** 起點與終點旗幟 (UX 表 5-2) 的位置圓圈: 中心在路線的端點, 種類顏色的外半徑與內側白色圓的半徑 (dp). */
private const val FLAG_CIRCLE_DP = 6f
private const val FLAG_CIRCLE_INNER_DP = 3.5f

/** 位置圓圈與旗桿外圍的白邊 (dp). */
private const val FLAG_EDGE_DP = 1f

/** 旗桿由圓圈中心垂直向上的高度與寬度 (dp). */
private const val FLAG_POLE_HEIGHT_DP = 35f
private const val FLAG_POLE_WIDTH_DP = 2.5f

/** 旗面的寬, 高, 與旗桿頂端的距離, 波浪的貝茲控制點偏移與因此超出上下緣的幅度 (dp). */
private const val FLAG_WIDTH_DP = 24f
private const val FLAG_HEIGHT_DP = 17f
private const val FLAG_TOP_INSET_DP = 1.5f
private const val FLAG_WAVE_DP = 3.5f
private const val FLAG_BULGE_DP = 1f

/** 旗面的白色外框與其上疊圖黑邊線的線寬, 兩者皆置中於旗面的邊緣 (dp). */
private const val FLAG_FRAME_DP = 3f
private const val FLAG_OUTLINE_DP = 1f

/** 照片標記: 縮圖的一半邊長, 白色邊框與種類顏色外圈的寬度, 標記外緣的圓角. */
private const val PHOTO_HALF_DP = 18f
private const val PHOTO_BORDER_DP = 2.5f
private const val PHOTO_RING_DP = 1.5f
private const val PHOTO_CORNER_DP = 8f
private const val PHOTO_EDGE_DP = PHOTO_HALF_DP + PHOTO_BORDER_DP + PHOTO_RING_DP

/** 終點旗幟的位置圓圈與總距離標籤的間隔 (dp). */
private const val TOTAL_LABEL_GAP_DP = 3f

/** 里程標記之間至少相隔的距離 (沿線換算到畫面). */
private const val MILEAGE_MIN_SPACING_DP = 44f

private const val DIMMED_ALPHA = 0.4f

/** 兩個方向箭頭的中心至少相隔的距離, 使外框不重疊. */
private const val ARROW_CLEARANCE_DP = 14f

/** 方向箭頭 (UX 表 5-2): V 形的半寬與深度, 疊圖黑外框與白色填色的線寬 (dp). */
private const val ARROW_HALF_WIDTH_DP = 3.6f
private const val ARROW_DEPTH_DP = 3.8f
private const val ARROW_OUTLINE_DP = 4.2f
private const val ARROW_FILL_DP = 2.2f

/** UX 表 5-1 的種類顏色. */
internal fun OverlayRouteKind.color(): Color =
    when (this) {
        OverlayRouteKind.RECORDING, OverlayRouteKind.RETURN_TO_START -> Jiudge.overlay.recordingTrack
        OverlayRouteKind.TRACK -> Jiudge.overlay.trackBlue
        OverlayRouteKind.PLAN, OverlayRouteKind.PLAN_EDITING -> Jiudge.overlay.planPurple
        OverlayRouteKind.MEASURE -> Jiudge.overlay.overlayBlack
    }

/** 深淺相間色帶中較淺的一色 (UX 表 5-1); 實線的種類沒有. */
internal fun OverlayRouteKind.lightColor(): Color =
    when (this) {
        OverlayRouteKind.PLAN, OverlayRouteKind.PLAN_EDITING -> Jiudge.overlay.planPurpleLight
        OverlayRouteKind.MEASURE -> Jiudge.overlay.measureGray
        else -> color()
    }

/**
 * 依 UX 第 5 章畫出一次的全部疊圖. 上下順序依 UX §5.7, 各層跨路線畫完再畫下一層.
 *
 * 底圖的步道, 階梯與道路 ([floatMarks]) 與地名與圖示 ([drawLabels]) 原本畫在底圖上, 須浮在路線之上, 因此由本類別在路線之後重畫.
 * 坡度開關開啟時不重畫前者, 使坡度色不被遮蔽.
 */
internal class OverlayPainter(
    private val scope: DrawScope,
    private val xf: ScreenTransform,
    private val floatMarks: (android.graphics.Canvas) -> Unit,
    private val drawLabels: (android.graphics.Canvas) -> Unit,
    private val scene: OverlayScene,
    private val shapes: List<RouteShape>,
    private val icons: OverlayIcons,
    private val thumbnails: Map<String, ImageBitmap>,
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
        val selected = shapes.filter { it.raw.route.selected }
        val others = shapes.filter { !it.raw.route.selected }
        for (s in others) drawBand(s)
        drawRouteGroup(others)
        // 選擇中的路線畫在全部路線之上, 外框與光帶隨該路線.
        for (s in selected) {
            drawBand(s)
            drawSelectionFrame(s)
        }
        drawRouteGroup(selected)
        drawProvisional()
        drawArrows()
        drawLabels(scope.drawContext.canvas.nativeCanvas)
        drawMileage()
        drawRouteMarkers()
        drawPhotos()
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

    /** 深淺相間色帶中較深的各段, 沿線公尺; 只用於虛線的種類. */
    private fun dashIntervals(
        shape: RouteShape,
        part: ShapePart,
    ): List<Pair<Double, Double>> {
        val dash = shape.raw.route.kind.dash ?: return emptyList()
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

    /** 導引光帶: 導引的對象與原路返回起點的路線下方, 圓端. */
    private fun drawBand(shape: RouteShape) {
        val r = shape.raw.route
        if (!r.guided && r.kind != OverlayRouteKind.RETURN_TO_START) return
        val path = Path()
        for (part in shape.parts) appendRange(path, part, part.startA, part.endA)
        layer(r.dimmed) {
            scope.drawPath(path, Jiudge.overlay.guideBand, style = stroke(dp(RouteDims.BAND_WIDTH), StrokeCap.Round))
        }
    }

    /** UX §5.1: 選擇中的路線的外框, 寬 20 dp, 畫在描邊之下, 描邊兩側各露出 2 dp; 兩端同樣多出一圈. */
    private fun drawSelectionFrame(shape: RouteShape) {
        val ext = (RouteDims.SELECTION_WIDTH - RouteDims.EDGE_WIDTH) / 2 * shape.mpd
        val path = Path()
        for (part in shape.parts) appendRange(path, part, part.startA - ext, part.endA + ext)
        scope.drawPath(path, black, style = stroke(dp(RouteDims.SELECTION_WIDTH)))
    }

    /**
     * 一群路線的本體, 與浮在其上的標示 (UX §5.1): 在離屏圖層內先畫各路線, 再把底圖的步道, 階梯與道路
     * 以 SRC_ATOP 畫一次, 標示因此只出現在路線 (描邊寬度) 的範圍內. 坡度開關開啟時只畫路線.
     */
    private fun drawRouteGroup(group: List<RouteShape>) {
        if (group.isEmpty()) return
        if (scene.slopeOn) {
            for (s in group) drawRouteBody(s)
            return
        }
        val canvas = scope.drawContext.canvas
        val bounds = Rect(Offset.Zero, scope.size)
        canvas.saveLayer(bounds, Paint())
        for (s in group) drawRouteBody(s)
        canvas.saveLayer(bounds, Paint().apply { blendMode = BlendMode.SrcAtop })
        floatMarks(canvas.nativeCanvas)
        canvas.restore()
        canvas.restore()
    }

    /** 一條路線: 各次經過的段由下而上依 [RouteShape.drawRuns] 繪製, 移動中的點相連的路段降為 40% 不透明. */
    private fun drawRouteBody(shape: RouteShape) {
        val r = shape.raw.route
        val total = shape.raw.totalM
        val moving = shape.raw.movingRange
        layer(r.dimmed) {
            for (run in shape.drawRuns) {
                if (r.dimmed || moving == null) {
                    drawRun(shape, run, 0.0, total)
                } else {
                    drawRun(shape, run, 0.0, moving.start)
                    drawRun(shape, run, moving.endInclusive, total)
                    layer(true) { drawRun(shape, run, moving.start, moving.endInclusive) }
                }
            }
        }
    }

    /**
     * UX 圖 5-1 的各層, 只畫 [run] 與沿線 [lo] 至 [hi] 公尺相交的部分. 坡度關閉時為描邊與種類色,
     * 開啟時為邊線, 分隔線與坡度色的核心. 規劃路線與量測的種類色為深淺相間的色帶.
     */
    private fun drawRun(
        shape: RouteShape,
        run: PassRun,
        lo: Double,
        hi: Double,
    ) {
        val part = shape.parts[run.part]
        if (part.size < 2) return
        val s0 = max(run.from, lo)
        val s1 = min(run.to, hi)
        if (s1 <= s0) return
        val r = shape.raw.route
        val slope = scene.slopeOn && r.slopeReady
        // 只在路線的端點多出一圈描邊 (坡度開啟時為邊線與分隔線), 段與段的交界不延長.
        val tip0 = if (s0 <= part.startA && lo <= part.startA) shape.mpd else 0.0
        val tip1 = if (s1 >= part.endA && hi >= part.endA) shape.mpd else 0.0
        val edge = Path()
        val edgeTip = if (slope) (RouteDims.SLOPE_EDGE_WIDTH - RouteDims.CORE_WIDTH) / 2 else 0f
        appendRange(edge, part, s0 - tip0 * edgeTip, s1 + tip1 * edgeTip)
        val dashes = Path()
        if (r.kind.dash != null) {
            for ((d0, d1) in dashIntervals(shape, part)) {
                val a0 = max(d0, s0)
                val a1 = min(d1, s1)
                if (a1 > a0) appendRange(dashes, part, a0, a1)
            }
        }
        if (!slope) {
            val outline = Path()
            appendRange(outline, part, s0 - tip0 * RouteDims.OUTLINE, s1 + tip1 * RouteDims.OUTLINE)
            scope.drawPath(outline, white, style = stroke(dp(RouteDims.OUTLINE_WIDTH)))
        }
        val edgeStyle = stroke(dp(if (slope) RouteDims.SLOPE_EDGE_WIDTH else RouteDims.EDGE_WIDTH))
        if (r.kind.dash != null) {
            scope.drawPath(edge, r.kind.lightColor(), style = edgeStyle)
            scope.drawPath(dashes, r.kind.color(), style = edgeStyle)
        } else {
            scope.drawPath(edge, r.kind.color(), style = edgeStyle)
        }
        if (!slope) return
        val sepTip = (RouteDims.SEPARATOR_WIDTH - RouteDims.CORE_WIDTH) / 2
        val sep = Path()
        val cores = Array(SlopeGrade.entries.size) { Path() }
        for (g in shape.gradeRuns) {
            val grade = g.grade ?: continue
            val g0 = max(g.from, s0)
            val g1 = min(g.to, s1)
            if (g1 <= g0) continue
            appendRange(
                sep,
                part,
                if (g0 <= s0) g0 - tip0 * sepTip else g0,
                if (g1 >= s1) g1 + tip1 * sepTip else g1,
            )
            appendRange(cores[grade.ordinal], part, g0, g1)
        }
        scope.drawPath(sep, white, style = stroke(dp(RouteDims.SEPARATOR_WIDTH)))
        for (g in SlopeGrade.entries) {
            scope.drawPath(cores[g.ordinal], Jiudge.slopeOnMap.of(g), style = stroke(dp(RouteDims.CORE_WIDTH)))
        }
    }

    /** UX §5.4: 錄製軌跡色的點線, 點直徑 2 dp, 間隔 4 dp, 加描邊. */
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

    /** 方向箭頭 (UX 表 5-2), 依路線順序; 被上層的路線或同一路線的其他次經過蓋住的路段不畫. */
    private fun drawArrows() {
        val normal = Path()
        val dim = Path()
        // 選擇中的路線畫在全部路線之上 (見 draw).
        val order = shapes.sortedBy { it.raw.route.selected }
        // 由上層的路線開始放置, 與已放置的箭頭重疊者略去 (例如折返處的去程與回程).
        val placed = ArrayList<Offset>()
        for (index in order.indices.reversed()) {
            val s = order[index]
            val above = order.subList(index + 1, order.size)
            val r = s.raw.route
            val spacing = RouteDims.ARROW_SPACING * s.mpd
            val margin = 14f * s.mpd
            val moving = s.raw.movingRange
            val arcs = generateSequence(spacing / 2) { it + spacing }.takeWhile { it < s.raw.totalM - margin }.filter { it > margin }.toList()
            // 回程在上時由回程的一端開始, 折返處留下的箭頭即為回程的方向.
            for (a in if (s.topPass > 1) arcs.reversed() else arcs) {
                val part = s.parts.firstOrNull { a > it.startA + margin && a < it.endA - margin && it.size >= 2 }
                if (part != null && !isCovered(s, part, a) && !isUnder(above, part, a) && place(placed, part, a)) {
                    val target = if (r.dimmed || (moving != null && a in moving)) dim else normal
                    addArrow(target, part, a, s.mpd)
                }
            }
        }
        for ((path, dimmed) in listOf(normal to false, dim to true)) {
            layer(dimmed) {
                scope.drawPath(path, black, style = stroke(dp(ARROW_OUTLINE_DP), StrokeCap.Round))
                scope.drawPath(path, white, style = stroke(dp(ARROW_FILL_DP), StrokeCap.Round))
            }
        }
    }

    /** 沿線 [a] 公尺處的箭頭不與 [placed] 重疊時加入其中並回傳 true. */
    private fun place(
        placed: MutableList<Offset>,
        part: ShapePart,
        a: Double,
    ): Boolean {
        part.positionAt(a, tmp)
        val c = Offset(xf.x(tmp[0], tmp[1]), xf.y(tmp[0], tmp[1]))
        if (placed.any { (it - c).getDistance() < dp(ARROW_CLEARANCE_DP) }) return false
        placed += c
        return true
    }

    /** [part] 沿線 [a] 公尺處是否落在 [above] 中任一條路線的描邊寬度以內. */
    private fun isUnder(
        above: List<RouteShape>,
        part: ShapePart,
        a: Double,
    ): Boolean {
        if (above.isEmpty()) return false
        part.positionAt(a, tmp)
        val x = tmp[0]
        val y = tmp[1]
        return above.any { s ->
            val reach = RouteDims.OUTLINE_WIDTH / 2 * s.mpd
            s.parts.any { p -> (0 until p.size).any { i -> hypot(p.x[i] - x, p.y[i] - y) <= reach } }
        }
    }

    /** 沿線 [a] 公尺處是否被同一路線較上層的另一次經過蓋住. */
    private fun isCovered(
        shape: RouteShape,
        part: ShapePart,
        a: Double,
    ): Boolean {
        val i = (part.upperBound(a) - 1).coerceIn(0, part.size - 1)
        val mask = part.overlap[i]
        if (mask == 0) return false
        val own = shape.rank(part.pass[i])
        for (m in 1..30) {
            if (mask and (1 shl m) != 0 && shape.rank(m) > own) return true
        }
        return false
    }

    /** 白色的 V 形箭頭, 加疊圖黑的外框. */
    private fun addArrow(
        path: Path,
        part: ShapePart,
        a: Double,
        mpd: Double,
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
        val half = dp(ARROW_HALF_WIDTH_DP)
        val depth = dp(ARROW_DEPTH_DP)
        val bx = cx - ux * depth / 2
        val by = cy - uy * depth / 2
        path.moveTo(bx - uy * half, by + ux * half)
        path.lineTo(cx + ux * depth / 2, cy + uy * depth / 2)
        path.lineTo(bx + uy * half, by - ux * half)
    }

    /**
     * 里程標記: 間隔依縮放在 1, 2, 5, 10 公里中選擇; 終點的總距離與選擇中的路線優先, 互相重疊者與照片標記蓋住者不畫.
     */
    private fun drawMileage() {
        if (!scene.mileageOn) return
        val placed = ArrayList<Rect>()
        val photos = shapes.flatMap { s -> s.raw.route.photos.map { Rect(screen(it.photo.at), dp(PHOTO_EDGE_DP)) } }
        val markers = shapes.flatMap { routeEnds(it)?.markerRects().orEmpty() } + photos
        val fill = labelStyle.copy(color = black)
        val items = ArrayList<Triple<RouteShape, Offset, String>>()
        val totals = ArrayList<Triple<RouteShape, Offset, String>>()
        for (s in shapes.sortedByDescending { it.raw.route.selected }) {
            if (!s.raw.route.kind.hasMileage || s.raw.totalM <= 0) continue
            val ends = routeEnds(s) ?: continue
            val end = ends.end ?: continue
            totals += Triple(s, end.at, Format.totalKm(s.raw.totalM))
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
            // 公里數置中於實際位置; 總距離在終點旗幟的位置圓圈旁, 依右, 左, 下, 上的順序取第一個不碰到任何旗幟與照片標記的位置.
            val rect =
                if (atEnd) {
                    val sides = totalLabelRects(s, w, h)
                    sides.firstOrNull { c -> markers.none { it.overlaps(c) } } ?: sides.first()
                } else {
                    Rect(anchor.x - w / 2, anchor.y - h / 2, anchor.x + w / 2, anchor.y + h / 2)
                }
            if (placed.any { it.overlaps(rect) } || (!atEnd && photos.any { it.overlaps(rect) })) return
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

    /** UX 表 5-2 的起點, 終點與各點. */
    private fun drawRouteMarkers() {
        for (s in shapes.sortedBy { it.raw.route.selected }) {
            val r = s.raw.route
            val color = r.kind.color()
            layer(r.dimmed) {
                if (r.kind.hasWaypoints) drawWaypoints(r, color)
                val ends = routeEnds(s) ?: return@layer
                // 畫面上較低的旗幟後畫.
                for (f in ends.flags().sortedBy { it.at.y }) drawFlag(f, color)
            }
        }
    }

    /** 照片標記: 照片的縮圖, 畫在全部路線的起點與終點旗幟之上. 數張合為一個時, 右上角寫出張數. */
    private fun drawPhotos() {
        for (s in shapes.sortedBy { it.raw.route.selected }) {
            val r = s.raw.route
            if (r.photos.isEmpty()) continue
            layer(r.dimmed) {
                for (photo in r.photos) {
                    val c = screen(photo.photo.at)
                    roundSquare(c, PHOTO_EDGE_DP, PHOTO_CORNER_DP, r.kind.color())
                    roundSquare(c, PHOTO_HALF_DP + PHOTO_BORDER_DP, PHOTO_CORNER_DP - PHOTO_RING_DP, white)
                    thumbnails[photo.photo.id]?.let { thumbnail(it, c) }
                    if (photo.count > 1) countBadge(c + Offset(dp(PHOTO_HALF_DP), -dp(PHOTO_HALF_DP)), photo.count)
                }
            }
        }
    }

    private fun roundSquare(
        c: Offset,
        halfDp: Float,
        cornerDp: Float,
        color: Color,
    ) {
        val half = dp(halfDp)
        scope.drawRoundRect(color, Offset(c.x - half, c.y - half), Size(2 * half, 2 * half), CornerRadius(dp(cornerDp)))
    }

    /** 正方形的縮圖, 圓角與外框同心. */
    private fun thumbnail(
        image: ImageBitmap,
        c: Offset,
    ) {
        val half = dp(PHOTO_HALF_DP)
        val rect = Rect(c, half)
        val clip = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(dp(PHOTO_CORNER_DP - PHOTO_RING_DP - PHOTO_BORDER_DP)))) }
        scope.clipPath(clip) {
            drawImage(
                image,
                dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
                dstSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt()),
                filterQuality = FilterQuality.Medium,
            )
        }
    }

    /** 照片標記右上角的張數: 疊圖黑的底, 白色的字與外圈. */
    private fun countBadge(
        c: Offset,
        count: Int,
    ) {
        val layout = textMeasurer.measure(count.toString(), labelStyle.copy(color = white))
        val h = maxOf(layout.size.height.toFloat(), dp(18f))
        val w = maxOf(h, layout.size.width + dp(8f))
        val o = dp(1.5f)
        scope.drawRoundRect(white, Offset(c.x - w / 2 - o, c.y - h / 2 - o), Size(w + 2 * o, h + 2 * o), CornerRadius(h / 2 + o))
        scope.drawRoundRect(black, Offset(c.x - w / 2, c.y - h / 2), Size(w, h), CornerRadius(h / 2))
        scope.drawText(layout, topLeft = Offset(c.x - layout.size.width / 2f, c.y - layout.size.height / 2f))
    }

    /** 一面旗幟: [at] 為路線端點在畫面上的位置, [facing] 為旗面的方向, 1 朝右, -1 朝左. */
    private inner class Flag(
        val at: Offset,
        val isEnd: Boolean,
        val facing: Float = 1f,
    ) {
        /** 位置圓圈含白邊的外接矩形. */
        val circleRect: Rect
            get() = Rect(at, dp(FLAG_CIRCLE_DP + FLAG_EDGE_DP))

        /** 旗桿含白邊與圓端的外接矩形. */
        private val poleRect: Rect
            get() {
                val half = dp(FLAG_POLE_WIDTH_DP / 2 + FLAG_EDGE_DP)
                return Rect(at.x - half, at.y - dp(FLAG_POLE_HEIGHT_DP) - half, at.x + half, at.y)
            }

        /** 旗面含波浪與白色外框的外接矩形. */
        val clothRect: Rect
            get() {
                val frame = FLAG_FRAME_DP / 2
                val reach = at.x + facing * dp(FLAG_WIDTH_DP + frame)
                val top = at.y - dp(FLAG_POLE_HEIGHT_DP - FLAG_TOP_INSET_DP + FLAG_BULGE_DP + frame)
                val bottom = top + dp(FLAG_HEIGHT_DP + 2 * (FLAG_BULGE_DP + frame))
                return Rect(min(at.x, reach), top, max(at.x, reach), bottom)
            }

        fun rects(): List<Rect> = listOf(circleRect, poleRect, clothRect)

        fun facing(direction: Float): Flag = Flag(at, isEnd, direction)
    }

    /** 一條路線的起點與終點旗幟; 不畫者為 null. */
    private inner class RouteEnds(
        val start: Flag?,
        val end: Flag?,
    ) {
        fun flags(): List<Flag> = listOfNotNull(start, end)

        /** 畫出的旗幟各部分的外接矩形. */
        fun markerRects(): List<Rect> = flags().flatMap { it.rects() }
    }

    /** 總距離標籤可放的位置: 終點旗幟位置圓圈的右, 左, 下, 上. */
    private fun totalLabelRects(
        s: RouteShape,
        w: Float,
        h: Float,
    ): List<Rect> {
        val end = routeEnds(s)?.end ?: return emptyList()
        val m = Rect(end.at, dp(FLAG_CIRCLE_DP))
        val gap = dp(TOTAL_LABEL_GAP_DP)
        val c = m.center
        return listOf(
            Rect(m.right + gap, c.y - h / 2, m.right + gap + w, c.y + h / 2),
            Rect(m.left - gap - w, c.y - h / 2, m.left - gap, c.y + h / 2),
            Rect(c.x - w / 2, m.bottom + gap, c.x + w / 2, m.bottom + gap + h),
            Rect(c.x - w / 2, m.top - gap - h, c.x + w / 2, m.top - gap),
        )
    }

    private fun routeEnds(s: RouteShape): RouteEnds? {
        val a = screen(s.raw.start ?: return null)
        val b = screen(s.raw.end ?: return null)
        // 原路返回起點的路線起於現在位置附近, 不畫起點.
        // 其終點即錄製軌跡的起點, 旗面朝左, 與朝右的起點旗錯開.
        if (s.raw.route.kind == OverlayRouteKind.RETURN_TO_START) return RouteEnds(null, Flag(b, isEnd = true, facing = -1f))
        val start = Flag(a, isEnd = false)
        // 錄製中的錄製軌跡還沒有終點, 錄製結束後才畫終點旗.
        if (s.raw.totalM <= 0 || s.raw.route.kind == OverlayRouteKind.RECORDING) return RouteEnds(start, null)
        val end = Flag(b, isEnd = true)
        // 兩面旗皆朝右時互相遮住, 則位置較左者朝左; 水平位置相同 (相距不足一個像素) 時起點朝左.
        val collides =
            start.clothRect.overlaps(end.clothRect) ||
                start.clothRect.overlaps(end.circleRect) ||
                end.clothRect.overlaps(start.circleRect)
        if (!collides) return RouteEnds(start, end)
        val endOnLeft = a.x - b.x >= 1f
        return if (endOnLeft) RouteEnds(start, end.facing(-1f)) else RouteEnds(start.facing(-1f), end)
    }

    /**
     * 起點或終點的旗幟: 位置圓圈, 旗桿與旗面, 以畫面座標繪製, 不隨地圖旋轉. 起點的旗面為綠底加朝右的白色三角形,
     * 終點為黑白方格. 先畫全部白邊, 再畫各部分.
     */
    private fun drawFlag(
        flag: Flag,
        color: Color,
    ) {
        val c = flag.at
        val w = flag.facing * dp(FLAG_WIDTH_DP)
        val h = dp(FLAG_HEIGHT_DP)
        val top = c.y - dp(FLAG_POLE_HEIGHT_DP - FLAG_TOP_INSET_DP)
        val wave = dp(FLAG_WAVE_DP)
        val cloth =
            Path().apply {
                moveTo(c.x, top)
                cubicTo(c.x + w * 0.33f, top - wave, c.x + w * 0.66f, top + wave, c.x + w, top)
                lineTo(c.x + w, top + h)
                cubicTo(c.x + w * 0.66f, top + h + wave, c.x + w * 0.33f, top + h - wave, c.x, top + h)
                close()
            }
        val poleTop = c - Offset(0f, dp(FLAG_POLE_HEIGHT_DP))
        scope.drawLine(white, c, poleTop, dp(FLAG_POLE_WIDTH_DP + 2 * FLAG_EDGE_DP), StrokeCap.Round)
        scope.drawPath(cloth, white, style = stroke(dp(FLAG_FRAME_DP)))
        ring(c, dp(FLAG_CIRCLE_DP), color, dp(FLAG_EDGE_DP), white)
        scope.drawCircle(white, dp(FLAG_CIRCLE_INNER_DP), c)
        scope.drawLine(color, c, poleTop, dp(FLAG_POLE_WIDTH_DP), StrokeCap.Round)
        scope.clipPath(cloth) {
            if (flag.isEnd) checkers(c.x, top, w) else startCloth(Offset(c.x + w / 2, top + h / 2), cloth)
        }
        scope.drawPath(cloth, black, style = stroke(dp(FLAG_OUTLINE_DP)))
    }

    /** 起點的旗面: 起點綠色, 中央為白色朝右的三角形, 旗面朝左時三角形仍朝右. */
    private fun startCloth(
        center: Offset,
        cloth: Path,
    ) {
        scope.drawPath(cloth, Jiudge.overlay.routeStart)
        val triangle =
            Path().apply {
                moveTo(center.x - dp(3.4f), center.y - dp(4.6f))
                lineTo(center.x + dp(5f), center.y)
                lineTo(center.x - dp(3.4f), center.y + dp(4.6f))
                close()
            }
        scope.drawPath(triangle, white)
    }

    /** 終點的旗面: 4 欄 3 列的黑白方格, 格線隨波浪起伏; 最上與最下一列向外延伸, 由旗面的輪廓裁切. */
    private fun checkers(
        left: Float,
        top: Float,
        w: Float,
    ) {
        val h = dp(FLAG_HEIGHT_DP)
        val spill = dp(2.5f)
        scope.drawRect(white, Offset(min(left, left + w), top - spill), Size(dp(FLAG_WIDTH_DP), h + 2 * spill))

        fun shift(u: Float): Float = -dp(FLAG_BULGE_DP) * sin(u * 2 * Math.PI.toFloat())
        for (i in 0 until 4) {
            for (j in 0 until 3) {
                if ((i + j) % 2 != 0) continue
                val u0 = i / 4f
                val u1 = (i + 1) / 4f
                val y0 = top + j * h / 3 - if (j == 0) spill else 0f
                val y1 = top + (j + 1) * h / 3 + if (j == 2) spill else 0f
                val cell =
                    Path().apply {
                        moveTo(left + w * u0, y0 + shift(u0))
                        lineTo(left + w * u1, y0 + shift(u1))
                        lineTo(left + w * u1, y1 + shift(u1))
                        lineTo(left + w * u0, y1 + shift(u0))
                        close()
                    }
                scope.drawPath(cell, black)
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
            // 第一點與最後一點以起點與終點旗幟顯示.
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
        val layout = textMeasurer.measure(label, labelStyle)
        val topLeft = Offset(tip.x + s * (320f / 960f) + dp(4f), headY - layout.size.height / 2f)
        // 白邊與文字共用同一份排版, 因此顏色與畫法兩次皆明確指定.
        scope.drawText(layout, color = white, topLeft = topLeft, drawStyle = Stroke(dp(2 * 1.5f)))
        scope.drawText(layout, color = black, topLeft = topLeft, drawStyle = Fill)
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

