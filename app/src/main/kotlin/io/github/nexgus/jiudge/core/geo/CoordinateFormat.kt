package io.github.nexgus.jiudge.core.geo

import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** PES 表 4-5 的五種座標格式, 依表列順序. */
enum class CoordFormat {
    DECIMAL,
    DEGREE_MINUTE,
    DEGREE_MINUTE_SECOND,
    TWD97,
    TWD67,
}

/**
 * 一段輸入文字的一種解讀.
 *
 * @property centralMeridianDeg 二度分帶的中央經線; WGS84 的三種格式為 null.
 */
data class CoordinateReading(
    val point: LatLong,
    val format: CoordFormat,
    val centralMeridianDeg: Int?,
)

object CoordinateFormat {
    private const val SEPARATOR = """(?:\s*,\s*|\s+)"""
    private const val DEGREE_MARK = """(?:\s*°\s*|\s+)"""
    private const val MINUTE_MARK = """(?:\s*'\s*|\s+)"""
    private const val DECIMAL_NUMBER = """[0-9]+(?:\.[0-9]+)?"""

    private val decimalPattern = geographicPattern("""($DECIMAL_NUMBER)(?:\s*°)?""")
    private val degreeMinutePattern =
        geographicPattern("""([0-9]{1,3})$DEGREE_MARK($DECIMAL_NUMBER)(?:\s*')?""")
    private val degreeMinuteSecondPattern =
        geographicPattern("""([0-9]{1,3})$DEGREE_MARK([0-9]{1,2})$MINUTE_MARK($DECIMAL_NUMBER)(?:\s*")?""")
    private val gridPattern = Regex("""(?:[Ee]\s*)?([0-9]{1,8})$SEPARATOR(?:[Nn]\s*)?([0-9]{1,8})""")

    /**
     * [text] 的全部解讀 (PES §4.4), 依 TWD97, TWD67 的順序, 各以 121 度的分帶在前. 二度分帶的數字依 TWD97 與 TWD67, 兩種分帶分別換算, 只保留落在
     * [coverage] (底圖的範圍) 之內的結果; WGS84 的三種格式只有一種解讀, 不受 [coverage] 限制.
     * 無法辨識為座標時為空清單.
     */
    fun parse(
        text: String,
        coverage: BoundingBox,
    ): List<CoordinateReading> {
        val input = normalize(text)
        parseGeographic(input)?.let { return listOf(it) }
        return gridReadings(input).filter { coverage.contains(it.point) }
    }

    /** [p] 以 [format] 顯示的文字; 不提供 TWD67 的地區, TWD67 為 null. */
    fun format(
        p: LatLong,
        format: CoordFormat,
    ): String? =
        when (format) {
            CoordFormat.DECIMAL -> String.format(Locale.ROOT, "%.6f, %.6f", p.latitude, p.longitude)
            CoordFormat.DEGREE_MINUTE -> "${degreeMinute(p.latitude, 'N', 'S')} ${degreeMinute(p.longitude, 'E', 'W')}"
            CoordFormat.DEGREE_MINUTE_SECOND ->
                "${degreeMinuteSecond(p.latitude, 'N', 'S')} ${degreeMinuteSecond(p.longitude, 'E', 'W')}"
            CoordFormat.TWD97 -> gridText(Twd97.fromWgs84(p))
            CoordFormat.TWD67 -> Twd67.fromWgs84(p)?.let(::gridText)
        }

    /**
     * 複製到剪貼簿的文字, 可以直接貼回搜尋的輸入欄. 二度分帶為不含千分位逗號與 E, N 的兩個整數,
     * 其餘格式與 [format] 相同.
     */
    fun copyText(
        p: LatLong,
        format: CoordFormat,
    ): String? =
        when (format) {
            CoordFormat.TWD97 -> plainGridText(Twd97.fromWgs84(p))
            CoordFormat.TWD67 -> Twd67.fromWgs84(p)?.let(::plainGridText)
            else -> format(p, format)
        }

    private fun gridText(grid: GridCoordinate): String =
        String.format(Locale.US, "E %,d  N %,d", grid.easting.roundToLong(), grid.northing.roundToLong())

