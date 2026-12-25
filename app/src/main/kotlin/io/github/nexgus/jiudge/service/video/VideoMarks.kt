package io.github.nexgus.jiudge.service.video

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import io.github.nexgus.jiudge.core.overlay.OverlayColors
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** 影片中推進的位置, 旗幟, 指北針與山頭的畫法 (PIS §5.12.4). 各圖片的原點為其左上角. */
internal object VideoMarks {
    const val DOT_SIZE = 100

    fun drawDot(canvas: Canvas) {
        val center = DOT_SIZE / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = OverlayColors.TRACK }
        paint.setShadowLayer(9.526f, 0f, 3f, DOT_SHADOW)
        canvas.drawCircle(center, center, 24f, paint)
        paint.clearShadowLayer()
        paint.color = OverlayColors.OUTLINE
        canvas.drawCircle(center, center, 15f, paint)
    }

    const val FLAG_WIDTH = 160
    const val FLAG_HEIGHT = 136

    /** 位置圓圈的中心在旗幟的圖片中的位置. */
    const val FLAG_X = 80f
    const val FLAG_Y = 112f

    private const val POLE_HEIGHT = 92f
    private const val CLOTH_WIDTH = 62f
    private const val CLOTH_HEIGHT = 44f
    private const val CLOTH_TOP = -89f
    private const val WAVE = 9f
    private const val CHECKER_COLUMNS = 4
    private const val CHECKER_ROWS = 3

    /** [side] 為旗面的方向, 1 為朝右, -1 為朝左. [isEnd] 為終點旗. */
    fun drawFlag(
        canvas: Canvas,
        isEnd: Boolean,
        side: Int,
    ) {
        val width = CLOTH_WIDTH * side
        val cloth = clothPath(width)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val line =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            }

        fun pole(
            color: Int,
            thickness: Float,
        ) {
            line.color = color
            line.strokeWidth = thickness
            canvas.drawLine(0f, 0f, 0f, -POLE_HEIGHT, line)
        }

        fun circle(
            color: Int,
            radius: Float,
        ) {
            fill.color = color
            canvas.drawCircle(0f, 0f, radius, fill)
        }

        fun border(
            color: Int,
            thickness: Float,
        ) {
            line.color = color
            line.strokeWidth = thickness
            canvas.drawPath(cloth, line)
        }
        canvas.save()
        canvas.translate(FLAG_X, FLAG_Y)
        pole(OverlayColors.OUTLINE, 12f)
        border(OverlayColors.OUTLINE, 8f)
        circle(OverlayColors.TRACK, 15f)
        circle(OverlayColors.OUTLINE, 9f)
        pole(OverlayColors.TRACK, 7f)
        canvas.save()
        canvas.clipPath(cloth)
        if (isEnd) drawChecker(canvas, width, fill) else drawStart(canvas, width, fill)
        canvas.restore()
        border(OverlayColors.BLACK, 2.5f)
        canvas.restore()
    }

    private fun clothPath(width: Float): Path =
        Path().apply {
            val bottom = CLOTH_TOP + CLOTH_HEIGHT
            moveTo(0f, CLOTH_TOP)
            cubicTo(width / 3, CLOTH_TOP - WAVE, width * 2 / 3, CLOTH_TOP + WAVE, width, CLOTH_TOP)
            lineTo(width, bottom)
            cubicTo(width * 2 / 3, bottom + WAVE, width / 3, bottom - WAVE, 0f, bottom)
            close()
        }

    private fun drawStart(
        canvas: Canvas,
        width: Float,
        fill: Paint,
    ) {
        canvas.drawColor(OverlayColors.START)
        val middle = width / 2
        val triangle =
            Path().apply {
                moveTo(middle - 9, CLOTH_TOP + 10)
                lineTo(middle + 13, CLOTH_TOP + CLOTH_HEIGHT / 2)
                lineTo(middle - 9, CLOTH_TOP + CLOTH_HEIGHT - 10)
                close()
            }
        fill.color = OverlayColors.OUTLINE
        canvas.drawPath(triangle, fill)
    }

    /** 方格的上下緣隨旗面的波形起伏. 旗桿側上角的方格為疊圖黑. */
    private fun drawChecker(
        canvas: Canvas,
        width: Float,
        fill: Paint,
    ) {
        canvas.drawColor(OverlayColors.OUTLINE)
        fill.color = OverlayColors.BLACK

        // 旗面上緣在寬度的比例 t 處的高低, 即兩個控制點偏移 WAVE 的三次貝茲曲線.
        fun wave(t: Float) = -3 * WAVE * t * (1 - t) * (1 - 2 * t)
        val cellHeight = CLOTH_HEIGHT / CHECKER_ROWS
        for (column in 0 until CHECKER_COLUMNS) {
            for (row in 0 until CHECKER_ROWS) {
                if ((column + row) % 2 != 0) continue
                val left = column.toFloat() / CHECKER_COLUMNS
                val right = (column + 1f) / CHECKER_COLUMNS
                val top = CLOTH_TOP + row * cellHeight
                val path = Path()
                path.moveTo(width * left, top + wave(left))
                for (i in 1..WAVE_STEPS) lerp(left, right, i).let { path.lineTo(width * it, top + wave(it)) }
                for (i in WAVE_STEPS downTo 0) lerp(left, right, i).let { path.lineTo(width * it, top + cellHeight + wave(it)) }
                path.close()
                canvas.drawPath(path, fill)
            }
        }
    }

    private const val WAVE_STEPS = 6

    private fun lerp(
        from: Float,
        to: Float,
        step: Int,
    ): Float = from + (to - from) * step / WAVE_STEPS

    const val COMPASS_SIZE = 144

    /** 指北針底圓的圓心在畫面上的位置. */
    const val COMPASS_X = 958f
    const val COMPASS_Y = 226f
    private val compassLetter = TextStyle(30, 700, OverlayColors.OUTLINE)

    /** [turn] 為指北端自正上方順時針轉動的角度, 單位為弧度. */
    fun drawCompass(
        canvas: Canvas,
        text: VideoText,
        turn: Double,
    ) {
        val center = COMPASS_SIZE / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = VideoColors.SCRIM
        canvas.drawCircle(center, center, 70f, paint)
        canvas.save()
        canvas.translate(center, center)
        canvas.rotate((turn * 180 / PI).toFloat())
        paint.color = VideoColors.NORTH
        canvas.drawPath(needle(-36f), paint)
        paint.color = OverlayColors.OUTLINE
        canvas.drawPath(needle(46f), paint)
        canvas.restore()
        val x = center + 52 * sin(turn).toFloat() - text.width("N", compassLetter) / 2
        // 由字母的中心換算為基線, 大寫字母的高度約為字級的 0.714 倍.
        val y = center - 52 * cos(turn).toFloat() + 2 + compassLetter.size * 0.357f
        text.draw(canvas, "N", x, y, compassLetter)
    }

    private fun needle(tip: Float): Path =
        Path().apply {
            moveTo(0f, tip)
            lineTo(15f, 4f)
            lineTo(-15f, 4f)
            close()
        }

    /** 山頭的標示中, 文字基線至三角形中心的距離. */
    private const val PEAK_TEXT_RISE = 26
    private const val PEAK_OUTLINE = 0xEBFFFFFF.toInt()

    /** 一個山頭的標示的大小, 以及山頭位於其中的位置. */
    class PeakBox(
        textWidth: Float,
        textSize: Int,
    ) {
        val x = ceil(textWidth / 2).toInt() + 8
        val y = PEAK_TEXT_RISE + ceil(textSize * 1.3).toInt()
        val width get() = x * 2
        val height get() = y + 10
    }

    fun drawPeak(
        canvas: Canvas,
        text: VideoText,
        label: String,
        textSize: Int,
        box: PeakBox,
    ) {
        val x = box.x.toFloat()
        val y = box.y.toFloat()
        val triangle =
            Path().apply {
                moveTo(x, y - 15)
                lineTo(x + 10, y + 3)
                lineTo(x - 10, y + 3)
                close()
            }
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeJoin = Paint.Join.ROUND
                strokeWidth = 6f
                color = PEAK_OUTLINE
            }
        canvas.drawPath(triangle, paint)
        paint.style = Paint.Style.FILL
        paint.color = OverlayColors.BLACK
        canvas.drawPath(triangle, paint)
        text.drawOutlined(canvas, label, x, y - PEAK_TEXT_RISE, peakStyle(textSize), PEAK_OUTLINE, 7f)
    }

    fun peakStyle(textSize: Int) = TextStyle(textSize, 600, OverlayColors.BLACK)

    private const val DOT_SHADOW = 0x59000000
}
