package io.github.nexgus.jiudge.mockup.screens.map.basemap

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.PathRecord
import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.screens.map.MapCamera
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.theme.JiudgeTheme

/*
 * 僅供開發時自我檢查的預覽, 正式畫面不呼叫. 一個畫面內含全部路線種類, 標記, 坡度與里程,
 * 以及現在位置, 暫定連線, 指定地點, 辨識到的符號, 候選點與準心.
 */

private fun PathRecord.overlay(
    kind: OverlayRouteKind,
    guided: Boolean = false,
    selected: Boolean = false,
    dimmed: Boolean = false,
    movingWaypoint: Int? = null,
): OverlayRoute =
    OverlayRoute(
        id = id,
        kind = kind,
        parts = parts,
        waypoints =
            waypoints.mapIndexed { i, w ->
                OverlayWaypoint(parts[w.part][w.index].p, fixed = w.fixed, selected = i == 1)
            },
        photos = photos.map { OverlayPhoto(it, Format.clock(it.time).take(5)) },
        guided = guided,
        selected = selected,
        dimmed = dimmed,
        movingWaypoint = movingWaypoint,
    )

@Preview(widthDp = 393, heightDp = 808)
@Composable
private fun MapOverlaysPreview() {
    val byId = SampleData.paths.associateBy { it.id }
    val live = SampleData.liveRecording(continuing = false)
    val liveEnd = live.last().last()
    val scene =
        OverlayScene(
            routes =
                listOf(
                    byId.getValue(SampleData.OUT_AND_BACK_TRACK_ID).overlay(OverlayRouteKind.TRACK, selected = true),
                    byId.getValue(SampleData.PHOTO_TRACK_ID).overlay(OverlayRouteKind.TRACK, dimmed = true),
                    byId.getValue("pln-nanya").overlay(OverlayRouteKind.PLAN, guided = true),
                    byId.getValue("pln-river-import").overlay(OverlayRouteKind.PLAN_EDITING, movingWaypoint = 2),
                    byId.getValue("pln-teapot").overlay(OverlayRouteKind.MEASURE),
                    OverlayRoute("live", OverlayRouteKind.RECORDING, live),
                    OverlayRoute("back", OverlayRouteKind.RETURN_TO_START, live.reversed().map { it.reversed() }),
                ),
            slopeOn = true,
            mileageOn = true,
            provisionalFrom = liveEnd.p,
            location = OverlayLocation(MapPoint(liveEnd.x + 60, liveEnd.y + 40), OverlayFix.GPS, 30f, 25f),
            pin = MapPoint(2511.0, 2458.0),
            pinLabel = "燦光寮山",
            identified = MapPoint(2100.0, 3000.0),
            candidates = listOf(MapPoint(1700.0, 2600.0), MapPoint(1720.0, 2630.0)),
            crosshair = OverlayCrosshair(snapped = true, busy = true),
        )
    JiudgeTheme(dark = false) {
        BaseMapView(camera = MapCamera(MapPoint(2600.0, 2900.0), 6.0), onCameraChange = {}, drawLabels = false) {
            MapOverlays(it, scene)
        }
    }
}
