package io.github.nexgus.jiudge.core.overlay

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import io.github.nexgus.jiudge.core.elevation.SlopeClass
import io.github.nexgus.jiudge.core.elevation.SlopeScale
import io.github.nexgus.jiudge.core.map.MapProjection
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle
import kotlin.math.ceil
import kotlin.math.floor

// 路線的斷面與兩端延長的長度 (PIS §5.10), dp.
private const val FRAME_WIDTH = 20.0
private const val FRAME_TIP = 3.5
private const val OUTLINE_WIDTH = 16.0
private const val OUTLINE_TIP = 1.5
private const val KIND_WIDTH = 13.0
private const val EDGE_WIDTH = 16.0
private const val EDGE_TIP = 2.0
private const val SEPARATOR_WIDTH = 13.5
private const val SEPARATOR_TIP = 0.75
private const val CORE_WIDTH = 12.0
private const val BAND_WIDTH = OUTLINE_WIDTH + 10

/** 相接的兩段重疊的長度, dp. 平頭的線端經反鋸齒後會在相接處露出下層的顏色. */
private const val JOINT = 0.5

private const val ARROW_HALF_WIDTH = 3.6
private const val ARROW_DEPTH = 3.8
private const val ARROW_OUTLINE = 4.2
private const val ARROW_FILL = 2.2

/** 箭頭含描邊的範圍的一半. */
private const val ARROW_REACH = ARROW_HALF_WIDTH + ARROW_OUTLINE / 2

private const val DOT_DIAMETER = 2.0
private const val DOT_SPACING = DOT_DIAMETER + 4.0
private const val DOT_OUTLINE = 1.5

/** 不透明度 40%. */
internal const val MUTED_ALPHA = 102

/** 路線畫出的範圍超出中心線的距離, 取最寬的光帶. */
private const val REACH = BAND_WIDTH / 2 + 1

/**
 * 路線與標記的畫法 (UX 第 5 章, PIS §5.10). 地圖檢視與存成的圖片共用. 只在一個執行緒使用.
 *
 * @param density 每 dp 的像素數.
 * @param textSizePx 里程標記與照片張數的字級.
 */
