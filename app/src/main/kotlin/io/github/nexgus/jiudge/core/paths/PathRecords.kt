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

/**
 * 路線的內容. 沒有 `seg` 也沒有 `pt` 時為 null.
 *
 * @param createdAt 加入時間. 錄製暫存檔的檔頭沒有這個欄位, 由呼叫者傳入.
 */
fun Parsed.toSavedPath(
    kind: PathKind,
    createdAt: Long,
): SavedPath? = if (contentKind() == null) null else pathOf(kind, createdAt)

/** 至少須有一點, 否則為 null. */
private fun Parsed.pathOf(
    kind: PathKind,
    createdAt: Long,
): SavedPath? {
    val sections = legacySections() + trackSections()
    if (sections.isEmpty()) return null
    return SavedPath(
        name = header.name.orEmpty(),
        kind = kind,
        createdAt = createdAt,
        origin = originOf(),
        sections = sections,
        photos = photos(),
        hidden = records.filterIsInstance<Record.Hidden>().map { it.place },
        unknown = records.filterIsInstance<Record.Unknown>().map { it.text },
    )
}

/**
 * 依序合併 `photo` 與 `unphoto` 紀錄後的照片, 依拍攝時刻排列. 同一張照片只保留最後一筆 (PIS §2.1.2, §2.2).
 *
 * 錄製暫存檔中來自原檔的照片, 其 [PathPhoto.fromSource] 為 true.
 */
fun Parsed.photos(): List<PathPhoto> {
    val merged = LinkedHashMap<PhotoKey, PathPhoto>()
    val sourcePoints = header.sourcePoints ?: 0
    var points = 0
    var count = 0
    // 版本 4 以下沒有 sourcePhotos, 原檔的紀錄止於它最後一點之後的第一個 sec.
    var isSource = sourcePoints > 0
    for (record in records) {
        when (record) {
            is Record.Point -> points++
            Record.Section -> if (points >= sourcePoints) isSource = false
            is Record.Photo -> {
                val fromSource = merged[record.key]?.fromSource ?: header.sourcePhotos?.let { count < it } ?: isSource
                count++
                merged[record.key] = PathPhoto(record.key, record.description, fromSource)
            }
            is Record.PhotoRemoved -> merged -= record.key
            else -> Unit
        }
    }
    return merged.values.sortedBy { it.key.takenAt }
}

/** 依內容判定的種類. 先前的版本把兩種路線放在同一個資料夾, 內容不同. 沒有任何路段與點時為 null. */
internal fun Parsed.contentKind(): PathKind? =
    when {
        records.any { it is Record.Segment } -> PathKind.PLAN
        records.any { it is Record.Point } -> PathKind.TRACK
        else -> null
    }

/** 路線檔案的檔頭, 不含版次. */
internal fun SavedPath.toHeader(name: String): Header = Header(name = name, createdAt = createdAt, origin = origin)

/** 全部的紀錄, 依 PIS §2.1.2 的順序. */
fun SavedPath.toRecords(): List<Record> = pointRecords(sections, photos) + hidden.map(Record::Hidden) + unknown.map(Record::Unknown)

/**
 * 規劃草稿的內容 (PIS §2.3).
 *
 * @property source 被編輯的路線檔案, 為先前保存的指稱. 新規劃時為 null.
 * @property path 編輯中的內容. 新規劃的名稱為空字串. 草稿不記錄加入時間, 因此讀取後為 0.
 */
data class PlanDraft(
    val source: String?,
    val path: SavedPath,
) {
    fun write(out: Writer) = TraceCodec.write(out, path.toHeader(path.name).copy(createdAt = null, source = source), path.toRecords())

    companion object {
        /** 草稿無效時為 null. 讀取的錯誤原樣拋出. */
        fun read(input: Reader): PlanDraft? {
            val parsed = TraceCodec.readUnfinished(input) ?: return null
            return parsed.pathOf(PathKind.PLAN, createdAt = 0)?.let { PlanDraft(parsed.header.source, it) }
        }
    }
}

