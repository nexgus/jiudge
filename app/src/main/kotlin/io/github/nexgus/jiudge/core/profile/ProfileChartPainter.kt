package io.github.nexgus.jiudge.core.profile

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.ui.geometry.Size
import androidx.core.graphics.PathParser
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import io.github.nexgus.jiudge.core.elevation.Profile
import io.github.nexgus.jiudge.core.elevation.SlopeScale
import io.github.nexgus.jiudge.core.places.ProfileMark

/** 圖釘的字形 (Material Symbols 的 location_on 實心), 檢視框高 960. */
private const val PIN_SHAPE =
    "M480,853Q466,853 452,848Q438,843 427,833Q362,773 312,716Q262,659 228.5,605.5Q195,552 177.5,502.5Q160,453 160,408" +
        "Q160,258 256.5,169Q353,80 480,80Q607,80 703.5,169Q800,258 800,408Q800,453 782.5,502.5Q765,552 731.5,605.5" +
        "Q698,659 648,716Q598,773 533,833Q522,843 508,848Q494,853 480,853Z" +
        "M480,480Q513,480 536.5,456.5Q560,433 560,400Q560,367 536.5,343.5Q513,320 480,320Q447,320 423.5,343.5" +
        "Q400,367 400,400Q400,433 423.5,456.5Q447,480 480,480Z"
private const val PIN_CENTER_X = 480f
private const val PIN_TOP = 80f
private const val PIN_TIP = 853f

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
    private val halo =
        stroke(ChartDp.HALO * 2).apply {
            color = colors.halo
            strokeJoin = Paint.Join.ROUND
        }
    private val letters = Paint(Paint.ANTI_ALIAS_FLAG).apply(::styleText)
    private val letterHalo = Paint(halo).apply(::styleText)

    /** 圖釘的外形, 原點為尖端. */
    private val pin =
        Path(PathParser.createPathFromPathData(PIN_SHAPE)).apply {
            val ratio = dp(ChartDp.PIN_HEIGHT) / (PIN_TIP - PIN_TOP)
            transform(
                Matrix().apply {
                    setTranslate(-PIN_CENTER_X, -PIN_TIP)
                    postScale(ratio, ratio)
                },
            )
        }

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

    /** 先以圓頭畫一次, 補滿換色處的轉折, 再以平頭畫一次, 使換色落在實際的位置. */
    private fun Canvas.drawCurve(layout: ChartLayout) {
        val plot = layout.plot
        val runs =
            layout.curve.map { run ->
                val path = Path()
                run.points.forEachIndexed { i, point ->
                    if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                }
                path to if (colors.dark) SlopeScale.darkColor(run.slope) else SlopeScale.lightColor(run.slope)
            }
        withClip(plot.left, 0f, plot.right, plot.bottom + dp(ChartDp.AXIS_GAP)) {
            for (cap in arrayOf(Paint.Cap.ROUND, Paint.Cap.BUTT)) {
                curve.strokeCap = cap
                for ((path, color) in runs) drawPath(path, curve.apply { this.color = color })
            }
        }
    }

    private fun Canvas.drawMark(placed: PlacedMark) {
        val own = placed.mark.addedId != null
        withTranslation(placed.point.x, placed.point.y) {
            if (own) {
                drawPath(pin, halo)
                drawPath(pin, fill(colors.place))
            } else {
                drawDot(ChartDp.DOT_RADIUS, ChartDp.HALO, colors.label)
            }
        }
        val name = placed.name ?: return
        drawText(name.text, name.bounds.left, name.bounds.top - letterHalo.fontMetrics.ascent, letterHalo)
        drawLetters(name.text, name.bounds.left, name.bounds.top, if (own) colors.place else colors.cursor)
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
