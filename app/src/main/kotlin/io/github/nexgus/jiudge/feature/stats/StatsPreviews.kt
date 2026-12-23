package io.github.nexgus.jiudge.feature.stats

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.nexgus.jiudge.core.elevation.Elevation
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.paths.HiddenPlace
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
    isTrack: Boolean,
    hasElevation: Boolean = true,
): TraceStats {
    val points = List(POINTS) { LatLong(25.17 + it * 0.0004, 121.52) }
    val times = listOf(List(POINTS) { STARTED_AT + it * 75_000L }).takeIf { isTrack }
    return TraceStatsCalculator.compute(listOf(points), times, times?.map { null }) { lat, _ ->
        val at = (lat - 25.17) / (POINTS * 0.0004)
        if (hasElevation) Elevation.Value((760 - 330 * cos(at * 2 * PI) + 45 * sin(at * 31)).toFloat()) else Elevation.Unreadable
    }
}

private fun mark(
    name: String,
    sample: Int,
    kind: PlaceKind? = PlaceKind.SUMMIT,
): ProfileMark {
    val place = kind?.let { Place(name, it.code, null, LatLong(25.17, 121.52), null) }
    return ProfileMark(name, sample, addedId = if (kind == null) "0a1b2c3d" else null, place = place)
}

private val MARKS =
    listOf(
        mark("冷水坑登山口", 0, PlaceKind.TRAILHEAD),
        mark(LONG_NAME, 70, kind = null),
        mark("七星山東峰", 112),
        mark("七星山", 124),
        mark("苗圃登山口", 230, PlaceKind.TRAILHEAD),
    )

private val HIDDEN =
    listOf(
        HiddenPlace("夢幻湖觀景平台", PlaceKind.VIEWPOINT.code, LatLong(25.17, 121.52)),
        HiddenPlace("小油坑遊憩區旁的舊登山口", PlaceKind.TRAILHEAD.code, LatLong(25.18, 121.52)),
    )

private fun shown(
    title: String = "大屯山西峰-北峰",
    isTrack: Boolean = true,
    hasElevation: Boolean = true,
    cursor: Int? = null,
    dialog: StatsDialog? = null,
) = StatsUi(
    title = title,
    isTrack = isTrack,
    stats = stats(isTrack, hasElevation),
    marks = MARKS,
    cursor = cursor,
    hidden = HIDDEN,
    canEditPlaces = true,
    dialog = dialog,
)

@Preview(name = "橫式", widthDp = 800, heightDp = 360)
@Preview(name = "字級最大", widthDp = 412, heightDp = 860, fontScale = 2f)
@Preview(name = "字級最大, 窄", widthDp = 320, heightDp = 640, fontScale = 2f)
private annotation class SizePreviews

@Composable
private fun StatsPreview(ui: StatsUi) =
    JiudgeTheme {
        StatsContent(ui, StatsActions())
        StatsDialogs(ui, StatsActions())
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
private fun PlanPreview() = StatsPreview(shown(title = "新規劃", isTrack = false, cursor = 40).copy(canEditPlaces = false))

@LightDarkPreview
@Composable
private fun NoElevationPreview() = StatsPreview(shown(hasElevation = false))

@LightDarkPreview
@Composable
private fun CalculatingPreview() = StatsPreview(StatsUi(title = "大屯山西峰-北峰", isTrack = true))

@LightDarkPreview
@Composable
private fun FailedPreview() = StatsPreview(StatsUi(title = "大屯山西峰-北峰", isTrack = true, failure = ErrorCode.STATS_FAILED.reason))

@LightDarkPreview
@SizePreviews
@Composable
private fun AddPlacePreview() = StatsPreview(shown(cursor = 40, dialog = StatsDialog.Add(40)))

@LightDarkPreview
@SizePreviews
@Composable
private fun RenamePlacePreview() = StatsPreview(shown(cursor = 70, dialog = StatsDialog.Rename("0a1b2c3d", LONG_NAME)))

@LightDarkPreview
@SizePreviews
@Composable
private fun HiddenPlacesPreview() = StatsPreview(shown(dialog = StatsDialog.Hidden))
