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
        photos = photos.map { OverlayPhoto(it.at, Format.clock(it.time).take(5)) },
        guided = guided,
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
                    byId.getValue(SampleData.OUT_AND_BACK_TRACK_ID).overlay(OverlayRouteKind.TRACK),
                    byId.getValue(SampleData.PHOTO_TRACK_ID).overlay(OverlayRouteKind.TRACK, dimmed = true),
                    byId.getValue("pln-shimen-main").overlay(OverlayRouteKind.PLAN, guided = true),
                    byId.getValue("pln-river-import").overlay(OverlayRouteKind.PLAN_EDITING, movingWaypoint = 2),
                    byId.getValue("pln-small-qilai").overlay(OverlayRouteKind.MEASURE),
                    OverlayRoute("live", OverlayRouteKind.RECORDING, live),
                    OverlayRoute("back", OverlayRouteKind.RETURN_TO_START, live.reversed().map { it.reversed() }),
                ),
            slopeOn = true,
            mileageOn = true,
            provisionalFrom = liveEnd.p,
            location = OverlayLocation(MapPoint(liveEnd.x + 60, liveEnd.y + 40), OverlayFix.GPS, 30f, 25f),
            pin = MapPoint(3330.0, 3720.0),
            pinLabel = "石門山觀景台",
            identified = MapPoint(1500.0, 4350.0),
            candidates = listOf(MapPoint(1700.0, 3850.0), MapPoint(1720.0, 3880.0)),
            crosshair = OverlayCrosshair(snapped = true, busy = true),
        )
    JiudgeTheme(dark = false) {
        FakeMapView(camera = MapCamera(MapPoint(2600.0, 2900.0), 6.0), onCameraChange = {}) {
            MapOverlays(it, scene)
        }
    }
}
