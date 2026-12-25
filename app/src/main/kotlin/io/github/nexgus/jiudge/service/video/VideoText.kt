package io.github.nexgus.jiudge.service.video

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import java.util.Locale

/** 文字的大小 (像素), 粗細與顏色. */
internal data class TextStyle(
    val size: Int,
    val weight: Int,
    val color: Int,
)

/** 影片文字的量測與繪製. 字體為系統的無襯線字體, 中文採繁體字形. 只在單一執行緒上使用. */
internal class VideoText {
    private val faces = HashMap<Int, Typeface>()
    private val paint =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { textLocale = Locale.TRADITIONAL_CHINESE }

    private fun paintOf(style: TextStyle): Paint =
        paint.apply {
            typeface = faces.getOrPut(style.weight) { typefaceOf(style.weight) }
            textSize = style.size.toFloat()
            color = style.color
        }

    // Android 9 以下只有一般與粗體兩種粗細.
    private fun typefaceOf(weight: Int): Typeface =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(Typeface.SANS_SERIF, weight, false)
        } else {
            Typeface.create(Typeface.SANS_SERIF, if (weight >= BOLD_FROM) Typeface.BOLD else Typeface.NORMAL)
        }

    fun width(
        text: String,
        style: TextStyle,
    ): Float = paintOf(style).measureText(text)

    fun metrics(style: TextStyle): Paint.FontMetrics = paintOf(style).fontMetrics

    /** [x] 為文字的左緣, [y] 為基線. */
    fun draw(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        style: TextStyle,
    ) = canvas.drawText(text, x, y, paintOf(style))

    /** 先以 [outline] 描邊寬 [outlinePx], 再畫文字. [centerX] 為文字的中心. */
    fun drawOutlined(
        canvas: Canvas,
        text: String,
        centerX: Float,
        y: Float,
        style: TextStyle,
        outline: Int,
        outlinePx: Float,
    ) {
        val x = centerX - width(text, style) / 2
        paintOf(style.copy(color = outline)).apply {
            this.style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeWidth = outlinePx
        }
        canvas.drawText(text, x, y, paint)
        paint.style = Paint.Style.FILL
        draw(canvas, text, x, y, style)
    }

    private companion object {
        const val BOLD_FROM = 600
    }
}

/** 逐字換行, 使每行的寬度不超過 [maxWidth]. */
internal fun wrapName(
    text: String,
    maxWidth: Float,
    width: (String) -> Float,
): List<String> {
    val lines = mutableListOf("")
    var i = 0
    while (i < text.length) {
        val next = i + Character.charCount(text.codePointAt(i))
        val longer = lines.last() + text.substring(i, next)
        if (width(longer) > maxWidth && lines.last().isNotEmpty()) lines += text.substring(i, next) else lines[lines.lastIndex] = longer
        i = next
    }
    return lines
}

/** 一行文字與它的縮排. */
internal data class IndentedLine(
    val text: String,
    val indent: Float,
)

/**
 * 來源標示的一項. 過寬時在標點處分為兩行以上, 接續行縮排至冒號之後 (PIS §5.12.4).
 */
internal fun wrapSource(
    text: String,
    maxWidth: Float,
    width: (String) -> Float,
): List<IndentedLine> {
    if (width(text) <= maxWidth) return listOf(IndentedLine(text, 0f))
    val label = text.substring(0, text.indexOf('：') + 1)
    val indent = width(label)
    val lines = mutableListOf<IndentedLine>()
    var rest = text
    while (rest.isNotEmpty()) {
        val room = if (lines.isEmpty()) maxWidth else maxWidth - indent
        val from = if (lines.isEmpty()) label.length + 1 else 1
        val end =
            if (width(rest) <= room) {
                rest.length
            } else {
                (rest.length - 1 downTo from).firstOrNull { canBreak(rest, it) && width(rest.substring(0, it)) <= room }
                    ?: (rest.length - 1 downTo 2).firstOrNull { width(rest.substring(0, it)) <= room }
                    ?: 1
            }
        lines += IndentedLine(rest.substring(0, end).trimEnd(), if (lines.isEmpty()) 0f else indent)
        rest = rest.substring(end).trimStart()
    }
    return lines
}

/** 是否可以在第 [i] 個字元之前換行. */
private fun canBreak(
    text: String,
    i: Int,
): Boolean = text[i] == '（' || text[i - 1] in "），、 "
