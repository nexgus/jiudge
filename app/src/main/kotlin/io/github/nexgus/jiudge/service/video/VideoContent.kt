package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.elevation.ElevationSource
import io.github.nexgus.jiudge.core.elevation.Profile
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.isReversed
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.durationText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** 一個項目的名稱, 數值與單位. 沒有單位時 [unit] 為空字串. */
internal data class Figure(
    val label: String,
    val value: String,
    val unit: String = "",
)

/** 影片上的文字 (PIS §5.12.1, §5.12.4). */
internal class VideoContent(
    val name: String,
    /** 開始錄製的日期. 不顯示時間時為 null. */
    val day: String?,
    /** 資訊方塊各欄, 參數為取樣點的編號. */
    val readouts: List<(Int) -> Figure>,
    /** 統計卡片的各項. */
    val totals: List<Figure>,
    /** 片尾的來源標示, 每項一個字串. */
    val sources: List<String>,
) {
    companion object {
        private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT)
        private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

        /**
         * @param stats 時間依 [shownTimes] 計算的統計數據.
         * @param elevations 各取樣點的海拔, 涵蓋範圍外者為 null. 高程資料無法讀取時整個為 null, 這時省略依海拔計算的項目.
         */
        fun of(
            path: SavedPath,
            stats: TraceStats,
            samples: RouteSamples,
            elevations: List<Float?>?,
            zone: ZoneId,
        ): VideoContent {
            val hasElevation = elevations?.any { it != null } == true
            val time = stats.time
            val clock = if (time != null) RouteClock(stats.profile) else null
            val text = Messages.Video

            fun meters(value: Number?) = value?.toDouble()?.roundToInt()?.toString() ?: Messages.Common.NO_DATA
            return VideoContent(
                name = path.name,
                day = time?.let { DAY.format(Instant.ofEpochMilli(it.startedAt).atZone(zone)) },
                readouts =
                    listOfNotNull(
                        { i: Int -> distance(samples.distanceM[i]) },
                        clock?.let {
                            { i: Int ->
                                val at = it.timeAt(samples.section[i], samples.distanceM[i])
                                Figure(
                                    text.CLOCK,
                                    at?.let { ms -> CLOCK.format(Instant.ofEpochMilli(ms).atZone(zone)) } ?: Messages.Common.NO_DATA,
                                )
                            }
                        },
                        elevations?.takeIf { hasElevation }?.let { { i: Int -> Figure(text.ELEVATION, meters(it[i]), text.METERS) } },
                    ),
                totals =
                    listOfNotNull(
                        distance(stats.distanceM),
                        time?.let { Figure(text.TOTAL_TIME, durationText(it.totalMs)) },
                        Figure(text.MAX_ELEVATION, meters(stats.maxElevationM), text.METERS).takeIf { hasElevation },
                        Figure(text.ASCENT, meters(stats.ascentM), text.METERS).takeIf { hasElevation },
                        Figure(text.DESCENT, meters(stats.descentM), text.METERS).takeIf { hasElevation },
                    ),
                sources = Messages.Sources.lines(ElevationSource.of(path.parts().flatten())),
            )
        }

        /** 未滿 1 km 以公尺, 其餘以公里顯示 (PES §8.1). */
        private fun distance(meters: Double): Figure {
            val rounded = meters.roundToInt()
            val text = Messages.Video
            return if (rounded < METERS_PER_KM) {
                Figure(text.DISTANCE, rounded.toString(), text.METERS)
            } else {
                Figure(text.DISTANCE, String.format(Locale.ROOT, "%.1f", meters / METERS_PER_KM), text.KILOMETERS)
            }
        }

        private const val METERS_PER_KM = 1_000
    }
}

/** 影片使用的各點的時刻. 依 PES §8.1 不顯示時間時為 null. */
internal fun shownTimes(path: SavedPath): List<List<Long?>>? {
    val times = path.sections.map { section -> section.points.map { it.timeMs } }
    val known = times.flatten().filterNotNull()
    return times.takeUnless { known.isEmpty() || path.origin == SavedPath.ORIGIN_IMPORT && known.isReversed() }
}

/** 由統計數據的剖面圖取得沿線的時刻. */
internal class RouteClock(
    private val profile: Profile,
) {
    /** 各錄製區段的時刻減去經過時間. 沒有時刻的區段為 null. */
    private val offsets: List<Long?> =
        (listOf(0) + profile.breaks).zip(profile.breaks + profile.samples.size) { from, to ->
            profile.samples.subList(from, to).firstNotNullOfOrNull { sample ->
                val time = sample.timeMs
                val elapsed = sample.elapsedMs
                if (time != null && elapsed != null) time - elapsed else null
            }
        }

    /** 錄製區段 [section] 中, 距離 [distanceM] 處的時刻. 該處沒有時刻時為 null. */
    fun timeAt(
        section: Int,
        distanceM: Double,
    ): Long? {
        val offset = offsets[section] ?: return null
        val points = profile.recorded[section]
        if (points.isEmpty() ||
            distanceM < points.first().distanceM - TOLERANCE_M ||
            distanceM > points.last().distanceM + TOLERANCE_M
        ) {
            return null
        }
        var low = 0
        var high = points.lastIndex
        while (low < high) {
            val middle = (low + high) / 2
            if (points[middle].distanceM < distanceM) low = middle + 1 else high = middle
        }
        val to = points[low]
        val from = points[maxOf(0, low - 1)]
        val length = to.distanceM - from.distanceM
        val elapsed =
            if (length >
                0
            ) {
                lerp(from.elapsedMs.toDouble(), to.elapsedMs.toDouble(), ((distanceM - from.distanceM) / length).coerceIn(0.0, 1.0))
            } else {
                to.elapsedMs.toDouble()
            }
        return offset + elapsed.toLong()
    }

    private companion object {
        /** 兩處分別累加的距離的捨入誤差. */
        const val TOLERANCE_M = 0.01
    }
}
