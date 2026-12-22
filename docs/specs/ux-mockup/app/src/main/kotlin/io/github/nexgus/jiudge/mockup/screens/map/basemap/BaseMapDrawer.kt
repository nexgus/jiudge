package io.github.nexgus.jiudge.mockup.screens.map.basemap

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.nexgus.jiudge.mockup.data.AreaMap
import io.github.nexgus.jiudge.mockup.data.LineKind
import io.github.nexgus.jiudge.mockup.data.MapLine
import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.PlaceCategory
import io.github.nexgus.jiudge.mockup.screens.map.MapProjection
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

/** 主曲線的海拔間隔依縮放選擇, 使最陡處的線距仍約有 5 dp; 計曲線為主曲線的 5 倍. */
internal fun contourIntervalM(metersPerDp: Double): Int =
    when {
        metersPerDp <= 4.5 -> 10
        metersPerDp <= 9.0 -> 20
        metersPerDp <= 22.0 -> 50
        else -> 100
    }

/** 浮在路線之上的標示: 白邊為標示線寬的倍數; 道路為底圖上的倍數, 填色不足下限時放大到下限 (dp). */
private const val HALO_SCALE = 1.7f
private const val FLOAT_ROAD_SCALE = 0.4f
private const val FLOAT_ROAD_MIN_DP = 1.5f

/** 同一名稱的線再次標註時, 兩個標註至少相隔的距離 (dp). */
private const val SAME_NAME_GAP_DP = 260f

/** 兩個等高線海拔標註之間至少相隔的距離 (dp). */
private const val CONTOUR_LABEL_GAP_DP = 90f

/** 超過此字數的名稱不標註. */
private const val NAME_MAX_CHARS = 14

/** 各種類開始顯示的縮放 (每 dp 公尺數的上限). */
private fun visibleBelow(kind: LineKind): Double =
    when (kind) {
        LineKind.ROAD_SERVICE, LineKind.CYCLEWAY -> 6.0
        LineKind.STREAM -> 7.0
        else -> Double.MAX_VALUE
    }

/** 各種類標註名稱的縮放 (每 dp 公尺數的上限). */
private fun namedBelow(kind: LineKind): Double =
    when (kind) {
        LineKind.ROAD_TRUNK, LineKind.ROAD_PRIMARY, LineKind.ROAD_SECONDARY, LineKind.RIVER, LineKind.RAILWAY -> 10.0
        LineKind.TRAIL, LineKind.ROAD_TERTIARY, LineKind.TRACK, LineKind.TRACK_GRAVEL, LineKind.TRACK_PAVED -> 4.5
        LineKind.STREAM -> 4.0
        LineKind.TRAIL_HARD, LineKind.STEPS -> 3.0
        LineKind.ROAD_LOCAL, LineKind.CYCLEWAY -> 2.0
        LineKind.ROAD_SERVICE -> 1.5
    }

/**
 * 魯地圖的線寬與虛線在目前縮放下的大小 (dp). 魯地圖以整數的縮放層級繪製圖磚, 再放大到實際的比例;
 * 線寬另乘以 1.5 的 (層級 - 12) 次方, 虛線的長度不隨層級改變.
 */
private class RudyScale(
    metersPerDp: Double,
) {
    private val zoom = ln(EQUATOR_M_PER_DP * COS_LATITUDE / metersPerDp) / ln(2.0)
    private val level = floor(zoom).toInt().coerceIn(MIN_LEVEL, MAX_LEVEL)

    /** 圖磚放大的倍數, 也是虛線長度的倍數. */
    val tile = 2.0.pow(zoom - level).toFloat()
    private val stroke = 1.5.pow(level - 12).toFloat() * tile

    /** 樣式中的線寬 [w] 換算為 dp. */
    fun width(w: Float): Float = w * stroke

    /** 依層級 13 至 18 給定的線寬. */
    fun width(byLevel: FloatArray): Float = byLevel[(level - 13).coerceIn(0, 5)] * stroke

    private companion object {
        const val EQUATOR_M_PER_DP = 156_543.034
        const val COS_LATITUDE = 0.9057
        const val MIN_LEVEL = 13
        const val MAX_LEVEL = 19
    }
}

