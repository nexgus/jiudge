package io.github.nexgus.jiudge.core.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.core.elevation.Elevation
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.places.PlaceKind
import io.github.nexgus.jiudge.core.places.ProfileMark
import org.mapsforge.core.model.LatLong
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// core/ 不引用 ui/ 的佈景, 因此預覽自帶 UX 表 3-1 的色值.
private val LIGHT =
    ChartColors(
        grid = 0xFFC1C9BE.toInt(),
        label = 0xFF414941.toInt(),
        cursor = 0xFF181D18.toInt(),
        place = 0xFF326941.toInt(),
        halo = 0xFFF6FBF2.toInt(),
        junction = 0xFF717970.toInt(),
        dark = false,
    )
private val DARK =
    ChartColors(
        grid = 0xFF414941.toInt(),
        label = 0xFFC1C9BE.toInt(),
        cursor = 0xFFDFE4DC.toInt(),
        place = 0xFF99D4A2.toInt(),
        halo = 0xFF101510.toInt(),
        junction = 0xFF8B9389.toInt(),
        dark = true,
    )

private const val POINTS = 160
private const val STEP_MS = 60_000L
private const val REST_MS = 25 * 60_000L

/** 分為兩個錄製區段, 上山後在山頂休息並暫停, 再下山. 有一小段沒有高程資料. */
private val STATS: TraceStats by lazy {
    val points = List(POINTS) { LatLong(25.17 + it * 0.00045, 121.52) }
    val sections = listOf(points.take(POINTS / 2), points.drop(POINTS / 2))
    val times = sections.map { section -> section.map { points.indexOf(it) * STEP_MS } }
    TraceStatsCalculator.compute(sections, times, listOf(times[0].last() + REST_MS, null)) { lat, _ ->
        val at = (lat - 25.17) / (POINTS * 0.00045)
        if (at in 0.86..0.89) {
            Elevation.OutOfCoverage
        } else {
            Elevation.Value((760 - 330 * cos(at * 2 * PI) + 45 * sin(at * 31)).toFloat())
        }
    }
}

private fun mark(
    name: String,
    at: Double,
    kind: PlaceKind? = PlaceKind.SUMMIT,
): ProfileMark {
    val sample = (STATS.profile.samples.size * at).toInt()
    val place = kind?.let { Place(name, it.code, null, LatLong(25.17, 121.52), null) }
    return ProfileMark(name, sample, addedId = if (kind == null) "0a1b2c3d" else null, place = place)
}

private val MARKS: List<ProfileMark> by lazy {
    listOf(
        mark("冷水坑登山口", 0.0, PlaceKind.TRAILHEAD),
        mark("觀瀑平台", 0.2, PlaceKind.VIEWPOINT),
        mark("午餐的大石頭", 0.33, kind = null),
        mark("七星山東峰", 0.47),
        mark("七星山", 0.52),
        mark("七星山主峰觀景平台", 0.55, PlaceKind.VIEWPOINT),
        mark("苗圃登山口", 0.999, PlaceKind.TRAILHEAD),
    )
}

@Preview(name = "直式", widthDp = 412, heightDp = 300)
@Preview(name = "橫式", widthDp = 520, heightDp = 260)
@Preview(name = "字級最大", widthDp = 412, heightDp = 300, fontScale = 2f)
private annotation class ChartPreviews

@Composable
private fun ChartPreview(
    colors: ChartColors,
    axis: Axis,
    cursor: Int? = null,
    marks: List<ProfileMark> = MARKS,
) {
    Box(Modifier.background(Color(colors.halo))) {
        ElevationProfileChart(
            stats = STATS,
            marks = marks,
            axis = axis,
            cursor = cursor,
            colors = colors,
            onCursor = {},
            onMarkTap = {},
            markDescription = { it.name },
            onInfoFits = {},
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(Modifier.background(Color(colors.grid), RoundedCornerShape(12.dp)).padding(12.dp)) {
                BasicText("距離 2.1 km", color = { Color(colors.cursor) })
                BasicText("海拔 698 m", color = { Color(colors.cursor) })
            }
        }
    }
}

@ChartPreviews
@Composable
private fun DistanceLightPreview() = ChartPreview(LIGHT, Axis.DISTANCE)

@ChartPreviews
@Composable
private fun DistanceDarkPreview() = ChartPreview(DARK, Axis.DISTANCE, cursor = 70)

@ChartPreviews
@Composable
private fun TimeLightPreview() = ChartPreview(LIGHT, Axis.TIME, cursor = 70)

@ChartPreviews
@Composable
private fun TimeDarkPreview() = ChartPreview(DARK, Axis.TIME)

@Preview(name = "沒有地點", widthDp = 412, heightDp = 300)
@Composable
private fun PlainPreview() = ChartPreview(LIGHT, Axis.DISTANCE, marks = emptyList())
