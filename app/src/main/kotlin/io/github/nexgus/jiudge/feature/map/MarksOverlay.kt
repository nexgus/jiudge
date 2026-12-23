package io.github.nexgus.jiudge.feature.map

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import androidx.core.graphics.withTranslation
import io.github.nexgus.jiudge.core.map.MapOverlay
import io.github.nexgus.jiudge.core.map.MapProjection
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Rectangle
import kotlin.math.cos
import kotlin.math.sin

// 顏色為 UX 表 3-3 的疊圖色值, 不隨深淺色改變.
private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF212121.toInt()
private const val LOCATION_BLUE = 0xFF1A73E8.toInt()
private const val STALE_GRAY = 0xFF757575.toInt()
private const val PIN_GREEN = 0xFF326941.toInt()

/** 描邊超出圖形的寬度, dp. */
private const val OUTLINE_DP = 1.5f

/** 圖釘的字形 (Material Symbols 的 location_on 的外框), 檢視框高 960. */
private const val PIN_OUTLINE =
    "M480,853Q466,853 452,848Q438,843 427,833Q362,773 312,716Q262,659 228.5,605.5Q195,552 177.5,502.5Q160,453 160,408" +
        "Q160,258 256.5,169Q353,80 480,80Q607,80 703.5,169Q800,258 800,408Q800,453 782.5,502.5Q765,552 731.5,605.5" +
        "Q698,659 648,716Q598,773 533,833Q522,843 508,848Q494,853 480,853Z"
private const val PIN_CENTER_X = 480f
private const val PIN_TOP = 80f
private const val PIN_TIP = 853f
private const val PIN_HOLE_Y = 400f
private const val PIN_HOLE_RADIUS = 80f
private const val PIN_HALF_WIDTH = 320f

/**
 * 現在位置, 指定的地點, 辨識到的符號與準心 (UX §5.5 至 §5.7). 尺寸依 PIS §5.10, 以畫面座標繪製而保持正立.
 */