/** 魯地圖樣式中步道類的線寬, 依層級 13 至 18. */
private val TRAIL_W = floatArrayOf(0.66f, 0.50f, 0.37f, 0.28f, 0.21f, 0.16f)
private val STEPS_W = floatArrayOf(0.66f, 0.50f, 0.50f, 0.37f, 0.28f, 0.21f)
private val HARD_W = floatArrayOf(0.50f, 0.38f, 0.28f, 0.21f, 0.16f, 0.12f)
private val HIKING_ROUTE_W = floatArrayOf(3.00f, 2.25f, 1.69f, 1.27f, 0.95f, 0.71f)

/** 魯地圖樣式中步道類的虛線, 線段與空隙交替. */
private val TRAIL_DASH = floatArrayOf(5f, 3f)
private val STEPS_DASH = floatArrayOf(1f, 1f)
private val HARD_DASH = floatArrayOf(2f, 1f, 2f, 3f, 5f, 3f, 2f, 1f, 2f, 3f)

/** 道路的外框與填色: 魯地圖樣式的線寬, 顏色與虛線. */
private class RoadStyle(
    val casingW: Float,
    val fillW: Float,
    val casing: Color,
    val fill: Color,
    val casingDash: FloatArray? = null,
    val fillDash: FloatArray? = null,
)

/** 由下而上的繪製順序. */
private val ROAD_STYLES: Map<LineKind, RoadStyle> =
    linkedMapOf(
        LineKind.TRACK to
            RoadStyle(
                0.95f,
                0.5f,
                BaseMapPalette.trackCasing,
                BaseMapPalette.track,
                floatArrayOf(21f, 5f),
                floatArrayOf(4f, 1f, 11f, 1f, 4f, 5f),
            ),
        LineKind.TRACK_GRAVEL to RoadStyle(0.95f, 0.5f, BaseMapPalette.trackCasing, BaseMapPalette.track),
        LineKind.TRACK_PAVED to RoadStyle(0.95f, 0.5f, BaseMapPalette.trackCasing, BaseMapPalette.trackPaved),
        LineKind.ROAD_SERVICE to RoadStyle(0.95f, 0.65f, BaseMapPalette.roadCasing, BaseMapPalette.roadLocal),
        LineKind.ROAD_LOCAL to RoadStyle(1.3f, 0.9f, BaseMapPalette.roadCasing, BaseMapPalette.roadLocal),
        LineKind.ROAD_TERTIARY to RoadStyle(1.45f, 1.05f, BaseMapPalette.roadCasing, BaseMapPalette.roadTertiary),
        LineKind.ROAD_SECONDARY to RoadStyle(1.45f, 1.05f, BaseMapPalette.roadCasing, BaseMapPalette.roadSecondary),
        LineKind.ROAD_PRIMARY to RoadStyle(1.45f, 1.05f, BaseMapPalette.roadCasing, BaseMapPalette.roadPrimary),
        LineKind.ROAD_TRUNK to RoadStyle(1.45f, 1.05f, BaseMapPalette.roadCasing, BaseMapPalette.roadTrunk),
    )

private val COVER_MIN = AreaMap.COVER_MIN_M.toFloat()
private val COVER_MAX = AreaMap.COVER_MAX_M.toFloat()

/** 地圖座標的矩形範圍. */
private class Bounds(
    val x0: Double,
    val y0: Double,
    val x1: Double,
    val y1: Double,
) {
    fun meets(l: MapLine): Boolean = l.maxX >= x0 && l.minX <= x1 && l.maxY >= y0 && l.minY <= y1

    fun meets(c: PathChunk): Boolean = c.maxX >= x0 && c.minX <= x1 && c.maxY >= y0 && c.minY <= y1

    fun contains(p: MapPoint): Boolean = p.x in x0..x1 && p.y in y0..y1
}

/** 同一種類而位置相鄰的線合為一個路徑 (地圖座標), 減少每幀的繪製次數, 並可依畫面範圍略過. */
private class PathChunk(
    val lines: List<MapLine>,
) {
    val minX = lines.minOf { it.minX }
    val maxX = lines.maxOf { it.maxX }
    val minY = lines.minOf { it.minY }
    val maxY = lines.maxOf { it.maxY }
    val path =
        Path().apply {
            for (l in lines) {
                l.points.forEachIndexed { i, p ->
                    if (i == 0) moveTo(p.x.toFloat(), p.y.toFloat()) else lineTo(p.x.toFloat(), p.y.toFloat())
                }
            }
        }
}