    private fun plainGridText(grid: GridCoordinate): String = "${grid.easting.roundToLong()} ${grid.northing.roundToLong()}"

    // 先把整個角度捨入為最小顯示單位的整數再分解, 捨入的進位才會傳到分與度, 不出現 60 分或 60 秒.
    private fun degreeMinute(
        value: Double,
        positive: Char,
        negative: Char,
    ): String {
        val units = (abs(value) * 600_000).roundToLong()
        return String.format(
            Locale.ROOT,
            "%d°%07.4f'%c",
            units / 600_000,
            (units % 600_000) / 10_000.0,
            if (value < 0) negative else positive,
        )
    }

    private fun degreeMinuteSecond(
        value: Double,
        positive: Char,
        negative: Char,
    ): String {
        val units = (abs(value) * 360_000).roundToLong()
        return String.format(
            Locale.ROOT,
            "%d°%02d'%05.2f\"%c",
            units / 360_000,
            units % 360_000 / 6_000,
            (units % 6_000) / 100.0,
            if (value < 0) negative else positive,
        )
    }

    private fun geographicPattern(body: String): Regex {
        val latitude = """(?:[Nn]\s*)?$body(?:\s*[Nn])?"""
        val longitude = """(?:[Ee]\s*)?$body(?:\s*[Ee])?"""
        return Regex("$latitude$SEPARATOR$longitude")
    }

    // 把全形字元與手機鍵盤的彎引號, 角分符號換為半形.
    private fun normalize(text: String): String =
        buildString(text.length) {
            for (c in text) {
                append(
                    when (c) {
                        in '\uFF01'..'\uFF5E' -> c - 0xFEE0
                        '\u3000', '\u00A0' -> ' '
                        '\u2018', '\u2019', '\u2032' -> '\''
                        '\u201C', '\u201D', '\u2033' -> '"'
                        '\u00BA', '\u02DA' -> '°'
                        else -> c
                    },
                )
            }
        }.trim()

    private fun parseGeographic(input: String): CoordinateReading? =
        parseAs(input, decimalPattern, CoordFormat.DECIMAL)
            ?: parseAs(input, degreeMinutePattern, CoordFormat.DEGREE_MINUTE)
            ?: parseAs(input, degreeMinuteSecondPattern, CoordFormat.DEGREE_MINUTE_SECOND)

    private fun parseAs(
        input: String,
        pattern: Regex,
        format: CoordFormat,
    ): CoordinateReading? {
        val values = pattern.matchEntire(input)?.groupValues ?: return null
        val half = (values.size - 1) / 2
        val latitude = angle(values.subList(1, 1 + half)) ?: return null
        val longitude = angle(values.subList(1 + half, values.size)) ?: return null
        val point = latLongOrNull(latitude, longitude) ?: return null
        return CoordinateReading(point, format, null)
    }

    // 依序為度, 分, 秒; 分與秒未滿 60.
    private fun angle(parts: List<String>): Double? {
        var degrees = 0.0
        var unit = 1.0
        for ((index, part) in parts.withIndex()) {
            val value = part.toDouble()
            if (index > 0 && value >= 60) return null
            degrees += value / unit
            unit *= 60
        }
        return degrees
    }

    private fun gridReadings(input: String): List<CoordinateReading> {
        val match = gridPattern.matchEntire(input) ?: return emptyList()
        val easting = match.groupValues[1].toDouble()
        val northing = match.groupValues[2].toDouble()
        val readings = mutableListOf<CoordinateReading>()
        for (format in listOf(CoordFormat.TWD97, CoordFormat.TWD67)) {
            for (centralMeridian in listOf(121, 119)) {
                val grid = GridCoordinate(easting, northing, centralMeridian)
                val point =
                    if (format == CoordFormat.TWD97) {
                        Twd97.toWgs84(grid)
                    } else {
                        Twd67.toWgs84(grid)?.takeIf(Twd67::isAvailable)
                    }
                // 換回的位置依其所在地區應使用的分帶, 須與解讀所用的分帶相同.
                if (point != null && Twd97.centralMeridianOf(point) == centralMeridian) {
                    readings += CoordinateReading(point, format, centralMeridian)
                }
            }
        }
        return readings
    }
}
