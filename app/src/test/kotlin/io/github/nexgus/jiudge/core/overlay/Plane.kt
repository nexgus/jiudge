package io.github.nexgus.jiudge.core.overlay

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.MapProjection
import org.mapsforge.core.model.LatLong

private val ORIGIN = LatLong(25.17, 121.55)
private val METERS_PER_LAT = GeoMath.distance(LatLong(25.165, 121.55), LatLong(25.175, 121.55)) / 0.01
private val METERS_PER_LON = GeoMath.distance(LatLong(25.17, 121.545), LatLong(25.17, 121.555)) / 0.01

/** 由原點向東 [east] m, 向北 [north] m 的位置. */
internal fun ground(
    east: Double,
    north: Double,
): LatLong = LatLong(ORIGIN.latitude + north / METERS_PER_LAT, ORIGIN.longitude + east / METERS_PER_LON)

/** 依序經過各位置 (向東與向北的 m) 的折線, 每 [step] m 一點. */
internal fun walk(
    vararg corners: Pair<Double, Double>,
    step: Double = 5.0,
): List<LatLong> {
    val result = mutableListOf(ground(corners[0].first, corners[0].second))
    for ((a, b) in corners.toList().zipWithNext()) {
        val count = (Math.hypot(b.first - a.first, b.second - a.second) / step).toInt().coerceAtLeast(1)
        for (i in 1..count) {
            val t = i.toDouble() / count
            result += ground(a.first + (b.first - a.first) * t, a.second + (b.second - a.second) * t)
        }
    }
    return result
}

/** 以原點為中央, 每像素為 [metersPerPixel] 的投影. 測試中每 dp 為 1 像素. */
internal fun viewOf(
    metersPerPixel: Double,
    width: Int = 400,
    height: Int = 800,
    rotation: Float = 0f,
    center: LatLong = ORIGIN,
): MapProjection {
    val reference = MapProjection(MapCamera(center, 10.0, rotation), width, height, 256)
    val zoom = 10 + Math.log(reference.metersPerPixel / metersPerPixel) / Math.log(2.0)
    return MapProjection(MapCamera(center, zoom, rotation), width, height, 256)
}

internal fun sceneOf(
    vararg paths: PaintedPath,
    metersPerPixel: Double = 1.0,
    slopes: SlopeSource? = null,
): PathScene = PathScene.of(paths.toList(), viewOf(metersPerPixel), 1f, slopes)
