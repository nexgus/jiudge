package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.paths.TrackPoint
import org.mapsforge.core.model.LatLong
import kotlin.math.floor
import kotlin.math.hypot

private const val NEARBY_M = 20.0
private const val DETOUR_M = 200.0

/**
 * 由 [recorded] 的最後一點返回第一點的路線, 略過離開某處後又回到該處附近的繞行 (PIS §5.4).
 *
 * 錄製區段之間的空隙為暫停期間實際走過的路, 因此直接相連, 並計入沿錄製軌跡的距離.
 */
internal fun backtrackRoute(recorded: List<List<TrackPoint>>): List<LatLong> {
    val points = recorded.flatten().map { LatLong(it.lat, it.lon) }
    if (points.size < 2) return points
    val along = GeoMath.cumulativeDistances(points)
    val grid = PointGrid(points)
    val route = mutableListOf(points.last())
    var i = points.lastIndex
    while (i > 0) {
        i = grid.earliestNear(i) { along[it] <= along[i] - DETOUR_M } ?: (i - 1)
        route += points[i]
    }
    return route
}

/** 以 [NEARBY_M] 見方的格網索引各點, 使長的錄製軌跡不必逐點兩兩比較. */
private class PointGrid(
    private val points: List<LatLong>,
) {
    private val frame = GeoMath.LocalFrame(points.first())

    /** 每格中各點的索引由小到大排列. */
    private val cells = points.indices.groupBy { cellX(points[it]) to cellY(points[it]) }

    /** 與第 [i] 點相距 [NEARBY_M] 以內, 且符合 [isCandidate] 的點中最早的一點. 符合者須皆在不符合者之前. */
    inline fun earliestNear(
        i: Int,
        isCandidate: (Int) -> Boolean,
    ): Int? {
        val around = GeoMath.LocalFrame(points[i])
        var earliest: Int? = null
        for (x in cellX(points[i]) - 1..cellX(points[i]) + 1) {
            for (y in cellY(points[i]) - 1..cellY(points[i]) + 1) {
                for (j in cells[x to y].orEmpty()) {
                    if (!isCandidate(j) || j >= (earliest ?: points.size)) break
                    if (hypot(around.x(points[j]), around.y(points[j])) <= NEARBY_M) earliest = j
                }
            }
        }
        return earliest
    }

    private fun cellX(p: LatLong): Int = floor(frame.x(p) / NEARBY_M).toInt()

    private fun cellY(p: LatLong): Int = floor(frame.y(p) / NEARBY_M).toInt()
}