/** 全部線狀地物的路徑, 依種類與區塊分組; 行程期間只建立一次. */
private object LineChunks {
    private const val CHUNK_M = 1000.0

    private val byKind: Map<LineKind, List<PathChunk>> =
        AreaMap.allLines.groupBy { it.kind }.mapValues { (_, lines) -> group(lines) }

    /** 登錄為健行路線的路段, 不分種類. */
    val hikingRoutes: List<PathChunk> = group(AreaMap.allLines.filter { it.hikingRoute })

    fun of(kind: LineKind): List<PathChunk> = byKind[kind].orEmpty()

    private fun group(lines: List<MapLine>): List<PathChunk> =
        lines
            .groupBy { floor((it.minX + it.maxX) / 2 / CHUNK_M).toInt() to floor((it.minY + it.maxY) / 2 / CHUNK_M).toInt() }
            .values
            .map { PathChunk(it) }
}

/** 線旁的一個名稱. [route] 為 true 時為健行路線的編號或名稱, 否則為線本身的名稱. */
private class LineLabel(
    val line: MapLine,
    val text: String,
    val route: Boolean,
)

/** 線的名稱, 重要者在前; 同種類之中較長者在前. */
private val lineLabels: List<LineLabel> by lazy {
    val rank =
        listOf(
            LineKind.ROAD_TRUNK, LineKind.ROAD_PRIMARY, LineKind.ROAD_SECONDARY, LineKind.TRAIL, LineKind.STEPS, LineKind.RIVER,
            LineKind.TRACK, LineKind.TRACK_GRAVEL, LineKind.TRACK_PAVED, LineKind.ROAD_TERTIARY, LineKind.STREAM, LineKind.TRAIL_HARD,
            LineKind.RAILWAY, LineKind.ROAD_LOCAL, LineKind.CYCLEWAY, LineKind.ROAD_SERVICE,
        )
    val sorted = AreaMap.allLines.sortedWith(compareBy<MapLine> { rank.indexOf(it.kind) }.thenByDescending { it.lengthM })
    val names = sorted.map { LineLabel(it, it.name, false) }
    val routes = sorted.filter { it.routeRef != it.name }.map { LineLabel(it, it.routeRef, true) }
    (names + routes).filter { it.text.isNotEmpty() && it.text.length <= NAME_MAX_CHARS }
}

/**
 * 底圖的繪製. 地形陰影與分層底色為預先算好的點陣圖, 等高線與線狀地物為預先算好的向量, 以矩陣轉換到畫面;
 * 文字每幀在畫面座標繪製. 道路與步道的顏色, 線寬與虛線依魯地圖 (RudyMap) 的樣式, 使看慣魯地圖的使用者不需重新辨認;
 * 等高線與底色為空殼自行選定. 畫面範圍外的地物略過.
 * 持有可重複使用的 Paint 與緩衝區, 以 remember 保存.
 */
internal class BaseMapDrawer {
    private val matrix = Matrix()
    private val bitmapMatrix = Matrix()
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val halo =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
    private val path = Path()
    private val mainBuf = FloatList(8192)
    private val indexBuf = FloatList(4096)
    private val placed = ArrayList<RectF>()
    private val placedNames = HashMap<String, MutableList<Offset>>()

