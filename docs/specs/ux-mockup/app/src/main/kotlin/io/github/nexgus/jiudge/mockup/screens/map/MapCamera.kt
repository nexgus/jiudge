package io.github.nexgus.jiudge.mockup.screens.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import io.github.nexgus.jiudge.mockup.data.FakeMap
import io.github.nexgus.jiudge.mockup.data.MapPoint
import java.io.Serializable
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * 地圖的視角 (第一階段提供的共用介面, 地圖畫面與假地圖共用).
 *
 * @param center 畫面中央對應的假地圖座標 (公尺).
 * @param metersPerDp 比例: 每 dp 代表幾公尺. 1:25,000 約為 3.97.
 * @param bearingDeg 地圖的旋轉角度 (度): 畫面上方對應的方位角, 北方朝上為 0, 行進方向朝東時為 90.
 */
data class MapCamera(
    val center: MapPoint,
    val metersPerDp: Double,
    val bearingDeg: Float = 0f,
) : Serializable {
    /** 比例尺的分母 (1 dp 約為 0.15875 mm). */
    val scaleDenominator: Double get() = metersPerDp / 0.00015875

    companion object {
        /** 放大的極限 (約 1:3,150). */
        const val MIN_METERS_PER_DP = 0.5

        /** 縮小的極限 (約 1:75,000): 直式與橫式畫面皆不超出假地圖 12 km 見方的地形範圍. */
        const val MAX_METERS_PER_DP = 12.0

        /** 1:25,000 的比例 (PES §4.5, §7 的驗收條件). */
        const val METERS_PER_DP_1_25000 = 25_000 * 0.00015875

        /** 首次啟動: 置中於假地圖, 比例使直式與橫式畫面皆被地圖填滿 (相當於 PES §4.1 的台灣本島全圖). */
        val Initial = MapCamera(MapPoint(FakeMap.WIDTH_M / 2, FakeMap.HEIGHT_M / 2), 7.0)

        /**
         * 框住 [points] 的視角. [widthDp] 與 [heightDp] 為地圖可見區域的大小, [paddingDp] 為四周的留白.
         * 旋轉角度沿用 [bearingDeg].
         */
        fun framing(
            points: List<MapPoint>,
            widthDp: Float,
            heightDp: Float,
            paddingDp: Float = 48f,
            bearingDeg: Float = 0f,
        ): MapCamera {
            if (points.isEmpty()) return Initial
            val minX = points.minOf { it.x }
            val maxX = points.maxOf { it.x }
            val minY = points.minOf { it.y }
            val maxY = points.maxOf { it.y }
            val w = max(1f, widthDp - 2 * paddingDp)
            val h = max(1f, heightDp - 2 * paddingDp)
            val mpd = max((maxX - minX) / w, (maxY - minY) / h).coerceIn(MIN_METERS_PER_DP, MAX_METERS_PER_DP)
            return MapCamera(MapPoint((minX + maxX) / 2, (minY + maxY) / 2), mpd, bearingDeg)
        }
    }
}

/** 假地圖座標與畫面像素之間的換算. [size] 為地圖元件的大小 (像素), [density] 為每 dp 的像素數. */
class MapProjection(
    val camera: MapCamera,
    val size: IntSize,
    val density: Float,
) {
    /** 每公尺的像素數. */
    val pxPerMeter: Float get() = (density / camera.metersPerDp).toFloat()

    private val rad = Math.toRadians(camera.bearingDeg.toDouble())
    private val c = cos(rad)
    private val s = sin(rad)

    /** 假地圖座標 → 畫面像素. */
    fun toScreen(p: MapPoint): Offset {
        val dx = (p.x - camera.center.x) * pxPerMeter
        val dy = -(p.y - camera.center.y) * pxPerMeter
        val rx = dx * c + dy * s
        val ry = -dx * s + dy * c
        return Offset((size.width / 2f + rx).toFloat(), (size.height / 2f + ry).toFloat())
    }

    /** 畫面像素 → 假地圖座標. */
    fun toMap(o: Offset): MapPoint {
        val rx = o.x - size.width / 2.0
        val ry = o.y - size.height / 2.0
        val dx = rx * c - ry * s
        val dy = rx * s + ry * c
        return MapPoint(camera.center.x + dx / pxPerMeter, camera.center.y - dy / pxPerMeter)
    }

    /** 公尺 → 像素長度. */
    fun metersToPx(m: Double): Float = (m * pxPerMeter).toFloat()
}
