package io.github.nexgus.jiudge.feature.map

import androidx.compose.runtime.Composable
import io.github.nexgus.jiudge.core.storage.MapOrientation
import io.github.nexgus.jiudge.feature.planning.PlanMode
import io.github.nexgus.jiudge.service.recording.RecInfo
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.ui.BannerLevel
import io.github.nexgus.jiudge.ui.LightDarkPreview
import io.github.nexgus.jiudge.ui.Messages

private val RUNNING =
    RecordingView(info = RecInfo(distanceM = 12_340.0, finishedMs = 19_442_000, ascentM = 1_234.0), pointCount = 900, photoCount = 12)
private val ALERTED = RUNNING.copy(hasAlert = true)
private val PAUSED = RUNNING.copy(isPaused = true)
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
        card = CardDetails(ascentM = 1_234.0, photoCount = 12),
        recordingState = if (recording.isPaused) RecState.PAUSED else RecState.RECORDING,
        isPhotosOn = true,
    ),
    recording,
)

@LightDarkPreview
@ShapePreviews
@Composable
private fun RecordingBarPreview() = RecordingPreview(RUNNING)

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
private fun RecordingPanelPreview() = RecordingPreview(RUNNING, MapUi(card = MapCard.RecordingPanel))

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
private fun RecordingRouteCardPreview() = RecordingPreview(RUNNING, MapUi(card = MapCard.RouteCard(PLAN_ROUTE.id)))
