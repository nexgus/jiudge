package io.github.nexgus.jiudge.service.video

import android.graphics.Canvas
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.ceil

/**
 * 照片的描述在影片中的排版 (PIS §5.12.1). 描述位於照片之下, 不疊在照片上.
 *
 * @property lines 由上而下的各行, 沒有描述時為空.
 * @property textSize 字級.
 */
internal class PhotoCaption private constructor(
    val lines: List<String>,
    val textSize: Int,
) {
    private val lineHeight: Double get() = LINE_HEIGHT * textSize / TEXT_SIZE

    /** 第一行的上緣. */
    val top: Double get() = BOTTOM - lines.size * lineHeight

    val height: Double get() = lines.size * lineHeight

    /** 照片可以使用的高度, 自畫面上緣算起. */
    val photoHeight: Double get() = if (lines.isEmpty()) VideoFrame.HEIGHT.toDouble() else top - PHOTO_GAP

    /** 畫在寬 [MAX_WIDTH], 高 [height] 的圖片上. */
    fun draw(
        canvas: Canvas,
        text: VideoText,
    ) {
        val style = styleOf(textSize)
        val metrics = text.metrics(style)
        lines.forEachIndexed { i, line ->
            val middle = (i + 0.5) * lineHeight
            val baseline = middle - (metrics.ascent + metrics.descent) / 2
            text.draw(canvas, line, (MAX_WIDTH - text.width(line, style)) / 2, baseline.toFloat(), style)
        }
    }

    fun image(text: VideoText): OverlayImage = OverlayImage.of(MAX_WIDTH.toInt(), ceil(height).toInt()) { draw(it, text) }

    companion object {
        const val MAX_WIDTH = 924f
        const val LEFT = (VideoFrame.WIDTH - MAX_WIDTH) / 2.0
        private const val TEXT_SIZE = 44
        private const val TEXT_SIZE_STEP = 2
        private const val LINE_HEIGHT = 62.0
        private const val MAX_LINES = 3
        private const val BOTTOM = 1_800.0
        private const val PHOTO_GAP = 40.0
        private const val WHITE = 0xFFFFFFFF.toInt()

        fun styleOf(textSize: Int) = TextStyle(textSize, 400, WHITE)

        /** 三行放不下 [description] 時縮小字級, 不截斷. [width] 為文字在某個字級的寬度. */
        fun of(
            description: String?,
            width: (text: String, textSize: Int) -> Float,
        ): PhotoCaption {
            if (description == null) return PhotoCaption(emptyList(), TEXT_SIZE)
            return (TEXT_SIZE downTo TEXT_SIZE_STEP step TEXT_SIZE_STEP)
                .asSequence()
                .map { size -> PhotoCaption(wrapText(description, MAX_WIDTH) { width(it, size) }, size) }
                .run { firstOrNull { it.lines.size <= MAX_LINES } ?: last() }
        }
    }
}

/** 依 Unicode 的斷行規則換行, 使每行的寬度不超過 [maxWidth]. 一行放不下一個英文詞時, 該詞逐字換行. */
internal fun wrapText(
    text: String,
    maxWidth: Float,
    width: (String) -> Float,
): List<String> {
    val breaks = BreakIterator.getLineInstance(Locale.TRADITIONAL_CHINESE).apply { setText(text) }
    val characters = BreakIterator.getCharacterInstance(Locale.TRADITIONAL_CHINESE).apply { setText(text) }

    // 行末的空白不計入寬度.
    fun fits(
        from: Int,
        to: Int,
    ) = width(text.substring(from, to).trimEnd()) <= maxWidth

    fun lastFit(
        iterator: BreakIterator,
        from: Int,
    ): Int? =
        generateSequence(iterator.following(from)) {
            iterator.next()
        }.takeWhile { it != BreakIterator.DONE && fits(from, it) }.lastOrNull()

    val lines = mutableListOf<String>()
    var from = 0
    while (from < text.length) {
        val end = lastFit(breaks, from) ?: lastFit(characters, from) ?: characters.following(from)
        lines += text.substring(from, end).trim()
        from = end
    }
    return lines
}
