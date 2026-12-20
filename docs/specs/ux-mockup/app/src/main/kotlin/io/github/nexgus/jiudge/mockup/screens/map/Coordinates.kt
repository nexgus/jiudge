package io.github.nexgus.jiudge.mockup.screens.map

import io.github.nexgus.jiudge.mockup.data.FakeMap
import io.github.nexgus.jiudge.mockup.data.MapPoint
import java.io.Serializable
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** WGS84 經緯度 (度). */
internal data class LatLon(
    val lat: Double,
    val lon: Double,
) : Serializable

/**
 * 座標的換算與辨識 (PES §4.4). 假地圖座標以 TWD97 二度分帶 (東經 121 度分帶) 的
 * 橫座標 [ORIGIN_E] + x, 縱座標 [ORIGIN_N] + y 對應到真實位置, 使 PES 表 4-5 的範例座標落在假地圖上.
 * TWD67 以常用的平移近似換算 (PES 要求誤差不超過 10 m, 空殼只用於呈現).
 */
internal object Coordinates {
    private const val ORIGIN_E = 273_000.0
    private const val ORIGIN_N = 2_663_000.0
    private const val TWD67_DE = -828.0
    private const val TWD67_DN = 207.0

    private const val A = 6_378_137.0
    private const val F = 1 / 298.257222101
    private const val K0 = 0.9999
    private const val FALSE_E = 250_000.0
    private val E2 = F * (2 - F)
    private val EP2 = E2 / (1 - E2)

    /** 二度分帶的中央經線: 澎湖, 金門, 馬祖為 119, 其餘為 121. */
    fun meridianOf(p: LatLon): Int = if (inOuterIslands(p)) 119 else 121

    private fun inOuterIslands(p: LatLon): Boolean =
        (p.lon in 119.25..119.75 && p.lat in 23.1..23.85) ||
            (p.lon in 118.1..118.5 && p.lat in 24.35..24.55) ||
            (p.lon in 119.85..120.55 && p.lat in 25.9..26.4)

    /** 地圖資料涵蓋範圍 (台灣本島與各離島) 的粗略判斷. */
    fun inCoverage(
        p: LatLon,
        meridian: Int,
    ): Boolean =
        if (meridian == 119) {
            inOuterIslands(p)
        } else {
            p.lon in 119.9..122.1 && p.lat in 21.85..25.35
        }

    fun toLatLon(p: MapPoint): LatLon = tmInverse(ORIGIN_E + p.x, ORIGIN_N + p.y, 121)

    fun toMapPoint(ll: LatLon): MapPoint {
        val (e, n) = tmForward(ll, 121)
        return MapPoint(e - ORIGIN_E, n - ORIGIN_N)
    }

    /** TWD97 二度分帶 (公尺). */
    fun twd97(
        ll: LatLon,
        meridian: Int = meridianOf(ll),
    ): Pair<Double, Double> = tmForward(ll, meridian)

    /** TWD67 二度分帶 (公尺). */
    fun twd67(
        ll: LatLon,
        meridian: Int = meridianOf(ll),
    ): Pair<Double, Double> {
        val (e, n) = tmForward(ll, meridian)
        return (e + TWD67_DE) to (n + TWD67_DN)
    }

    /** 鄰近的行政區; 只有假地圖涵蓋範圍內有資料 (與 SampleData 的地點一致). */
    fun district(p: MapPoint): String? {
        if (p.x < FakeMap.COVER_MIN_M || p.y < FakeMap.COVER_MIN_M || p.x > FakeMap.COVER_MAX_M || p.y > FakeMap.COVER_MAX_M) return null
        return if (p.x < 3500) "南投縣仁愛鄉" else "花蓮縣秀林鄉"
    }

    fun formatDecimal(ll: LatLon): String = String.format(Locale.US, "%.6f, %.6f", ll.lat, ll.lon)

    fun formatDm(ll: LatLon): String = "${dm(ll.lat, 'N', 'S')} ${dm(ll.lon, 'E', 'W')}"

