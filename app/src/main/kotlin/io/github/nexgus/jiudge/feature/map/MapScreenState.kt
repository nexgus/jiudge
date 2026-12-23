package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.map.normalizeDegrees
import io.github.nexgus.jiudge.core.map.turn
import io.github.nexgus.jiudge.core.places.PlaceKind
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.MapOrientation
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** 地圖畫面需要主 Activity 進行的操作. */
internal interface MapScreenHost {
    val locationAccess: LocationAccess

    /** 要求精確定位的權限, 使用者回應後返回. */
    suspend fun requestLocation()

    fun openLocationSettings()

    fun copy(text: String)

    fun showMessage(text: String)
}

/**
 * 地圖畫面的狀態 (PIS 表 1-1). 只在負責畫面的執行緒上呼叫.
 *
 * 地圖檢視建立後以 [attach] 交付, 釋放前呼叫 [detach]. 檢視不存在期間, 位置由本類別保存.
 */
internal class MapScreenState(
    private val scope: CoroutineScope,
    private val settings: AppSettings,
    private val device: MapDevice,
    private val queries: MapQueries,
    private val host: MapScreenHost,
    private val xdpi: Float,
    private val claimUnreadableNotice: () -> Boolean = { unreadableNoticeShown.compareAndSet(false, true) },
) {
    /**
     * 因開啟卡片而須保持看得到的點 (PIS §5.15).
     *
     * @property isCentered 為 true 時維持在目的位置, 否則只在看不到時移動.
     */
    private class Kept(
        val at: LatLong,
        val isCentered: Boolean,
    )

    private val _ui = MutableStateFlow(MapUi())
    private val _orientation = MutableStateFlow(settings.mapOrientation)
    private val _rotation = MutableStateFlow(0f)
    private val _markerOnScreen = MutableStateFlow<Point?>(null)
    private val _isUnreadableShown = MutableStateFlow(false)
    private val _placement = MutableStateFlow<MapLayout?>(null)

    val ui: StateFlow<MapUi> = _ui.asStateFlow()
    val orientation: StateFlow<MapOrientation> = _orientation.asStateFlow()

    /** 地圖在畫面上順時針轉過的角度, 供方向鍵的指針使用. */
    val rotation: StateFlow<Float> = _rotation.asStateFlow()

    /** 現在位置標記在畫面上的位置. 沒有標記時為 null. */
    val markerOnScreen: StateFlow<Point?> = _markerOnScreen.asStateFlow()

    /** "無法讀取地圖" 的對話框是否顯示中. */
    val isUnreadableShown: StateFlow<Boolean> = _isUnreadableShown.asStateFlow()

    /** 地圖上各部分的位置. 尚未排列時為 null. */
    val placement: StateFlow<MapLayout?> = _placement.asStateFlow()

    private var map: MapHandle? = null
    private val layout: MapLayout? get() = _placement.value
    private var marks = MapMarks()

    /** 檢視不存在時, 下次建立時還原的位置. */
    private var camera: MapCamera? = savedCamera()

    /** 首次啟動時顯示台灣本島全圖, 於版面確定後進行. */
    private var needsOverview = camera == null

    /** 收到下一個定位時, 把現在位置移到畫面中央一次. 啟動後的第一個定位亦同 (PES §4.1). */
    private var isCenterPending = true
    private var kept: Kept? = null
    private var isVisible = false
    private var query: Job? = null

    init {
        scope.launch {
            combine(device.fix, device.fixStale, device.serviceEnabled, device.heading, device.headingAccuracyDeg) { _, _, _, _, _ -> }
                .collect { onDeviceChanged() }
        }
    }

    // 地圖檢視.

    fun attach(handle: MapHandle) {
        map = handle
        camera?.let(handle::jumpTo)
        handle.gesturesEnabled = _ui.value.symbol == null
        handle.show(marks)
        showOverviewIfNeeded()
    }

    fun detach() {
        camera = map?.projection?.camera ?: camera
        map = null
    }

    /** 主 Activity 進入 `onStop` 時呼叫. */
    fun savePosition() {
        // 尚未顯示過任何位置時, 下次啟動仍視為首次啟動.
        if (needsOverview) return
        val current = map?.projection?.camera ?: camera ?: return
        settings.mapLat = current.center.latitude
        settings.mapLon = current.center.longitude
        settings.mapZoom = current.zoom
    }

    /** 地圖畫面是否看得到. 只在看得到時取得定位 (PES §4.2). */
    fun setVisible(visible: Boolean) {
        if (isVisible == visible) return
        isVisible = visible
        if (visible) device.start() else device.stop()
    }

    fun onLayout(new: MapLayout) {
        if (layout == new) return
        _placement.value = new
        showOverviewIfNeeded()
        kept?.let(::keepInSight)
        centerIfPending()
        updateMarkerOnScreen()
    }

    fun onCameraChanged(byUser: Boolean) {
        if (byUser) {
            isCenterPending = false
            kept = null
        }
        _rotation.value = map?.projection?.camera?.rotation ?: 0f
        updateMarkerOnScreen()
    }

    fun onCameraIdle() = followHeading()

    fun onTap(
        x: Float,
        y: Float,
    ) {
        val at = map?.projection?.toLatLong(x.toDouble(), y.toDouble()) ?: return
        val current = _ui.value
        when (current.mode) {
            MapMode.MAP -> update(current.tapped(isOnMarker(x, y)))
            MapMode.IDENTIFY -> identify(at)
        }
        if (!current.isHidden && _ui.value.isHidden && !settings.hintHideButtonsShown) {
            settings.hintHideButtonsShown = true
            host.showMessage(Messages.MapRoutes.BUTTONS_HIDDEN)
        }
    }

    fun onLongPress(
        x: Float,
        y: Float,
    ) {
        val at = map?.projection?.toLatLong(x.toDouble(), y.toDouble()) ?: return
        val current = _ui.value
        val next = current.longPressed(at, isOnMarker(x, y))
        if (next == current) return
        update(next)
        keepVisible(at)
    }

    /** 底圖或地圖樣式無法讀取. 每個行程只告知一次 (PIS §4.2.2). */
    fun onUnreadable() {
        if (claimUnreadableNotice()) _isUnreadableShown.value = true
    }

    fun dismissUnreadable() {
        _isUnreadableShown.value = false
    }

    // 按鍵.

    fun openMenu() = update(_ui.value.copy(isMenuOpen = true))

    fun closeMenu() = update(_ui.value.copy(isMenuOpen = false))

    fun openDialog(dialog: MapDialog) = update(_ui.value.copy(dialog = dialog, isMenuOpen = false))

    fun closeDialog() = update(_ui.value.copy(dialog = null))

    fun openSearch() = update(_ui.value.copy(isSearchOpen = true))

    fun closeSearch() = update(_ui.value.copy(isSearchOpen = false))

    fun closeCard() = update(_ui.value.copy(card = null))

    fun backToResults() = update(_ui.value.backToResults())

    fun onIdentifyKey() = update(_ui.value.identifyKeyPressed())

    /** 收起一層或離開目前的狀態. 沒有可以收起者時為 false. */
    fun back(): Boolean {
        update(_ui.value.back() ?: return false)
        return true
    }

    /** PES 表 4-2. */
    fun onLocationKey() {
        kept = null
        val fix = device.fix.value
        when {
            host.locationAccess == LocationAccess.DENIED -> requestLocation(centerWhenGranted = true)
            !device.serviceEnabled.value -> host.openLocationSettings()
            fix == null -> {
                isCenterPending = true
                host.showMessage(Messages.Location.LOCATING)
            }
            else -> centerOn(fix)
        }
    }

    /** 要求精確定位的權限. */
    fun requestLocation(centerWhenGranted: Boolean = false) {
        if (centerWhenGranted) isCenterPending = true
        scope.launch { host.requestLocation() }
    }

    fun onDirectionKey() {
        val next = if (_orientation.value == MapOrientation.NORTH_UP) MapOrientation.HEADING_UP else MapOrientation.NORTH_UP
        _orientation.value = next
        settings.mapOrientation = next
        if (next == MapOrientation.NORTH_UP) map?.rotateTo(0f, visibleLocation()) else followHeading()
    }

    /** 選擇搜尋的結果 (PES 表 4-7 步驟 3). */
    fun pick(place: PickedPlace) {
        isCenterPending = false
        update(_ui.value.picked(place))
        kept = Kept(place.at, isCentered = true)
        val handle = map ?: return
        val needed =
            when (place) {
                is PickedPlace.Named -> PlaceKind.fromCode(place.place.kind)?.labelMinZoom?.toDouble() ?: 0.0
                is PickedPlace.Typed -> zoomForScale(place.at, TRAIL_SCALE, xdpi, handle.projection.tileSize)
            }
        handle.moveTo(place.at, target(handle), maxOf(handle.projection.camera.zoom, needed))
    }

    // 符號說明模式.

    /** 查詢準心所在之處. */
    fun identifyAtCrosshair() {
        map?.let { identify(it.projection.camera.center) }
    }

    fun selectCandidate(candidate: SymbolCandidate) = showSymbols(listOf(candidate))

    fun closeCandidates() = update(_ui.value.copy(candidates = emptyList()))

    fun closeSymbol() = update(_ui.value.copy(symbol = null))

    private fun identify(at: LatLong) {
        val current = _ui.value
        if (current.symbol != null || current.candidates.isNotEmpty()) return
        val zoom = map?.projection?.camera?.zoom ?: return
        query?.cancel()
        query =
            scope.launch {
                val found = queries.identify(at, zoom.roundToInt())
                found.onSuccess(::showSymbols).onFailure { onUnreadable() }
            }
    }

    private fun showSymbols(found: List<SymbolCandidate>) {
        if (found.isEmpty()) {
            host.showMessage(Messages.Identify.NO_SYMBOL)
            return
        }
        update(_ui.value.identified(found))
        _ui.value.symbol?.let { keepVisible(it.at) }
    }

    // 查詢.

    suspend fun elevationAt(at: LatLong): Float? = queries.elevation(at)

    suspend fun settlementAt(at: LatLong): String? = queries.settlement(at)

    fun copyCoordinate(text: String) {
        host.copy(text)
        host.showMessage(Messages.Coordinate.COPIED)
    }

    // 內部.

    private fun update(next: MapUi) {
        val previous = _ui.value
        _ui.value = next
        if (next.mode != previous.mode) {
            isCenterPending = false
            query?.cancel()
        }
        if (next.card != previous.card || next.symbol != previous.symbol) kept = null
        map?.gesturesEnabled = next.symbol == null
        updateMarks()
        if (next.mode != previous.mode) followHeading()
    }

    private fun onDeviceChanged() {
        updateMarks()
        centerIfPending()
        followHeading()
    }

    private fun updateMarks() {
        val current = _ui.value
        val card = current.card
        val new =
            MapMarks(
                location = locationMarker(),
                pin = card?.at,
                pinName = ((card as? MapCard.PlaceCard)?.picked as? PickedPlace.Named)?.place?.name,
                identified = current.symbol?.at,
                candidates = current.candidates.map { it.at },
                hasCrosshair = current.mode == MapMode.IDENTIFY,
            )
        if (new == marks) return
        marks = new
        map?.show(new)
        updateMarkerOnScreen()
    }

    private fun locationMarker(): LocationMarker? {
        val fix = device.fix.value ?: return null
        val isStale = isStale()
        // 沒有方向感測器時, 只在移動時顯示行進方向 (PES §4.2).
        val direction = if (device.hasCompass) device.heading.value else fix.bearingDeg.takeUnless { isStale }
        return LocationMarker(
            at = fix.at,
            source =
                when {
                    isStale -> LocationSource.STALE
                    fix.fromGps -> LocationSource.SATELLITE
                    else -> LocationSource.NETWORK
                },
            accuracyM = fix.accuracyM.takeUnless { isStale },
            headingDeg = direction?.roundToInt(),
            spreadDeg = headingSpread(device.headingAccuracyDeg.value.takeIf { device.hasCompass }),
        )
    }

    private fun isStale() = device.fixStale.value || !device.serviceEnabled.value

    private fun centerIfPending() {
        val fix = device.fix.value ?: return
        if (!isCenterPending || isStale() || map == null || layout == null) return
        centerOn(fix)
    }

    private fun centerOn(fix: LocationFix) {
        isCenterPending = false
        kept = null
        val handle = map ?: return
        handle.moveTo(fix.at, target(handle))
    }

    private fun target(handle: MapHandle): Point = layout?.target() ?: handle.projection.let { Point(it.width / 2.0, it.height / 2.0) }

    private fun keepVisible(at: LatLong) =
        Kept(at, isCentered = false).let {
            kept = it
            keepInSight(it)
        }

    private fun keepInSight(point: Kept) {
        val handle = map ?: return
        val current = layout ?: return
        val onScreen = handle.projection.toScreen(point.at)
        if (point.isCentered || !current.shows(onScreen) || current.isCovered(onScreen)) handle.moveTo(point.at, current.target())
    }

    private fun showOverviewIfNeeded() {
        val handle = map ?: return
        val current = layout ?: return
        if (!needsOverview || current.width == 0) return
        needsOverview = false
        val top = current.bannersBottom.toDouble()
        handle.fitTo(MAIN_ISLAND, Rectangle(0.0, top, current.width.toDouble(), maxOf(top, current.barTop.toDouble())))
    }

    /** 行進方向朝上時, 以現在位置為軸心旋轉 (PES 表 4-4). */
    private fun followHeading() {
        if (_orientation.value != MapOrientation.HEADING_UP || _ui.value.mode != MapMode.MAP) return
        val handle = map ?: return
        if (handle.isMoving) return
        val pivot = visibleLocation() ?: return
        val heading = travelDirection() ?: return
        val rotation = normalizeDegrees(-heading)
        if (abs(turn(handle.projection.camera.rotation, rotation)) >= MIN_TURN_DEG) handle.rotateTo(rotation, pivot)
    }

    /** 移動時為定位的移動方向, 靜止時為手機朝向的方向. 兩者皆沒有時為 null, 地圖維持最後的方向. */
    private fun travelDirection(): Float? =
        device.fix.value
            ?.bearingDeg
            .takeUnless { isStale() } ?: device.heading.value

    /** 現在位置, 在畫面上看不到時為 null. */
    private fun visibleLocation(): LatLong? {
        val at = device.fix.value?.at ?: return null
        val onScreen = map?.projection?.toScreen(at) ?: return null
        return at.takeIf { layout?.shows(onScreen) == true }
    }

    private fun isOnMarker(
        x: Float,
        y: Float,
    ): Boolean {
        val marker = marks.location ?: return false
        val onScreen = map?.projection?.toScreen(marker.at) ?: return false
        return hypot(onScreen.x - x, onScreen.y - y) <= TAP_TOLERANCE_DP * (layout?.density ?: 1f)
    }

    private fun updateMarkerOnScreen() {
        _markerOnScreen.value = marks.location?.let { marker -> map?.projection?.toScreen(marker.at) }
    }

    private fun savedCamera(): MapCamera? {
        val lat = settings.mapLat ?: return null
        val lon = settings.mapLon ?: return null
        return MapCamera(LatLong(lat, lon), settings.mapZoom ?: return null)
    }

    private companion object {
        /** 選擇座標後, 看得清步道的比例尺為 1:25,000 (PIS §5.15). */
        const val TRAIL_SCALE = 25_000.0

        /** 單擊現在位置標記的容差 (PIS §5.9). */
        const val TAP_TOLERANCE_DP = 24

        /** 行進方向朝上時, 方向的改變小於此值不旋轉, 避免地圖隨感測器的雜訊持續轉動. */
        const val MIN_TURN_DEG = 2f

        /** 台灣本島的西南角與東北角. */
        val MAIN_ISLAND = listOf(LatLong(21.89, 120.03), LatLong(25.31, 122.01))

        val unreadableNoticeShown = AtomicBoolean()
    }
}

internal val LocationFix.at: LatLong get() = LatLong(lat, lon)

private const val DEFAULT_SPREAD_DEG = 60
private const val MIN_SPREAD_DEG = 30
private const val MAX_SPREAD_DEG = 90

/** 方向扇形的張角, 涵蓋朝向兩側的誤差 (PIS §4.2.8). 沒有誤差的估計值時為預設值. */
internal fun headingSpread(accuracyDeg: Float?): Int =
    accuracyDeg?.let { (2 * it).roundToInt().coerceIn(MIN_SPREAD_DEG, MAX_SPREAD_DEG) } ?: DEFAULT_SPREAD_DEG
