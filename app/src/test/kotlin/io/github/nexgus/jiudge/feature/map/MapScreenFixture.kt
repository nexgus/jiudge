package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.location.GnssSummary
import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.overlay.PaintOptions
import io.github.nexgus.jiudge.core.overlay.PaintedPath
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.photos.FakeMedia
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.places.SearchResult
import io.github.nexgus.jiudge.core.routing.RouteResult
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.FakePreferences
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.feature.planning.PlanEditor
import io.github.nexgus.jiudge.feature.planning.PlanHost
import io.github.nexgus.jiudge.feature.planning.PlanRouting
import io.github.nexgus.jiudge.feature.planning.PlanTotals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle

/** 地圖畫面狀態的測試共用的準備. 地圖, 裝置與路網為替代物, 路線的檔案與編輯為實際的程式. */
internal abstract class MapScreenFixture {
    protected val here = LatLong(24.0, 121.0)
    protected val far = LatLong(23.0, 120.5)
    protected val layout =
        MapLayout(
            width = 1000,
            height = 2000,
            bannersBottom = 100,
            barTop = 1800,
            card = null,
            rightKeysWidth = 104,
            isLandscape = false,
            density = 2f,
        )

    /** 動畫立即完成的地圖. */
    protected inner class FakeMap : MapHandle {
        var camera = MapCamera(LatLong(0.0, 0.0), 5.0)
        val moves = mutableListOf<LatLong>()
        val turns = mutableListOf<Pair<Float, LatLong?>>()
        var fitted: Rectangle? = null
        var framed = listOf<LatLong>()
        var marks = MapMarks()
        var paths = listOf<PaintedPath>()
        var options = PaintOptions(slope = false, distanceMarkers = false)
        var pathUpdates = 0

        /** 單擊任何一處時, 該處的路線. */
        var hits: () -> List<PaintedPath> = { emptyList() }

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
            isPath: Boolean,
        ) {
            framed = points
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

        override fun showPaths(
            paths: List<PaintedPath>,
            options: PaintOptions,
        ) {
            this.paths = paths
            this.options = options
            pathUpdates++
        }

        override fun pathsAt(
            x: Float,
            y: Float,
            toleranceDp: Double,
        ) = hits()

        fun onScreen(at: LatLong): Point = projection.toScreen(at)
    }

    protected class FakeDevice : MapDevice {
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

    protected class FakeHost : MapScreenHost {
        override var locationAccess = LocationAccess.PRECISE
        var answer = LocationAccess.PRECISE
        var requests = 0
        var settingsOpened = 0
        var copied: String? = null
        val messages = mutableListOf<String>()
        var filesGranted = true
        var filesOpened = 0
        val stats = mutableListOf<StatsTarget>()
        val images = mutableListOf<String>()
        val videos = mutableListOf<String>()
        val photos = mutableListOf<Pair<String?, List<PhotoKey>>>()
        var notificationSettingsOpened = 0

        override fun openPhotos(
            file: String?,
            photos: List<PhotoKey>,
        ) {
            this.photos += file to photos
        }

        override fun openNotificationSettings() {
            notificationSettingsOpened++
        }

        override suspend fun requireFiles() = filesGranted

        override fun openFiles() {
            filesOpened++
        }

        override fun openStats(target: StatsTarget) {
            stats += target
        }

        override fun saveImage(file: String) {
            images += file
        }

        override fun askVideo(file: String) {
            videos += file
        }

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

    protected class FakeQueries : MapQueries {
        var found: Result<List<SymbolCandidate>> = Result.success(emptyList())
        val asked = mutableListOf<Pair<LatLong, Int>>()

        var hasElevation = true
        val ascents = mutableListOf<CompletableDeferred<Double?>>()

        override suspend fun ascent(parts: List<List<LatLong>>): Double? = CompletableDeferred<Double?>().also { ascents += it }.await()

        override suspend fun canReadElevation(parts: List<List<LatLong>>) = hasElevation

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

    /** 把兩點以直線相連的路網. */
    protected class FakeRoads : PlanRouting {
        var isNearRoad: (LatLong) -> Boolean = { true }
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun isReadable() = true

        override suspend fun snap(
            p: LatLong,
            maxSnapM: Double,
        ) = route(p, p, maxSnapM)

        override suspend fun route(
            from: LatLong,
            to: LatLong,
            maxSnapM: Double,
        ): RouteResult {
            gate?.await()
            if (!isNearRoad(from) || !isNearRoad(to)) return RouteResult.Failed(ErrorCode.NO_ROAD_NEARBY)
            return RouteResult.Success(listOf(from, to), to)
        }
    }

    @get:Rule
    val dirs = StorageRule()

    @get:Rule
    val recordingStatus = RecordingStatusRule()

    protected val scope = CoroutineScope(Dispatchers.Unconfined)
    protected val settings = AppSettings(FakePreferences())
    protected val device = FakeDevice()
    protected val host = FakeHost()
    protected val queries = FakeQueries()
    protected val roads = FakeRoads()
    protected val store = PathStore()
    protected var opened = OpenedPaths(scope, store, { true }, Dispatchers.Unconfined)
    protected val commands = FakeRecordingCommands()
    protected var noticeClaimed = false
    protected val media = FakeMedia()
    private var stateScope: CoroutineScope? = null
    protected var state = newState()
    protected val map = FakeMap()

    /** 重新建立狀態, 先前的狀態不再收集各項資料. */
    protected fun newState(): MapScreenState {
        stateScope?.cancel()
        val own = CoroutineScope(Dispatchers.Unconfined).also { stateScope = it }
        val recording = RecordingControl(own, commands, opened, FakeRecordingHost())
        return MapScreenState(
            own,
            settings,
            device,
            queries,
            opened,
            { editor(own, it) },
            recording,
            host,
            xdpi = 400f,
            photos = PhotoLookup(own, PhotoAlbum(media), opened, Dispatchers.Unconfined),
            thumbnail = { _, _ -> error("沒有照片檔") },
        ) { !noticeClaimed.also { noticeClaimed = true } }
    }

    private fun editor(
        scope: CoroutineScope,
        host: PlanHost,
    ) = PlanEditor(
        scope,
        store,
        opened,
        roads,
        host,
        measure = { PlanTotals(it.sumOf(GeoMath::length), 0.0, 0.0) },
        io = Dispatchers.Unconfined,
    )

    /** 已顯示過地圖, 縮放為 [zoom]. */
    protected fun settle(zoom: Double = 14.0) {
        settings.mapLat = here.latitude
        settings.mapLon = here.longitude
        settings.mapZoom = zoom
        state = newState()
        state.attach(map)
        state.onLayout(layout)
        state.onCameraChanged(byUser = true)
    }

    @After
    fun tearDown() {
        stateScope?.cancel()
        scope.cancel()
    }

    protected fun assertPoint(
        x: Double,
        y: Double,
        actual: Point,
    ) {
        assertEquals(x, actual.x, 0.01)
        assertEquals(y, actual.y, 0.01)
    }
}