    fun formatDms(ll: LatLon): String = "${dms(ll.lat, 'N', 'S')} ${dms(ll.lon, 'E', 'W')}"

    fun formatTm(en: Pair<Double, Double>): String =
        String.format(Locale.US, "E %,d  N %,d", en.first.roundToInt(), en.second.roundToInt())

    /** 二度分帶複製到剪貼簿的寫法: 不含千分位逗號與 E, N 的兩個整數 (PES §4.4). */
    fun copyTm(en: Pair<Double, Double>): String = "${en.first.roundToInt()} ${en.second.roundToInt()}"

    private fun dm(
        v: Double,
        pos: Char,
        neg: Char,
    ): String {
        val a = abs(v)
        var d = floor(a).toInt()
        var m = (a - d) * 60
        if (String.format(Locale.US, "%.4f", m) == "60.0000") {
            d += 1
            m = 0.0
        }
        return String.format(Locale.US, "%d°%07.4f'%c", d, m, if (v >= 0) pos else neg)
    }

    private fun dms(
        v: Double,
        pos: Char,
        neg: Char,
    ): String {
        val a = abs(v)
        var d = floor(a).toInt()
        val mAll = (a - d) * 60
        var m = floor(mAll).toInt()
        var s = (mAll - m) * 60
        if (String.format(Locale.US, "%.2f", s) == "60.00") {
            s = 0.0
            m += 1
        }
        if (m == 60) {
            m = 0
            d += 1
        }
        return String.format(Locale.US, "%d°%02d'%05.2f\"%c", d, m, s, if (v >= 0) pos else neg)
    }

    private fun tmForward(
        ll: LatLon,
        meridian: Int,
    ): Pair<Double, Double> {
        val phi = Math.toRadians(ll.lat)
        val lam = Math.toRadians(ll.lon - meridian)
        val n = A / sqrt(1 - E2 * sin(phi).pow(2))
        val t = tan(phi).pow(2)
        val c = EP2 * cos(phi).pow(2)
        val a = lam * cos(phi)
        val m = meridianArc(phi)
        val x =
            K0 * n * (a + (1 - t + c) * a.pow(3) / 6 + (5 - 18 * t + t * t + 72 * c - 58 * EP2) * a.pow(5) / 120) + FALSE_E
        val y =
            K0 * (
                m + n * tan(phi) * (
                    a * a / 2 + (5 - t + 9 * c + 4 * c * c) * a.pow(4) / 24 +
                        (61 - 58 * t + t * t + 600 * c - 330 * EP2) * a.pow(6) / 720
                )
            )
        return x to y
    }

    private fun meridianArc(phi: Double): Double {
        val e4 = E2 * E2
        val e6 = e4 * E2
        return A * (
            (1 - E2 / 4 - 3 * e4 / 64 - 5 * e6 / 256) * phi -
                (3 * E2 / 8 + 3 * e4 / 32 + 45 * e6 / 1024) * sin(2 * phi) +
                (15 * e4 / 256 + 45 * e6 / 1024) * sin(4 * phi) -
                (35 * e6 / 3072) * sin(6 * phi)
        )
    }

