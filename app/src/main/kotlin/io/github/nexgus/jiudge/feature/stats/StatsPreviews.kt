package io.github.nexgus.jiudge.feature.stats

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.nexgus.jiudge.core.elevation.Elevation
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.places.PlaceKind
import io.github.nexgus.jiudge.core.places.ProfileMark
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightDarkPreview
import org.mapsforge.core.model.LatLong
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val POINTS = 160
private const val STARTED_AT = 1_791_501_560_000L

/** 五十個字的名稱. */
private const val LONG_NAME = "二〇二六年秋季陽明山東西大縱走第一段小觀音山經大屯山與七星山至擎天崗並於冷水坑下山搭乘公車返回台北市"

private fun stats(
    timeRecord: TimeRecord,
    hasElevation: Boolean = true,
): TraceStats {
    val points = List(POINTS) { LatLong(25.17 + it * 0.0004, 121.52) }
    val known =
        when (timeRecord) {
            TimeRecord.NONE, TimeRecord.REVERSED -> IntRange.EMPTY
            TimeRecord.COMPLETE -> 0 until POINTS
            TimeRecord.PARTIAL -> 0 until POINTS / 2
        }
    val times = listOf(List(POINTS) { i -> (STARTED_AT + i * 75_000L).takeIf { i in known } })
    return TraceStatsCalculator.compute(listOf(points), times, listOf(null)) { lat, _ ->
        val at = (lat - 25.17) / (POINTS * 0.0004)
        if (hasElevation) Elevation.Value((760 - 330 * cos(at * 2 * PI) + 45 * sin(at * 31)).toFloat()) else Elevation.Unreadable
    }
}

private fun mark(
    name: String,
    sample: Int,
    kind: PlaceKind = PlaceKind.SUMMIT,
) = ProfileMark(sample, Place(name, kind.code, null, LatLong(25.17, 121.52), null))

private val MARKS =
    listOf(
        mark("冷水坑登山口", 0, PlaceKind.TRAILHEAD),
        mark(LONG_NAME, 70, PlaceKind.VIEWPOINT),
        mark("七星山東峰", 112),
        mark("七星山", 124),
        mark("苗圃登山口", 230, PlaceKind.TRAILHEAD),
    )

private fun shown(
    title: String = "大屯山西峰-北峰",
    timeRecord: TimeRecord = TimeRecord.COMPLETE,
    hasElevation: Boolean = true,
    cursor: Int? = null,
) = StatsUi(
    title = title,
    timeRecord = timeRecord,
    stats = stats(timeRecord, hasElevation),
    marks = MARKS,
    cursor = cursor,
    canRemovePlaces = true,
)

@Preview(name = "橫式", widthDp = 800, heightDp = 360)
@Preview(name = "字級最大", widthDp = 412, heightDp = 860, fontScale = 2f)
@Preview(name = "字級最大, 窄", widthDp = 320, heightDp = 640, fontScale = 2f)
private annotation class SizePreviews

@Composable
private fun StatsPreview(ui: StatsUi) =
    JiudgeTheme {
        StatsContent(ui, StatsActions())
        StatsFailureDialog(ui, StatsActions())
    }

@LightDarkPreview
@SizePreviews
@Composable
private fun TrackPreview() = StatsPreview(shown())

@LightDarkPreview
@SizePreviews
@Composable
private fun LongNamePreview() = StatsPreview(shown(title = LONG_NAME, cursor = 70))

@LightDarkPreview
@SizePreviews
@Composable
private fun CursorPreview() = StatsPreview(shown(cursor = 40))

@LightDarkPreview
@SizePreviews
@Composable
private fun PlacePreview() = StatsPreview(shown(cursor = 112))

@LightDarkPreview
@SizePreviews
@Composable
private fun PlanPreview() = StatsPreview(shown(title = "新規劃", timeRecord = TimeRecord.NONE, cursor = 40).copy(canRemovePlaces = false))

@LightDarkPreview
@SizePreviews
@Composable
private fun PartialTimePreview() = StatsPreview(shown(timeRecord = TimeRecord.PARTIAL))

@LightDarkPreview
@SizePreviews
@Composable
private fun ReversedTimePreview() = StatsPreview(shown(timeRecord = TimeRecord.REVERSED))

@LightDarkPreview
@Composable
private fun NoElevationPreview() = StatsPreview(shown(hasElevation = false))

@LightDarkPreview
@Composable
private fun CalculatingPreview() = StatsPreview(StatsUi(title = "大屯山西峰-北峰", timeRecord = TimeRecord.COMPLETE))

@LightDarkPreview
@Composable
private fun FailedPreview() =
    StatsPreview(StatsUi(title = "大屯山西峰-北峰", timeRecord = TimeRecord.COMPLETE, failure = ErrorCode.STATS_FAILED.reason))
