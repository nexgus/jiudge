package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.places.Place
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
    private val identify = MapUi(mode = MapMode.IDENTIFY)

    @Test
    fun tapOnBlankTogglesButtons() {
        val hidden = MapUi().tapped(onMarker = false)
        assertEquals(MapUi(isHidden = true), hidden)
        assertEquals(MapUi(), hidden.tapped(onMarker = false))
    }

    @Test
    fun tapOnBlankOnlyClosesCard() {
        assertEquals(MapUi(), MapUi(card = card).tapped(onMarker = false))
    }

    @Test
    fun tapOnMarkerShowsLocationInfo() {
        assertEquals(MapUi(dialog = MapDialog.LOCATION_INFO), MapUi().tapped(onMarker = true))
        assertEquals(MapDialog.LOCATION_INFO, MapUi(card = card).tapped(onMarker = true).dialog)
    }

    @Test
    fun tapOnMarkerWhileHiddenOnlyRestoresButtons() {
        assertEquals(MapUi(), MapUi(isHidden = true).tapped(onMarker = true))
    }

    @Test
    fun longPressShowsCoordinateCardAndButtons() {
        assertEquals(MapUi(card = card), MapUi(isHidden = true).longPressed(at, onMarker = false))
    }

    @Test
    fun longPressDoesNothingOnMarkerOrInIdentifyMode() {
        assertEquals(MapUi(), MapUi().longPressed(at, onMarker = true))
        assertEquals(identify, identify.longPressed(at, onMarker = false))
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
}