    private fun tmInverse(
        e: Double,
        nn: Double,
        meridian: Int,
    ): LatLon {
        val e4 = E2 * E2
        val e6 = e4 * E2
        val m = nn / K0
        val mu = m / (A * (1 - E2 / 4 - 3 * e4 / 64 - 5 * e6 / 256))
        val e1 = (1 - sqrt(1 - E2)) / (1 + sqrt(1 - E2))
        val phi1 =
            mu + (3 * e1 / 2 - 27 * e1.pow(3) / 32) * sin(2 * mu) +
                (21 * e1 * e1 / 16 - 55 * e1.pow(4) / 32) * sin(4 * mu) +
                (151 * e1.pow(3) / 96) * sin(6 * mu) + (1097 * e1.pow(4) / 512) * sin(8 * mu)
        val c1 = EP2 * cos(phi1).pow(2)
        val t1 = tan(phi1).pow(2)
        val n1 = A / sqrt(1 - E2 * sin(phi1).pow(2))
        val r1 = A * (1 - E2) / (1 - E2 * sin(phi1).pow(2)).pow(1.5)
        val d = (e - FALSE_E) / (n1 * K0)
        val phi =
            phi1 - (n1 * tan(phi1) / r1) * (
                d * d / 2 - (5 + 3 * t1 + 10 * c1 - 4 * c1 * c1 - 9 * EP2) * d.pow(4) / 24 +
                    (61 + 90 * t1 + 298 * c1 + 45 * t1 * t1 - 252 * EP2 - 3 * c1 * c1) * d.pow(6) / 720
            )
        val lam =
            (d - (1 + 2 * t1 + c1) * d.pow(3) / 6 + (5 - 2 * c1 + 28 * t1 - 3 * c1 * c1 + 8 * EP2 + 24 * t1 * t1) * d.pow(5) / 120) /
                cos(phi1)
        return LatLon(Math.toDegrees(phi), meridian + Math.toDegrees(lam))
    }

    private fun tmToLatLon(
        e: Double,
        n: Double,
        meridian: Int,
        twd67: Boolean,
    ): LatLon = if (twd67) tmInverse(e - TWD67_DE, n - TWD67_DN, meridian) else tmInverse(e, n, meridian)

    /**
     * 辨識搜尋輸入中的座標 (PES §4.4). 回傳落在地圖資料涵蓋範圍內的每一種解讀; 無法辨識為座標時回傳空清單.
     */
    fun parse(input: String): List<CoordResult> {
        val raw = input.trim().uppercase(Locale.US)
        if (raw.isEmpty()) return emptyList()
        if (raw.count { it == ',' } > 1) return emptyList()
        val cleaned = raw.map { if (it in "°'\"′″") ' ' else it }.joinToString("")
        if (cleaned.any { !(it.isDigit() || it == '.' || it == '-' || it == ',' || it == ' ' || it == 'N' || it == 'E') }) return emptyList()
        val groups =
            if (cleaned.contains(',')) {
                cleaned.split(',').map { numbers(it) ?: return emptyList() }
            } else {
                val all = numbers(cleaned) ?: return emptyList()
                if (all.size % 2 != 0 || all.isEmpty()) return emptyList()
                listOf(all.subList(0, all.size / 2).toList(), all.subList(all.size / 2, all.size).toList())
            }
        if (groups.size != 2 || groups[0].size != groups[1].size || groups[0].isEmpty()) return emptyList()
        val a = groups[0]
        val b = groups[1]
        return when (a.size) {
            1 -> {
                val x = a[0]
                val y = b[0]
                val integers = !x.contains('.') && !y.contains('.')
                val xv = x.toDoubleOrNull() ?: return emptyList()
                val yv = y.toDoubleOrNull() ?: return emptyList()
                if (integers && xv >= 10_000 && yv >= 100_000) {
                    val out = ArrayList<CoordResult>()
                    for (twd67 in listOf(false, true)) {
                        for (mer in listOf(121, 119)) {
                            val ll = tmToLatLon(xv, yv, mer, twd67)
                            if (inCoverage(ll, mer)) {
                                out += CoordResult(if (twd67) MapStrings.BASIS_TWD67 else MapStrings.BASIS_TWD97, mer, ll)
                            }
                        }
                    }
                    out
                } else {
                    wgs(xv, yv)
                }
            }
            2 -> {
                val lat = dmToDeg(a[0], a[1]) ?: return emptyList()
                val lon = dmToDeg(b[0], b[1]) ?: return emptyList()
                wgs(lat, lon)
            }
            3 -> {
                val lat = dmsToDeg(a[0], a[1], a[2]) ?: return emptyList()
                val lon = dmsToDeg(b[0], b[1], b[2]) ?: return emptyList()
                wgs(lat, lon)
            }
            else -> emptyList()
        }
    }