    /**
     * 畫出底圖. [labels] 為 false 時不畫地名與圖示 (山頭, 聚落, 路名, 等高線標註), 由疊圖在路線之上以 [drawLabels] 繪製.
     */
    fun draw(
        canvas: Canvas,
        proj: MapProjection,
        data: BaseMapData?,
        fontScale: Float,
        labels: Boolean = true,
    ) {
        if (proj.size.width == 0 || proj.size.height == 0) return
        val t = ScreenTransform(proj)
        val dp = proj.density
        val mpd = proj.camera.metersPerDp
        t.toMatrix(matrix)
        canvas.drawColor(BaseMapPalette.outside.toArgb())

        canvas.save()
        canvas.concat(matrix)
        canvas.clipRect(COVER_MIN, COVER_MIN, COVER_MAX, COVER_MAX)
        if (data == null) {
            fill.color = BaseMapPalette.land.toArgb()
            canvas.drawRect(COVER_MIN, COVER_MIN, COVER_MAX, COVER_MAX, fill)
        } else {
            val cell = BaseMapData.SHADE_CELL_M.toFloat()
            bitmapMatrix.setTranslate(COVER_MIN - cell / 2f, COVER_MAX + cell / 2f)
            bitmapMatrix.preScale(cell, -cell)
            canvas.save()
            canvas.concat(bitmapMatrix)
            canvas.drawBitmap(data.shade, 0f, 0f, bitmapPaint)
            canvas.restore()
            drawContours(canvas, proj, t, data, dp, mpd)
        }
        canvas.restore()

        val b = bounds(proj)
        canvas.save()
        canvas.concat(matrix)
        val px = dp / t.ppm.toFloat()
        stroke.pathEffect = null
        stroke.strokeCap = Paint.Cap.ROUND
        chunks(canvas, LineKind.STREAM, b, mpd, BaseMapPalette.river, 1.0f * px)
        chunks(canvas, LineKind.RIVER, b, mpd, BaseMapPalette.river, 2.0f * px)
        val rudy = RudyScale(mpd)
        drawRailways(canvas, b, mpd, px, rudy)
        drawRoads(canvas, b, mpd, px, rudy, floating = false)
        drawHikingRoutes(canvas, b, px, rudy)
        drawTrails(canvas, b, mpd, px, rudy)
        canvas.restore()
        if (labels) drawLabels(canvas, proj, data, fontScale)
    }

    /** 地名與圖示: 山頭, 瀑布與觀景點, 聚落, 道路, 河流與步道的名稱, 計曲線的海拔標註. 互相重疊者不畫. */
    fun drawLabels(
        canvas: Canvas,
        proj: MapProjection,
        data: BaseMapData?,
        fontScale: Float,
    ) {
        if (proj.size.width == 0 || proj.size.height == 0) return
        val t = ScreenTransform(proj)
        val dp = proj.density
        val mpd = proj.camera.metersPerDp
        val b = bounds(proj)
        placed.clear()
        placedNames.clear()
        val sp = dp * fontScale
        drawPeaks(canvas, t, b, dp, sp, mpd)
        drawSpots(canvas, t, b, dp, sp, mpd)
        drawSettlements(canvas, t, b, dp, sp, mpd)
        drawLineNames(canvas, t, b, proj, dp, sp, mpd)
        if (data != null && mpd <= 10.0) drawContourLabels(canvas, t, proj, data, sp, mpd)
    }

    /**
     * 浮在路線之上的標示 (UX §5.1): 道路與步道再畫一次, 先畫連續實線的白邊 (寬為標示線寬的 [HALO_SCALE] 倍),
     * 再以底圖上的顏色與虛線畫一次. 道路的線寬為底圖上的 [FLOAT_ROAD_SCALE] 倍, 填色不足 [FLOAT_ROAD_MIN_DP] dp 時整條道路
     * (外框與填色同比例) 放大到填色為該寬度. 健行路線的粉紅底不浮起.
     * 呼叫端在離屏圖層內以 SRC_ATOP 合成, 使標示只出現在路線的範圍內.
     */
    fun drawFloating(
        canvas: Canvas,
        proj: MapProjection,
        halo: Color,
    ) {
        val t = ScreenTransform(proj)
        val mpd = proj.camera.metersPerDp
        val b = bounds(proj)
        t.toMatrix(matrix)
        val px = proj.density / t.ppm.toFloat()
        val rudy = RudyScale(mpd)
        canvas.save()
        canvas.concat(matrix)
        solid()
        for ((kind, style) in ROAD_STYLES) {
            chunks(canvas, kind, b, mpd, halo, rudy.width(style.casingW) * floatRoadScale(style, rudy) * HALO_SCALE * px)
        }
        chunks(canvas, LineKind.TRAIL, b, mpd, halo, rudy.width(TRAIL_W) * HALO_SCALE * px)
        chunks(canvas, LineKind.TRAIL_HARD, b, mpd, halo, rudy.width(TRAIL_W) * HALO_SCALE * px)
        chunks(canvas, LineKind.STEPS, b, mpd, halo, rudy.width(STEPS_W) * HALO_SCALE * px)
        drawRoads(canvas, b, mpd, px, rudy, floating = true)
        drawTrails(canvas, b, mpd, px, rudy)
        canvas.restore()
    }

