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
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.storage.MapOrientation
import io.github.nexgus.jiudge.core.storage.ScreenOrientation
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
) {
    JiudgeTheme {
        MapScreenContent(
            model = MapScreenModel(ui, banners, orientation, LocationKeyIcon.READY, card),
            rotation = { if (orientation == MapOrientation.HEADING_UP) 40f else 0f },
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
private fun IdentifyPreview() = MapPreview(MapUi(mode = MapMode.IDENTIFY, symbol = SYMBOL), listOf(HINT_BANNER))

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
    JiudgeTheme { MapUpdateDialog(model, {}, {}, {}) }
}

@LightDarkPreview
@Composable
private fun MapUpdateCheckingPreview() {
    val text = Messages.MapUpdate
    val model = MapUpdateModel(text.currentVersion("v2026.12.01"), isChecking = true, message = text.CHECKING)
    JiudgeTheme { MapUpdateDialog(model, {}, {}, {}) }
}

private object NoActions : MapActions {
    override fun openMenu() = Unit

    override fun closeMenu() = Unit

    override fun openPreflight() = Unit

    override fun openMapUpdate() = Unit

    override fun openDialog(dialog: MapDialog) = Unit

    override fun onIdentifyKey() = Unit

    override fun openSearch() = Unit

    override fun onDirectionKey() = Unit

    override fun onLocationKey() = Unit

    override fun identify() = Unit

    override fun selectCandidate(candidate: SymbolCandidate) = Unit

    override fun closeSymbol() = Unit

    override fun closeCard() = Unit

    override fun backToResults() = Unit

    override fun copyCoordinate(text: String) = Unit

    override fun onBanner(kind: MapBannerKind) = Unit

    override fun cancelUpdate() = Unit
}
