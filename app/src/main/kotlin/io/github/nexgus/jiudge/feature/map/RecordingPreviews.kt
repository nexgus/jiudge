package io.github.nexgus.jiudge.feature.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.nexgus.jiudge.core.storage.MapOrientation
import io.github.nexgus.jiudge.feature.planning.PlanMode
import io.github.nexgus.jiudge.service.recording.GuidanceTarget
import io.github.nexgus.jiudge.service.recording.RecInfo
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.ui.BannerLevel
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightDarkPreview
import io.github.nexgus.jiudge.ui.Messages

private val RUNNING =
    RecordingView(info = RecInfo(distanceM = 12_340.0, finishedMs = 19_442_000, ascentM = 1_234.0), pointCount = 900, photoCount = 12)
private val GUIDED = RUNNING.copy(guidance = GuidanceView(3_210.0, hasArrived = false))
private val ALERTED = GUIDED.copy(hasAlert = true)
private val PAUSED = RUNNING.copy(isPaused = true, guidance = GuidanceView(0.0, hasArrived = true))
private val LOCATING = RecordingView(isLocating = true, accuracyM = 35)
private val ALERTS =
    listOf(
        MapBanner(MapBannerKind.LOCATION_OFF, BannerLevel.ERROR, Messages.Recording.LOCATION_OFF),
        MapBanner(MapBannerKind.NOTIFICATIONS, BannerLevel.WARNING, Messages.Recording.NOTIFICATIONS_OFF),
    )

@Composable
private fun RecordingPreview(
    recording: RecordingView,
    ui: MapUi = MapUi(),
    planMode: PlanMode? = null,
    banners: List<MapBanner> = emptyList(),
) = MapPreview(
    MapScreenModel(
        ui,
        ui.mode(planMode),
        banners,
        MapOrientation.NORTH_UP,
        LocationKeyIcon.READY,
        switches = MapSwitches(isMileageOn = true, isSlopeOn = false, isTrailsOnTop = false),
        routes = listOf(TRACK_ROUTE, PLAN_ROUTE),
        card = CardDetails(ascentM = 1_234.0),
        recordingState = if (recording.isPaused) RecState.PAUSED else RecState.RECORDING,
        guided = PLAN_ROUTE.id,
        isPhotosOn = true,
    ),
    recording,
)

@LightDarkPreview
@ShapePreviews
@Composable
private fun RecordingBarPreview() = RecordingPreview(GUIDED)

@LightDarkPreview
@ShapePreviews
@Composable
private fun RecordingAlertPreview() = RecordingPreview(ALERTED, banners = ALERTS)

@LightDarkPreview
@ShapePreviews
@Composable
private fun RecordingLocatingPreview() = RecordingPreview(LOCATING)

@LightDarkPreview
@ShapePreviews
@Composable
private fun RecordingPanelPreview() = RecordingPreview(GUIDED, MapUi(card = MapCard.RecordingPanel))

@LightDarkPreview
@ShapePreviews
@Composable
private fun RecordingPausedPreview() = RecordingPreview(PAUSED, MapUi(card = MapCard.RecordingPanel))

@LightDarkPreview
@ShapePreviews
@Composable
private fun RecordingHiddenPreview() = RecordingPreview(ALERTED, MapUi(isHidden = true))

@LightDarkPreview
@ShapePreviews
@Composable
private fun RecordingIdentifyPreview() = RecordingPreview(RUNNING, MapUi(isIdentifying = true))

@LightDarkPreview
@ShapePreviews
@Composable
private fun GuidedRouteCardPreview() = RecordingPreview(RUNNING, MapUi(card = MapCard.RouteCard(PLAN_ROUTE.id)))

@LightDarkPreview
@Preview(name = "橫式, 字級最大", widthDp = 720, heightDp = 360, fontScale = 2f)
@Preview(name = "字級最大", widthDp = 360, heightDp = 720, fontScale = 2f)
@Composable
private fun GuidanceDialogPreview() =
    JiudgeTheme {
        GuidanceDialog(
            routes = listOf(TRACK_ROUTE, PLAN_ROUTE),
            target = GuidanceTarget.Path(PLAN_ROUTE.file, PLAN_ROUTE.path.name, PLAN_ROUTE.parts, reversed = false),
            canBacktrack = true,
            onRoute = {},
            onBacktrack = {},
            onReverse = {},
            onEnd = {},
            onClose = {},
        )
    }
