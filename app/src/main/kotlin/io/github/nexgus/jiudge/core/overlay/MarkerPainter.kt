package io.github.nexgus.jiudge.core.overlay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import io.github.nexgus.jiudge.core.map.MapProjection
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle

private const val FLAG_INNER_RADIUS = 3.5
private const val FLAG_WAVE = 3.5
private const val FLAG_OUTLINE = 1.0
private const val TRIANGLE_HALF_HEIGHT = 4.6
private const val TRIANGLE_BASE = 3.4
private const val TRIANGLE_TIP = 5.0
private const val CHECKER_COLUMNS = 4
private const val CHECKER_ROWS = 3
private const val PHOTO_CORNER = 8.0
private const val LABEL_CORNER = 8.0
private const val LABEL_BORDER = 1.5

/** 里程標記, 各點, 旗幟與照片標記的畫法 (UX §5.3, §5.5, §5.6). 一律以畫面座標繪製而保持正立. */
internal class MarkerPainter(
    density: Float,
    textSizePx: Float,
) {
    private val density = density.toDouble()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
    private val picture = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val letters =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = textSizePx
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
    private val textSize = TextSize((letters.descent() - letters.ascent()).toDouble()) { letters.measureText(it).toDouble() }

    /** 旗面的輪廓與方格, 分別為朝右與朝左. 原點為位置圓圈的中心. */
    private val cloths = mapOf(1 to Cloth(1), -1 to Cloth(-1))
    private val triangle =
        Path().apply {
            moveTo(px(-TRIANGLE_BASE), px(-TRIANGLE_HALF_HEIGHT))
            lineTo(px(TRIANGLE_TIP), 0f)
            lineTo(px(-TRIANGLE_BASE), px(TRIANGLE_HALF_HEIGHT))
            close()
        }
    private val photoArea =
        RectF(px(-MarkerSize.PHOTO_HALF), px(-MarkerSize.PHOTO_HALF), px(MarkerSize.PHOTO_HALF), px(MarkerSize.PHOTO_HALF))
    private val photoClip =
        Path().apply {
            val corner = px(PHOTO_CORNER - MarkerSize.PHOTO_RING - MarkerSize.PHOTO_BORDER)
            addRoundRect(photoArea, corner, corner, Path.Direction.CW)
        }

    /** 版面的計算條件. 平移地圖時不變. */
    private data class Key(
        val scene: PathScene,
        val rotation: Float,
        val scale: Double,
        val hasDistances: Boolean,
        val hasPhotos: Boolean,
    )

    private var laidOut: Pair<Key, MarkerLayout>? = null

    private fun px(dp: Double): Float = (dp * density).toFloat()

    fun layout(
        scene: PathScene,
        projection: MapProjection,
        options: PaintOptions,
    ): MarkerLayout {
        val frame = ScreenFrame(projection, 1.0)
        val key = Key(scene, projection.camera.rotation, frame.scale, options.distanceMarkers, options.photoMarkers)
        laidOut?.let { (previous, layout) -> if (previous == key) return layout }
        val layout = MarkerLayout.of(scene, frame, density.toFloat(), textSize, options.distanceMarkers, options.photoMarkers)
        laidOut = key to layout
        return layout
    }

    /** 由下而上依序為里程標記, 各點與旗幟, 照片標記 (UX §5.7). */
    fun draw(
        canvas: Canvas,
        projection: MapProjection,
        scene: PathScene,
        marks: MarkerLayout,
    ) {
        val drawing = Drawing(canvas, projection)
        val items = scene.items.zip(marks.items)
        for ((item, own) in items) {
            for (mark in own.distances) drawing.drawDistance(item, mark)
        }
        for ((item, own) in items) {
            for (mark in own.points) drawing.drawPoint(item, mark)
            for (flag in own.flags) drawing.drawFlag(item, flag)
        }
        for ((item, own) in items) {
            for (photo in own.photos) drawing.drawPhoto(item, photo)
        }
        val moving = scene.items.find { item -> item.path.points.any { it.isMoving } } ?: return
        drawRing(
            canvas,
            projection.width / 2f,
            projection.height / 2f,
            MarkerSize.MOVING_POINT_RADIUS,
            moving.path.kind.color,
            OverlayColors.OUTLINE,
        )
    }

    private fun drawRing(
        canvas: Canvas,
        x: Float,
        y: Float,
        radiusDp: Double,
        color: Int,
        ring: Int,
    ) {
        fill.color = ring
        canvas.drawCircle(x, y, px(radiusDp + MarkerSize.POINT_RING), fill)
        fill.color = color
        canvas.drawCircle(x, y, px(radiusDp), fill)
    }

    /** 一次繪製. 標記的座標於平移到畫面後才轉為 Float, 因為放大時平移之前的座標超出 Float 的精度. */
    private inner class Drawing(
        private val canvas: Canvas,
        projection: MapProjection,
    ) {
        private val screen = Rectangle(0.0, 0.0, projection.width.toDouble(), projection.height.toDouble())
        private val shift = ScreenFrame(projection, 1.0).let { Point(it.shiftX, it.shiftY) }

        /** 略去畫面外的標記. 變淡的標記各自合成, 使合成的範圍不涵蓋整個畫面. */
        private inline fun show(
            item: SceneItem,
            box: Rectangle,
            draw: () -> Unit,
        ) {
            if (!screen.intersects(box)) return
            if (!item.isMuted) return draw()
            canvas.saveLayerAlpha(box.left.toFloat(), box.top.toFloat(), box.right.toFloat(), box.bottom.toFloat(), MUTED_ALPHA)
            draw()
            canvas.restore()
        }

        private fun box(
            x: Float,
            y: Float,
            halfDp: Double,
            topDp: Double = halfDp,
        ) = Rectangle(x - halfDp * density, y - topDp * density, x + halfDp * density, y + halfDp * density)

        fun drawDistance(
            item: SceneItem,
            mark: DistanceMark,
        ) {
            val box = mark.box.shift(shift)
            show(item, box) { drawLabel(box, mark.text, item.path.kind.color) }
        }

        private fun drawLabel(
            box: Rectangle,
            text: String,
            color: Int,
        ) {
            val inset = px(LABEL_BORDER / 2)
            val corner = px(LABEL_CORNER)
            val left = box.left.toFloat()
            val top = box.top.toFloat()
            val right = box.right.toFloat()
            val bottom = box.bottom.toFloat()
            fill.color = OverlayColors.OUTLINE
            canvas.drawRoundRect(left, top, right, bottom, corner, corner, fill)
            line.color = color
            line.strokeWidth = px(LABEL_BORDER)
            canvas.drawRoundRect(left + inset, top + inset, right - inset, bottom - inset, corner - inset, corner - inset, line)
            drawText(text, (left + right) / 2, (top + bottom) / 2, OverlayColors.BLACK)
        }

        private fun drawText(
            text: String,
            x: Float,
            y: Float,
            color: Int,
        ) {
            letters.color = color
            canvas.drawText(text, x, y - (letters.ascent() + letters.descent()) / 2, letters)
        }

        fun drawPoint(
            item: SceneItem,
            mark: PointMark,
        ) {
            val x = (mark.x + shift.x).toFloat()
            val y = (mark.y + shift.y).toFloat()
            val color = item.path.kind.color
            val inner = if (mark.isFilled) color else OverlayColors.OUTLINE
            show(item, box(x, y, mark.radiusDp + MarkerSize.POINT_RING)) {
                if (mark.isSquare) {
                    drawSquare(x, y, mark.radiusDp + MarkerSize.POINT_RING, 0.0, color)
                    drawSquare(x, y, mark.radiusDp, 0.0, inner)
                } else {
                    drawRing(canvas, x, y, mark.radiusDp, inner, color)
                }
            }
        }

        private fun drawSquare(
            x: Float,
            y: Float,
            halfDp: Double,
            cornerDp: Double,
            color: Int,
        ) {
            fill.color = color
            val half = px(halfDp)
            canvas.drawRoundRect(x - half, y - half, x + half, y + half, px(cornerDp), px(cornerDp), fill)
        }

        fun drawFlag(
            item: SceneItem,
            flag: FlagMark,
        ) {
            val x = (flag.x + shift.x).toFloat()
            val y = (flag.y + shift.y).toFloat()
            val side = MarkerSize.FLAG_WIDTH + MarkerSize.FLAG_FRAME
            show(item, box(x, y, side, MarkerSize.FLAG_POLE_HEIGHT + MarkerSize.FLAG_FRAME)) {
                canvas.withTranslation(x, y) { drawFlag(flag, item.path.kind.color) }
            }
        }

        /** 先畫全部的白邊, 使白邊不切斷位置圓圈, 旗桿與旗面的相接處. */
        private fun Canvas.drawFlag(
            flag: FlagMark,
            color: Int,
        ) {
            val cloth = cloths.getValue(flag.facing)
            val poleTop = px(-MarkerSize.FLAG_POLE_HEIGHT)
            line.color = OverlayColors.OUTLINE
            line.strokeWidth = px(MarkerSize.FLAG_POLE_WIDTH + 2 * MarkerSize.FLAG_EDGE)
            drawLine(0f, 0f, 0f, poleTop, line)
            line.strokeWidth = px(MarkerSize.FLAG_FRAME)
            drawPath(cloth.outline, line)
            fill.color = OverlayColors.OUTLINE
            drawCircle(0f, 0f, px(MarkerSize.FLAG_CIRCLE_RADIUS + MarkerSize.FLAG_EDGE), fill)
            fill.color = color
            drawCircle(0f, 0f, px(MarkerSize.FLAG_CIRCLE_RADIUS), fill)
            fill.color = OverlayColors.OUTLINE
            drawCircle(0f, 0f, px(FLAG_INNER_RADIUS), fill)
            line.color = color
            line.strokeWidth = px(MarkerSize.FLAG_POLE_WIDTH)
            drawLine(0f, 0f, 0f, poleTop, line)
            fill.color = if (flag.isEnd) OverlayColors.OUTLINE else OverlayColors.START
            drawPath(cloth.outline, fill)
            if (flag.isEnd) {
                fill.color = OverlayColors.BLACK
                drawPath(cloth.checkers, fill)
            } else {
                fill.color = OverlayColors.OUTLINE
                withTranslation(px(flag.facing * MarkerSize.FLAG_WIDTH / 2), cloth.centerY) { drawPath(triangle, fill) }
            }
            line.color = OverlayColors.BLACK
            line.strokeWidth = px(FLAG_OUTLINE)
            drawPath(cloth.outline, line)
        }

        fun drawPhoto(
            item: SceneItem,
            photo: PhotoSpot,
        ) {
            val count = photo.group.photos.size
            val badge = badgeSize(count, textSize, density)
            val ring = MarkerSize.BADGE_RING * density
            val corner = MarkerSize.PHOTO_HALF * density
            val reach = maxOf(MarkerSize.PHOTO_EDGE * density, corner + badge.x / 2 + ring, corner + badge.y / 2 + ring)
            val x = (photo.x + shift.x).toFloat()
            val y = (photo.y + shift.y).toFloat()
            show(item, Rectangle(x - reach, y - reach, x + reach, y + reach)) {
                drawSquare(x, y, MarkerSize.PHOTO_EDGE, PHOTO_CORNER, item.path.kind.color)
                drawSquare(
                    x,
                    y,
                    MarkerSize.PHOTO_HALF + MarkerSize.PHOTO_BORDER,
                    PHOTO_CORNER - MarkerSize.PHOTO_RING,
                    OverlayColors.OUTLINE,
                )
                photo.group.thumbnail?.let { image ->
                    canvas.withTranslation(x, y) {
                        withClip(photoClip) { drawBitmap(image, squareOf(image), photoArea, picture) }
                    }
                }
                if (count > 1) drawBadge("$count", x + corner, y - corner, badge.x / 2, badge.y / 2)
            }
        }

        private fun drawBadge(
            text: String,
            x: Double,
            y: Double,
            halfWidth: Double,
            halfHeight: Double,
        ) {
            fun pill(
                extra: Double,
                color: Int,
            ) {
                fill.color = color
                val radius = (halfHeight + extra).toFloat()
                canvas.drawRoundRect(
                    (x - halfWidth - extra).toFloat(),
                    (y - halfHeight - extra).toFloat(),
                    (x + halfWidth + extra).toFloat(),
                    (y + halfHeight + extra).toFloat(),
                    radius,
                    radius,
                    fill,
                )
            }
            pill(MarkerSize.BADGE_RING * density, OverlayColors.OUTLINE)
            pill(0.0, OverlayColors.BLACK)
            drawText(text, x.toFloat(), y.toFloat(), OverlayColors.OUTLINE)
        }
    }

    /** 縮圖中央的正方形. */
    private fun squareOf(image: Bitmap): Rect {
        val side = minOf(image.width, image.height)
        val left = (image.width - side) / 2
        val top = (image.height - side) / 2
        return Rect(left, top, left + side, top + side)
    }

    private inner class Cloth(
        facing: Int,
    ) {
        private val width = facing * MarkerSize.FLAG_WIDTH
        private val top = MarkerSize.FLAG_INSET - MarkerSize.FLAG_POLE_HEIGHT
        val centerY = px(top + MarkerSize.FLAG_HEIGHT / 2)
        val outline =
            Path().apply {
                val bottom = top + MarkerSize.FLAG_HEIGHT
                moveTo(0f, px(top))
                cubicTo(px(width / 3), px(top - FLAG_WAVE), px(width * 2 / 3), px(top + FLAG_WAVE), px(width), px(top))
                lineTo(px(width), px(bottom))
                cubicTo(px(width * 2 / 3), px(bottom + FLAG_WAVE), px(width / 3), px(bottom - FLAG_WAVE), 0f, px(bottom))
                close()
            }

        /** 黑色的方格, 橫向的格線隨旗面的波浪起伏. 旗桿側上角為黑色. */
        val checkers =
            Path().apply {
                for (column in 0 until CHECKER_COLUMNS) {
                    for (row in 0 until CHECKER_ROWS) {
                        if ((column + row) % 2 != 0) continue
                        addCell(column, row)
                    }
                }
            }

        private fun Path.addCell(
            column: Int,
            row: Int,
        ) {
            val steps = 0..CELL_STEPS
            for (i in steps) {
                val u = (column + i.toDouble() / CELL_STEPS) / CHECKER_COLUMNS
                val y = edgeAt(u, row)
                if (i == 0) moveTo(px(width * u), px(y)) else lineTo(px(width * u), px(y))
            }
            for (i in steps.reversed()) {
                val u = (column + i.toDouble() / CELL_STEPS) / CHECKER_COLUMNS
                lineTo(px(width * u), px(edgeAt(u, row + 1)))
            }
            close()
        }

        /** 旗面寬度的比例 [u] 處, 第 [row] 條橫線的高度. 與 [outline] 的貝茲曲線相同. */
        private fun edgeAt(
            u: Double,
            row: Int,
        ): Double = top + row * MarkerSize.FLAG_HEIGHT / CHECKER_ROWS + 3 * FLAG_WAVE * u * (1 - u) * (2 * u - 1)
    }

    private companion object {
        /** 一格的橫邊以幾段直線近似曲線. */
        const val CELL_STEPS = 4
    }
}
