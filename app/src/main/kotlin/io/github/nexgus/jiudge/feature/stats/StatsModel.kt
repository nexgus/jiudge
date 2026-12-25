package io.github.nexgus.jiudge.feature.stats

import io.github.nexgus.jiudge.core.elevation.ProfileSample
import io.github.nexgus.jiudge.core.elevation.SlopeClass
import io.github.nexgus.jiudge.core.elevation.SlopeScale
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.isReversed
import io.github.nexgus.jiudge.core.places.ProfileMark
import io.github.nexgus.jiudge.core.profile.Axis
import io.github.nexgus.jiudge.feature.map.speedText
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.distanceText
import io.github.nexgus.jiudge.ui.durationText
import io.github.nexgus.jiudge.ui.metersText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** 上坡與下坡項目的箭頭的顏色, 取陡上坡與陡下坡的坡度色 (UX 表 3-4). */
internal val SlopeClass.arrowColor: Int
    get() = SlopeScale.color(if (this == SlopeClass.UP) SlopeClass.STEEP_UP else SlopeClass.STEEP_DOWN)

/** 路線的時刻的完整程度, 決定統計畫面是否顯示時間與速度 (PES §8.1). 它與路線的種類無關. */
internal enum class TimeRecord {
    NONE,
    COMPLETE,

    /** 有些點沒有時刻. */
    PARTIAL,

    /** 匯入的路線的時刻依順序有減少. 無從得知哪些時刻正確, 因此皆不使用. */
    REVERSED,
}

internal val SavedPath.timeRecord: TimeRecord
    get() {
        val times = sections.flatMap { section -> section.points.map { it.timeMs } }
        val known = times.filterNotNull()
        return when {
            known.isEmpty() -> TimeRecord.NONE
            origin == SavedPath.ORIGIN_IMPORT && known.isReversed() -> TimeRecord.REVERSED
            known.size < times.size -> TimeRecord.PARTIAL
            else -> TimeRecord.COMPLETE
        }
    }

/** 統計使用的各點的時刻. 不顯示時間與速度時為 null. */
internal fun SavedPath.statsTimes(): List<List<Long?>>? =
    when (timeRecord) {
        TimeRecord.NONE, TimeRecord.REVERSED -> null
        TimeRecord.COMPLETE, TimeRecord.PARTIAL -> sections.map { section -> section.points.map { it.timeMs } }
    }

/** 時間與速度不完整或不顯示的原因. 沒有須說明的事項時為 null. */
internal val TimeRecord.notice: String?
    get() =
        when (this) {
            TimeRecord.NONE, TimeRecord.COMPLETE -> null
            TimeRecord.PARTIAL -> Messages.Stats.PARTIAL_TIME
            TimeRecord.REVERSED -> Messages.Stats.REVERSED_TIME
        }

/** 沒有任何海拔時不顯示剖面圖. */
internal val TraceStats.hasElevation: Boolean get() = profile.samples.any { it.elevationM != null }

/** 路線經過之處的高程資料可以讀取. 不可讀取時, 依海拔計算的項目皆沒有值. */
internal val TraceStats.isElevationReadable: Boolean get() = ascentM != null

/** 統計畫面目前的內容. */
internal data class StatsUi(
    /** 讀取完成之前為空字串. */
    val title: String = "",
    val timeRecord: TimeRecord = TimeRecord.NONE,
    /** 計算完成之前為 null. */
    val stats: TraceStats? = null,
    val axis: Axis = Axis.DISTANCE,
    val marks: List<ProfileMark> = emptyList(),
    /** 游標所在的取樣點. */
    val cursor: Int? = null,
    /** 使用者以點選或拖曳選定的地點. 數個地點在同一個取樣點時, 用於決定游標在哪一個地點上. */
    val picked: ProfileMark? = null,
    /** 檔案尚未定案的對象不能移除地點 (PES §8.4). */
    val canRemovePlaces: Boolean = false,
    /** 對象為已儲存的路線, 可以存成圖片 (PES §11.6). */
    val isSaved: Boolean = false,
    /** 讀取或計算失敗的原因. */
    val failure: String? = null,
) {
    val hasElevation: Boolean = stats?.hasElevation == true

    /** 顯示時間與速度的統計, 以及橫軸的切換鍵. */
    val hasTime: Boolean get() = timeRecord == TimeRecord.COMPLETE || timeRecord == TimeRecord.PARTIAL

    val timeNotice: String? get() = timeRecord.notice

    /** 總時間為零時不能以時間為橫軸 (PES §8.3). */
    val canSelectTime: Boolean get() = hasElevation && (stats?.time?.totalMs ?: 0) > 0

    val cursorSample: ProfileSample? get() = cursor?.let { stats?.profile?.samples?.getOrNull(it) }

    /** 游標所在的地點. 游標不在地點上時為 null. */
    val cursorMark: ProfileMark?
        get() {
            val here = marks.filter { it.sample == cursor }
            return here.firstOrNull { it.place == picked?.place } ?: here.firstOrNull()
        }
}

