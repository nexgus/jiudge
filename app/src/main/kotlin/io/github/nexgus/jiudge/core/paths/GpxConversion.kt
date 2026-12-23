package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.geo.simplifyPolyline
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import org.mapsforge.core.model.LatLong

private const val SIMPLIFY_TOLERANCE_M = 3.0

/**
 * 匯入的內容轉換為路線 (PIS §4.4). 每一點皆有時間且不減時為錄製軌跡, 其餘為規劃路線.
 *
 * @param createdAt 匯入的時刻.
 * @throws JiudgeException GPX_TOO_FEW_POINTS, 規劃路線沒有任何至少 2 點的部分.
 */
fun GpxContent.toSavedPath(
    name: String,
    createdAt: Long,
): SavedPath {
    if (isTrack()) {
        return SavedPath(
            name = name,
            kind = PathKind.TRACK,
            createdAt = createdAt,
            origin = SavedPath.ORIGIN_IMPORT,
            sections = parts.map { part -> TrackSection(part.map { TrackPoint(it.lat, it.lon, it.timeMs!!) }) },
        )
    }
    val segments =
        parts.filter { it.size >= 2 }.mapIndexed { n, part ->
            val line = simplifyPolyline(part.map { LatLong(it.lat, it.lon) }, SIMPLIFY_TOLERANCE_M)
            PlanSegment(line, imported = true, gap = n > 0)
        }
    if (segments.isEmpty()) throw JiudgeException(ErrorCode.GPX_TOO_FEW_POINTS)
    return SavedPath(
        name = name,
        kind = PathKind.PLAN,
        createdAt = createdAt,
        origin = SavedPath.ORIGIN_IMPORT,
        waypoints = waypointsOf(segments),
        segments = segments,
    )
}

private fun GpxContent.isTrack(): Boolean {
    val times = parts.flatten().map { it.timeMs ?: return false }
    return times.zipWithNext().all { (a, b) -> a <= b }
}

/** "匯入 GPX" 對話框預填的名稱. [displayName] 為來源的顯示名稱, 只在檔案內沒有名稱時使用. */
fun GpxContent.suggestedName(displayName: String?): String {
    val fromFile = displayName?.let { if ('.' in it) it.substringBeforeLast('.') else it }
    return PathName.take(PathName.trim(name ?: fromFile.orEmpty()), PathName.MAX_LENGTH)
}
