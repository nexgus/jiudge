package io.github.nexgus.jiudge.core.map

import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle
import org.mapsforge.core.util.LatLongUtils
import org.mapsforge.core.util.MercatorProjection
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * 地圖的位置.
 *
 * @property center 地圖檢視中央的位置.
 * @property zoom 縮放, 可為小數.
 * @property rotation 地圖在畫面上順時針轉過的角度, 0 為北方朝上.
 */
data class MapCamera(
    val center: LatLong,
    val zoom: Double,
    val rotation: Float = 0f,
)

/**
 * [camera] 的地圖在 [width] x [height] 像素的檢視中, 經緯度與畫面座標的換算, 已計入旋轉與縮放的小數部分.
 *
 * @property tileSize 縮放為整數時圖磚的邊長 (像素).
 */
class MapProjection(
    val camera: MapCamera,
    val width: Int,
    val height: Int,
    val tileSize: Int,
) {
    private val worldSize = tileSize * 2.0.pow(camera.zoom)
    private val centerX = worldX(camera.center.longitude)
    private val centerY = worldY(camera.center.latitude)
    private val cos = cos(Math.toRadians(camera.rotation.toDouble()))
    private val sin = sin(Math.toRadians(camera.rotation.toDouble()))

    /** 畫面中央的緯度上, 每像素的地面距離 (PIS §5.9). */
    val metersPerPixel: Double
        get() = cos(Math.toRadians(camera.center.latitude)) * 2 * PI * LatLongUtils.EQUATORIAL_RADIUS / worldSize

    /** 包住整個檢視的經緯度範圍. */
    val bounds: BoundingBox
        get() {
            val right = width.toDouble()
            val bottom = height.toDouble()
            return BoundingBox(listOf(toLatLong(0.0, 0.0), toLatLong(right, 0.0), toLatLong(0.0, bottom), toLatLong(right, bottom)))
        }

    fun toScreen(at: LatLong): Point {
        val dx = (worldX(at.longitude) - centerX) * worldSize
        val dy = (worldY(at.latitude) - centerY) * worldSize
        return Point(width / 2.0 + dx * cos - dy * sin, height / 2.0 + dx * sin + dy * cos)
    }

    fun toLatLong(
        x: Double,
        y: Double,
    ): LatLong {
        val dx = x - width / 2.0
        val dy = y - height / 2.0
        return latLong(
            centerX + (dx * cos + dy * sin) / worldSize,
            centerY + (dy * cos - dx * sin) / worldSize,
        )
    }

    /** 使 [at] 位於畫面座標 ([x], [y]) 的地圖位置. */
    fun cameraWith(
        at: LatLong,
        x: Double,
        y: Double,
        zoom: Double = camera.zoom,
        rotation: Float = camera.rotation,
    ): MapCamera {
        // 以 at 為中央的地圖中, 畫面中央相對於 (x, y) 之處即為新的中央.
        val centered = MapProjection(MapCamera(at, zoom, rotation), width, height, tileSize)
        return MapCamera(centered.toLatLong(width - x, height - y), zoom, rotation)
    }

    /**
     * 角度不變, 把 [points] 的外接矩形放進畫面上的 [area], 四周各留 [margin] 像素的最大縮放, 不大於 [maxZoom].
     * 沒有任何點時為 null.
     *
     * @param endRoom 最後一點的右側另須留出的寬度, 像素. 只有一個位置時不留.
     */
    fun cameraFitting(
        points: List<LatLong>,
        area: Rectangle,
        margin: Double,
        maxZoom: Double,
        endRoom: Double = 0.0,
    ): MapCamera? {
        if (points.isEmpty()) return null
        // 旋轉後的外接矩形, 單位為目前縮放的像素.
        val onScreen = points.map(::toScreen)
        val left = onScreen.minOf { it.x }
        val right = onScreen.maxOf { it.x }
        val top = onScreen.minOf { it.y }
        val bottom = onScreen.maxOf { it.y }
        val end = onScreen.last().x
        val room = if (right > left || bottom > top) endRoom else 0.0
        // 可見區域小於兩側的邊距時, 仍以 1 像素計算而得到有限的縮放.
        val width = area.width - 2 * margin
        val scale =
            minOf(
                width.coerceAtLeast(1.0) / (right - left),
                (width - room).coerceAtLeast(1.0) / (end - left),
                (area.height - 2 * margin).coerceAtLeast(1.0) / (bottom - top),
            )
        val zoom = minOf(camera.zoom + log2(scale), maxZoom)
        val rightWithRoom = maxOf(right, end + room / 2.0.pow(zoom - camera.zoom))
        return cameraWith(toLatLong((left + rightWithRoom) / 2, (top + bottom) / 2), area.centerX, area.centerY, zoom = zoom)
    }

    private companion object {
        /** 麥卡托投影的平面座標, 全世界為 0 至 1. */
        fun worldX(longitude: Double): Double = (longitude + 180) / 360

        fun worldY(latitude: Double): Double {
            val s = sin(Math.toRadians(latitude.coerceIn(MercatorProjection.LATITUDE_MIN, MercatorProjection.LATITUDE_MAX)))
            return 0.5 - ln((1 + s) / (1 - s)) / (4 * PI)
        }

        fun latLong(
            x: Double,
            y: Double,
        ): LatLong =
            LatLong(
                Math.toDegrees(asin(tanh((0.5 - y.coerceIn(0.0, 1.0)) * 2 * PI))),
                x.coerceIn(0.0, 1.0) * 360 - 180,
            )
    }
}

/**
 * [from] 至 [to] 之間比例 [fraction] 處的地圖位置. [anchor] 在畫面上沿直線移動, 兩端的位置相同時全程不動,
 * 旋轉取較短的方向.
 */
internal fun interpolateCamera(
    from: MapProjection,
    to: MapProjection,
    anchor: LatLong,
    fraction: Double,
): MapCamera {
    val start = from.toScreen(anchor)
    val end = to.toScreen(anchor)
    return to.cameraWith(
        anchor,
        start.x + (end.x - start.x) * fraction,
        start.y + (end.y - start.y) * fraction,
        from.camera.zoom + (to.camera.zoom - from.camera.zoom) * fraction,
        normalizeDegrees(from.camera.rotation + turn(from.camera.rotation, to.camera.rotation) * fraction.toFloat()),
    )
}

/** 由 [from] 轉到 [to] 的角度, -180 至 180. */
internal fun turn(
    from: Float,
    to: Float,
): Float = normalizeDegrees(to - from + 180) - 180

/** 0 (含) 至 360 度之間的同一角度. */
internal fun normalizeDegrees(degrees: Float): Float = ((degrees % 360) + 360) % 360
