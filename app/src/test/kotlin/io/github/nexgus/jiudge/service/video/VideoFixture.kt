package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.TrackPoint
import io.github.nexgus.jiudge.core.paths.TrackSection
import io.github.nexgus.jiudge.core.storage.PathKind
import org.mapsforge.core.model.LatLong

internal val ORIGIN = LatLong(24.0, 121.0)
internal const val STARTED = 1_766_112_000_000L

/** 原點以東 [east], 以北 [north] 公尺處. */
internal fun place(
    east: Double,
    north: Double,
): LatLong {
    val frame = GeoMath.LocalFrame(ORIGIN)
    val x = frame.x(LatLong(24.0, 121.01)) / 0.01
    val y = frame.y(LatLong(24.01, 121.0)) / 0.01
    return LatLong(24.0 + north / y, 121.0 + east / x)
}

/** 東, 北 (公尺) 與自 [STARTED] 起的秒數. 沒有時刻時秒數為 null. */
internal fun recorded(
    vararg sections: List<Triple<Double, Double, Int?>>,
    origin: String = SavedPath.ORIGIN_JIUDGE,
) = SavedPath(
    name = "測試",
    kind = PathKind.TRACK,
    createdAt = STARTED,
    origin = origin,
    sections =
        sections.map { points ->
            TrackSection(
                points.map { (east, north, second) ->
                    val at = place(east, north)
                    TrackPoint(at.latitude, at.longitude, second?.let { STARTED + it * 1000L })
                },
            )
        },
)

/** 以 [height] 決定各點海拔的網格, 原點在中央, 每邊 [size] 公尺. */
internal fun terrain(
    size: Double,
    step: Double = 30.0,
    height: (x: Double, z: Double) -> Double,
): TerrainGrid {
    val side = (size / step).toInt() + 1
    val from = -(side - 1) * step / 2
    val meters = FloatArray(side * side) { height(from + it % side * step, from + it / side * step).toFloat() }
    return TerrainGrid(side, side, from, from, step, step, meters)
}
