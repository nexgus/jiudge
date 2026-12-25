package io.github.nexgus.jiudge.service.video

import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import io.github.nexgus.jiudge.ui.LightColors
import io.github.nexgus.jiudge.ui.Messages

/** 影片使用的介面顏色, 皆為淺色值 (UX 表 3-1). */
internal object VideoColors {
    val SURFACE = LightColors.surface.toArgb()
    val ON_SURFACE = LightColors.onSurface.toArgb()
    val ON_SURFACE_VARIANT = LightColors.onSurfaceVariant.toArgb()
    val PRIMARY = LightColors.primary.toArgb()
    val DIVIDER = LightColors.outlineVariant.toArgb()

    /** 天空. */
    val SKY = LightColors.surfaceContainer.toArgb()

    /** 指北針與資訊方塊的底, 60% 不透明的遮罩色. */
    val SCRIM = LightColors.scrim.copy(alpha = 0.6f).toArgb()

    /** 照片的底, 92% 不透明的遮罩色. */
    val PHOTO_SCRIM = LightColors.scrim.copy(alpha = 0.92f).toArgb()

    /** 指北紅 (UX 表 3-3). */
    const val NORTH = 0xFFFF5A4F.toInt()
}

private const val WHITE = 0xFFFFFFFF.toInt()