    /** 畫面四角換算到地圖座標的外接矩形, 四周另加 12 dp. */
    private fun bounds(proj: MapProjection): Bounds {
        val w = proj.size.width.toFloat()
        val h = proj.size.height.toFloat()
        val c = listOf(proj.toMap(Offset(0f, 0f)), proj.toMap(Offset(w, 0f)), proj.toMap(Offset(0f, h)), proj.toMap(Offset(w, h)))
        val m = 12 * proj.camera.metersPerDp
        return Bounds(c.minOf { it.x } - m, c.minOf { it.y } - m, c.maxOf { it.x } + m, c.maxOf { it.y } + m)
    }

    private fun drawContours(
        canvas: Canvas,
        proj: MapProjection,
        t: ScreenTransform,
        data: BaseMapData,
        dp: Float,
        mpd: Double,
    ) {
        val interval = contourIntervalM(mpd)
        val indexInterval = interval * 5
        val set = if (mpd <= 3.0) data.fineContours else data.coarseContours
        // 畫面四角換算到地圖座標, 取外接矩形決定要畫的分桶.
        val corners =
            listOf(
                proj.toMap(Offset(0f, 0f)),
                proj.toMap(Offset(proj.size.width.toFloat(), 0f)),
                proj.toMap(Offset(0f, proj.size.height.toFloat())),
                proj.toMap(Offset(proj.size.width.toFloat(), proj.size.height.toFloat())),
            )
        val n = ContourSet.BUCKETS_PER_SIDE
        val bx0 = ContourSet.bucketAxis(corners.minOf { it.x })
        val bx1 = ContourSet.bucketAxis(corners.maxOf { it.x })
        val by0 = ContourSet.bucketAxis(corners.minOf { it.y })
        val by1 = ContourSet.bucketAxis(corners.maxOf { it.y })
        mainBuf.clear()
        indexBuf.clear()
        for (li in 0 until set.levelCount) {
            val level = set.minLevel + li * CONTOUR_STEP_M
            if (level % interval != 0) continue
            val target = if (level % indexInterval == 0) indexBuf else mainBuf
            for (by in by0..by1) {
                for (bx in bx0..bx1) {
                    val seg = set.segmentsOf(li, by * n + bx) ?: continue
                    target.addAll(seg)
                }
            }
        }
        val ppm = t.ppm.toFloat()
        stroke.pathEffect = null
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.color = BaseMapPalette.contour.toArgb()
        stroke.strokeWidth = 0.7f * dp / ppm
        canvas.drawLines(mainBuf.array, 0, mainBuf.size, stroke)
        stroke.color = BaseMapPalette.contourIndex.toArgb()
        stroke.strokeWidth = 1.2f * dp / ppm
        canvas.drawLines(indexBuf.array, 0, indexBuf.size, stroke)
    }

    /** 以地圖座標畫出 [kind] 在 [b] 範圍內的線; [width] 為地圖座標的線寬. */
    private fun chunks(
        canvas: Canvas,
        kind: LineKind,
        b: Bounds,
        mpd: Double,
        color: Color,
        width: Float,
    ) {
        if (mpd > visibleBelow(kind)) return
        stroke.color = color.toArgb()
        stroke.strokeWidth = width
        for (c in LineChunks.of(kind)) if (b.meets(c)) canvas.drawPath(c.path, stroke)
    }

    private fun solid() {
        stroke.pathEffect = null
        stroke.strokeCap = Paint.Cap.ROUND
    }

    /** 虛線: [pattern] 為樣式中線段與空隙的長度; null 為實線. */
    private fun dash(
        pattern: FloatArray?,
        px: Float,
        rudy: RudyScale,
    ) {
        if (pattern == null) {
            solid()
            return
        }
        stroke.strokeCap = Paint.Cap.BUTT
        stroke.pathEffect = DashPathEffect(FloatArray(pattern.size) { pattern[it] * rudy.tile * px }, 0f)
    }

    /** 道路浮起時外框與填色共用的倍率: 填色 [FLOAT_ROAD_SCALE] 倍不足 [FLOAT_ROAD_MIN_DP] 時, 放大到填色為該寬度. */
    private fun floatRoadScale(
        style: RoadStyle,
        rudy: RudyScale,
    ): Float = maxOf(FLOAT_ROAD_SCALE, FLOAT_ROAD_MIN_DP / rudy.width(style.fillW)).coerceAtMost(1f)

