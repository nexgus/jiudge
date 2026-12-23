package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.core.geo.CoordFormat
import io.github.nexgus.jiudge.core.geo.CoordinateReading
import io.github.nexgus.jiudge.core.location.GnssSummary
import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.places.SearchResult
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.FakePreferences
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MapOrientation
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle

class MapScreenStateTest {
    private val here = LatLong(24.0, 121.0)
    private val far = LatLong(23.0, 120.5)
    private val layout =
        MapLayout(width = 1000, height = 2000, bannersBottom = 100, barTop = 1800, card = null, isLandscape = false, density = 2f)

    /** 動畫立即完成的地圖. */
    private inner class FakeMap : MapHandle {
        var camera = MapCamera(LatLong(0.0, 0.0), 5.0)
        val moves = mutableListOf<LatLong>()
        val turns = mutableListOf<Pair<Float, LatLong?>>()
        var fitted: Rectangle? = null
        var marks = MapMarks()

        override val projection get() = MapProjection(camera, 1000, 2000, 256)
        override var isMoving = false
        override var gesturesEnabled = true

        override fun jumpTo(camera: MapCamera) {
            this.camera = camera
        }

        override fun moveTo(
            at: LatLong,
            to: Point,
            zoom: Double?,
        ) {
            moves += at
            camera = projection.cameraWith(at, to.x, to.y, zoom ?: camera.zoom)
            state.onCameraChanged(byUser = false)
        }

        override fun fitTo(
            points: List<LatLong>,
            area: Rectangle,
        ) {
            fitted = area
        }

        override fun rotateTo(
            rotation: Float,
            pivot: LatLong?,
        ) {
            turns += rotation to pivot
            camera = camera.copy(rotation = rotation)
            state.onCameraChanged(byUser = false)
        }

        override fun show(marks: MapMarks) {
            this.marks = marks
        }

        fun onScreen(at: LatLong): Point = projection.toScreen(at)
    }

    private class FakeDevice : MapDevice {
        override val fix = MutableStateFlow<LocationFix?>(null)
        override val fixStale = MutableStateFlow(true)
        override val gnss = MutableStateFlow<GnssSummary?>(null)
        override val serviceEnabled = MutableStateFlow(true)
        override var hasCompass = true
        override val heading = MutableStateFlow<Float?>(null)
        override val headingAccuracyDeg = MutableStateFlow<Float?>(null)
        var starts = 0
        var stops = 0

        override fun start() {
            starts++
        }

        override fun stop() {
            stops++
        }

        fun locate(
            at: LatLong,
            bearing: Float? = null,
        ) {
            fixStale.value = false
            fix.value = LocationFix(at.latitude, at.longitude, 0, true, 5f, null, bearing, null, null)
        }
    }

    private class FakeHost : MapScreenHost {
        override var locationAccess = LocationAccess.PRECISE
        var answer = LocationAccess.PRECISE
        var requests = 0
        var settingsOpened = 0
        var copied: String? = null
        val messages = mutableListOf<String>()

        override suspend fun requestLocation() {
            requests++
            locationAccess = answer
        }

        override fun openLocationSettings() {
            settingsOpened++
        }

        override fun copy(text: String) {
            copied = text
        }

        override fun showMessage(text: String) {
            messages += text
        }
    }

    private class FakeQueries : MapQueries {
        var found: Result<List<SymbolCandidate>> = Result.success(emptyList())
        val asked = mutableListOf<Pair<LatLong, Int>>()

        override suspend fun elevation(at: LatLong): Float? = null

        override suspend fun settlement(at: LatLong): String? = null

        override suspend fun search(query: String) = SearchResult(emptyList(), emptyList(), false)

        override suspend fun identify(
            at: LatLong,
            zoom: Int,
        ): Result<List<SymbolCandidate>> {
            asked += at to zoom
            return found
        }
    }

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val settings = AppSettings(FakePreferences())
    private val device = FakeDevice()
    private val host = FakeHost()
    private val queries = FakeQueries()
    private var noticeClaimed = false
    private var state = newState()
    private val map = FakeMap()

    private fun newState() =
        MapScreenState(scope, settings, device, queries, host, xdpi = 400f) { !noticeClaimed.also { noticeClaimed = true } }

    /** 已顯示過地圖, 且啟動時的置中已完成或取消. */
    private fun settle(zoom: Double = 14.0) {
        settings.mapLat = here.latitude
        settings.mapLon = here.longitude
        settings.mapZoom = zoom
        state = newState()
        state.attach(map)
        state.onLayout(layout)
        state.onCameraChanged(byUser = true)
    }

    @After
    fun tearDown() = scope.cancel()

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
    fun firstFixAfterLaunchCentersOnce() {
        state.attach(map)
        state.onLayout(layout)
        device.locate(here)
        assertEquals(listOf(here), map.moves)
        device.locate(far)
        assertEquals(1, map.moves.size)
    }

    @Test
    fun staleFixDoesNotCenterAfterLaunch() {
        state.attach(map)
        state.onLayout(layout)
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
    fun hintIsShownOnlyOnce() {
        settle()
        repeat(3) { state.onTap(10f, 10f) }
        assertTrue(state.ui.value.isHidden)
        assertEquals(listOf(Messages.MapRoutes.BUTTONS_HIDDEN), host.messages)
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
            state.ui.value.card!!
                .at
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

    private fun assertPoint(
        x: Double,
        y: Double,
        actual: Point,
    ) {
        assertEquals(x, actual.x, 0.01)
        assertEquals(y, actual.y, 0.01)
    }
}
