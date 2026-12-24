package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.core.geo.CoordFormat
import io.github.nexgus.jiudge.core.geo.CoordinateReading
import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MapOrientation
import io.github.nexgus.jiudge.ui.Messages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.Rectangle

internal class MapScreenStateTest : MapScreenFixture() {
    // 位置.

    @Test
    fun firstLaunchShowsMainIslandBetweenBannersAndBar() {
        state.attach(map)
        assertNull(map.fitted)
        state.savePosition()
        assertNull(settings.mapZoom)
        state.onLayout(layout)
        assertEquals(Rectangle(0.0, 100.0, 1000.0, 1800.0), map.fitted)
        state.savePosition()
        assertNotNull(settings.mapZoom)
    }

    @Test
    fun savedPositionIsRestored() {
        settle(zoom = 13.5)
        assertNull(map.fitted)
        assertEquals(MapCamera(here, 13.5), map.camera)
        map.camera = MapCamera(far, 12.0, 30f)
        state.detach()
        state.savePosition()
        assertEquals(far.latitude, settings.mapLat!!, 1e-9)
        assertEquals(12.0, settings.mapZoom!!, 1e-9)
        val again = FakeMap()
        state.attach(again)
        assertEquals(MapCamera(far, 12.0, 30f), again.camera)
    }

    @Test
    fun locatesOnlyWhileVisible() {
        state.setVisible(true)
        state.setVisible(true)
        state.setVisible(false)
        assertEquals(1 to 1, device.starts to device.stops)
    }

    // 定位鍵與待移動 (PES 表 4-2).

    @Test
    fun firstFixAfterLaunchLeavesMapInPlace() {
        state.attach(map)
        state.onLayout(layout)
        val before = map.camera
        device.locate(here)
        assertTrue(map.moves.isEmpty())
        assertEquals(before, map.camera)
        assertEquals(here, map.marks.location?.at)
    }

    @Test
    fun locationKeyBeforeFirstFixCentersOnce() {
        state.attach(map)
        state.onLayout(layout)
        state.onLocationKey()
        assertEquals(listOf(Messages.Location.LOCATING), host.messages)
        assertTrue(map.moves.isEmpty())
        device.locate(here)
        assertEquals(listOf(here), map.moves)
        device.locate(far)
        assertEquals(1, map.moves.size)
    }

    @Test
    fun staleFixDoesNotCenter() {
        state.attach(map)
        state.onLayout(layout)
        state.onLocationKey()
        device.fix.value = LocationFix(24.0, 121.0, 0, true, 5f, null, null, null, null)
        assertTrue(map.moves.isEmpty())
        device.fixStale.value = false
        assertEquals(listOf(here), map.moves)
    }

    @Test
    fun movingMapCancelsPendingCenter() {
        settle()
        state.onLocationKey()
        assertEquals(listOf(Messages.Location.LOCATING), host.messages)
        state.onCameraChanged(byUser = true)
        device.locate(far)
        assertTrue(map.moves.isEmpty())
    }

    @Test
    fun otherModeAndPickCancelPendingCenter() {
        settle()
        state.onLocationKey()
        state.onIdentifyKey()
        state.onIdentifyKey()
        device.locate(far)
        assertTrue(map.moves.isEmpty())

        device.fix.value = null
        state.onLocationKey()
        state.pick(named("summit"))
        map.moves.clear()
        device.locate(far)
        assertTrue(map.moves.isEmpty())
    }

    @Test
    fun locationKeyCentersWithoutChangingZoom() {
        settle(zoom = 12.0)
        device.locate(far)
        state.onLocationKey()
        assertEquals(12.0, map.camera.zoom, 1e-9)
        assertPoint(500.0, 1000.0, map.onScreen(far))
    }

    @Test
    fun locationKeyUsesUncoveredPart() {
        settle()
        device.locate(far)
        state.onLayout(layout.copy(card = MapLayout.CardBounds(top = 900, right = 1000)))
        state.onLocationKey()
        assertPoint(500.0, 500.0, map.onScreen(far))
    }

    @Test
    fun locationKeyRequestsPermissionThenCenters() {
        settle()
        host.locationAccess = LocationAccess.DENIED
        state.onLocationKey()
        assertEquals(1, host.requests)
        assertTrue(map.moves.isEmpty())
        device.locate(far)
        assertEquals(listOf(far), map.moves)
    }

