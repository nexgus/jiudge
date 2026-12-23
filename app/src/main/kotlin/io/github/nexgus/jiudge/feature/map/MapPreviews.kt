package io.github.nexgus.jiudge.feature.map

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import io.github.nexgus.jiudge.core.geo.CoordFormat
import io.github.nexgus.jiudge.core.geo.CoordinateReading
import io.github.nexgus.jiudge.core.location.SignalRating
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.overlay.CrosshairTarget
import io.github.nexgus.jiudge.core.paths.PhotoMark
import io.github.nexgus.jiudge.core.paths.PlanSegment
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.storage.MapOrientation
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.ScreenOrientation
import io.github.nexgus.jiudge.feature.planning.MovingPoint
import io.github.nexgus.jiudge.feature.planning.PlanDoc
import io.github.nexgus.jiudge.feature.planning.PlanKey
import io.github.nexgus.jiudge.feature.planning.PlanMode
import io.github.nexgus.jiudge.feature.planning.PlanOperation
import io.github.nexgus.jiudge.feature.planning.PlanState
import io.github.nexgus.jiudge.feature.planning.PlanTotals
import io.github.nexgus.jiudge.service.download.ItemStatus
import io.github.nexgus.jiudge.ui.BannerLevel
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightDarkPreview
import io.github.nexgus.jiudge.ui.Messages
import org.mapsforge.core.model.LatLong

@Preview(name = "橫式", widthDp = 800, heightDp = 360)
@Preview(name = "橫式, 深色", widthDp = 800, heightDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "字級最大", widthDp = 360, heightDp = 720, fontScale = 2f)
@Preview(name = "橫式, 字級最大", widthDp = 720, heightDp = 360, fontScale = 2f)
private annotation class ShapePreviews

private val SUMMIT = LatLong(25.17669, 121.52166)
private val SUMMIT_PLACE = PickedPlace.Named(Place("大屯山", "summit", 1092, SUMMIT, "臺北市北投區"))
private val SYMBOL = SymbolCandidate("步道", "大屯山步道", null, "石階", null, 3.0, SUMMIT)

private val LOCATION_BANNER = MapBanner(MapBannerKind.LOCATION_ACCESS, BannerLevel.WARNING, Messages.Permission.NOT_ALLOWED_BANNER)
private val UPDATE_BANNER =
    MapBanner(
        MapBannerKind.UPDATE_PROGRESS,
        BannerLevel.INFO,
        Messages.MapUpdate.progressBanner(Messages.MapDataItem.BASEMAP, "40%"),
        percent = 40,
    )
private val HINT_BANNER = MapBanner(MapBannerKind.IDENTIFY_HINT, BannerLevel.INFO, Messages.Identify.HINT)

@Composable
private fun MapPreview(
    ui: MapUi,
    banners: List<MapBanner> = emptyList(),
    orientation: MapOrientation = MapOrientation.NORTH_UP,
    card: CardDetails = CardDetails(),
) = MapPreview(MapScreenModel(ui, ui.mode(null), banners, orientation, LocationKeyIcon.READY, card = card, isLocated = true))

@Composable
private fun MapPreview(model: MapScreenModel) {
    JiudgeTheme {
        MapScreenContent(
            model = model,
            rotation = { if (model.orientation == MapOrientation.HEADING_UP) 40f else 0f },
            markerOnScreen = { null },
            actions = NoActions,
            onLayout = {},
        ) { Box(Modifier.fillMaxSize().background(Color(0xFFE6EBD8))) }
    }
}

@LightDarkPreview
@ShapePreviews
@Composable
private fun MapStatePreview() = MapPreview(MapUi(), listOf(LOCATION_BANNER, UPDATE_BANNER), MapOrientation.HEADING_UP)

@LightDarkPreview
@Composable
private fun HiddenPreview() = MapPreview(MapUi(isHidden = true), listOf(UPDATE_BANNER))

@LightDarkPreview
@ShapePreviews
@Composable
private fun PlaceCardPreview() =
    MapPreview(
        MapUi(card = MapCard.PlaceCard(SUMMIT_PLACE)),
        card = CardDetails(distance = Messages.Search.distance("3.42 km", "東北")),
    )

@LightDarkPreview
@ShapePreviews
@Composable
private fun CoordinateCardPreview() =
    MapPreview(MapUi(card = MapCard.CoordinateCard(SUMMIT)), listOf(LOCATION_BANNER), card = CardDetails(elevationM = 1088f))

@LightDarkPreview
@ShapePreviews
@Composable
private fun IdentifyPreview() = MapPreview(MapUi(isIdentifying = true, symbol = SYMBOL), listOf(HINT_BANNER))

@LightDarkPreview
@ShapePreviews
@Composable
private fun SearchPreview() {
    val reading = CoordinateReading(SUMMIT, CoordFormat.TWD97, 121)
    val rows = listOf(SearchRow.Coordinate(PickedPlace.Typed(reading), "臺北市北投區"), SearchRow.Named(SUMMIT_PLACE))
    JiudgeTheme { PlaceSearchView("大屯", SearchContent(rows, Messages.Search.TOO_MANY), {}, {}, {}) }
}

