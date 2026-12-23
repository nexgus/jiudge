package io.github.nexgus.jiudge.core.overlay

import io.github.nexgus.jiudge.core.map.MapProjection
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle
import kotlin.math.cos
import kotlin.math.sin

/**
 * 平面座標與畫面座標的換算. 平面座標的單位為全世界寬度的 1 / [worldSize].
 *
 * 換算分為兩步. 先旋轉與縮放, 其結果只在旋轉與縮放時改變, 標記的版面以此座標計算. 再平移 ([shiftX], [shiftY]) 到畫面.
 * 全程以 Double 計算, 因為放大時平面座標超出 Float 的精度.
 */
internal class ScreenFrame(
    projection: MapProjection,
    worldSize: Double,
) {
    /** 每單位的像素數. */
    val scale = worldPixels(projection) / worldSize
    private val cos = cos(Math.toRadians(projection.camera.rotation.toDouble())) * scale
    private val sin = sin(Math.toRadians(projection.camera.rotation.toDouble())) * scale
    private val width = projection.width.toDouble()
    private val height = projection.height.toDouble()
    val shiftX: Double
    val shiftY: Double

    init {
        val center = unitPoint(projection.camera.center)
        shiftX = width / 2 - turnedX(center.x * worldSize, center.y * worldSize)
        shiftY = height / 2 - turnedY(center.x * worldSize, center.y * worldSize)
    }

    /** 旋轉與縮放後, 平移之前的位置. */
    fun turnedX(
        x: Double,
        y: Double,
    ): Double = x * cos - y * sin

    fun turnedY(
        x: Double,
        y: Double,
    ): Double = x * sin + y * cos

    fun screenX(
        x: Double,
        y: Double,
    ): Float = (turnedX(x, y) + shiftX).toFloat()

    fun screenY(
        x: Double,
        y: Double,
    ): Float = (turnedY(x, y) + shiftY).toFloat()

    /** 畫面位置在平面上的座標. */
    fun planeAt(
        screenX: Double,
        screenY: Double,
    ): Point {
        val dx = screenX - shiftX
        val dy = screenY - shiftY
        val square = scale * scale
        return Point((dx * cos + dy * sin) / square, (dy * cos - dx * sin) / square)
    }

    /** 包住畫面與四周 [margin] 像素的平面範圍. */
    fun visibleArea(margin: Double): Rectangle =
        boundsOf(
            listOf(
                planeAt(-margin, -margin),
                planeAt(width + margin, -margin),
                planeAt(-margin, height + margin),
                planeAt(width + margin, height + margin),
            ),
        )

    /** 平面範圍 [area] 在畫面上的外接矩形. */
    fun screenBounds(area: Rectangle): Rectangle =
        boundsOf(
            listOf(area.left to area.top, area.right to area.top, area.left to area.bottom, area.right to area.bottom)
                .map { (x, y) -> Point(turnedX(x, y) + shiftX, turnedY(x, y) + shiftY) },
        )

    private fun boundsOf(points: List<Point>) =
        Rectangle(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
}