/** 影片中的三個文字方塊的位置與內容 (PIS §5.12.4). 圖片的原點為各方塊的左上角. */
internal class VideoCards(
    private val content: VideoContent,
    private val text: VideoText,
) {
    private val titleStyle = TextStyle(52, 700, VideoColors.ON_SURFACE)
    private val titleDayStyle = TextStyle(36, 500, VideoColors.ON_SURFACE_VARIANT)
    private val sourceStyle = TextStyle(24, 400, VideoColors.ON_SURFACE_VARIANT)
    private val nameStyle = TextStyle(42, 700, VideoColors.ON_SURFACE)
    private val dayStyle = TextStyle(30, 500, VideoColors.ON_SURFACE_VARIANT)
    private val labelStyle = TextStyle(27, 500, VideoColors.ON_SURFACE_VARIANT)
    private val valueStyle = TextStyle(48, 700, VideoColors.PRIMARY)
    private val unitStyle = TextStyle(26, 500, VideoColors.ON_SURFACE_VARIANT)

    private val titleLines = wrapName(content.name, TITLE_WRAP) { text.width(it, titleStyle) }
    private val nameLines = wrapName(content.name, CARD_WRAP) { text.width(it, nameStyle) }
    private val sourceLines = content.sources.flatMap { source -> wrapSource(source, CARD_WRAP) { text.width(it, sourceStyle) } }

    /** 片頭的標題. 沒有日期時方塊隨之縮短. */
    val titleArea: Area =
        Area(70.0, 150.0, 870.0, 150.0 + 158 + titleLines.size * TITLE_LINE - if (content.day == null) TITLE_DAY_HEIGHT else 0)

    // 統計卡片中, 以名稱末行的基線為準的位置. 沒有日期或統計數據只有一列時, 其下的內容上移.
    private val firstTotals = DAY_HEIGHT + 62 - if (content.day == null) DAY_HEIGHT else 0
    private val divider = firstTotals + TOTALS_HEIGHT * (content.totals.size - 1).floorDiv(TOTALS_COLUMNS) + 72
    private val firstSource = divider + 40
    private val nameBaseline = NAME_TOP + (nameLines.size - 1) * NAME_LINE

    /** 片尾的統計卡片. 上緣隨內容的行數上移. */
    val cardArea: Area =
        Area(
            70.0,
            (CARD_BOTTOM - (nameBaseline + firstSource + (sourceLines.size - 1) * SOURCE_LINE + 59)).toDouble(),
            1010.0,
            CARD_BOTTOM.toDouble(),
        )

    val readoutArea = Area(60.0, 1690.0, 1020.0, 1862.0)

    /** 資訊方塊中數值的列, 各欄的寬度相同. */
    val readoutValueTop = 64

    /** 各欄的寬度. */
    val readoutWidth: Double get() = readoutArea.width / content.readouts.size

    fun drawTitle(canvas: Canvas) {
        drawBox(canvas, titleArea, 42f, VideoColors.SURFACE)
        titleLines.forEachIndexed { i, line -> text.draw(canvas, line, 42f, 82f + i * TITLE_LINE, titleStyle) }
        val bottom = titleArea.height.toFloat()
        content.day?.let { text.draw(canvas, it, 42f, bottom - 78, titleDayStyle) }
        text.draw(canvas, Messages.Sources.MAP_DATA_SHORT, 42f, bottom - 34, sourceStyle)
    }

    fun drawCard(canvas: Canvas) {
        drawBox(canvas, cardArea, 42f, VideoColors.SURFACE)
        nameLines.forEachIndexed { i, line -> text.draw(canvas, line, CARD_LEFT, (NAME_TOP + i * NAME_LINE).toFloat(), nameStyle) }
        content.day?.let { text.draw(canvas, it, CARD_LEFT, (nameBaseline + DAY_HEIGHT).toFloat(), dayStyle) }
        content.totals.forEachIndexed { i, figure ->
            val x = CARD_LEFT + i % TOTALS_COLUMNS * TOTALS_WIDTH
            val y = (nameBaseline + firstTotals + i / TOTALS_COLUMNS * TOTALS_HEIGHT).toFloat()
            text.draw(canvas, figure.label, x, y, labelStyle)
            text.draw(canvas, figure.value, x, y + 52, valueStyle)
            text.draw(canvas, figure.unit, x + text.width(figure.value, valueStyle) + UNIT_GAP, y + 52, unitStyle)
        }
        val line = (nameBaseline + divider).toFloat()
        canvas.drawRect(CARD_LEFT, line, CARD_LEFT + CARD_WRAP, line + 2, Paint().apply { color = VideoColors.DIVIDER })
        sourceLines.forEachIndexed { i, (words, indent) ->
            text.draw(canvas, words, CARD_LEFT + indent, (nameBaseline + firstSource + i * SOURCE_LINE).toFloat(), sourceStyle)
        }
    }

    /** 資訊方塊的底與各項的名稱. */
    fun drawReadoutBox(canvas: Canvas) {
        drawBox(canvas, readoutArea, 36f, VideoColors.SCRIM)
        content.readouts.forEachIndexed { i, readout ->
            val label = readout(0).label
            val center = (readoutWidth * (i + 0.5)).toFloat()
            text.draw(canvas, label, center - text.width(label, READOUT_LABEL) / 2, 56f, READOUT_LABEL)
        }
    }

    /** 一欄的數值與單位, 合併置中. */
    fun drawReadout(
        canvas: Canvas,
        figure: Figure,
    ) {
        val width = text.width(figure.value, READOUT_VALUE)
        val unitWidth = if (figure.unit.isEmpty()) 0f else UNIT_GAP + text.width(figure.unit, READOUT_UNIT)
        val x = (readoutWidth.toFloat() - width - unitWidth) / 2
        text.draw(canvas, figure.value, x, READOUT_BASELINE, READOUT_VALUE)
        text.draw(canvas, figure.unit, x + width + UNIT_GAP, READOUT_BASELINE, READOUT_UNIT)
    }

    private fun drawBox(
        canvas: Canvas,
        area: Area,
        corner: Float,
        color: Int,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = color }
        canvas.drawRoundRect(0f, 0f, area.width.toFloat(), area.height.toFloat(), corner, corner, paint)
    }

    private companion object {
        const val TITLE_WRAP = 720f
        const val TITLE_LINE = 68
        const val TITLE_DAY_HEIGHT = 50

        const val CARD_BOTTOM = 1862
        const val CARD_LEFT = 50f
        const val CARD_WRAP = 840f
        const val NAME_TOP = 72
        const val NAME_LINE = 56
        const val DAY_HEIGHT = 46
        const val TOTALS_COLUMNS = 3
        const val TOTALS_WIDTH = 290
        const val TOTALS_HEIGHT = 104
        const val SOURCE_LINE = 35
        const val UNIT_GAP = 10f

        const val READOUT_BASELINE = 70f
        val READOUT_LABEL = TextStyle(32, 500, WHITE)
        val READOUT_VALUE = TextStyle(64, 700, WHITE)
        val READOUT_UNIT = TextStyle(30, 500, WHITE)
    }
}