@LightDarkPreview
@ShapePreviews
@Composable
private fun LocationInfoPreview() {
    val rows =
        listOf(
            LocationInfoRow(Messages.Location.ELEVATION_DEM, "1088 m"),
            LocationInfoRow(Messages.Location.ELEVATION_GNSS, "1095 m"),
            LocationInfoRow(Messages.Location.STATUS, Messages.Location.STATUS_SATELLITE),
            LocationInfoRow(Messages.Location.SATELLITES, "14／27"),
            LocationInfoRow(Messages.Location.SIGNAL, "23 dB-Hz", SignalRating.WEAK),
            LocationInfoRow(Messages.Location.SPEED, "3.2 km/h"),
        )
    JiudgeTheme { LocationInfoDialog(SUMMIT, rows, {}, {}) }
}

@LightDarkPreview
@ShapePreviews
@Composable
private fun SettingsPreview() = JiudgeTheme { SettingsDialog(ScreenOrientation.AUTO, true, {}, {}, {}) }

@LightDarkPreview
@ShapePreviews
@Composable
private fun AboutPreview() = JiudgeTheme { AboutDialog("1.0.0+a1b2c3d", "v2026.12.01", {}) }

@LightDarkPreview
@ShapePreviews
@Composable
private fun CandidatesPreview() = JiudgeTheme { CandidatesDialog(listOf(SYMBOL, SYMBOL.copy(symbol = null, name = null)), {}, {}) }

@LightDarkPreview
@ShapePreviews
@Composable
private fun MapUpdatePreview() {
    val text = Messages.MapUpdate
    val model =
        MapUpdateModel(
            version = text.currentVersion("v2026.12.01"),
            rows =
                listOf(
                    MapUpdateRow(ItemStatus.NEWER, text.itemNewer(Messages.MapDataItem.BASEMAP, "2026-12-20")),
                    MapUpdateRow(ItemStatus.UP_TO_DATE, text.itemLatest(Messages.MapDataItem.STYLE)),
                    MapUpdateRow(ItemStatus.CHECK_FAILED, text.itemCheckFailed(Messages.MapDataItem.DEM)),
                    MapUpdateRow(ItemStatus.UNKNOWN, text.itemUnknown(Messages.MapDataItem.ROUTING)),
                ),
            message = text.noSpace("940 MB", "512 MB"),
            button = MapUpdateButton(text.update("312 MB"), emptyList(), isEnabled = false),
            canRetry = true,
        )
    JiudgeTheme { MapUpdateDialog(model, {}, {}, {}, {}, {}) }
}

@LightDarkPreview
@Composable
private fun MapUpdateCheckingPreview() {
    val text = Messages.MapUpdate
    val model = MapUpdateModel(text.currentVersion("v2026.12.01"), isChecking = true, message = text.CHECKING)
    JiudgeTheme { MapUpdateDialog(model, {}, {}, {}, {}, {}) }
}

@LightDarkPreview
@Composable
private fun MapUpdateRunningPreview() {
    val text = Messages.Download.downloading(Messages.MapDataItem.BASEMAP, "42%")
    val model = MapUpdateModel(Messages.MapUpdate.currentVersion("v2026.12.01"), message = text, percent = 42)
    JiudgeTheme { MapUpdateDialog(model, {}, {}, {}, {}, {}) }
}

@LightDarkPreview
@Composable
private fun MapUpdateReadyPreview() {
    val text = Messages.MapUpdate
    val model = MapUpdateModel(text.currentVersion("v2026.12.01"), message = text.READY, canApply = true)
    JiudgeTheme { MapUpdateDialog(model, {}, {}, {}, {}, {}) }
}

private val TRACK_ROUTE =
    previewRoute(1, PathKind.TRACK, "大屯山主峰, 南峰與西峰連走, 由清天宮上山, 經面天坪與向天池下山, 一月三日.", 12_340.0, passCount = 2)
private val PLAN_ROUTE = previewRoute(2, PathKind.PLAN, "燦光寮古道至不厭亭", 5_620.0, passCount = 2)

/** 路線的內容只用於顯示, 不繪於預覽的底圖. */
private fun previewRoute(
    id: Long,
    kind: PathKind,
    name: String,
    distanceM: Double,
    passCount: Int = 1,
): OpenedPath {
    val points = listOf(SUMMIT, LatLong(25.18, 121.53))
    val path =
        SavedPath(
            recId = null,
            name = name,
            createdAt = 0,
            origin = SavedPath.ORIGIN_JIUDGE,
            kind = kind,
            waypoints = if (kind == PathKind.PLAN) points else emptyList(),
            photos = if (kind == PathKind.TRACK) List(12) { PhotoMark("$it.jpg", 0, SUMMIT) } else emptyList(),
        )
    return OpenedPath(id, name, path, listOf(points), distanceM, passCount)
}

