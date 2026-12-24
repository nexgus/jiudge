package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.feature.planning.PlanMode
import io.github.nexgus.jiudge.feature.transfer.MapMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong

/** PES 表 11-5 中地圖狀態與符號說明模式的各列. */
class MapUiTest {
    private val at = LatLong(24.0, 121.0)
    private val card = MapCard.CoordinateCard(at)
    private val place = PickedPlace.Named(Place("玉山主峰", "summit", 3952, at, null))
    private val symbol = SymbolCandidate("步道", null, null, null, null, 0.0, at)
    private val identify = MapUi(isIdentifying = true)

    @Test
    fun tapOnBlankTogglesButtons() {
        val hidden = MapUi().tapped(MapHit.Blank)
        assertEquals(MapUi(isHidden = true), hidden)
        assertEquals(MapUi(), hidden.tapped(MapHit.Blank))
    }

    @Test
    fun tapOnBlankOnlyClosesCard() {
        assertEquals(MapUi(), MapUi(card = card).tapped(MapHit.Blank))
    }

    @Test
    fun tapOnMarkerShowsLocationInfo() {
        assertEquals(MapUi(dialog = MapDialog.LOCATION_INFO), MapUi().tapped(MapHit.Marker))
        assertEquals(MapDialog.LOCATION_INFO, MapUi(card = card).tapped(MapHit.Marker).dialog)
    }

    @Test
    fun tapOnMarkerWhileHiddenOnlyRestoresButtons() {
        assertEquals(MapUi(), MapUi(isHidden = true).tapped(MapHit.Marker))
    }

    @Test
    fun longPressShowsCoordinateCardAndButtons() {
        assertEquals(MapUi(card = card), MapUi(isHidden = true).longPressed(at, onMarker = false))
    }

    @Test
    fun longPressDoesNothingOnMarker() {
        assertEquals(MapUi(), MapUi().longPressed(at, onMarker = true))
    }

    @Test
    fun recordingBarTogglesPanel() {
        val panel = MapUi(card = MapCard.RecordingPanel)
        assertEquals(panel, MapUi(card = card).recordingBarPressed())
        assertEquals(MapUi(), panel.recordingBarPressed())
        assertEquals(MapUi(), panel.recordingEnded())
        assertEquals(MapUi(card = card), MapUi(card = card).recordingEnded())
        assertEquals(MapUi(), panel.tapped(MapHit.Blank))
    }

    @Test
    fun identifyKeyEntersAndLeavesMode() {
        assertEquals(identify, MapUi(card = card).identifyKeyPressed())
        assertEquals(MapUi(), identify.copy(symbol = symbol).identifyKeyPressed())
    }

    @Test
    fun singleSymbolSkipsCandidates() {
        assertEquals(symbol, identify.identified(listOf(symbol)).symbol)
        val several = identify.identified(listOf(symbol, symbol))
        assertNull(several.symbol)
        assertEquals(2, several.candidates.size)
    }

    @Test
    fun resultArrivingAfterLeavingModeIsIgnored() {
        assertEquals(MapUi(), MapUi().identified(listOf(symbol)))
    }

    @Test
    fun pickingShowsCardAndReturnsToResults() {
        val picked = MapUi(isSearchOpen = true).picked(place)
        assertEquals(MapUi(card = MapCard.PlaceCard(place)), picked)
        assertEquals(MapUi(isSearchOpen = true), picked.backToResults())
    }

    @Test
    fun backClosesCardThenRestoresButtonsThenLeaves() {
        assertEquals(MapUi(isHidden = true), MapUi(card = card, isHidden = true).back())
        assertEquals(MapUi(), MapUi(isHidden = true).back())
        assertNull(MapUi().back())
    }

    @Test
    fun backClosesSearchFirst() {
        assertEquals(MapUi(card = card), MapUi(card = card, isSearchOpen = true).back())
    }

    @Test
    fun backInIdentifyModeClosesResultThenLeavesMode() {
        assertEquals(identify, identify.copy(symbol = symbol).back())
        assertEquals(MapUi(), identify.back())
        assertTrue(identify.back()?.back() == null)
    }

    // 路線.

    private val fromMap = MapCard.RouteCard(1)
    private val fromList = MapCard.RouteCard(1, isFromList = true)

    @Test
    fun tapOnRouteShowsItsCard() {
        assertEquals(MapUi(card = fromMap), MapUi(card = card).tapped(MapHit.Routes(listOf(1))))
        assertEquals(MapUi(), MapUi(isHidden = true).tapped(MapHit.Routes(listOf(1))))
    }

    @Test
    fun tapOnSeveralRoutesAsksWhich() {
        val asking = MapUi(card = card).tapped(MapHit.Routes(listOf(2, 1)))
        assertEquals(listOf(2L, 1L), asking.choices)
        assertTrue(asking.hasDialog)
        assertEquals(MapUi(card = fromMap), asking.routeSelected(1))
    }

    @Test
    fun routesKeyTogglesList() {
        val list = MapUi(card = card).routesKeyPressed()
        assertEquals(MapUi(card = MapCard.RouteList), list)
        assertEquals(MapUi(), list.routesKeyPressed())
    }

    @Test
    fun backReturnsToListOnlyWhenOpenedFromIt() {
        assertEquals(MapUi(card = MapCard.RouteList), MapUi(card = fromList).back())
        assertEquals(MapUi(), MapUi(card = fromMap).back())
    }

    @Test
    fun closedRouteClosesItsCard() {
        assertEquals(MapUi(card = MapCard.RouteList), MapUi(card = fromList).routesChanged(setOf(2)))
        assertEquals(MapUi(), MapUi(card = fromList).routesChanged(emptySet()))
        assertEquals(MapUi(), MapUi(card = fromMap).routesChanged(setOf(2)))
        assertEquals(MapUi(), MapUi(card = MapCard.RouteList).routesChanged(emptySet()))
        assertEquals(MapUi(card = card), MapUi(card = card).routesChanged(emptySet()))
        assertEquals(listOf(2L), MapUi(choices = listOf(2, 1)).routesChanged(setOf(2)).choices)
    }

    // 編輯與量測.

    @Test
    fun planningComesBeforeIdentifying() {
        assertEquals(MapMode.MAP, MapUi().mode(null))
        assertEquals(MapMode.SYMBOL, identify.mode(null))
        assertEquals(MapMode.EDITING, MapUi().mode(PlanMode.EDITING))
        assertEquals(MapMode.MEASURE, MapUi().mode(PlanMode.MEASURE))
    }

    @Test
    fun planningClosesEverythingOnMap() {
        assertEquals(MapUi(), MapUi(card = card, isHidden = true, isSearchOpen = true, pin = place).planningChanged())
    }

    @Test
    fun pickingWhilePlanningShowsNoCard() {
        assertEquals(MapUi(pin = place), MapUi(isSearchOpen = true).pickedWhilePlanning(place))
    }
}
