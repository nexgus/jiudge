package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.geo.GeoMath
import org.mapsforge.core.model.LatLong

/** 與點相距此距離以內的路線起點與終點, 視為同一處. */
private const val SAME_PLACE_M = 0.5

/** 路段的分界的索引 (PIS §2.1.2). */
internal val TrackSection.boundaries: List<Int>
    get() = points.indices.filter { it == 0 || it == points.lastIndex || points[it].mark != null }

/** 各路段的兩端的點, 即地圖上標示的點. */
val SavedPath.waypoints: List<LatLong>
    get() = sections.flatMap { section -> section.boundaries.map { section.points[it].at } }

/**
 * [route] 的兩端改為 [from] 與 [to], 使路段的端點與點完全相同 (PIS §2.1.2).
 *
 * 匯入的路段的端點可能不在路網上, 這時以直線連接.
 */
internal fun joined(
    from: LatLong,
    route: List<LatLong>,
    to: LatLong,
): List<LatLong> {
    val inner =
        route
            .dropWhile { GeoMath.distance(it, from) <= SAME_PLACE_M }
            .dropLastWhile { GeoMath.distance(it, to) <= SAME_PLACE_M }
    return listOf(from) + inner + to
}
