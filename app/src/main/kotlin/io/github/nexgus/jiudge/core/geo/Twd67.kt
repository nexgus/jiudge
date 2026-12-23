package io.github.nexgus.jiudge.core.geo

import org.mapsforge.core.model.LatLong
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * WGS84 與 TWD67 二度分帶的換算, 以七參數轉換基準. 高度一律取 0 m.
 *
 * 旋轉的符號依座標框架 (coordinate frame) 的慣例, 不可改為位置向量 (position vector) 的慣例;
 * 這組參數只在座標框架的慣例下與基本控制點的 TWD67 成果相符.
 */
object Twd67 {
    private val projection = TransverseMercator(Ellipsoid(a = 6_378_160.0, f = 1.0 / 298.25))

    private const val TX = 730.160
    private const val TY = 346.212
    private const val TZ = 472.186
    private const val SCALE = 1 + 18.2e-6
    private val rx = Math.toRadians(-7.968 / 3600)
    private val ry = Math.toRadians(-3.5498 / 3600)
    private val rz = Math.toRadians(-0.4063 / 3600)

    private const val LATITUDE_ITERATIONS = 5

    /** TWD67 只在本島與澎湖提供; 金門, 烏坵與馬祖沒有官方成果. */
    fun isAvailable(p: LatLong): Boolean = Twd97.centralMeridianOf(p) == 121 || Twd97.isInPenghu(p)

    /** [p] 的 TWD67 二度分帶座標; 不提供 TWD67 的地區為 null. */
    fun fromWgs84(p: LatLong): GridCoordinate? {
        if (!isAvailable(p)) return null
        val (x, y, z) = toGeocentric(p.latitude, p.longitude, Twd97.projection.ellipsoid)
        val (latitude, longitude) =
            toGeographic(
                TX + SCALE * (x - rz * y + ry * z),
                TY + SCALE * (rz * x + y - rx * z),
                TZ + SCALE * (-ry * x + rx * y + z),
                projection.ellipsoid,
            )
        return projection.forward(latitude, longitude, Twd97.centralMeridianOf(p))
    }

    /**
     * 依 [grid] 指定的中央經線換回 WGS84 經緯度; 數值超出投影可換算的範圍時為 null. 不檢查結果
     * 是否落在提供 TWD67 的地區, 由呼叫者以 [isAvailable] 判定.
     */
    fun toWgs84(grid: GridCoordinate): LatLong? {
        val (latitude67, longitude67) = projection.inverse(grid) ?: return null
        val (x67, y67, z67) = toGeocentric(latitude67, longitude67, projection.ellipsoid)
        val u = (x67 - TX) / SCALE
        val v = (y67 - TY) / SCALE
        val w = (z67 - TZ) / SCALE

        // 旋轉矩陣的反矩陣.
        val det = 1 + rx * rx + ry * ry + rz * rz
        val x = ((1 + rx * rx) * u + (rx * ry + rz) * v + (rx * rz - ry) * w) / det
        val y = ((rx * ry - rz) * u + (1 + ry * ry) * v + (ry * rz + rx) * w) / det
        val z = ((rx * rz + ry) * u + (ry * rz - rx) * v + (1 + rz * rz) * w) / det

        val (latitude, longitude) = toGeographic(x, y, z, Twd97.projection.ellipsoid)
        return latLongOrNull(latitude, longitude)
    }

    private fun toGeocentric(
        latitude: Double,
        longitude: Double,
        ellipsoid: Ellipsoid,
    ): Triple<Double, Double, Double> {
        val phi = Math.toRadians(latitude)
        val lambda = Math.toRadians(longitude)
        val n = ellipsoid.a / sqrt(1 - ellipsoid.e2 * sin(phi) * sin(phi))
        return Triple(n * cos(phi) * cos(lambda), n * cos(phi) * sin(lambda), n * (1 - ellipsoid.e2) * sin(phi))
    }

    private fun toGeographic(
        x: Double,
        y: Double,
        z: Double,
        ellipsoid: Ellipsoid,
    ): Pair<Double, Double> {
        val p = hypot(x, y)
        var phi = atan2(z, p * (1 - ellipsoid.e2))
        repeat(LATITUDE_ITERATIONS) {
            val n = ellipsoid.a / sqrt(1 - ellipsoid.e2 * sin(phi) * sin(phi))
            phi = atan2(z + ellipsoid.e2 * n * sin(phi), p)
        }
        return Math.toDegrees(phi) to Math.toDegrees(atan2(y, x))
    }
}
