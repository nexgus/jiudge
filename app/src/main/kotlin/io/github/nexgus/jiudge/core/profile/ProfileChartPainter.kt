package io.github.nexgus.jiudge.core.profile

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.ui.geometry.Size
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import io.github.nexgus.jiudge.core.elevation.Profile
import io.github.nexgus.jiudge.core.elevation.SlopeScale
import io.github.nexgus.jiudge.core.overlay.OverlayColors
import io.github.nexgus.jiudge.core.places.ProfileMark

/** 標籤中的字元間距, 以字級的倍數表示. */
private const val LETTER_SPACING = 0.5f / 12

/** 剖面圖的畫法, 供統計畫面與存成的圖片共用 (PIS §4.2.9). */
object ProfileChartPainter {
    /**
     * @param viewport 橫軸的可見範圍. 全程見 [Axis.fullViewport].
     * @param cursor 游標所在的取樣點, 沒有游標時為 null.
     */
    fun draw(
        canvas: Canvas,
        size: Size,
        profile: Profile,
        marks: List<ProfileMark>,
        axis: Axis,
        viewport: Viewport,
        cursor: Int?,
        colors: ChartColors,
        scale: ChartScale,
    ) {
        val pens = ChartPens(colors, scale)
        val layout = ChartLayout(size, ChartSeries(profile, axis, viewport.end), marks, viewport, scale, pens.text)
        pens.draw(canvas, layout, cursor)
    }
}

/** 一組顏色與倍率下的畫筆. 建立一次可重複繪製. */
internal class ChartPens(
    private val colors: ChartColors,
    private val scale: ChartScale,
) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = stroke(ChartDp.LINE)
    private val dashes =
        stroke(ChartDp.LINE).apply {
            color = colors.junction
            pathEffect = DashPathEffect(floatArrayOf(dp(ChartDp.DASH), dp(ChartDp.DASH_GAP)), 0f)
        }
    private val curve = stroke(ChartDp.CURVE).apply { strokeJoin = Paint.Join.ROUND }
    private val casing =
        stroke(ChartDp.CURVE + ChartDp.CURVE_EDGE * 2).apply {
            color = OverlayColors.BLACK
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
    private val halo =
        stroke(ChartDp.HALO * 2).apply {
            color = colors.halo
            strokeJoin = Paint.Join.ROUND
        }
    private val letters = Paint(Paint.ANTI_ALIAS_FLAG).apply(::styleText)
    private val letterHalo = Paint(halo).apply(::styleText)

    val text: ChartText = letters.fontMetrics.let { ChartText(it.descent - it.ascent, letters::measureText) }

    fun draw(
        canvas: Canvas,
        layout: ChartLayout,
        cursor: Int?,
    ) {
        canvas.drawAxes(layout)
        canvas.drawCurve(layout)
        // 優先者畫在上層.
        layout.marks.asReversed().forEach { canvas.drawMark(it) }
        if (cursor != null) canvas.drawCursor(layout, cursor)
    }

    private fun Canvas.drawAxes(layout: ChartLayout) {
        val plot = layout.plot
        val gap = dp(ChartDp.AXIS_GAP)
        line.color = colors.grid
        for (tick in layout.elevation.ticks) {
            val y = layout.yOf(tick.value)
            drawLine(plot.left, y, plot.right, y, line)
            drawLetters(tick.label, plot.left - gap - text.width(tick.label), y - text.height / 2, colors.label)
        }
        var labelEnd = Float.NEGATIVE_INFINITY
        for (tick in layout.ticks) {
            val x = layout.xOf(tick.value)
            val width = text.width(tick.label)
            drawLine(x, plot.top, x, plot.bottom, line)
            // 靠近右緣的刻度, 文字向左移入畫面. 移入後與前一個文字重疊時不寫.
            val left = minOf(x - width / 2, plot.right + dp(ChartDp.RIGHT) - gap - width)
            if (left < labelEnd) continue
            drawLetters(tick.label, left, plot.bottom + layout.belowPlot, colors.label)
            labelEnd = left + width
        }
        for (junction in layout.junctions) {
            // 以 drawLine 畫虛線時, Android 8 的硬體加速不支援.
            val x = layout.xOf(junction)
            drawPath(
                Path().apply {
                    moveTo(x, plot.top)
                    lineTo(x, plot.bottom)
                },
                dashes,
            )
        }
    }

    /**
     * 底線整條畫完後才畫各段的顏色, 使相鄰兩段之間沒有黑色的接縫. 顏色先以圓頭畫一次, 補滿換色處的轉折,
     * 再以平頭畫一次, 使換色落在實際的位置.
     */
    private fun Canvas.drawCurve(layout: ChartLayout) {
        val plot = layout.plot
        val runs =
            layout.curve.map { run ->
                val path = Path()
                run.points.forEachIndexed { i, point ->
                    if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                }
                path to SlopeScale.color(run.slope)
            }
        withClip(plot.left, 0f, plot.right, plot.bottom + dp(ChartDp.AXIS_GAP)) {
            for ((path, _) in runs) drawPath(path, casing)
            for (cap in arrayOf(Paint.Cap.ROUND, Paint.Cap.BUTT)) {
                curve.strokeCap = cap
                for ((path, color) in runs) drawPath(path, curve.apply { this.color = color })
            }
        }
    }

    private fun Canvas.drawMark(placed: PlacedMark) {
        withTranslation(placed.point.x, placed.point.y) { drawDot(ChartDp.DOT_RADIUS, ChartDp.HALO, colors.label) }
        val name = placed.name ?: return
        drawText(name.text, name.bounds.left, name.bounds.top - letterHalo.fontMetrics.ascent, letterHalo)
        drawLetters(name.text, name.bounds.left, name.bounds.top, colors.cursor)
    }

    private fun Canvas.drawCursor(
        layout: ChartLayout,
        cursor: Int,
    ) {
        val x = layout.cursorX(cursor) ?: return
        line.color = colors.cursor
        drawLine(x, layout.plot.top, x, layout.plot.bottom, line)
        val point = layout.cursorPoint(cursor) ?: return
        drawLine(layout.plot.left, point.y, layout.plot.right, point.y, line)
        withTranslation(point.x, point.y) { drawDot(ChartDp.CURSOR_RADIUS, ChartDp.CURSOR_RING, colors.cursor) }
    }

    private fun Canvas.drawDot(
        radiusDp: Float,
        ringDp: Float,
        color: Int,
    ) {
        drawCircle(0f, 0f, dp(radiusDp + ringDp), fill(colors.halo))
        drawCircle(0f, 0f, dp(radiusDp), fill(color))
    }

    private fun Canvas.drawLetters(
        value: String,
        left: Float,
        top: Float,
        color: Int,
    ) = drawText(value, left, top - letters.fontMetrics.ascent, letters.apply { this.color = color })

    private fun fill(color: Int): Paint = fill.apply { this.color = color }

    private fun stroke(widthDp: Float): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(widthDp)
        }

    private fun styleText(paint: Paint) {
        paint.textSize = scale.textPx
        paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        paint.letterSpacing = LETTER_SPACING
    }

    private fun dp(value: Float): Float = value * scale.density
}
