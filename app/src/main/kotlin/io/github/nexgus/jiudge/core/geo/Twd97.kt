package io.github.nexgus.jiudge.core.geo

import org.mapsforge.core.model.LatLong
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * 二度分帶座標, 單位 m.
 *
 * @property centralMeridianDeg 分帶的中央經線, 本島為 121, 澎湖, 金門, 烏坵與馬祖為 119.
 */
data class GridCoordinate(
    val easting: Double,
    val northing: Double,
    val centralMeridianDeg: Int,
)

/**
 * WGS84 與 TWD97 二度分帶的換算. TWD97 以 GRS80 為橢球, 在本 App 的精度下與 WGS84 視為相同,
 * 不做基準轉換.
 *
 * 119 度與 121 度兩帶的經度範圍重疊 (馬祖東引在 120.5 度, 比本島西岸更東), 不能以單一經度界線
 * 判定, 因此以離島的範圍框判定.
 */
object Twd97 {
    internal val projection = TransverseMercator(Ellipsoid(a = 6_378_137.0, f = 1.0 / 298.257222101))

    // 範圍框涵蓋島嶼外緣, 另留約 5 km 給海岸線, 堤防與定位誤差.
    private val kinmen = LatLonBox(24.30..24.60, 118.15..118.55)
    private val wuqiu = LatLonBox(24.94..25.05, 119.40..119.51)
    private val penghu = LatLonBox(23.13..23.84, 119.25..119.76)
    private val matsu = LatLonBox(25.91..26.43, 119.88..120.55)
    private val zone119Boxes = listOf(kinmen, wuqiu, penghu, matsu)

    /** [p] 所用分帶的中央經線, 119 或 121. */
    fun centralMeridianOf(p: LatLong): Int = if (zone119Boxes.any { p in it }) 119 else 121

    internal fun isInPenghu(p: LatLong): Boolean = p in penghu

    fun fromWgs84(p: LatLong): GridCoordinate = projection.forward(p.latitude, p.longitude, centralMeridianOf(p))

    /** 依 [grid] 指定的中央經線換回經緯度; 數值超出投影可換算的範圍時為 null. */
    fun toWgs84(grid: GridCoordinate): LatLong? = projection.inverse(grid)?.let { (lat, lon) -> latLongOrNull(lat, lon) }
}

private class LatLonBox(
    private val latRange: ClosedFloatingPointRange<Double>,
    private val lonRange: ClosedFloatingPointRange<Double>,
) {
    operator fun contains(p: LatLong): Boolean = p.latitude in latRange && p.longitude in lonRange
}

/** [LatLong] 的建構子對超出範圍的值拋出例外, 換算與輸入所得的值須先經此檢查. */
internal fun latLongOrNull(
    latitude: Double,
    longitude: Double,
): LatLong? = if (latitude in -90.0..90.0 && longitude in -180.0..180.0) LatLong(latitude, longitude) else null

internal class Ellipsoid(
    val a: Double,
    f: Double,
) {
    val e2 = f * (2 - f)
}

