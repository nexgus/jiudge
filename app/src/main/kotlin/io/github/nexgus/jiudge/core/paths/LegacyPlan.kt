package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.paths.TraceCodec.Parsed
import io.github.nexgus.jiudge.core.paths.TraceCodec.Record
import org.mapsforge.core.model.LatLong

/** 較早的格式版本沒有 `gap` 與檔頭的 `origin` (PIS §2.1.3). */
internal const val FIRST_VERSION_WITH_GAP = 3

/**
 * 版本 3 以前的檔案中, 兩點之間的一段規劃路線. [gap] 為 true 時, 本段開始一個新的不相連的部分.
 * [imported] 的路段不能移除.
 */
data class PlanSegment(
    val points: List<LatLong>,
    val imported: Boolean = false,
    val gap: Boolean = false,
)

/** 版本 3 以前的 `wpt` 與 `seg` 紀錄表示的內容. 只有 `wpt` 時為只有一點的部分, 只見於規劃草稿. */
internal fun Parsed.legacySections(): List<TrackSection> {
    val segments = planSegments()
    return sectionsOf(planWaypoints(segments), segments)
}

internal fun Parsed.planSegments(): List<PlanSegment> {
    val sorted = records.filterIsInstance<Record.Segment>().sortedBy { it.index }
    return sorted.mapIndexed { n, record ->
        val previous = sorted.getOrNull(n - 1) ?: return@mapIndexed record.segment.copy(gap = false)
        val joined = previous.segment.points.last() == record.segment.points.first()
        val legacyGap = header.version < FIRST_VERSION_WITH_GAP && previous.segment.imported && record.segment.imported
        // 中間的路段因無法解析而捨棄時, 其前後兩段不相連.
        val missing = record.index > previous.index + 1
        record.segment.copy(gap = record.segment.gap || (!joined && (legacyGap || missing)))
    }
}

/** 規劃時放下的點. 第 i 段的起點為第 i+g 點, g 為第 0 段至第 i 段之中帶 `gap` 的段數. */
internal fun Parsed.planWaypoints(segments: List<PlanSegment>): List<LatLong> {
    val recorded = records.filterIsInstance<Record.Waypoint>().sortedBy { it.index }.map { it.at }
    if (segments.isEmpty()) return recorded.take(1)
    val expected = segments.size + 1 + segments.count { it.gap }
    if (header.version >= FIRST_VERSION_WITH_GAP && recorded.size == expected) return recorded
    return waypointsOf(segments)
}

/** 由各段的端點重建規劃時放下的點, 即每個不相連的部分的第一點, 以及每一段的最後一點. */
internal fun waypointsOf(segments: List<PlanSegment>): List<LatLong> =
    segments.flatMapIndexed { n, segment ->
        if (n == 0 || segment.gap) listOf(segment.points.first(), segment.points.last()) else listOf(segment.points.last())
    }

/**
 * 先前版本儲存的檔案, 相鄰兩段在接點的座標相差可達數十公分, 因此使各段的兩端與點相同.
 *
 * @param waypoints 沒有任何路段時最多一點.
 */
internal fun sectionsOf(
    waypoints: List<LatLong>,
    segments: List<PlanSegment>,
): List<TrackSection> {
    if (segments.isEmpty()) return waypoints.map { TrackSection(listOf(it.toPoint(WaypointMark.PLAN))) }
    val parts = mutableListOf<MutableList<TrackPoint>>()
    var next = 0
    for (segment in segments) {
        if (parts.isEmpty() || segment.gap) {
            parts += mutableListOf(waypoints[next].toPoint(if (segment.imported) null else WaypointMark.PLAN))
            next++
        }
        val from = waypoints[next - 1]
        val to = waypoints[next]
        val isJoined = segment.points.first() == from && segment.points.last() == to
        val line = if (isJoined) segment.points else joined(from, segment.points, to)
        parts.last() += line.subList(1, line.lastIndex).map { it.toPoint(null) }
        parts.last() += to.toPoint(if (segment.imported) WaypointMark.FIXED else WaypointMark.PLAN)
        next++
    }
    return parts.map { TrackSection(it) }
}

private fun LatLong.toPoint(mark: WaypointMark?) = TrackPoint(latitude, longitude, timeMs = null, mark = mark)
