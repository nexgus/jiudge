package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.paths.TraceCodec.Header
import io.github.nexgus.jiudge.core.paths.TraceCodec.Parsed
import io.github.nexgus.jiudge.core.paths.TraceCodec.Record
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.PathSummary
import org.mapsforge.core.model.LatLong
import java.io.Reader
import java.io.Writer

/** 較早的格式版本沒有 `gap` 與檔頭的 `origin` (PIS §2.1.3). */
private const val FIRST_VERSION_WITH_GAP = 3

/**
 * 路線的內容. 沒有 `seg` 也沒有 `pt` 時為 null.
 *
 * @param createdAt 加入時間. 錄製暫存檔的檔頭沒有這個欄位, 由呼叫者傳入.
 * @param photoFiles 仍存在的照片複本. 不在其中的 `photo` 紀錄略過.
 */
fun Parsed.toSavedPath(
    createdAt: Long,
    photoFiles: Set<String>,
): SavedPath? {
    val name = header.name.orEmpty()
    val segments = planSegments()
    if (segments.isNotEmpty()) {
        return SavedPath(
            name = name,
            kind = PathKind.PLAN,
            createdAt = createdAt,
            origin = originOf(segments),
            waypoints = planWaypoints(segments),
            segments = segments,
            added = added(),
            hidden = hidden(),
            unknown = unknown(),
        )
    }
    val sections = trackSections()
    if (sections.isEmpty()) return null
    return SavedPath(
        name = name,
        kind = PathKind.TRACK,
        createdAt = createdAt,
        origin = originOf(segments),
        recId = header.recId,
        sections = sections,
        photos =
            records
                .filterIsInstance<Record.Photo>()
                .filter { it.file in photoFiles }
                .map { PhotoMark(it.file, it.takenAt, photoPosition(sections, it.takenAt)!!) }
                .sortedBy { it.takenAt },
        added = added(),
        hidden = hidden(),
        unknown = unknown(),
    )
}

/** 路線檔案的檔頭, 不含版次. */
internal fun SavedPath.toHeader(name: String): Header =
    Header(name = name, createdAt = createdAt, origin = origin, recId = recId.takeIf { kind == PathKind.TRACK })

/** 全部的紀錄, 依 PIS §2.1.2 的順序. */
fun SavedPath.toRecords(): List<Record> =
    (if (kind == PathKind.PLAN) planRecords(waypoints, segments) else trackRecords(sections, photos)) +
        placeRecords(added, hidden, unknown)

/**
 * 規劃草稿的內容 (PIS §2.3).
 *
 * @property name 新規劃時為空字串.
 * @property source 被編輯的路線檔案. 新規劃時為 null.
 * @property origin 被編輯的規劃路線的來源, 使原檔已不存在時仍可寫回.
 */
data class PlanDraft(
    val name: String,
    val source: String?,
    val origin: String,
    val waypoints: List<LatLong>,
    val segments: List<PlanSegment>,
    val added: List<AddedPlace> = emptyList(),
    val hidden: List<HiddenPlace> = emptyList(),
    val unknown: List<String> = emptyList(),
) {
    fun write(out: Writer) =
        TraceCodec.write(
            out,
            Header(name = name, origin = origin, source = source),
            planRecords(waypoints, segments) + placeRecords(added, hidden, unknown),
        )

    companion object {
        /** 草稿無效時為 null. 讀取的錯誤原樣拋出. */
        fun read(input: Reader): PlanDraft? {
            val parsed = TraceCodec.readUnfinished(input) ?: return null
            if (parsed.records.none { it is Record.Waypoint }) return null
            val segments = parsed.planSegments()
            return PlanDraft(
                name = parsed.header.name.orEmpty(),
                source = parsed.header.source,
                origin = parsed.originOf(segments),
                waypoints = parsed.planWaypoints(segments),
                segments = segments,
                added = parsed.added(),
                hidden = parsed.hidden(),
                unknown = parsed.unknown(),
            )
        }
    }
}

/** 各不相連的部分的折線 (PES §6.1). 相鄰兩段路線的接點只列一次. */
fun SavedPath.parts(): List<List<LatLong>> =
    if (kind == PathKind.PLAN) {
        val parts = mutableListOf<MutableList<LatLong>>()
        for (segment in segments) {
            if (parts.isEmpty() || segment.gap) parts += mutableListOf<LatLong>()
            val part = parts.last()
            part += if (part.lastOrNull() == segment.points.first()) segment.points.drop(1) else segment.points
        }
        parts
    } else {
        sections.map { section -> section.points.map { LatLong(it.lat, it.lon) } }
    }