    private fun wgs(
        lat: Double,
        lon: Double,
    ): List<CoordResult> {
        if (abs(lat) > 90 || abs(lon) > 180) return emptyList()
        val ll = LatLon(lat, lon)
        val mer = meridianOf(ll)
        return if (inCoverage(ll, mer)) listOf(CoordResult(MapStrings.BASIS_WGS84, null, ll)) else emptyList()
    }

    /** 以空白分隔的數字; 含 N, E 以外的字元或格式不符時為 null. */
    private fun numbers(s: String): List<String>? {
        val tokens = s.replace('N', ' ').replace('E', ' ').trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.any { !it.matches(Regex("-?\\d+(\\.\\d+)?")) }) return null
        return tokens
    }

    private fun dmToDeg(
        d: String,
        m: String,
    ): Double? {
        val dv = d.toDoubleOrNull() ?: return null
        val mv = m.toDoubleOrNull() ?: return null
        if (d.contains('.') || mv < 0 || mv >= 60) return null
        return dv + mv / 60
    }

    private fun dmsToDeg(
        d: String,
        m: String,
        s: String,
    ): Double? {
        val dv = d.toDoubleOrNull() ?: return null
        val mv = m.toDoubleOrNull() ?: return null
        val sv = s.toDoubleOrNull() ?: return null
        if (d.contains('.') || m.contains('.') || mv >= 60 || sv >= 60) return null
        return dv + mv / 60 + sv / 3600
    }

    /** 由 [from] 看 [to] 的方位 (八方位, PES 表 11-9 的 {方位}). */
    fun direction(
        from: MapPoint,
        to: MapPoint,
    ): String {
        val deg = (Math.toDegrees(atan2(to.x - from.x, to.y - from.y)) + 360) % 360
        val idx = ((deg + 22.5) / 45).toInt() % 8
        return MapStrings.DIRECTIONS[idx]
    }
}

/**
 * 搜尋輸入的一種座標解讀 (PES §4.4, §4.5).
 *
 * @param basis 基準: WGS84, TWD97 或 TWD67.
 * @param meridian 二度分帶的中央經線; WGS84 為 null.
 */
internal data class CoordResult(
    val basis: String,
    val meridian: Int?,
    val latLon: LatLon,
) : Serializable {
    val at: MapPoint get() = Coordinates.toMapPoint(latLon)

    /** 該基準的座標寫法. */
    val text: String
        get() =
            when (basis) {
                MapStrings.BASIS_TWD97 -> Coordinates.formatTm(Coordinates.twd97(latLon, meridian ?: 121))
                MapStrings.BASIS_TWD67 -> Coordinates.formatTm(Coordinates.twd67(latLon, meridian ?: 121))
                else -> Coordinates.formatDecimal(latLon)
            }

    /** 基準與分帶. */
    val basisText: String get() = if (meridian == null) basis else "$basis　${MapStrings.zone(meridian)}"
}

/** 一個點的五種格式座標 (PES 表 4-5): 顯示的文字與複製的文字. */
internal data class CoordRow(
    val label: String,
    val zone: String?,
    val display: String,
    val copy: String,
)

internal fun coordRows(p: MapPoint): List<CoordRow> {
    val ll = Coordinates.toLatLon(p)
    val mer = Coordinates.meridianOf(ll)
    val t97 = Coordinates.twd97(ll, mer)
    val t67 = Coordinates.twd67(ll, mer)
    val dm = Coordinates.formatDm(ll)
    val dms = Coordinates.formatDms(ll)
    return listOf(
        CoordRow(MapStrings.FMT_WGS84_DEC, null, Coordinates.formatDecimal(ll), Coordinates.formatDecimal(ll)),
        CoordRow(MapStrings.FMT_WGS84_DM, null, dm, dm),
        CoordRow(MapStrings.FMT_WGS84_DMS, null, dms, dms),
        CoordRow(MapStrings.FMT_TWD97, MapStrings.zone(mer), Coordinates.formatTm(t97), Coordinates.copyTm(t97)),
        CoordRow(MapStrings.FMT_TWD67, MapStrings.zone(mer), Coordinates.formatTm(t67), Coordinates.copyTm(t67)),
    )
}