    /** 道路先畫全部的外框再畫填色, 等級低者在下. [floating] 為 true 時為浮在路線之上的版本, 線寬依 [floatRoadScale]. */
    private fun drawRoads(
        canvas: Canvas,
        b: Bounds,
        mpd: Double,
        px: Float,
        rudy: RudyScale,
        floating: Boolean,
    ) {
        for ((kind, style) in ROAD_STYLES) {
            dash(style.casingDash, px, rudy)
            val k = if (floating) floatRoadScale(style, rudy) else 1f
            chunks(canvas, kind, b, mpd, style.casing, rudy.width(style.casingW) * k * px)
        }
        for ((kind, style) in ROAD_STYLES) {
            dash(style.fillDash, px, rudy)
            val k = if (floating) floatRoadScale(style, rudy) else 1f
            chunks(canvas, kind, b, mpd, style.fill, rudy.width(style.fillW) * k * px)
        }
        dash(TRAIL_DASH, px, rudy)
        chunks(canvas, LineKind.CYCLEWAY, b, mpd, BaseMapPalette.cycleway, rudy.width(0.4f) * px)
        solid()
    }

    /** 健行路線的粉紅底, 畫在道路之上, 步道的虛線之下. */
    private fun drawHikingRoutes(
        canvas: Canvas,
        b: Bounds,
        px: Float,
        rudy: RudyScale,
    ) {
        solid()
        stroke.color = BaseMapPalette.hikingRoute.toArgb()
        stroke.strokeWidth = rudy.width(HIKING_ROUTE_W) * px
        for (c in LineChunks.hikingRoutes) if (b.meets(c)) canvas.drawPath(c.path, stroke)
    }

    /** 步道: 紅色虛線; 階梯: 紅色點線; 艱難路線: 暗紅色的細虛線. */
    private fun drawTrails(
        canvas: Canvas,
        b: Bounds,
        mpd: Double,
        px: Float,
        rudy: RudyScale,
    ) {
        dash(HARD_DASH, px, rudy)
        chunks(canvas, LineKind.TRAIL_HARD, b, mpd, BaseMapPalette.trailHard, rudy.width(HARD_W) * px)
        dash(TRAIL_DASH, px, rudy)
        chunks(canvas, LineKind.TRAIL, b, mpd, BaseMapPalette.trail, rudy.width(TRAIL_W) * px)
        dash(STEPS_DASH, px, rudy)
        chunks(canvas, LineKind.STEPS, b, mpd, BaseMapPalette.trail, rudy.width(STEPS_W) * px)
        solid()
    }

    private fun drawRailways(
        canvas: Canvas,
        b: Bounds,
        mpd: Double,
        px: Float,
        rudy: RudyScale,
    ) {
        stroke.pathEffect = null
        stroke.strokeCap = Paint.Cap.BUTT
        chunks(canvas, LineKind.RAILWAY, b, mpd, BaseMapPalette.railwayCasing, rudy.width(0.8f) * px)
        chunks(canvas, LineKind.RAILWAY, b, mpd, BaseMapPalette.railwayGap, rudy.width(0.5f) * px)
        dash(floatArrayOf(15f, 15f), px, rudy)
        chunks(canvas, LineKind.RAILWAY, b, mpd, BaseMapPalette.railway, rudy.width(0.5f) * px)
        solid()
    }

    private fun setText(
        size: Float,
        bold: Boolean,
        color: Color,
        haloWidth: Float,
    ) {
        text.textSize = size
        text.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        text.color = color.toArgb()
        halo.textSize = size
        halo.typeface = text.typeface
        halo.color = BaseMapPalette.labelHalo.toArgb()
        halo.strokeWidth = haloWidth
    }

    /** 文字的外接矩形 (未旋轉時的近似) 與已放置的文字不重疊時才放置. */
    private fun tryPlace(
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        angleDeg: Float = 0f,
    ): Boolean {
        val rad = Math.toRadians(angleDeg.toDouble())
        val c = abs(cos(rad)).toFloat()
        val s = abs(sin(rad)).toFloat()
        val bw = w * c + h * s
        val bh = w * s + h * c
        val r = RectF(cx - bw / 2, cy - bh / 2, cx + bw / 2, cy + bh / 2)
        if (placed.any { RectF.intersects(it, r) }) return false
        placed += r
        return true
    }

    private fun drawText(
        canvas: Canvas,
        s: String,
        cx: Float,
        baseline: Float,
    ) {
        canvas.drawText(s, cx, baseline, halo)
        canvas.drawText(s, cx, baseline, text)
    }