/** 各不相連的部分的折線 (PES §6.1). */
fun SavedPath.parts(): List<List<LatLong>> = sections.map { section -> section.points.map { it.at } }

/** 活動日期 (PES 表 11-6). 錄製軌跡為第一個時刻, 沒有任何時刻時與規劃路線同為加入時間. */
val SavedPath.activityAt: Long
    get() =
        when (kind) {
            PathKind.PLAN -> createdAt
            PathKind.TRACK -> sections.firstNotNullOfOrNull { section -> section.points.firstNotNullOfOrNull { it.timeMs } } ?: createdAt
        }

internal fun SavedPath.toSummary(file: String): PathSummary =
    PathSummary(file, name, kind, origin, createdAt, activityAt, parts().sumOf(GeoMath::length))

/**
 * 拍攝時刻 [takenAt] 在路線上的位置 (PIS §5.4.3). 沒有任何點時為 null.
 *
 * 只以有時刻的點計算. 早於第一點者取第一點, 晚於最後一點者取最後一點, 落在兩個錄製區段之間者取前一區段的最後一點.
 * 完全沒有時刻時取路線的第一點.
 */
fun photoPosition(
    sections: List<TrackSection>,
    takenAt: Long,
): LatLong? {
    val section =
        sections.lastOrNull { part -> part.points.any { it.isBy(takenAt) } }
            ?: sections.firstOrNull { part -> part.points.any { it.timeMs != null } }
            ?: return sections.firstNotNullOfOrNull { it.points.firstOrNull() }?.at
    val points = section.points
    // 取最後一個不晚於拍攝時刻的點, 使定位的時刻倒退時, 下一點的時刻仍必定較晚.
    val index = points.indexOfLast { it.isBy(takenAt) }
    if (index < 0) return points.first { it.timeMs != null }.at
    val before = points[index]
    val from = before.timeMs ?: return before.at
    val next = (index + 1..points.lastIndex).firstOrNull { points[it].timeMs != null } ?: return before.at
    val to = points[next].timeMs ?: return before.at
    val fraction = (takenAt - from).toDouble() / (to - from)
    // 其間沒有時刻的點仍在路線上, 沿它們內插.
    val line = points.subList(index, next + 1).map { it.at }
    if (line.size == 2) return GeoMath.interpolate(line.first(), line.last(), fraction)
    val along = GeoMath.cumulativeDistances(line)
    return GeoMath.pointAlong(line, along, along.last() * fraction)
}

private fun TrackPoint.isBy(time: Long): Boolean = timeMs != null && timeMs <= time

private fun Parsed.originOf(): String {
    val imported =
        if (header.version < FIRST_VERSION_WITH_GAP) {
            records.any { it is Record.Segment && it.segment.imported }
        } else {
            header.origin == SavedPath.ORIGIN_IMPORT
        }
    return if (imported) SavedPath.ORIGIN_IMPORT else SavedPath.ORIGIN_JIUDGE
}

/** `pt` 紀錄表示的各不相連的部分. 沒有任何點者捨棄. */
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

/** 照片依拍攝時刻插入點之間, 使紀錄維持時間的順序. */
private fun pointRecords(
    sections: List<TrackSection>,
    photos: List<PathPhoto>,
): List<Record> =
    buildList {
        val waiting = ArrayDeque(photos.sortedBy { it.key.takenAt })

        fun addPhotosBefore(time: Long) {
            while (waiting.isNotEmpty() && waiting.first().key.takenAt < time) add(waiting.removeFirst().toRecord())
        }
        sections.filter { it.points.isNotEmpty() }.forEachIndexed { n, section ->
            if (n > 0) section.points.firstNotNullOfOrNull { it.timeMs }?.let(::addPhotosBefore)
            add(Record.Section)
            for (point in section.points) {
                point.timeMs?.let(::addPhotosBefore)
                add(Record.Point(point))
            }
            section.endedAt?.let {
                addPhotosBefore(it)
                add(Record.SectionEnd(it))
            }
        }
        waiting.forEach { add(it.toRecord()) }
    }

private fun PathPhoto.toRecord() = Record.Photo(key, description)
