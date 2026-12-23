package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.PathKind
import org.mapsforge.core.model.LatLong

internal const val CREATED = 1_766_112_000_000L
internal const val REC_ID = "20251219-104000-ab12"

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
    waypoints = waypointsOf(segments.toList()),
    segments = segments.toList(),
)

/** 每個區段為自 [CREATED] 起的秒數. 緯度隨秒數增加. */
internal fun track(
    vararg sections: List<Int> = arrayOf(listOf(0, 10)),
    recId: String? = null,
    photos: List<PhotoMark> = emptyList(),
    createdAt: Long = CREATED,
) = SavedPath(
    name = "",
    kind = PathKind.TRACK,
    createdAt = createdAt,
    origin = SavedPath.ORIGIN_JIUDGE,
    recId = recId,
    sections = sections.map { seconds -> TrackSection(seconds.map(::trackPoint)) },
    photos = photos,
)

internal fun trackPoint(second: Int) = TrackPoint(24 + second / 10_000.0, 121.0, at(second))

internal fun at(second: Int): Long = CREATED + second * 1000L

internal fun parse(vararg lines: String): TraceCodec.Parsed? = TraceCodec.read(lines.joinToString("\n").reader())

/** 讀取為路線, [photos] 為存在的照片複本. */
internal fun pathOf(
    vararg lines: String,
    photos: Set<String> = emptySet(),
): SavedPath? = parse(*lines)?.let { it.toSavedPath(it.header.createdAt!!, photos) }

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
