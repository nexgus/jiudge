package io.github.nexgus.jiudge.service.video

import kotlin.math.PI
import kotlin.math.tan

/** 垂直視野 (PIS §5.12.2). */
private const val FIELD_OF_VIEW = 38 * PI / 180

/** 畫面上的一點. [depth] 為沿視線方向與鏡頭的距離, 不大於 0 時在鏡頭之後. */
internal data class ScreenPoint(
    val x: Double,
    val y: Double,
    val depth: Double,
)

/** 位於 [eye], 朝向 [target] 的鏡頭. 兩者不得位於同一條鉛直線上. */
internal class Camera(
    val eye: Vec3,
    val target: Vec3,
) {
    val forward: Vec3 = (target - eye).normalized()

    /** 畫面的右方, 為水平方向. */
    val right: Vec3 = (forward cross UP).normalized()

    /** 畫面的上方. */
    val up: Vec3 = right cross forward

    val distance: Double get() = (eye - target).length

    fun project(p: Vec3): ScreenPoint {
        val v = p - eye
        val depth = v dot forward
        return ScreenPoint(
            x = ((v dot right) / depth * SCALE_X * 0.5 + 0.5) * VideoFrame.WIDTH,
            y = (0.5 - (v dot up) / depth * SCALE_Y * 0.5) * VideoFrame.HEIGHT,
            depth = depth,
        )
    }

    /** OpenGL 的投影矩陣, 以欄為主的順序存放. */
    fun matrix(
        near: Double,
        far: Double,
    ): FloatArray {
        val q = 1 / (near - far)
        val a = (far + near) * q
        val b = 2 * far * near * q
        val back = forward * -1.0
        val moved = Vec3(-(right dot eye), -(up dot eye), -(back dot eye))

        fun column(
            x: Double,
            y: Double,
            z: Double,
            w: Double,
        ) = floatArrayOf((x * SCALE_X).toFloat(), (y * SCALE_Y).toFloat(), (z * a + w * b).toFloat(), (-z).toFloat())
        return column(right.x, up.x, back.x, 0.0) +
            column(right.y, up.y, back.y, 0.0) +
            column(right.z, up.z, back.z, 0.0) +
            column(moved.x, moved.y, moved.z, 1.0)
    }

    companion object {
        private val UP = Vec3(0.0, 1.0, 0.0)

        /** 深度為 1 處, 畫面高度的一半對應的長度的倒數. */
        val SCALE_Y = 1 / tan(FIELD_OF_VIEW / 2)
        val SCALE_X = SCALE_Y * VideoFrame.HEIGHT / VideoFrame.WIDTH

        /** 與鏡頭相距 1 公尺處, 畫面上一個像素對應的長度. */
        val METERS_PER_PIXEL = 2 / SCALE_Y / VideoFrame.HEIGHT
    }
}