internal class MarksOverlay(
    private val density: Float,
) : MapOverlay {
    var marks = MapMarks()

    /** 名稱的字級, 隨手機的字級設定改變. */
    var nameSizePx = 0f

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shaded = Paint(Paint.ANTI_ALIAS_FLAG)
    private val namePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val headingBounds = RectF(-dp(HEADING_RADIUS_DP), -dp(HEADING_RADIUS_DP), dp(HEADING_RADIUS_DP), dp(HEADING_RADIUS_DP))
    private val blueHeading = headingShader(LOCATION_BLUE)
    private val grayHeading = headingShader(STALE_GRAY)
    private val shadow =
        RadialGradient(
            0f,
            0f,
            dp(SHADOW_RADIUS_DP),
            intArrayOf(alpha(BLACK, 0.28f), alpha(BLACK, 0.28f), alpha(BLACK, 0f)),
            floatArrayOf(0f, 0.75f, 1f),
            Shader.TileMode.CLAMP,
        )
    private val pinScale = dp(PIN_HEIGHT_DP) / (PIN_TIP - PIN_TOP)

    /** 圖釘的外框, 原點為尖端. */
    private val pin =
        Path(PathParser.createPathFromPathData(PIN_OUTLINE)).apply {
            transform(
                Matrix().apply {
                    setTranslate(-PIN_CENTER_X, -PIN_TIP)
                    postScale(pinScale, pinScale)
                },
            )
        }

    override fun draw(
        canvas: Canvas,
        projection: MapProjection,
    ) {
        val shown = marks
        shown.location?.let { canvas.at(projection, it.at) { drawLocation(it, projection) } }
        shown.pin?.let {
            canvas.at(projection, it) {
                drawPin()
                shown.pinName?.let { name -> drawName(name) }
            }
        }
        shown.candidates.forEach { canvas.at(projection, it) { drawDot(5f, BLACK, 2f) } }
        shown.identified?.let { canvas.at(projection, it) { drawIdentified() } }
        if (shown.crosshair != CrosshairMark.NONE) {
            canvas.withTranslation(projection.width / 2f, projection.height / 2f) {
                drawCrosshair(isOnPath = shown.crosshair == CrosshairMark.ON_PATH)
            }
        }
    }

    private inline fun Canvas.at(
        projection: MapProjection,
        position: LatLong,
        block: Canvas.() -> Unit,
    ) {
        val point = projection.toScreen(position)
        withTranslation(point.x.toFloat(), point.y.toFloat(), block)
    }

    private fun Canvas.drawLocation(
        marker: LocationMarker,
        projection: MapProjection,
    ) {
        val color = if (marker.source == LocationSource.STALE) STALE_GRAY else LOCATION_BLUE
        val accuracy = marker.accuracyM?.let { (it / projection.metersPerPixel).toFloat() } ?: 0f
        if (accuracy > dp(DOT_RADIUS_DP)) {
            drawCircle(0f, 0f, accuracy, fill.apply { this.color = alpha(color, 0.12f) })
            drawCircle(0f, 0f, accuracy, line(alpha(color, 0.4f), 1f))
        }
        marker.headingDeg?.let { drawHeading(it + projection.camera.rotation, marker.spreadDeg.toFloat(), color) }
        withTranslation(y = dp(1f)) { drawCircle(0f, 0f, dp(SHADOW_RADIUS_DP), shaded.apply { shader = shadow }) }
        when (marker.source) {
            LocationSource.SATELLITE, LocationSource.STALE -> drawDot(DOT_RADIUS_DP, color, 3f)
            LocationSource.NETWORK -> {
                drawDot(DOT_RADIUS_DP, color, 2f)
                drawCircle(0f, 0f, dp(DOT_RADIUS_DP - 4f), fill.apply { this.color = WHITE })
            }
        }
    }

    /** [screenDeg] 為方向在畫面上的角度, 朝上為 0 度, 順時針為正. */
    private fun Canvas.drawHeading(
        screenDeg: Float,
        spreadDeg: Float,
        color: Int,
    ) {
        // drawArc 的 0 度朝右.
        val start = screenDeg - 90f - spreadDeg / 2
        drawArc(headingBounds, start, spreadDeg, true, shaded.apply { shader = if (color == STALE_GRAY) grayHeading else blueHeading })
        val edge = line(alpha(color, 0.7f), 1.5f)
        for (degrees in floatArrayOf(start, start + spreadDeg)) {
            val radians = Math.toRadians(degrees.toDouble())
            drawLine(0f, 0f, (cos(radians) * dp(HEADING_RADIUS_DP)).toFloat(), (sin(radians) * dp(HEADING_RADIUS_DP)).toFloat(), edge)
        }
    }

    private fun Canvas.drawDot(
        radiusDp: Float,
        color: Int,
        ringDp: Float,
    ) {
        drawCircle(0f, 0f, dp(radiusDp + ringDp), fill.apply { this.color = WHITE })
        drawCircle(0f, 0f, dp(radiusDp), fill.apply { this.color = color })
    }

    /** 圖釘與其名稱佔用的範圍, 原點為尖端. 沒有名稱時為 null. */
    fun nameBounds(): Rectangle? {
        val name = marks.pinName ?: return null
        val text = namePaint()
        val half = maxOf(-text.ascent() + text.descent(), 0f) / 2 + dp(OUTLINE_DP)
        val centerY = (PIN_HOLE_Y - PIN_TIP) * pinScale
        return Rectangle(
            -(nameLeft() - dp(NAME_GAP_DP)).toDouble(),
            minOf(centerY - half, -dp(PIN_HEIGHT_DP)).toDouble(),
            (nameLeft() + text.measureText(name) + dp(OUTLINE_DP)).toDouble(),
            maxOf(centerY + half, 0f).toDouble(),
        )
    }

    private fun nameLeft() = PIN_HALF_WIDTH * pinScale + dp(NAME_GAP_DP)

    private fun namePaint() =
        namePaint.apply {
            textSize = nameSizePx
            typeface = Typeface.DEFAULT_BOLD
        }

    /** 名稱在圖釘頭部的右側. */
    private fun Canvas.drawName(name: String) {
        val text = namePaint()
        val baseline = (PIN_HOLE_Y - PIN_TIP) * pinScale - (text.ascent() + text.descent()) / 2
        text.style = Paint.Style.STROKE
        text.strokeJoin = Paint.Join.ROUND
        text.strokeWidth = dp(2 * OUTLINE_DP)
        text.color = WHITE
        drawText(name, nameLeft(), baseline, text)
        text.style = Paint.Style.FILL
        text.color = BLACK
        drawText(name, nameLeft(), baseline, text)
    }

    private fun Canvas.drawPin() {
        drawPath(pin, line(WHITE, 2 * OUTLINE_DP).apply { strokeJoin = Paint.Join.ROUND })
        drawPath(pin, fill.apply { color = PIN_GREEN })
        drawCircle(0f, (PIN_HOLE_Y - PIN_TIP) * pinScale, PIN_HOLE_RADIUS * pinScale, fill.apply { color = WHITE })
    }

    private fun Canvas.drawIdentified() {
        val radius = dp(IDENTIFIED_RADIUS_DP - IDENTIFIED_WIDTH_DP / 2)
        drawCircle(0f, 0f, radius, line(WHITE, IDENTIFIED_WIDTH_DP + 2 * OUTLINE_DP))
        drawCircle(0f, 0f, radius, line(BLACK, IDENTIFIED_WIDTH_DP))
    }

    /** 落在點或路線上時, 十字加粗並外加圓圈 (UX §5.6). */
    private fun Canvas.drawCrosshair(isOnPath: Boolean) {
        val width = if (isOnPath) CROSS_ON_PATH_WIDTH_DP else CROSS_WIDTH_DP
        if (isOnPath) drawCircle(0f, 0f, dp(CROSS_RING_RADIUS_DP), line(WHITE, CROSS_WIDTH_DP + 2 * OUTLINE_DP))
        drawCross(CROSS_GAP_DP / 2 - OUTLINE_DP, CROSS_GAP_DP / 2 + CROSS_ARM_DP + OUTLINE_DP, line(WHITE, width + 2 * OUTLINE_DP))
        if (isOnPath) drawCircle(0f, 0f, dp(CROSS_RING_RADIUS_DP), line(BLACK, CROSS_WIDTH_DP))
        drawCross(CROSS_GAP_DP / 2, CROSS_GAP_DP / 2 + CROSS_ARM_DP, line(BLACK, width))
    }

    private fun Canvas.drawCross(
        innerDp: Float,
        outerDp: Float,
        paint: Paint,
    ) {
        val inner = dp(innerDp)
        val outer = dp(outerDp)
        drawLine(inner, 0f, outer, 0f, paint)
        drawLine(-inner, 0f, -outer, 0f, paint)
        drawLine(0f, inner, 0f, outer, paint)
        drawLine(0f, -inner, 0f, -outer, paint)
    }

    private fun line(
        color: Int,
        widthDp: Float,
    ): Paint =
        line.apply {
            this.color = color
            strokeWidth = dp(widthDp)
        }

    private fun headingShader(color: Int) =
        RadialGradient(0f, 0f, dp(HEADING_RADIUS_DP), alpha(color, 0.6f), alpha(color, 0.15f), Shader.TileMode.CLAMP)

    private fun alpha(
        color: Int,
        fraction: Float,
    ): Int = ColorUtils.setAlphaComponent(color, (fraction * Color.alpha(WHITE)).toInt())

    private fun dp(value: Float): Float = value * density

    companion object {
        const val DOT_RADIUS_DP = 8f
        const val SHADOW_RADIUS_DP = 13f
        const val HEADING_RADIUS_DP = 48f
        const val PIN_HEIGHT_DP = 36f
        const val NAME_SIZE_SP = 12f
        const val NAME_GAP_DP = 4f
        const val IDENTIFIED_RADIUS_DP = 16f
        const val IDENTIFIED_WIDTH_DP = 3f
        const val CROSS_ARM_DP = 10f
        const val CROSS_WIDTH_DP = 2f
        const val CROSS_GAP_DP = 6f
        const val CROSS_ON_PATH_WIDTH_DP = 3f
        const val CROSS_RING_RADIUS_DP = 14f
    }
}