/** 活動日期 (PES 表 11-6). 錄製軌跡為第一點的時刻, 規劃路線為加入時間. */
val SavedPath.activityAt: Long
    get() =
        sections
            .firstOrNull()
            ?.points
            ?.firstOrNull()
            ?.timeMs ?: createdAt

internal fun SavedPath.toSummary(file: String): PathSummary =
    PathSummary(file, name, kind, origin, createdAt, activityAt, parts().sumOf(GeoMath::length))

/**
 * 拍攝時刻 [takenAt] 在錄製軌跡上的位置 (PIS §5.5). 沒有任何點時為 null.
 *
 * 早於第一點者取第一點, 晚於最後一點者取最後一點, 落在兩個錄製區段之間者取前一區段的最後一點.
 */
fun photoPosition(
    sections: List<TrackSection>,
    takenAt: Long,
): LatLong? {
    var section = sections.lastOrNull { part -> part.points.any { it.timeMs <= takenAt } }
    if (section == null) section = sections.firstOrNull { it.points.isNotEmpty() } ?: return null
    val points = section.points
    // 取最後一個不晚於拍攝時刻的點, 使定位的時刻倒退時, 下一點的時刻仍必定較晚.
    val index = points.indexOfLast { it.timeMs <= takenAt }.coerceAtLeast(0)
    val before = points[index].let { LatLong(it.lat, it.lon) }
    val next = points.getOrNull(index + 1)
    if (next == null || takenAt <= points[index].timeMs) return before
    val fraction = (takenAt - points[index].timeMs).toDouble() / (next.timeMs - points[index].timeMs)
    return GeoMath.interpolate(before, LatLong(next.lat, next.lon), fraction)
}

private fun Parsed.originOf(segments: List<PlanSegment>): String {
    val imported =
        if (header.version < FIRST_VERSION_WITH_GAP) segments.any { it.imported } else header.origin == SavedPath.ORIGIN_IMPORT
    return if (imported) SavedPath.ORIGIN_IMPORT else SavedPath.ORIGIN_JIUDGE
}

private fun Parsed.planSegments(): List<PlanSegment> {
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

private fun Parsed.planWaypoints(segments: List<PlanSegment>): List<LatLong> {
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

/** 沒有任何點的錄製區段捨棄. */
private fun Parsed.trackSections(): List<TrackSection> {
    class Open(
        val points: MutableList<TrackPoint> = mutableListOf(),
        var endedAt: Long? = null,
    )
    val sections = mutableListOf(Open())
    for (record in records) {
        when (record) {
            Record.Section -> sections += Open()
            is Record.Point -> sections.last().points += record.point
            is Record.SectionEnd -> sections.last().endedAt = record.timeMs
            else -> Unit
        }
    }
    return sections.filter { it.points.isNotEmpty() }.map { TrackSection(it.points, it.endedAt) }
}

private fun Parsed.added(): List<AddedPlace> = records.filterIsInstance<Record.Added>().map { it.place }

private fun Parsed.hidden(): List<HiddenPlace> = records.filterIsInstance<Record.Hidden>().map { it.place }

private fun Parsed.unknown(): List<String> = records.filterIsInstance<Record.Unknown>().map { it.text }

private fun planRecords(
    waypoints: List<LatLong>,
    segments: List<PlanSegment>,
): List<Record> = waypoints.mapIndexed(Record::Waypoint) + segments.mapIndexed(Record::Segment)

/** 照片依拍攝時刻插入點之間, 使紀錄維持時間的順序. */
private fun trackRecords(
    sections: List<TrackSection>,
    photos: List<PhotoMark>,
): List<Record> =
    buildList {
        val waiting = ArrayDeque(photos.sortedBy { it.takenAt })

        fun addPhotosBefore(time: Long) {
            while (waiting.isNotEmpty() && waiting.first().takenAt < time) add(waiting.removeFirst().toRecord())
        }
        sections.filter { it.points.isNotEmpty() }.forEachIndexed { n, section ->
            if (n > 0) addPhotosBefore(section.points.first().timeMs)
            add(Record.Section)
            for (point in section.points) {
                addPhotosBefore(point.timeMs)
                add(Record.Point(point))
            }
            section.endedAt?.let {
                addPhotosBefore(it)
                add(Record.SectionEnd(it))
            }
        }
        waiting.forEach { add(it.toRecord()) }
    }

private fun PhotoMark.toRecord() = Record.Photo(file, takenAt)

private fun placeRecords(
    added: List<AddedPlace>,
    hidden: List<HiddenPlace>,
    unknown: List<String>,
): List<Record> = added.map(Record::Added) + hidden.map(Record::Hidden) + unknown.map(Record::Unknown)
