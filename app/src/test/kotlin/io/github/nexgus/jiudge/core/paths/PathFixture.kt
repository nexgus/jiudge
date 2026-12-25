package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.PathKind
import org.mapsforge.core.model.LatLong

internal const val CREATED = 1_766_112_000_000L

internal fun ll(
    lat: Double,
    lon: Double,
) = LatLong(lat, lon)

internal fun plan(
    vararg segments: PlanSegment = arrayOf(PlanSegment(listOf(ll(24.0, 121.0), ll(24.001, 121.001)))),
    createdAt: Long = CREATED,
    origin: String = SavedPath.ORIGIN_JIUDGE,
) = SavedPath(
    name = "",
    kind = PathKind.PLAN,
    createdAt = createdAt,
    origin = origin,
    sections = planSections(*segments),
)

/** 由較早的格式的路段組成的內容. */
internal fun planSections(vararg segments: PlanSegment): List<TrackSection> = sectionsOf(waypointsOf(segments.toList()), segments.toList())

/** 每個區段為自 [CREATED] 起的秒數. 緯度隨秒數增加. */
internal fun track(
    vararg sections: List<Int> = arrayOf(listOf(0, 10)),
    photos: List<PathPhoto> = emptyList(),
    createdAt: Long = CREATED,
) = SavedPath(
    name = "",
    kind = PathKind.TRACK,
    createdAt = createdAt,
    origin = SavedPath.ORIGIN_JIUDGE,
    sections = sections.map { seconds -> TrackSection(seconds.map(::trackPoint)) },
    photos = photos,
)

/**
 * 具備每一種可以儲存的資料的路線, 用於確認改寫時沒有遺失. 相簿中沒有這些照片.
 *
 * 依序為有時刻與結束時刻, 只有一點, 部分的點沒有時刻而含有規劃時放下的點, 以及完全沒有時刻的部分.
 */
internal fun everything(kind: PathKind) =
    track(photos = listOf(photo("a.jpg", 3, "山屋前的 \"杜鵑\""), photo("b.jpg", 21))).copy(
        kind = kind,
        origin = SavedPath.ORIGIN_IMPORT,
        sections =
            listOf(
                TrackSection(listOf(trackPoint(0), trackPoint(5).copy(network = true), trackPoint(9)), endedAt = at(12)),
                TrackSection(listOf(trackPoint(20))),
                TrackSection(
                    listOf(
                        trackPoint(30).copy(timeMs = null, mark = WaypointMark.PLAN),
                        trackPoint(35),
                        trackPoint(40).copy(mark = WaypointMark.FIXED),
                        trackPoint(45).copy(timeMs = null, mark = WaypointMark.PLAN),
                    ),
                    endedAt = at(50),
                ),
                TrackSection(listOf(60, 65, 70).map { trackPoint(it).copy(timeMs = null) }),
            ),
        hidden = listOf(HiddenPlace("大屯山", "peak", ll(24.001, 121.0))),
        unknown = listOf("""{"k":"new","x":[ 1 ]}"""),
    )

/** 拍攝於 [CREATED] 之後 [second] 秒的照片. */
internal fun photo(
    file: String,
    second: Int = 5,
    description: String? = null,
) = PathPhoto(PhotoKey(file, at(second)), description)

internal fun trackPoint(second: Int) = TrackPoint(24 + second / 10_000.0, 121.0, at(second))

internal fun at(second: Int): Long = CREATED + second * 1000L

internal fun parse(vararg lines: String): TraceCodec.Parsed? = TraceCodec.read(lines.joinToString("\n").reader())

/** 讀取為路線, 種類依內容判定. */
internal fun pathOf(vararg lines: String): SavedPath? =
    parse(*lines)?.let { it.toSavedPath(it.contentKind() ?: PathKind.TRACK, it.header.createdAt!!) }

internal fun written(
    path: SavedPath,
    name: String = "x",
): List<String> =
    java.io
        .StringWriter()
        .also { TraceCodec.write(it, path.toHeader(name), path.toRecords()) }
        .toString()
        .removeSuffix("\n")
        .split("\n")
