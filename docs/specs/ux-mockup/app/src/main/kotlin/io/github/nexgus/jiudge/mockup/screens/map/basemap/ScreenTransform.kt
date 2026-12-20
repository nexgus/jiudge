package io.github.nexgus.jiudge.mockup.screens.map.basemap

import android.graphics.Matrix
import io.github.nexgus.jiudge.mockup.screens.map.MapProjection
import kotlin.math.cos
import kotlin.math.sin

/**
 * [MapProjection.toScreen] 的快速版本: 以座標分量換算, 不配置 MapPoint 物件, 供每幀換算大量的點.
 * 公式與 [MapProjection] 相同, 兩者的結果一致.
 */
internal class ScreenTransform(
    proj: MapProjection,
) {
    private val cx = proj.camera.center.x
    private val cy = proj.camera.center.y

    /** 每公尺的像素數. */
    val ppm: Double = proj.pxPerMeter.toDouble()
    private val bearing = proj.camera.bearingDeg
    private val c = cos(Math.toRadians(bearing.toDouble()))
    private val s = sin(Math.toRadians(bearing.toDouble()))
    private val w2 = proj.size.width / 2.0
    private val h2 = proj.size.height / 2.0

    fun x(
        mx: Double,
        my: Double,
    ): Float {
        val dx = (mx - cx) * ppm
        val dy = -(my - cy) * ppm
        return (w2 + dx * c + dy * s).toFloat()
    }

    fun y(
        mx: Double,
        my: Double,
    ): Float {
        val dx = (mx - cx) * ppm
        val dy = -(my - cy) * ppm
        return (h2 - dx * s + dy * c).toFloat()
    }

    /** 地圖上的方向 (由東起逆時針, 度) 換算為畫面上的角度 (由右起順時針, 度). */
    fun screenAngle(mapAngleDeg: Double): Float = (-mapAngleDeg - bearing).toFloat()

    /** 把地圖公尺座標轉為畫面像素的矩陣, 寫入 [m]. */
    fun toMatrix(m: Matrix) {
        m.reset()
        m.setTranslate(w2.toFloat(), h2.toFloat())
        m.preRotate(-bearing)
        m.preScale(ppm.toFloat(), -ppm.toFloat())
        m.preTranslate(-cx.toFloat(), -cy.toFloat())
    }
}