class PathPainter(
    density: Float,
    textSizePx: Float,
) {
    private val density = density.toDouble()
    private val markers = MarkerPainter(density, textSizePx)
    private val stroke =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
    private val dots = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val markingLayer = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }
    private val path = Path()
    private val darkPath = Path()
    private val corePaths = SlopeClass.entries.associateWith { Path() }
    private val point = DoubleArray(2)
    private val extent = RectF()

    private fun px(dp: Double): Float = (dp * density).toFloat()

    /**
     * 依 UX §5.7 的順序畫出 [scene]. [scene] 的縮放與 [projection] 不同時, 以縮放的比例放大或縮小, 線寬不變.
     *
     * @param drawMarkings 把標示層畫到同一個 canvas. 至多呼叫一次, 坡度開關開啟時不呼叫.
     * @param drawLabels 畫地名與圖示. 一律呼叫一次.
     */
    fun draw(
        canvas: Canvas,
        projection: MapProjection,
        scene: PathScene,
        options: PaintOptions,
        drawMarkings: (Canvas) -> Unit,
        drawLabels: (Canvas) -> Unit,
    ) {
        val frame = ScreenFrame(projection, scene.worldDp.takeIf { it > 0 } ?: 1.0)
        val area = frame.visibleArea(px(REACH).toDouble())
        val visible = scene.items.map { VisibleItem(it, it.shape.visibleIn(area)) }.filter { it.line.spans.isNotEmpty() }
        val screen = Rectangle(0.0, 0.0, projection.width.toDouble(), projection.height.toDouble())
        val drawing = Drawing(canvas, frame, screen, options.slope)
        val marks = markers.layout(scene, projection, options)

        drawing.byOpacity(visible.filter { it.item.path.hasBand }) { drawing.drawBand(it) }
        drawing.drawLines(visible, drawMarkings)
        options.provisional?.let { drawing.drawProvisional(projection.toScreen(it.from), projection.toScreen(it.to)) }
        drawing.drawArrows(scene.items, marks)
        drawLabels(canvas)
        markers.draw(canvas, projection, scene, marks)
    }

    private class VisibleItem(
        val item: SceneItem,
        val line: VisibleLine,
    )

    /** 一次繪製. */
    private inner class Drawing(
        private val canvas: Canvas,
        private val frame: ScreenFrame,
        private val screen: Rectangle,
        private val hasSlope: Boolean,
    ) {
        /** 平面座標的一個單位為多少 dp. 縮放的手勢進行中不為 1. */
        private val zoomed = frame.scale / density

        private fun units(dp: Double) = dp / zoomed

        /** 連續的同一種不透明度的路線一起合成, 變淡的路線因此不互相透出. */
        fun byOpacity(
            items: List<VisibleItem>,
            draw: (VisibleItem) -> Unit,
        ) {
            var i = 0
            while (i < items.size) {
                val isMuted = items[i].item.isMuted
                val group = items.subList(i, items.size).takeWhile { it.item.isMuted == isMuted }
                if (isMuted) muted(boundsOf(group)) { group.forEach(draw) } else group.forEach(draw)
                i += group.size
            }
        }

        /** [items] 畫出的範圍與畫面的交集. */
        private fun boundsOf(items: List<VisibleItem>): Rectangle? {
            val boxes = items.mapNotNull { it.line.bounds }.map { frame.screenBounds(it).envelope(REACH * density) }
            if (boxes.isEmpty()) return null
            return onScreen(Rectangle(boxes.minOf { it.left }, boxes.minOf { it.top }, boxes.maxOf { it.right }, boxes.maxOf { it.bottom }))
        }

        /** [area] 與畫面的交集. 沒有交集時為 null. */
        private fun onScreen(area: Rectangle): Rectangle? {
            val left = maxOf(area.left, screen.left)
            val top = maxOf(area.top, screen.top)
            val right = minOf(area.right, screen.right)
            val bottom = minOf(area.bottom, screen.bottom)
            return if (left < right && top < bottom) Rectangle(left, top, right, bottom) else null
        }

        private inline fun muted(
            bounds: Rectangle?,
            draw: () -> Unit,
        ) {
            if (bounds == null) return
            canvas.saveLayerAlpha(
                bounds.left.toFloat(),
                bounds.top.toFloat(),
                bounds.right.toFloat(),
                bounds.bottom.toFloat(),
                MUTED_ALPHA,
            )
            draw()
            canvas.restore()
        }

        private fun layer(
            bounds: Rectangle,
            paint: Paint?,
        ) = canvas.saveLayer(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat(), paint)

        private fun stroke(
            path: Path,
            color: Int,
            widthDp: Double,
            cap: Paint.Cap = Paint.Cap.BUTT,
        ) {
            stroke.color = color
            stroke.strokeWidth = px(widthDp)
            stroke.strokeCap = cap
            canvas.drawPath(path, stroke)
        }

        fun drawBand(visible: VisibleItem) {
            path.rewind()
            for (span in visible.line.spans) path.addLine(visible.item.shape, span.part, span.from, span.to)
            stroke(path, OverlayColors.GUIDANCE_BAND, BAND_WIDTH, Paint.Cap.ROUND)
        }

        /** 坡度開關關閉時, 標示層只疊在路線的範圍內. */
        fun drawLines(
            items: List<VisibleItem>,
            drawMarkings: (Canvas) -> Unit,
        ) {
            val bounds = boundsOf(items) ?: return
            if (hasSlope) {
                byOpacity(items, ::drawLine)
                return
            }
            layer(bounds, null)
            byOpacity(items, ::drawLine)
            layer(bounds, markingLayer)
            drawMarkings(canvas)
            canvas.restore()
            canvas.restore()
        }

        private fun drawLine(visible: VisibleItem) {
            val item = visible.item
            if (item.path.isSelected) drawFrame(visible)
            val total = item.shape.length.last()
            val pending = item.path.pendingM?.let { pendingOf(item, it) }
            for (run in item.runs) {
                if (pending == null) {
                    drawRun(visible, run, run.from, run.to)
                } else {
                    drawRun(visible, run, 0.0, pending.start)
                    drawRun(visible, run, pending.endInclusive, total)
                    muted(boundsOf(listOf(visible))) { drawRun(visible, run, pending.start, pending.endInclusive) }
                }
            }
        }

        /** 尚未確定的路段在畫出的線上的範圍. */
        private fun pendingOf(
            item: SceneItem,
            pendingM: ClosedFloatingPointRange<Double>,
        ): ClosedFloatingPointRange<Double> {
            val shape = item.shape
            val parts = 0 until shape.partCount
            val first = parts.first { shape.meters[shape.starts[it + 1] - 1] >= pendingM.start || it == parts.last }
            val last = parts.last { shape.meters[shape.starts[it]] <= pendingM.endInclusive || it == 0 }
            return shape.lengthAt(first, pendingM.start)..shape.lengthAt(last, pendingM.endInclusive)
        }

        private fun drawFrame(visible: VisibleItem) {
            val shape = visible.item.shape
            path.rewind()
            for (span in visible.line.spans) {
                path.addLine(
                    shape,
                    span.part,
                    shape.extended(span.part, span.from, -FRAME_TIP),
                    shape.extended(span.part, span.to, FRAME_TIP),
                )
            }
            stroke(path, OverlayColors.BLACK, FRAME_WIDTH)
        }

        /** [at] 為部分的端點時, 向外延長 [tipDp] 以包住端點, 否則不變. [tipDp] 為負時為起點. */
        private fun PathShape.extended(
            part: Int,
            at: Double,
            tipDp: Double,
        ): Double {
            val isTip = if (tipDp < 0) at <= startOf(part) else at >= endOf(part)
            return if (isTip) at + units(tipDp) else at
        }

        /** [run] 之中位於畫面內, 且沿線 [from] 至 [to] 的部分. */
        private fun drawRun(
            visible: VisibleItem,
            run: PassRun,
            from: Double,
            to: Double,
        ) {
            val shape = visible.item.shape
            val ranges =
                visible.line.spans.filter { it.part == run.part }.mapNotNull { span ->
                    val low = maxOf(span.from, run.from, from)
                    val high = minOf(span.to, run.to, to)
                    if (low < high) low to minOf(high + units(JOINT), shape.endOf(run.part)) else null
                }
            if (ranges.isEmpty()) return
            if (hasSlope) {
                drawKind(visible.item, run.part, ranges, EDGE_WIDTH, EDGE_TIP)
                drawSlope(visible.item, run.part, ranges)
            } else {
                path.rewind()
                for ((low, high) in ranges) path.addExtended(shape, run.part, low, high, OUTLINE_TIP)
                stroke(path, OverlayColors.OUTLINE, OUTLINE_WIDTH)
                drawKind(visible.item, run.part, ranges, KIND_WIDTH, 0.0)
            }
        }

        private fun drawKind(
            item: SceneItem,
            part: Int,
            ranges: List<Pair<Double, Double>>,
            widthDp: Double,
            tipDp: Double,
        ) {
            val shape = item.shape
            val banding = item.path.kind.banding
            path.rewind()
            darkPath.rewind()
            for ((low, high) in ranges) {
                path.addExtended(shape, part, low, high, tipDp)
                if (banding == null) continue
                darkRanges(
                    shape.extended(part, low, -tipDp) - shape.startOf(part),
                    shape.extended(part, high, tipDp) - shape.startOf(part),
                    banding,
                ).forEach { (start, end) -> darkPath.addLine(shape, part, shape.startOf(part) + start, shape.startOf(part) + end) }
            }
            stroke(path, banding?.lightColor ?: item.path.kind.color, widthDp)
            if (banding != null) stroke(darkPath, item.path.kind.color, widthDp)
        }

        /** 沒有海拔的路段不畫, 露出種類的顏色. */
        private fun drawSlope(
            item: SceneItem,
            part: Int,
            ranges: List<Pair<Double, Double>>,
        ) {
            val shape = item.shape
            path.rewind()
            corePaths.values.forEach { it.rewind() }
            for (slope in item.slopes) {
                val core = corePaths[slope.slope ?: continue] ?: continue
                if (slope.part != part) continue
                for ((low, high) in ranges) {
                    val start = maxOf(low, slope.from)
                    val end = minOf(high, slope.to)
                    if (start >= end) continue
                    val joined = minOf(end + units(JOINT), high)
                    path.addExtended(shape, part, start, joined, SEPARATOR_TIP)
                    core.addLine(shape, part, start, joined)
                }
            }
            stroke(path, OverlayColors.OUTLINE, SEPARATOR_WIDTH)
            for ((slope, core) in corePaths) if (!core.isEmpty) stroke(core, SlopeScale.lightColor(slope), CORE_WIDTH)
        }

        private fun Path.addExtended(
            shape: PathShape,
            part: Int,
            from: Double,
            to: Double,
            tipDp: Double,
        ) = addLine(shape, part, shape.extended(part, from, -tipDp), shape.extended(part, to, tipDp))

        private fun Path.addLine(
            shape: PathShape,
            part: Int,
            from: Double,
            to: Double,
        ) {
            if (from >= to) return
            shape.positionAt(part, from, point)
            moveTo(frame.screenX(point[0], point[1]), frame.screenY(point[0], point[1]))
            var i = shape.firstAfter(part, from)
            while (i < shape.starts[part + 1] && shape.length[i] < to) {
                lineTo(frame.screenX(shape.x[i], shape.y[i]), frame.screenY(shape.x[i], shape.y[i]))
                i++
            }
            shape.positionAt(part, to, point)
            lineTo(frame.screenX(point[0], point[1]), frame.screenY(point[0], point[1]))
        }

        fun drawProvisional(
            from: Point,
            to: Point,
        ) {
            val points = dotsAlong(from, to, DOT_SPACING * density, screen.envelope(DOT_SPACING * density))
            dots.color = OverlayColors.OUTLINE
            dots.strokeWidth = px(DOT_DIAMETER + 2 * DOT_OUTLINE)
            canvas.drawPoints(points, dots)
            dots.color = OverlayColors.RECORDING
            dots.strokeWidth = px(DOT_DIAMETER)
            canvas.drawPoints(points, dots)
        }

        /** 與標記重疊的箭頭不畫. */
        fun drawArrows(
            items: List<SceneItem>,
            marks: MarkerLayout,
        ) {
            val reach = ARROW_REACH * density
            val shift = Point(frame.shiftX, frame.shiftY)
            val occupied = marks.occupied.map { it.shift(shift) }.filter(screen::intersects)
            path.rewind()
            darkPath.rewind()
            for (item in items) {
                for (spot in item.arrows) {
                    val x = frame.turnedX(spot.x, spot.y) + frame.shiftX
                    val y = frame.turnedY(spot.x, spot.y) + frame.shiftY
                    if (x < -reach || y < -reach || x > screen.right + reach || y > screen.bottom + reach) continue
                    val box = Rectangle(x - reach, y - reach, x + reach, y + reach)
                    if (occupied.any(box::intersects)) continue
                    val isMuted = item.isMuted || item.path.pendingM?.contains(spot.distanceM) == true
                    (if (isMuted) darkPath else path).addArrow(spot, x, y)
                }
            }
            drawArrows(path)
            if (darkPath.isEmpty) return
            darkPath.computeBounds(extent, false)
            val area = Rectangle(extent.left.toDouble(), extent.top.toDouble(), extent.right.toDouble(), extent.bottom.toDouble())
            muted(onScreen(area.envelope(reach))) { drawArrows(darkPath) }
        }

        private fun drawArrows(arrows: Path) {
            stroke(arrows, OverlayColors.BLACK, ARROW_OUTLINE, Paint.Cap.ROUND)
            stroke(arrows, OverlayColors.OUTLINE, ARROW_FILL, Paint.Cap.ROUND)
        }

        private fun Path.addArrow(
            spot: ArrowSpot,
            x: Double,
            y: Double,
        ) {
            val forwardX = frame.turnedX(spot.directionX, spot.directionY) / frame.scale * density
            val forwardY = frame.turnedY(spot.directionX, spot.directionY) / frame.scale * density
            val backX = x - forwardX * ARROW_DEPTH / 2
            val backY = y - forwardY * ARROW_DEPTH / 2
            moveTo((backX - forwardY * ARROW_HALF_WIDTH).toFloat(), (backY + forwardX * ARROW_HALF_WIDTH).toFloat())
            lineTo((x + forwardX * ARROW_DEPTH / 2).toFloat(), (y + forwardY * ARROW_DEPTH / 2).toFloat())
            lineTo((backX + forwardY * ARROW_HALF_WIDTH).toFloat(), (backY - forwardX * ARROW_HALF_WIDTH).toFloat())
        }
    }
}

/** 深淺相間的色帶中, 距部分的起點 [from] 至 [to] 之間的深色段. */
internal fun darkRanges(
    from: Double,
    to: Double,
    banding: Banding,
): List<Pair<Double, Double>> {
    val half = banding.darkDp / 2
    val first = floor((from + half) / banding.periodDp).toInt().coerceAtLeast(0)
    val last = ceil((to - half) / banding.periodDp).toInt()
    return (first..last).mapNotNull { k ->
        val start = maxOf(k * banding.periodDp - half, from)
        val end = minOf(k * banding.periodDp + half, to)
        if (start < end) start to end else null
    }
}