    @Test
    fun permissionGrantedWithoutLocationKeyLeavesMapInPlace() {
        settle()
        host.locationAccess = LocationAccess.DENIED
        state.requestLocation()
        assertEquals(1, host.requests)
        device.locate(far)
        assertTrue(map.moves.isEmpty())
    }

    @Test
    fun locationKeyOpensSettingsWhenServiceIsOff() {
        settle()
        device.locate(far)
        device.serviceEnabled.value = false
        state.onLocationKey()
        assertEquals(1, host.settingsOpened)
        assertTrue(map.moves.isEmpty())
    }

    // 方向 (PES 表 4-4).

    @Test
    fun headingUpTurnsAroundVisibleLocation() {
        settle()
        device.locate(here)
        device.heading.value = 90f
        assertTrue(map.turns.isEmpty())
        state.onDirectionKey()
        assertEquals(MapOrientation.HEADING_UP, settings.mapOrientation)
        assertEquals(listOf(270f to here), map.turns.toList())
        assertEquals(270f, state.rotation.value)
        device.heading.value = 91f
        assertEquals(1, map.turns.size)
        device.heading.value = 93f
        assertEquals(267f, map.camera.rotation)
        state.onDirectionKey()
        assertEquals(0f to here, map.turns.last())
    }

    @Test
    fun travelDirectionComesBeforeCompass() {
        settle()
        device.heading.value = 90f
        device.locate(here, bearing = 10f)
        state.onDirectionKey()
        assertEquals(350f, map.camera.rotation)
        device.locate(here)
        assertEquals(270f, map.camera.rotation)
    }

    @Test
    fun mapStopsTurningWhenLocationIsNotVisible() {
        settle()
        state.onDirectionKey()
        device.heading.value = 90f
        device.locate(far)
        assertTrue(map.turns.isEmpty())
        state.onDirectionKey()
        assertEquals(0f to null, map.turns.single())
    }

    @Test
    fun mapDoesNotTurnWhileMovingOrIdentifying() {
        settle()
        state.onDirectionKey()
        device.locate(here)
        map.isMoving = true
        device.heading.value = 90f
        assertTrue(map.turns.isEmpty())
        map.isMoving = false
        state.onCameraIdle()
        assertEquals(1, map.turns.size)
        state.onIdentifyKey()
        device.heading.value = 180f
        assertEquals(1, map.turns.size)
        state.onIdentifyKey()
        assertEquals(180f, map.camera.rotation)
    }

    // 標記.

    @Test
    fun marker() {
        settle()
        device.heading.value = 45.4f
        device.headingAccuracyDeg.value = 20f
        device.locate(here)
        assertEquals(LocationMarker(here, LocationSource.SATELLITE, 5f, 45, 40), map.marks.location)
        device.fixStale.value = true
        assertEquals(LocationMarker(here, LocationSource.STALE, null, 45, 40), map.marks.location)
    }

    @Test
    fun markerWithoutCompassPointsOnlyWhileMoving() {
        settle()
        device.hasCompass = false
        device.locate(here, bearing = 80f)
        assertEquals(80, map.marks.location?.headingDeg)
        device.locate(here)
        assertNull(map.marks.location?.headingDeg)
    }

    @Test
    fun headingSpreadIsLimited() {
        assertEquals(60, headingSpread(null))
        assertEquals(30, headingSpread(5f))
        assertEquals(90, headingSpread(55f))
    }

    // 點選.

    @Test
    fun tapHidesAndShowsKeysWithoutMessage() {
        settle()
        state.onTap(10f, 10f)
        assertTrue(state.ui.value.isHidden)
        state.onTap(10f, 10f)
        assertFalse(state.ui.value.isHidden)
        assertTrue(host.messages.isEmpty())
    }

    @Test
    fun markerIsTappableWithinTolerance() {
        settle()
        device.locate(here)
        state.onTap(500f + 48f, 1000f)
        assertEquals(MapDialog.LOCATION_INFO, state.ui.value.dialog)
        state.closeDialog()
        state.onTap(500f + 49f, 1000f)
        assertNull(state.ui.value.dialog)
    }

    @Test
    fun longPressPlacesPinAndMovesOnlyWhenCovered() {
        settle()
        state.onLongPress(500f, 1500f)
        val at =
            (state.ui.value.card as MapCard.Pinned).at
        assertEquals(at, map.marks.pin)
        assertNull(map.marks.pinName)
        assertTrue(map.moves.isEmpty())
        state.onLayout(layout.copy(card = MapLayout.CardBounds(top = 1200, right = 1000)))
        assertPoint(500.0, 1000.0, map.onScreen(at))
    }