    private fun drawPeaks(
        canvas: Canvas,
        t: ScreenTransform,
        b: Bounds,
        dp: Float,
        sp: Float,
        mpd: Double,
    ) {
        val side = 10f * dp
        val h = side * 0.866f
        for (peak in AreaMap.peaks) {
            if (!b.contains(peak.at)) continue
            val x = t.x(peak.at.x, peak.at.y)
            val y = t.y(peak.at.x, peak.at.y)
            if (!tryPlace(x, y - h / 4f, side, h * 1.5f)) continue
            path.rewind()
            path.moveTo(x, y - h * 2f / 3f)
            path.lineTo(x + side / 2f, y + h / 3f)
            path.lineTo(x - side / 2f, y + h / 3f)
            path.close()
            stroke.color = BaseMapPalette.labelHalo.toArgb()
            stroke.strokeWidth = 2f * dp
            canvas.drawPath(path, stroke)
            fill.color = BaseMapPalette.peak.toArgb()
            canvas.drawPath(path, fill)
            setText(12.5f * sp, true, BaseMapPalette.peakLabel, 3f * dp)
            val nameW = text.measureText(peak.name)
            val nameBase = y - h - 3f * dp
            if (tryPlace(x, nameBase - text.textSize * 0.35f, nameW, text.textSize)) drawText(canvas, peak.name, x, nameBase)
            if (mpd > 7.0 || peak.ele <= 0) continue
            setText(11f * sp, false, BaseMapPalette.peakLabel, 3f * dp)
            val ele = peak.ele.toString()
            val eleBase = y + h / 3f + 3f * dp + text.textSize * 0.8f
            if (tryPlace(x, eleBase - text.textSize * 0.35f, text.measureText(ele), text.textSize)) drawText(canvas, ele, x, eleBase)
        }
    }

    /** 瀑布, 觀景點, 景點與其他地點: 小圓點加名稱. */
    private fun drawSpots(
        canvas: Canvas,
        t: ScreenTransform,
        b: Bounds,
        dp: Float,
        sp: Float,
        mpd: Double,
    ) {
        if (mpd > 3.5) return
        for (p in AreaMap.places) {
            if (p.category == PlaceCategory.PEAK || !b.contains(p.at) || p.name.length > NAME_MAX_CHARS) continue
            val x = t.x(p.at.x, p.at.y)
            val y = t.y(p.at.x, p.at.y)
            val color = if (p.category == PlaceCategory.WATERFALL) BaseMapPalette.riverLabel else BaseMapPalette.spotLabel
            setText(10.5f * sp, false, color, 3f * dp)
            val w = text.measureText(p.name)
            // 圓點與其右側的名稱視為一體, 放不下時兩者皆不畫.
            if (!tryPlace(x + (w + 6f * dp) / 2f, y, w + 14f * dp, text.textSize)) continue
            fill.color = BaseMapPalette.labelHalo.toArgb()
            canvas.drawCircle(x, y, 4f * dp, fill)
            fill.color = color.toArgb()
            canvas.drawCircle(x, y, 2.6f * dp, fill)
            drawText(canvas, p.name, x + 7f * dp + w / 2f, y + text.textSize * 0.35f)
        }
    }

    private fun drawSettlements(
        canvas: Canvas,
        t: ScreenTransform,
        b: Bounds,
        dp: Float,
        sp: Float,
        mpd: Double,
    ) {
        for (s in AreaMap.settlements) {
            if ((!s.major && mpd > 5.0) || !b.contains(s.at)) continue
            val x = t.x(s.at.x, s.at.y)
            val y = t.y(s.at.x, s.at.y)
            setText((if (s.major) 13f else 11f) * sp, s.major, BaseMapPalette.settlementLabel, 3f * dp)
            if (tryPlace(x, y, text.measureText(s.name), text.textSize)) drawText(canvas, s.name, x, y + text.textSize * 0.35f)
        }
    }