/**
 * @property slope 項目名稱前的箭頭所表示的坡度. 沒有箭頭時為 null.
 * @property isFromElevation 依海拔計算的項目.
 */
internal data class StatItem(
    val label: String,
    val value: String,
    val slope: SlopeClass? = null,
    val isFromElevation: Boolean = false,
)

internal data class StatGroup(
    val title: String,
    val items: List<StatItem>,
)

/** 標題下方的摘要 (PES §11.6). [stats] 計算完成之前為 null. */
internal fun summaryItems(stats: TraceStats?): List<StatItem> =
    listOf(
        StatItem(Messages.Stats.DISTANCE, stats?.let { distanceText(it.distanceM) } ?: Messages.Common.NO_DATA),
        StatItem(Messages.Stats.ASCENT, metersText(stats?.ascentM)),
        StatItem(Messages.Stats.DESCENT, metersText(stats?.descentM)),
    )

/** PES 表 8-1 的各組. 沒有時刻時只有第一組. */
internal fun statGroups(
    stats: TraceStats,
    zone: ZoneId = ZoneId.systemDefault(),
): List<StatGroup> {
    val max = stats.maxElevationM?.roundToInt()
    val min = stats.minElevationM?.roundToInt()
    val distance =
        StatGroup(
            Messages.Stats.GROUP_DISTANCE,
            listOf(
                StatItem(Messages.Stats.DISTANCE, distanceText(stats.distanceM)),
                StatItem(Messages.Stats.ASCENT, metersText(stats.ascentM), SlopeClass.UP, isFromElevation = true),
                StatItem(Messages.Stats.DESCENT, metersText(stats.descentM), SlopeClass.DOWN, isFromElevation = true),
                StatItem(Messages.Stats.UPHILL, optionalDistance(stats.uphillM), SlopeClass.UP, isFromElevation = true),
                StatItem(Messages.Stats.DOWNHILL, optionalDistance(stats.downhillM), SlopeClass.DOWN, isFromElevation = true),
                StatItem(Messages.Stats.MAX_ELEVATION, metersText(max), isFromElevation = true),
                StatItem(Messages.Stats.MIN_ELEVATION, metersText(min), isFromElevation = true),
                // 取畫面上兩個海拔的差, 使三者一致.
                StatItem(Messages.Stats.ELEVATION_RANGE, metersText(max?.let { high -> min?.let { high - it } }), isFromElevation = true),
            ),
        )
    val time = stats.time ?: return listOf(distance)
    return listOf(
        distance,
        StatGroup(
            Messages.Stats.GROUP_TIME,
            listOf(
                StatItem(Messages.Stats.STARTED_AT, dateTimeText(time.startedAt, zone)),
                StatItem(Messages.Stats.ENDED_AT, dateTimeText(time.endedAt, zone)),
                StatItem(Messages.Stats.TOTAL_TIME, durationText(time.totalMs)),
                StatItem(Messages.Stats.MOVING_TIME, durationText(time.movingMs)),
                // 取畫面上兩個時間的差, 使三者一致.
                StatItem(Messages.Stats.STILL_TIME, durationText(time.totalMs / MS_PER_S * MS_PER_S - time.movingMs / MS_PER_S * MS_PER_S)),
            ),
        ),
        StatGroup(
            Messages.Stats.GROUP_SPEED,
            listOf(
                StatItem(Messages.Stats.AVERAGE_SPEED, speedText(time.avgMps?.toFloat())),
                StatItem(Messages.Stats.MOVING_SPEED, speedText(time.movingAvgMps?.toFloat())),
                StatItem(Messages.Stats.MAX_SPEED, speedText(time.maxMps?.toFloat())),
            ),
        ),
    )
}

/** 游標的資訊的各項 (PES §8.2). 游標處沒有時刻時, 不含時刻與經過時間. */
internal fun cursorItems(
    sample: ProfileSample,
    zone: ZoneId = ZoneId.systemDefault(),
): List<StatItem> =
    listOfNotNull(
        StatItem(Messages.Stats.CURSOR_DISTANCE, distanceText(sample.distanceM)),
        StatItem(Messages.Stats.CURSOR_ELEVATION, metersText(sample.elevationM)),
        StatItem(Messages.Stats.CURSOR_SLOPE, sample.slopeDeg?.let { "${it.roundToInt()}°" } ?: Messages.Common.NO_DATA),
        sample.timeMs?.let { StatItem(Messages.Stats.CURSOR_TIME, TIME.format(Instant.ofEpochMilli(it).atZone(zone))) },
        sample.elapsedMs?.let { StatItem(Messages.Stats.CURSOR_ELAPSED, durationText(it)) },
    )

/** 地點的類別的名稱. */
internal val ProfileMark.kindName: String get() = Messages.PLACE_KINDS[place.kind].orEmpty()

private fun optionalDistance(meters: Double?): String = meters?.let(::distanceText) ?: Messages.Common.NO_DATA

internal fun dateTimeText(
    ms: Long,
    zone: ZoneId,
): String = DATE_TIME.format(Instant.ofEpochMilli(ms).atZone(zone))

private const val MS_PER_S = 1000L
private val DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT)
private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)
