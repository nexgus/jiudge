package io.github.nexgus.jiudge.feature.stats

import io.github.nexgus.jiudge.core.elevation.ProfileSample
import io.github.nexgus.jiudge.core.elevation.SlopeClass
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.paths.HiddenPlace
import io.github.nexgus.jiudge.core.places.ProfileMark
import io.github.nexgus.jiudge.core.profile.Axis
import io.github.nexgus.jiudge.feature.map.distanceText
import io.github.nexgus.jiudge.feature.map.metersText
import io.github.nexgus.jiudge.feature.map.speedText
import io.github.nexgus.jiudge.ui.Messages
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** 統計畫面目前的內容. */
internal data class StatsUi(
    /** 讀取完成之前為空字串. */
    val title: String = "",
    val isTrack: Boolean = false,
    /** 計算完成之前為 null. */
    val stats: TraceStats? = null,
    val axis: Axis = Axis.DISTANCE,
    val marks: List<ProfileMark> = emptyList(),
    /** 游標所在的取樣點. */
    val cursor: Int? = null,
    /** 使用者點選的地點. 數個地點在同一個取樣點時, 用於決定游標在哪一個地點上. */
    val picked: ProfileMark? = null,
    /** 已移除的自動標示的地點. */
    val hidden: List<HiddenPlace> = emptyList(),
    /** 檔案尚未定案的對象不能增減地點 (PES §8.4). */
    val canEditPlaces: Boolean = false,
    val dialog: StatsDialog? = null,
    /** 讀取或計算失敗的原因. */
    val failure: String? = null,
) {
    /** 沒有任何海拔時不顯示剖面圖. */
    val hasElevation: Boolean = stats?.profile?.samples?.any { it.elevationM != null } == true

    /** 總時間為零時不能以時間為橫軸 (PES §8.3). */
    val canSelectTime: Boolean get() = hasElevation && (stats?.time?.totalMs ?: 0) > 0

    val canRestorePlaces: Boolean get() = canEditPlaces && hidden.isNotEmpty()

    val cursorSample: ProfileSample? get() = cursor?.let { stats?.profile?.samples?.getOrNull(it) }

    /** 游標所在的地點. 游標不在地點上時為 null. */
    val cursorMark: ProfileMark?
        get() {
            val here = marks.filter { it.sample == cursor }
            return here.firstOrNull { it.addedId == picked?.addedId && it.place == picked?.place } ?: here.firstOrNull()
        }

    /** 游標處可對地點進行的操作 (PES §8.4). [canEditPlaces] 為 false 時全部停用. */
    val placeActions: List<PlaceAction>
        get() {
            val mark = cursorMark
            return when {
                cursorSample == null -> emptyList()
                mark == null -> listOf(PlaceAction.ADD)
                mark.addedId != null -> listOf(PlaceAction.RENAME, PlaceAction.REMOVE)
                else -> listOf(PlaceAction.REMOVE)
            }
        }
}

internal enum class PlaceAction(
    val label: String,
) {
    ADD(Messages.Stats.ADD_PLACE),
    RENAME(Messages.Stats.RENAME_PLACE),
    REMOVE(Messages.Stats.REMOVE_PLACE),
}

internal sealed interface StatsDialog {
    /** 在取樣點 [sample] 加入地點. */
    data class Add(
        val sample: Int,
    ) : StatsDialog

    data class Rename(
        val id: String,
        val name: String,
    ) : StatsDialog

    /** 已移除的地點. */
    data object Hidden : StatsDialog
}

/** @property slope 項目名稱前的箭頭所表示的坡度. 沒有箭頭時為 null. */
internal data class StatItem(
    val label: String,
    val value: String,
    val slope: SlopeClass? = null,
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

/** PES 表 8-1 的各組. 時間與速度兩組只用於錄製軌跡. */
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
                StatItem(Messages.Stats.ASCENT, metersText(stats.ascentM), SlopeClass.UP),
                StatItem(Messages.Stats.DESCENT, metersText(stats.descentM), SlopeClass.DOWN),
                StatItem(Messages.Stats.UPHILL, optionalDistance(stats.uphillM), SlopeClass.UP),
                StatItem(Messages.Stats.DOWNHILL, optionalDistance(stats.downhillM), SlopeClass.DOWN),
                StatItem(Messages.Stats.MAX_ELEVATION, metersText(max)),
                StatItem(Messages.Stats.MIN_ELEVATION, metersText(min)),
                // 取畫面上兩個海拔的差, 使三者一致.
                StatItem(Messages.Stats.ELEVATION_RANGE, metersText(if (max != null && min != null) max - min else null)),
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
                StatItem(Messages.Stats.STILL_TIME, secondsText(time.totalMs / MS_PER_S - time.movingMs / MS_PER_S)),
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

/** 游標的資訊的各項 (PES §8.2). 規劃路線沒有時刻與經過時間. */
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
internal val ProfileMark.kindName: String get() = place?.let { placeKindName(it.kind) } ?: Messages.Stats.ADDED_KIND

internal fun placeKindName(code: String): String = Messages.PLACE_KINDS[code].orEmpty()

/** "時:分:秒", 不足一秒者捨去. */
internal fun durationText(ms: Long): String = secondsText(ms / MS_PER_S)

private fun secondsText(seconds: Long): String = String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)

private fun optionalDistance(meters: Double?): String = meters?.let(::distanceText) ?: Messages.Common.NO_DATA

private fun dateTimeText(
    ms: Long,
    zone: ZoneId,
): String = DATE_TIME.format(Instant.ofEpochMilli(ms).atZone(zone))

private const val MS_PER_S = 1000L
private val DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT)
private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)
