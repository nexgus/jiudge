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
import io.github.nexgus.jiudge.mockup.data.FakeMap
import io.github.nexgus.jiudge.mockup.data.LineKind
import io.github.nexgus.jiudge.mockup.data.MapLine
import io.github.nexgus.jiudge.mockup.screens.map.MapProjection
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/** 主曲線的海拔間隔依縮放選擇, 使最陡處的線距仍約有 5 dp; 計曲線為主曲線的 5 倍. */
internal fun contourIntervalM(metersPerDp: Double): Int =
    when {
        metersPerDp <= 4.5 -> 10
        metersPerDp <= 9.0 -> 20
        metersPerDp <= 22.0 -> 50
        else -> 100
    }

/** 底圖顯示階梯符號的縮放上限 (每 dp 公尺數); 約 1:50,000 以內. */
internal const val STEPS_MAX_METERS_PER_DP = 8.0

private val COVER_MIN = FakeMap.COVER_MIN_M.toFloat()
private val COVER_MAX = FakeMap.COVER_MAX_M.toFloat()

/**
 * 假地圖的繪製. 地形陰影與分層底色為預先算好的點陣圖, 等高線為預先算好的向量線段,
 * 兩者以矩陣轉換到畫面; 步道, 道路, 河流, 階梯與文字每幀在畫面座標繪製, 線寬與字級不隨縮放改變.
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
    private val xs = FloatArray(64)
    private val ys = FloatArray(64)

    fun draw(
        canvas: Canvas,
        proj: MapProjection,
        data: BaseMapData?,
        fontScale: Float,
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

        drawLines(canvas, t, dp)
        if (mpd <= STEPS_MAX_METERS_PER_DP) drawSteps(canvas, t, dp)

        placed.clear()
        val sp = dp * fontScale
        drawPeaks(canvas, t, dp, sp, mpd)
        drawLineNames(canvas, t, proj, dp, sp, mpd)
        if (data != null && mpd <= 10.0) drawContourLabels(canvas, t, proj, data, sp, mpd)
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

    private fun linePath(
        line: MapLine,
        t: ScreenTransform,
    ) {
        path.rewind()
        line.points.forEachIndexed { i, p ->
            val x = t.x(p.x, p.y)
            val y = t.y(p.x, p.y)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
    }

    private fun strokeLine(
        canvas: Canvas,
        color: Color,
        width: Float,
    ) {
        stroke.color = color.toArgb()
        stroke.strokeWidth = width
        canvas.drawPath(path, stroke)
    }

    private fun drawLines(
        canvas: Canvas,
        t: ScreenTransform,
        dp: Float,
    ) {
        stroke.pathEffect = null
        stroke.strokeCap = Paint.Cap.ROUND
        for (line in FakeMap.rivers) {
            linePath(line, t)
            strokeLine(canvas, BaseMapPalette.river, 1.8f * dp)
        }
        // 道路先畫外框再畫填色; 外框的半寬 (2.3 dp) 小於路線與實際位置的間距 (4 dp).
        for (line in FakeMap.roads) {
            linePath(line, t)
            if (line.kind == LineKind.ROAD_MAJOR) {
                strokeLine(canvas, BaseMapPalette.roadMajorCasing, 4.6f * dp)
            } else {
                strokeLine(canvas, BaseMapPalette.roadMinorCasing, 3.8f * dp)
            }
        }
        for (line in FakeMap.roads) {
            linePath(line, t)
            if (line.kind == LineKind.ROAD_MAJOR) {
                strokeLine(canvas, BaseMapPalette.roadMajor, 3.0f * dp)
            } else {
                strokeLine(canvas, BaseMapPalette.roadMinor, 2.3f * dp)
            }
        }
        val dash = DashPathEffect(floatArrayOf(5f * dp, 3.5f * dp), 0f)
        for (line in FakeMap.trails) {
            linePath(line, t)
            if (line.kind == LineKind.TRAIL_FAINT) {
                stroke.strokeCap = Paint.Cap.BUTT
                stroke.pathEffect = dash
            }
            strokeLine(canvas, BaseMapPalette.trail, 1.6f * dp)
            stroke.pathEffect = null
            stroke.strokeCap = Paint.Cap.ROUND
        }
    }

    /** 階梯: 沿步道每 3 dp 一條垂直於步道的短橫線, 長 6 dp (半長小於路線的間距 4 dp). */
    private fun drawSteps(
        canvas: Canvas,
        t: ScreenTransform,
        dp: Float,
    ) {
        stroke.pathEffect = null
        stroke.strokeCap = Paint.Cap.BUTT
        stroke.color = BaseMapPalette.steps.toArgb()
        stroke.strokeWidth = 1.2f * dp
        val spacing = 3f * dp
        val half = 3f * dp
        for (sec in FakeMap.stepSections) {
            val pts = FakeMap.line(sec.lineId).points.subList(sec.from, sec.to + 1)
            var carry = spacing / 2f
            for (i in 1 until pts.size) {
                val ax = t.x(pts[i - 1].x, pts[i - 1].y)
                val ay = t.y(pts[i - 1].x, pts[i - 1].y)
                val bx = t.x(pts[i].x, pts[i].y)
                val by = t.y(pts[i].x, pts[i].y)
                val len = hypot(bx - ax, by - ay)
                if (len < 0.01f) continue
                val ux = (bx - ax) / len
                val uy = (by - ay) / len
                var d = carry
                while (d <= len) {
                    val px = ax + ux * d
                    val py = ay + uy * d
                    canvas.drawLine(px - uy * half, py + ux * half, px + uy * half, py - ux * half, stroke)
                    d += spacing
                }
                carry = d - len
            }
        }
        stroke.strokeCap = Paint.Cap.ROUND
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
        dp: Float,
        sp: Float,
        mpd: Double,
    ) {
        val side = 10f * dp
        val h = side * 0.866f
        for (peak in FakeMap.peaks) {
            val x = t.x(peak.at.x, peak.at.y)
            val y = t.y(peak.at.x, peak.at.y)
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
            placed += RectF(x - side / 2f, y - h, x + side / 2f, y + h / 2f)
            if (mpd > 30.0) continue
            setText(12.5f * sp, true, BaseMapPalette.peakLabel, 3f * dp)
            val nameW = text.measureText(peak.name)
            val nameBase = y - h - 3f * dp
            if (tryPlace(x, nameBase - text.textSize * 0.35f, nameW, text.textSize)) drawText(canvas, peak.name, x, nameBase)
            if (mpd > 12.0) continue
            setText(11f * sp, false, BaseMapPalette.peakLabel, 3f * dp)
            val ele = peak.ele.toString()
            val eleBase = y + h / 3f + 3f * dp + text.textSize * 0.8f
            if (tryPlace(x, eleBase - text.textSize * 0.35f, text.measureText(ele), text.textSize)) drawText(canvas, ele, x, eleBase)
        }
    }

    /** 道路與河流在約 1:60,000 以內標註名稱, 步道在約 1:25,000 以內; 標在線的中點, 沿線的方向. */
    private fun drawLineNames(
        canvas: Canvas,
        t: ScreenTransform,
        proj: MapProjection,
        dp: Float,
        sp: Float,
        mpd: Double,
    ) {
        val lines = ArrayList<MapLine>()
        if (mpd <= 10.0) lines += FakeMap.roads + FakeMap.rivers
        if (mpd <= 4.5) lines += FakeMap.trails
        for (line in lines) {
            val pts = line.points
            if (pts.size < 2 || pts.size > xs.size) continue
            var total = 0f
            for (i in pts.indices) {
                xs[i] = t.x(pts[i].x, pts[i].y)
                ys[i] = t.y(pts[i].x, pts[i].y)
                if (i > 0) total += hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
            }
            val (color, bold) =
                when (line.kind) {
                    LineKind.RIVER -> BaseMapPalette.riverLabel to false
                    LineKind.ROAD_MAJOR, LineKind.ROAD_MINOR -> BaseMapPalette.roadLabel to true
                    LineKind.TRAIL, LineKind.TRAIL_FAINT -> BaseMapPalette.trailLabel to false
                }
            setText(11f * sp, bold, color, 3f * dp)
            val w = text.measureText(line.name)
            if (total < w * 1.5f) continue
            // 由中點起向兩側找出畫面內且不重疊的位置.
            val candidates = listOf(0.5f, 0.35f, 0.65f, 0.2f, 0.8f)
            for (f in candidates) {
                var target = total * f
                var i = 1
                while (i < pts.size - 1 && target > hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])) {
                    target -= hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
                    i++
                }
                val segLen = hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1]).coerceAtLeast(0.01f)
                val k = (target / segLen).coerceIn(0f, 1f)
                val cx = xs[i - 1] + (xs[i] - xs[i - 1]) * k
                val cy = ys[i - 1] + (ys[i] - ys[i - 1]) * k
                if (cx < 0 || cy < 0 || cx > proj.size.width || cy > proj.size.height) continue
                var angle = Math.toDegrees(atan2((ys[i] - ys[i - 1]).toDouble(), (xs[i] - xs[i - 1]).toDouble())).toFloat()
                if (angle > 90f) angle -= 180f
                if (angle < -90f) angle += 180f
                // 名稱放在線的一側, 不壓在線上.
                val off = 7f * dp + text.textSize * 0.35f
                val rad = Math.toRadians(angle.toDouble())
                val ox = cx + (sin(rad) * off).toFloat()
                val oy = cy - (cos(rad) * off).toFloat()
                if (!tryPlace(ox, oy, w, text.textSize, angle)) continue
                canvas.save()
                canvas.rotate(angle, ox, oy)
                drawText(canvas, line.name, ox, oy + text.textSize * 0.35f)
                canvas.restore()
                break
            }
        }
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
        for (label in data.contourLabels) {
            if (label.level % indexInterval != 0) continue
            val x = t.x(label.x, label.y)
            val y = t.y(label.x, label.y)
            if (x < 0 || y < 0 || x > proj.size.width || y > proj.size.height) continue
            var angle = t.screenAngle(label.angleDeg.toDouble())
            while (angle > 90f) angle -= 180f
            while (angle < -90f) angle += 180f
            val s = label.level.toString()
            if (!tryPlace(x, y, text.measureText(s), text.textSize, angle)) continue
            canvas.save()
            canvas.rotate(angle, x, y)
            drawText(canvas, s, x, y + text.textSize * 0.35f)
            canvas.restore()
        }
    }
}