/** 二度分帶的橫麥卡托投影, 尺度 0.9999, 東偏 250,000 m, 北偏 0 m. */
internal class TransverseMercator(
    val ellipsoid: Ellipsoid,
) {
    private val a = ellipsoid.a
    private val e2 = ellipsoid.e2
    private val ep2 = e2 / (1 - e2)

    // 子午線弧長級數的係數.
    private val m0 = 1 - e2 / 4 - 3 * e2 * e2 / 64 - 5 * e2 * e2 * e2 / 256
    private val m2 = 3 * e2 / 8 + 3 * e2 * e2 / 32 + 45 * e2 * e2 * e2 / 1024
    private val m4 = 15 * e2 * e2 / 256 + 45 * e2 * e2 * e2 / 1024
    private val m6 = 35 * e2 * e2 * e2 / 3072

    fun forward(
        latitude: Double,
        longitude: Double,
        centralMeridianDeg: Int,
    ): GridCoordinate {
        val phi = Math.toRadians(latitude)
        val sinPhi = sin(phi)
        val cosPhi = cos(phi)
        val tanPhi = tan(phi)

        val n = a / sqrt(1 - e2 * sinPhi * sinPhi)
        val t = tanPhi * tanPhi
        val c = ep2 * cosPhi * cosPhi
        val a1 = Math.toRadians(longitude - centralMeridianDeg) * cosPhi
        val m = a * (m0 * phi - m2 * sin(2 * phi) + m4 * sin(4 * phi) - m6 * sin(6 * phi))

        val easting =
            FALSE_EASTING +
                K0 * n * (
                    a1 +
                        (1 - t + c) * a1.pow(3) / 6 +
                        (5 - 18 * t + t * t + 72 * c - 58 * ep2) * a1.pow(5) / 120
                )
        val northing =
            K0 * (
                m +
                    n * tanPhi * (
                        a1 * a1 / 2 +
                            (5 - t + 9 * c + 4 * c * c) * a1.pow(4) / 24 +
                            (61 - 58 * t + t * t + 600 * c - 330 * ep2) * a1.pow(6) / 720
                    )
            )
        return GridCoordinate(easting, northing, centralMeridianDeg)
    }

    /**
     * 反算為 (緯度, 經度). 級數只在中央經線附近成立, 因此以正算驗證結果, 不能還原到 [grid] 時為 null.
     */
    fun inverse(grid: GridCoordinate): Pair<Double, Double>? {
        val mu = grid.northing / K0 / (a * m0)
        val e1 = (1 - sqrt(1 - e2)) / (1 + sqrt(1 - e2))
        val phi1 =
            mu +
                (3 * e1 / 2 - 27 * e1.pow(3) / 32) * sin(2 * mu) +
                (21 * e1 * e1 / 16 - 55 * e1.pow(4) / 32) * sin(4 * mu) +
                (151 * e1.pow(3) / 96) * sin(6 * mu) +
                (1097 * e1.pow(4) / 512) * sin(8 * mu)
        val sinPhi = sin(phi1)
        val cosPhi = cos(phi1)
        val tanPhi = tan(phi1)
        val n1 = a / sqrt(1 - e2 * sinPhi * sinPhi)
        val t1 = tanPhi * tanPhi
        val c1 = ep2 * cosPhi * cosPhi
        val r1 = a * (1 - e2) / (1 - e2 * sinPhi * sinPhi).pow(1.5)
        val d = (grid.easting - FALSE_EASTING) / (n1 * K0)

        val latitude =
            Math.toDegrees(
                phi1 -
                    (n1 * tanPhi / r1) * (
                        d * d / 2 -
                            (5 + 3 * t1 + 10 * c1 - 4 * c1 * c1 - 9 * ep2) * d.pow(4) / 24 +
                            (61 + 90 * t1 + 298 * c1 + 45 * t1 * t1 - 252 * ep2 - 3 * c1 * c1) * d.pow(6) / 720
                    ),
            )
        val longitude =
            grid.centralMeridianDeg +
                Math.toDegrees(
                    (
                        d -
                            (1 + 2 * t1 + c1) * d.pow(3) / 6 +
                            (5 - 2 * c1 + 28 * t1 - 3 * c1 * c1 + 8 * ep2 + 24 * t1 * t1) * d.pow(5) / 120
                    ) / cosPhi,
                )
        if (abs(latitude) > 90 || abs(longitude) > 180) return null

        val back = forward(latitude, longitude, grid.centralMeridianDeg)
        val error = hypot(back.easting - grid.easting, back.northing - grid.northing)
        return if (error <= INVERSE_TOLERANCE_M) latitude to longitude else null
    }

    private companion object {
        const val K0 = 0.9999
        const val FALSE_EASTING = 250_000.0
        const val INVERSE_TOLERANCE_M = 1.0
    }
}
