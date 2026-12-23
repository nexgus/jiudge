package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.geo.CoordFormat
import io.github.nexgus.jiudge.core.geo.CoordinateFormat
import io.github.nexgus.jiudge.core.geo.CoordinateReading
import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.geo.Twd97
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.places.PlaceKind
import io.github.nexgus.jiudge.ui.Messages
import org.mapsforge.core.model.LatLong
import java.util.Locale
import kotlin.math.log2
import kotlin.math.roundToInt

private const val METERS_PER_INCH = 0.0254

/** 公尺, 取整數. */
internal fun metersText(meters: Number?): String = meters?.let { "${it.toDouble().roundToInt()} m" } ?: Messages.Common.NO_DATA

/** 未滿 1 km 以公尺, 其餘以公里顯示 (PES §8.1). */
internal fun distanceText(meters: Double): String {
    val rounded = meters.roundToInt()
    return if (rounded < 1_000) "$rounded m" else String.format(Locale.ROOT, "%.2f km", meters / 1_000)
}

internal fun speedText(metersPerSecond: Float?): String =
    metersPerSecond?.let { String.format(Locale.ROOT, "%.1f km/h", it * 3.6) } ?: Messages.Common.NO_DATA

/** 方位的名稱. 正北為 0 度, 每個方位涵蓋 45 度 (PES §11.9). */
internal fun directionName(bearingDeg: Double): String = Messages.DIRECTIONS[((bearingDeg + 22.5) / 45).toInt() % Messages.DIRECTIONS.size]

/** 地點卡中與現在位置的距離與方位. */
internal fun distanceFrom(
    here: LatLong,
    place: LatLong,
): String = Messages.Search.distance(distanceText(GeoMath.distance(here, place)), directionName(GeoMath.bearing(here, place)))

/**
 * 座標卡與定位資訊的一列.
 *
 * @property copyText 複製到剪貼簿的文字. 該格式不適用於此處時為 null, 不能複製.
 */
internal data class CoordinateRow(
    val label: String,
    val text: String,
    val copyText: String?,
)

/** [at] 的五種格式, 依 PES 表 4-5 的順序. */
internal fun coordinateRows(at: LatLong): List<CoordinateRow> =
    CoordFormat.entries.map { format ->
        val name =
            when (format) {
                CoordFormat.DECIMAL -> Messages.Coordinate.WGS84_DECIMAL
                CoordFormat.DEGREE_MINUTE -> Messages.Coordinate.WGS84_DEGREE_MINUTE
                CoordFormat.DEGREE_MINUTE_SECOND -> Messages.Coordinate.WGS84_DEGREE_MINUTE_SECOND
                CoordFormat.TWD97 -> Messages.Coordinate.TWD97_GRID
                CoordFormat.TWD67 -> Messages.Coordinate.TWD67_GRID
            }
        val text = shownText(at, format)
        val isGrid = format == CoordFormat.TWD97 || format == CoordFormat.TWD67
        CoordinateRow(
            label = if (isGrid && text != null) "$name　${Messages.Coordinate.zone(Twd97.centralMeridianOf(at))}" else name,
            text = text ?: Messages.Common.NO_DATA,
            copyText = CoordinateFormat.copyText(at, format),
        )
    }

internal val CoordinateReading.text: String get() = shownText(point, format) ?: Messages.Common.NO_DATA

/** 畫面上的座標. 二度分帶的 E, N 與其數字之間不換行, 放不下時在兩個數字之間換行. */
private fun shownText(
    at: LatLong,
    format: CoordFormat,
): String? {
    val text = CoordinateFormat.format(at, format)
    val isGrid = format == CoordFormat.TWD97 || format == CoordFormat.TWD67
    return if (isGrid) text?.replace("E ", "E\u00A0")?.replace("N ", "N\u00A0") else text
}

/** 座標的基準與分帶. */
internal val CoordinateReading.basis: String
    get() {
        val datum =
            when (format) {
                CoordFormat.TWD97 -> Messages.Coordinate.DATUM_TWD97
                CoordFormat.TWD67 -> Messages.Coordinate.DATUM_TWD67
                else -> Messages.Coordinate.DATUM_WGS84
            }
        return centralMeridianDeg?.let { "$datum　${Messages.Coordinate.zone(it)}" } ?: datum
    }

/** 地點的名稱, 山頭附上海拔 (PES §4.5). */
internal val Place.title: String
    get() = if (kind == PlaceKind.SUMMIT.code && elevationM != null) "$name　$elevationM m" else name

internal val Place.kindName: String get() = Messages.PLACE_KINDS[kind].orEmpty()

/** 在 [at] 處比例尺為 1:[denominator] 的縮放 (PIS §5.9). [xdpi] 為 `DisplayMetrics.xdpi`. */
internal fun zoomForScale(
    at: LatLong,
    denominator: Double,
    xdpi: Float,
    tileSize: Int,
): Double {
    val wanted = denominator * METERS_PER_INCH / xdpi
    val whole = MapProjection(MapCamera(at, 0.0), 0, 0, tileSize)
    return log2(whole.metersPerPixel / wanted)
}