@Composable
private fun RoutesPreview(
    routes: List<OpenedPath>,
    ui: MapUi = MapUi(),
) = MapPreview(
    MapScreenModel(
        ui,
        ui.mode(null),
        emptyList(),
        MapOrientation.NORTH_UP,
        LocationKeyIcon.READY,
        switches = MapSwitches(isMileageOn = true, isSlopeOn = false),
        routes = routes,
        card = CardDetails(ascentM = 1_234.0),
    ),
)

@LightDarkPreview
@ShapePreviews
@Composable
private fun RoutesOnMapPreview() = RoutesPreview(listOf(TRACK_ROUTE))

@LightDarkPreview
@ShapePreviews
@Composable
private fun RouteCardPreview() = RoutesPreview(listOf(TRACK_ROUTE), MapUi(card = MapCard.RouteCard(TRACK_ROUTE.id)))

@LightDarkPreview
@ShapePreviews
@Composable
private fun PlanCardPreview() = RoutesPreview(listOf(PLAN_ROUTE), MapUi(card = MapCard.RouteCard(PLAN_ROUTE.id)))

@LightDarkPreview
@ShapePreviews
@Composable
private fun RouteListPreview() = RoutesPreview(listOf(PLAN_ROUTE), MapUi(card = MapCard.RouteList))

@LightDarkPreview
@ShapePreviews
@Composable
private fun LongRouteListPreview() =
    RoutesPreview(List(10) { (if (it % 2 == 0) PLAN_ROUTE else TRACK_ROUTE).copy(id = it.toLong()) }, MapUi(card = MapCard.RouteList))

@LightDarkPreview
@ShapePreviews
@Composable
private fun ChooseRoutePreview() = JiudgeTheme { ChooseRouteDialog(listOf(TRACK_ROUTE, PLAN_ROUTE), {}, {}) }

@Composable
private fun PlanningPreview(
    mode: PlanMode,
    target: CrosshairTarget? = null,
    isMoving: Boolean = false,
    busyKey: PlanKey? = null,
) {
    val points = listOf(SUMMIT, LatLong(25.18, 121.53), LatLong(25.19, 121.54))
    val doc = PlanDoc.of(points, points.zipWithNext { from, to -> PlanSegment(listOf(from, to)) })
    val state =
        PlanState(
            mode,
            doc,
            moving = if (isMoving) MovingPoint(doc, 1) else null,
            target = target,
            operation = busyKey?.let { PlanOperation(it, target) },
            totals = PlanTotals(12_340.0, 1_234.0, 1_198.0),
        )
    MapPreview(
        MapScreenModel(
            MapUi(),
            MapUi().mode(mode),
            emptyList(),
            MapOrientation.NORTH_UP,
            LocationKeyIcon.READY,
            switches = MapSwitches(isMileageOn = true, isSlopeOn = false),
            plan = PlanView(mode, state.keys, state.totals, isMoving, state.isComputing),
        ),
    )
}

@LightDarkPreview
@ShapePreviews
@Composable
private fun EditingPreview() = PlanningPreview(PlanMode.EDITING, CrosshairTarget.OnPoint(1))

@LightDarkPreview
@ShapePreviews
@Composable
private fun EditingBusyPreview() = PlanningPreview(PlanMode.EDITING, busyKey = PlanKey.ADD)

@LightDarkPreview
@ShapePreviews
@Composable
private fun EditingMovePreview() = PlanningPreview(PlanMode.EDITING, isMoving = true)

@LightDarkPreview
@ShapePreviews
@Composable
private fun MeasurePreview() = PlanningPreview(PlanMode.MEASURE)

private object NoActions : MapActions {
    override fun openMenu() = Unit

    override fun closeMenu() = Unit

    override fun openPreflight() = Unit

    override fun openMapUpdate() = Unit

    override fun openDialog(dialog: MapDialog) = Unit

    override fun onIdentifyKey() = Unit

    override fun openSearch() = Unit

    override fun onMileageKey() = Unit

    override fun onSlopeKey() = Unit

    override fun onDirectionKey() = Unit

    override fun onLocationKey() = Unit

    override fun startPlan() = Unit

    override fun startMeasure() = Unit

    override fun openFiles() = Unit

    override fun onRoutesKey() = Unit

    override fun onPlanKey(key: PlanKey) = Unit

    override fun identify() = Unit

    override fun selectCandidate(candidate: SymbolCandidate) = Unit

    override fun closeSymbol() = Unit

    override fun closeCard() = Unit

    override fun backToResults() = Unit

    override fun measureToCard() = Unit

    override fun openRouteStats() = Unit

    override fun nextPass() = Unit

    override fun editRoute() = Unit

    override fun closeRoute() = Unit

    override fun openRoute(id: Long) = Unit

    override fun closeAllRoutes() = Unit

    override fun copyCoordinate(text: String) = Unit

    override fun onBanner(kind: MapBannerKind) = Unit

    override fun cancelUpdate() = Unit
}
