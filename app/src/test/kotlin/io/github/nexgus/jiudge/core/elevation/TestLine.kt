package io.github.nexgus.jiudge.core.elevation

import io.github.nexgus.jiudge.core.geo.GeoMath
import org.mapsforge.core.model.LatLong

private val ORIGIN = LatLong(24.0, 121.0)
private val DEGREES_PER_M = 0.01 / GeoMath.distance(ORIGIN, LatLong(24.01, 121.0))

/** 由固定的起點向北 [northM] 處的點. */
internal fun north(northM: Double): LatLong = LatLong(ORIGIN.latitude + northM * DEGREES_PER_M, ORIGIN.longitude)

internal fun north(vararg northM: Int): List<LatLong> = northM.map { north(it.toDouble()) }

/** 海拔只隨向北的距離改變, 依 [heights] 的 (距離, 海拔) 線性內插. 海拔為 null 的一段沒有高程資料. */
internal fun terrain(vararg heights: Pair<Int, Int>): (Double, Double) -> Elevation =
    { lat, _ ->
        val at = (lat - ORIGIN.latitude) / DEGREES_PER_M
        val i = heights.indexOfLast { it.first <= at + 1e-3 }.coerceIn(0, heights.size - 2)
        val (d0, h0) = heights[i]
        val (d1, h1) = heights[i + 1]
        Elevation.Value((h0 + (h1 - h0) * (at - d0) / (d1 - d0)).toFloat())
    }

/** [range] 之內改為 [instead]. */
internal fun ((Double, Double) -> Elevation).except(
    range: ClosedFloatingPointRange<Double>,
    instead: Elevation,
): (Double, Double) -> Elevation = { lat, lon -> if ((lat - ORIGIN.latitude) / DEGREES_PER_M in range) instead else this(lat, lon) }