    // 搜尋的結果.

    private fun named(kind: String) = PickedPlace.Named(Place("地點", kind, null, far, null))

    @Test
    fun pickedPlaceIsLabelledAndZoomedEnough() {
        settle(zoom = 9.0)
        state.pick(named("waterfall"))
        assertEquals(15.0, map.camera.zoom, 1e-9)
        assertPoint(500.0, 1000.0, map.onScreen(far))
        assertEquals(far, map.marks.pin)
        assertEquals("地點", map.marks.pinName)
        map.camera = map.camera.copy(zoom = 17.0)
        state.pick(named("waterfall"))
        assertEquals(17.0, map.camera.zoom, 1e-9)
    }

    @Test
    fun pickedCoordinateIsShownAtTrailScale() {
        settle(zoom = 9.0)
        state.pick(PickedPlace.Typed(CoordinateReading(far, CoordFormat.DECIMAL, null)))
        assertEquals(zoomForScale(far, 25_000.0, 400f, 256), map.camera.zoom, 1e-9)
        assertNull(map.marks.pinName)
    }

    /** 旋轉畫面後重新置中, 使用者移動地圖後不再置中 (PES §11.2). */
    @Test
    fun pickedPlaceStaysInSightUntilUserMoves() {
        settle()
        state.pick(named("summit"))
        state.onLayout(layout.copy(card = MapLayout.CardBounds(top = 900, right = 1000)))
        assertPoint(500.0, 500.0, map.onScreen(far))
        state.onCameraChanged(byUser = true)
        val count = map.moves.size
        state.onLayout(layout.copy(card = MapLayout.CardBounds(top = 700, right = 1000)))
        assertEquals(count, map.moves.size)
    }

    // 符號說明模式.

    private val symbol = SymbolCandidate("步道", null, null, null, null, 0.0, here)

    @Test
    fun crosshairQueryShowsSymbolAndLocksMap() {
        settle(zoom = 14.6)
        state.onIdentifyKey()
        assertTrue(map.marks.hasCrosshair)
        queries.found = Result.success(listOf(symbol))
        state.identifyAtCrosshair()
        assertEquals(15, queries.asked.single().second)
        assertEquals(symbol, state.ui.value.symbol)
        assertEquals(here, map.marks.identified)
        assertFalse(map.gesturesEnabled)
        state.onTap(10f, 10f)
        assertEquals(1, queries.asked.size)
        state.closeSymbol()
        assertTrue(map.gesturesEnabled)
        assertNull(map.marks.identified)
    }

    @Test
    fun candidatesAreMarkedUntilSelected() {
        settle()
        state.onIdentifyKey()
        queries.found = Result.success(listOf(symbol, symbol.copy(at = far)))
        state.onTap(10f, 10f)
        assertEquals(listOf(here, far), map.marks.candidates)
        state.selectCandidate(symbol)
        assertTrue(map.marks.candidates.isEmpty())
        assertEquals(symbol, state.ui.value.symbol)
    }

    @Test
    fun nothingFound() {
        settle()
        state.onIdentifyKey()
        state.identifyAtCrosshair()
        assertEquals(listOf(Messages.Identify.NO_SYMBOL), host.messages)
    }

    @Test
    fun unreadableMapIsReportedOncePerProcess() {
        settle()
        state.onIdentifyKey()
        queries.found = Result.failure(JiudgeException(ErrorCode.MAP_UNREADABLE))
        state.identifyAtCrosshair()
        assertTrue(state.isUnreadableShown.value)
        state.dismissUnreadable()
        state.onUnreadable()
        assertFalse(state.isUnreadableShown.value)
        state.identifyAtCrosshair()
        assertTrue("使用者的操作每次皆告知", state.isUnreadableShown.value)
    }

    @Test
    fun backReportsWhetherSomethingWasClosed() {
        settle()
        state.onLongPress(10f, 10f)
        assertTrue(state.back())
        assertNull(state.ui.value.card)
        assertFalse(state.back())
    }

    @Test
    fun copying() {
        state.copyCoordinate("24, 121")
        assertEquals("24, 121", host.copied)
        assertEquals(listOf(Messages.Coordinate.COPIED), host.messages)
    }
}