    /** 線的名稱標在線的一側, 沿該處的走向; 同名的線相隔 [SAME_NAME_GAP_DP] 以上才再標註. */
    private fun drawLineNames(
        canvas: Canvas,
        t: ScreenTransform,
        b: Bounds,
        proj: MapProjection,
        dp: Float,
        sp: Float,
        mpd: Double,
    ) {
        for (label in lineLabels) {
            val line = label.line
            if (mpd > namedBelow(line.kind) || !b.meets(line)) continue
            val size = 11f * sp
            // 中文字的寬度約等於字級, 先以此排除明顯過短的線.
            val total = line.lengthM * t.ppm
            if (total < label.text.length * size * 0.6) continue
            val (color, bold) =
                when {
                    line.kind.isWater -> BaseMapPalette.riverLabel to false
                    label.route -> BaseMapPalette.hikingRouteLabel to false
                    else -> BaseMapPalette.pathLabel to true
                }
            setText(size, bold, color, 3f * dp)
            val w = text.measureText(label.text)
            if (total < w * 1.2) continue
            for (f in NAME_POSITIONS) {
                val half = (w / 2 / t.ppm).coerceAtMost(line.lengthM * minOf(f, 1 - f))
                val mid = pointAt(line, line.lengthM * f)
                if (!b.contains(mid)) continue
                val a0 = pointAt(line, line.lengthM * f - half)
                val a1 = pointAt(line, line.lengthM * f + half)
                val cx = t.x(mid.x, mid.y)
                val cy = t.y(mid.x, mid.y)
                if (cx < 0 || cy < 0 || cx > proj.size.width || cy > proj.size.height) continue
                val dx = t.x(a1.x, a1.y) - t.x(a0.x, a0.y)
                val dy = t.y(a1.x, a1.y) - t.y(a0.x, a0.y)
                // 名稱跨越彎折很大的一段時, 直排的文字與線不符, 改試下一個位置.
                if (hypot(dx, dy) < w * 0.7f) continue
                val used = placedNames[label.text]
                if (used != null && used.any { hypot(it.x - cx, it.y - cy) < SAME_NAME_GAP_DP * dp }) continue
                var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                if (angle > 90f) angle -= 180f
                if (angle < -90f) angle += 180f
                val off = 7f * dp + text.textSize * 0.35f
                val rad = Math.toRadians(angle.toDouble())
                val ox = cx + (sin(rad) * off).toFloat()
                val oy = cy - (cos(rad) * off).toFloat()
                if (!tryPlace(ox, oy, w, text.textSize, angle)) continue
                placedNames.getOrPut(label.text) { ArrayList() } += Offset(cx, cy)
                canvas.save()
                canvas.rotate(angle, ox, oy)
                drawText(canvas, label.text, ox, oy + text.textSize * 0.35f)
                canvas.restore()
                break
            }
        }
    }

    /** 沿 [line] 走 [dist] 公尺的位置. */
    private fun pointAt(
        line: MapLine,
        dist: Double,
    ): MapPoint {
        val pts = line.points
        var left = dist
        for (i in 1 until pts.size) {
            val len = pts[i - 1].distanceTo(pts[i])
            if (left <= len && len > 0) {
                val f = (left / len).coerceAtLeast(0.0)
                return MapPoint(pts[i - 1].x + (pts[i].x - pts[i - 1].x) * f, pts[i - 1].y + (pts[i].y - pts[i - 1].y) * f)
            }
            left -= len
        }
        return pts.last()
    }

    private fun drawContourLabels(
        canvas: Canvas,
        t: ScreenTransform,
        proj: MapProjection,
        data: BaseMapData,
        sp: Float,
        mpd: Double,
    ) {
        val indexInterval = contourIntervalM(mpd) * 5
        setText(9.5f * sp, false, BaseMapPalette.contourLabel, 2.5f * proj.density)
        val done = ArrayList<Offset>()
        val gap = CONTOUR_LABEL_GAP_DP * proj.density
        for (label in data.contourLabels) {
            if (label.level % indexInterval != 0) continue
            val x = t.x(label.x, label.y)
            val y = t.y(label.x, label.y)
            if (x < 0 || y < 0 || x > proj.size.width || y > proj.size.height) continue
            if (done.any { hypot(it.x - x, it.y - y) < gap }) continue
            var angle = t.screenAngle(label.angleDeg.toDouble())
            while (angle > 90f) angle -= 180f
            while (angle < -90f) angle += 180f
            val s = label.level.toString()
            if (!tryPlace(x, y, text.measureText(s), text.textSize, angle)) continue
            done += Offset(x, y)
            canvas.save()
            canvas.rotate(angle, x, y)
            drawText(canvas, s, x, y + text.textSize * 0.35f)
            canvas.restore()
        }
    }

    private companion object {
        val NAME_POSITIONS = listOf(0.5, 0.35, 0.65, 0.2, 0.8)
    }
}
