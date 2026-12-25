package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.geo.GeoMath
import org.mapsforge.core.model.LatLong
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sqrt

/** 影片的畫面 (PIS §5.12). */
internal object VideoFrame {
    const val WIDTH = 1080
    const val HEIGHT = 1920
    const val FPS = 30
}

/** 3D 地形的高度相對於實際海拔的倍數 (PIS §5.12.3). */
internal const val HEIGHT_SCALE = 1.5

/** 畫面上的矩形範圍, 單位為像素. */
internal data class Area(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double,
) {
    val width: Double get() = right - left
    val height: Double get() = bottom - top

    /** 與 [other] 重疊的面積. */
    fun overlap(other: Area): Double =
        maxOf(0.0, minOf(right, other.right) - maxOf(left, other.left)) *
            maxOf(0.0, minOf(bottom, other.bottom) - maxOf(top, other.top))

    fun intersects(other: Area): Boolean = left < other.right && right > other.left && top < other.bottom && bottom > other.top
}

/** 3D 空間的一點或向量. x 向東, y 向上, z 向南, 單位為公尺, y 為放大後的高度. */
internal data class Vec3(
    val x: Double,
    val y: Double,
    val z: Double,
) {
    val length: Double get() = sqrt(x * x + y * y + z * z)

    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)

    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)

    operator fun times(k: Double) = Vec3(x * k, y * k, z * k)

    infix fun dot(o: Vec3): Double = x * o.x + y * o.y + z * o.z

    infix fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)

    fun normalized(): Vec3 = times(1 / length)
}

/** [a] 與 [b] 之間比例 [t] 處的點. */
internal fun lerp(
    a: Vec3,
    b: Vec3,
    t: Double,
): Vec3 = a + (b - a) * t

internal fun lerp(
    a: Double,
    b: Double,
    t: Double,
): Double = a + (b - a) * t

/** 0 至 1 之間兩端緩和的內插, 超出者取端點. */
internal fun smoothStep(v: Double): Double {
    val t = v.coerceIn(0.0, 1.0)
    return t * t * (3 - 2 * t)
}

/** 四捨五入, 0.5 一律進位. */
internal fun roundUp(v: Double): Long = floor(v + 0.5).toLong()

/** 以標準差 [sigma] 點的高斯視窗平滑. 視窗超出兩端的部分不計入平均. */
internal fun gaussianSmooth(
    values: DoubleArray,
    sigma: Double,
): DoubleArray {
    val radius = ceil(sigma * 3).toInt()
    val weights =
        DoubleArray(2 * radius + 1) {
            val k = it - radius
            exp(-k * k / (2 * sigma * sigma))
        }
    return DoubleArray(values.size) { i ->
        var sum = 0.0
        var total = 0.0
        for (j in maxOf(0, i - radius)..minOf(values.lastIndex, i + radius)) {
            val weight = weights[j - i + radius]
            sum += values[j] * weight
            total += weight
        }
        sum / total
    }
}

/** 以 [center] 為原點的局部平面. 經緯度與平面座標為線性的關係. */
internal class LocalPlane(
    val center: LatLong,
) {
    /** 經度 1 度的長度. */
    val metersPerLongitude: Double

    /** 緯度 1 度的長度. */
    val metersPerLatitude: Double

    init {
        val frame = GeoMath.LocalFrame(center)
        metersPerLongitude = frame.x(LatLong(center.latitude, center.longitude + PROBE_DEG)) / PROBE_DEG
        metersPerLatitude = frame.y(LatLong(center.latitude + PROBE_DEG, center.longitude)) / PROBE_DEG
    }

    fun x(longitude: Double): Double = (longitude - center.longitude) * metersPerLongitude

    fun z(latitude: Double): Double = (center.latitude - latitude) * metersPerLatitude

    fun latLong(
        x: Double,
        z: Double,
    ) = LatLong(center.latitude - z / metersPerLatitude, center.longitude + x / metersPerLongitude)

    private companion object {
        const val PROBE_DEG = 0.5
    }
}
