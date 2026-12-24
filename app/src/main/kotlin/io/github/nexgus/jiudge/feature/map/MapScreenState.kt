package io.github.nexgus.jiudge.feature.map

import android.graphics.Bitmap
import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.map.normalizeDegrees
import io.github.nexgus.jiudge.core.map.turn
import io.github.nexgus.jiudge.core.overlay.PaintOptions
import io.github.nexgus.jiudge.core.overlay.PaintedPath
import io.github.nexgus.jiudge.core.overlay.PathPoint
import io.github.nexgus.jiudge.core.overlay.PathStyleKind
import io.github.nexgus.jiudge.core.overlay.PhotoGroup
import io.github.nexgus.jiudge.core.overlay.ProvisionalLink
import io.github.nexgus.jiudge.core.places.PlaceKind
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.MapOrientation
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.feature.planning.Crosshair
import io.github.nexgus.jiudge.feature.planning.PlanDoc
import io.github.nexgus.jiudge.feature.planning.PlanEditor
import io.github.nexgus.jiudge.feature.planning.PlanHost
import io.github.nexgus.jiudge.feature.planning.PlanKeyItem
import io.github.nexgus.jiudge.feature.planning.PlanMode
import io.github.nexgus.jiudge.feature.planning.PlanTotals
import io.github.nexgus.jiudge.feature.transfer.MapMode
import io.github.nexgus.jiudge.service.recording.GuidanceTarget
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** 一個照片標記在畫面上的位置. [count] 為它代表的張數, [takenAt] 為第一張的拍攝時刻. */
internal data class PhotoSpot(
    val at: Point,
    val count: Int,
    val takenAt: Long,
)

/** 地圖畫面需要主 Activity 進行的操作. */
internal interface MapScreenHost {
    val locationAccess: LocationAccess

    /** 要求精確定位的權限, 使用者回應後返回. */
    suspend fun requestLocation()

    /** 檢查檔案存取權. 未授予時顯示訊息並回傳 false. */
    suspend fun requireFiles(): Boolean

    fun openFiles()

    fun openStats(target: StatsTarget)

    /** 開啟照片檢視畫面. [file] 為錄製軌跡的檔名, 本次錄製時為 null. [photos] 為照片複本的檔名, 自第一張開始檢視. */
    fun openPhotos(
        file: String?,
        photos: List<String>,
    )

    fun openLocationSettings()

    fun openNotificationSettings()

    fun copy(text: String)

    fun showMessage(text: String)
}

/** 編輯與量測中, 地圖畫面顯示的內容. [isComputing] 為路線計算中. */
internal data class PlanView(
    val mode: PlanMode,
    val keys: List<PlanKeyItem>,
    val totals: PlanTotals,
    val isComputing: Boolean = false,
)

/**
 * 地圖畫面的狀態 (PIS 表 1-1). 只在負責畫面的執行緒上呼叫.
 *
 * 地圖檢視建立後以 [attach] 交付, 釋放前呼叫 [detach]. 檢視不存在期間, 位置由本類別保存.
 * 須在 [opened] 第一次開啟路線之前建立, 才會收到它發出的 [OpenedPaths.shown].
 *
 * @param planEditor 以所給的 [PlanHost] 建立編輯與量測的狀態持有者.
 * @param thumbnail 讀取照片的縮圖, 引數為錄製識別碼, 照片複本的檔名與邊長的像素. 於背景呼叫.
 */
internal class MapScreenState(
    private val scope: CoroutineScope,
    private val settings: AppSettings,
    private val device: MapDevice,
    private val queries: MapQueries,
    private val opened: OpenedPaths,
    planEditor: (PlanHost) -> PlanEditor,
    val recording: RecordingControl,
    private val host: MapScreenHost,
    private val xdpi: Float,
    thumbnail: (recId: String, file: String, px: Int) -> Bitmap?,
    private val claimUnreadableNotice: () -> Boolean = { unreadableNoticeShown.compareAndSet(false, true) },
) {
    /** 因開啟卡片, 或開始編輯而須保持看得到的內容 (PIS §5.15). */
    private sealed interface Kept {
        /** [isCentered] 為 true 時維持在目的位置, 否則只在看不到時移動. */
        class Point(
            val at: LatLong,
            val isCentered: Boolean,
        ) : Kept

        /** 框住整條路線. */
        class Path(
            val points: List<LatLong>,
        ) : Kept
    }

    /**
     * 決定地圖上各路線的全部條件, 與目前相同時不重新產生 (PIS §4.2.3).
     *
     * @property guided 導引的對象.
     * @property photos 各錄製軌跡的照片標記, 不含本次錄製.
     */
    private data class PathsKey(
        val opened: List<OpenedPath>,
        val selected: Long?,
        val guided: Long?,
        val editedFile: String?,
        val mode: PlanMode?,
        val doc: PlanDoc?,
        val photos: Map<String?, List<PhotoGroup>>,
    )

    /** 錄製中由 Jiudge 進行的地圖移動, 完成後不視為使用者移動了地圖 (PIS §5.15). */
    private enum class OwnMove { CENTER, TURN }

    val plan: PlanEditor = planEditor(PlanMap())

    private val _ui = MutableStateFlow(MapUi())
    private val _mode = MutableStateFlow(MapMode.MAP)
    private val _planView = MutableStateFlow<PlanView?>(null)
    private val _hasPaths = MutableStateFlow(false)
    private val _showSlope = MutableStateFlow(settings.showSlope)
    private val _showTrailsOnTop = MutableStateFlow(settings.showTrailsOnTop)
    private val _showMileage = MutableStateFlow(settings.showDistanceMarkers)
    private val _showPhotos = MutableStateFlow(settings.showPhotoMarkers)
    private val _hasPhotos = MutableStateFlow(false)
    private val _photoSpots = MutableStateFlow(emptyList<PhotoSpot>())
    private val _guided = MutableStateFlow<Long?>(null)
    private val _ascent = MutableStateFlow<Double?>(null)
    private val _orientation = MutableStateFlow(settings.mapOrientation)
    private val _rotation = MutableStateFlow(0f)
    private val _markerOnScreen = MutableStateFlow<Point?>(null)
    private val _isUnreadableShown = MutableStateFlow(false)
    private val _isDrawn = MutableStateFlow(false)
    private val _placement = MutableStateFlow<MapLayout?>(null)

    val ui: StateFlow<MapUi> = _ui.asStateFlow()

    /** 地圖畫面的狀態 (PES 表 11-3), 由 [ui] 與 [plan] 決定. */
    val mode: StateFlow<MapMode> = _mode.asStateFlow()

    /** 不在編輯或量測中時為 null. */
    val planView: StateFlow<PlanView?> = _planView.asStateFlow()

    /** 已開啟的路線, 由下層到上層. */
    val routes: StateFlow<List<OpenedPath>> get() = opened.paths

    /** 地圖上有路線, 包括編輯中與量測的路線. 里程, 坡度與步道在上開關只在此時顯示. */
    val hasPaths: StateFlow<Boolean> = _hasPaths.asStateFlow()
    val showSlope: StateFlow<Boolean> = _showSlope.asStateFlow()
    val showTrailsOnTop: StateFlow<Boolean> = _showTrailsOnTop.asStateFlow()
    val showMileage: StateFlow<Boolean> = _showMileage.asStateFlow()
    val showPhotos: StateFlow<Boolean> = _showPhotos.asStateFlow()

    /** 地圖狀態中, 已開啟的錄製軌跡或本次錄製有照片. 照片開關只在此時顯示. */
    val hasPhotos: StateFlow<Boolean> = _hasPhotos.asStateFlow()

    /** 畫面上的照片標記, 供無障礙功能使用. 地圖移動期間不更新. */
    val photoSpots: StateFlow<List<PhotoSpot>> = _photoSpots.asStateFlow()

    /** 為導引對象的已開啟路線, 以 [OpenedPath.id] 表示. */
    val guided: StateFlow<Long?> = _guided.asStateFlow()

    /** 路線卡所說明的路線的累計爬升. 計算完成之前與沒有高程資料時為 null. */
    val ascent: StateFlow<Double?> = _ascent.asStateFlow()

    val orientation: StateFlow<MapOrientation> = _orientation.asStateFlow()

    /** 地圖在畫面上順時針轉過的角度, 供方向鍵的指針使用. */
    val rotation: StateFlow<Float> = _rotation.asStateFlow()

    /** 現在位置標記在畫面上的位置. 沒有標記時為 null. */
    val markerOnScreen: StateFlow<Point?> = _markerOnScreen.asStateFlow()

    /** "無法讀取地圖" 的對話框是否顯示中. */
    val isUnreadableShown: StateFlow<Boolean> = _isUnreadableShown.asStateFlow()

    /** 地圖曾經在畫面上全部繪出. */
    val isDrawn: StateFlow<Boolean> = _isDrawn.asStateFlow()

    /** 地圖上各部分的位置. 尚未排列時為 null. */
    val placement: StateFlow<MapLayout?> = _placement.asStateFlow()

    private var map: MapHandle? = null
    private val layout: MapLayout? get() = _placement.value
    private var marks = MapMarks()

    /** 檢視不存在時, 下次建立時還原的位置. */
    private var camera: MapCamera? = savedCamera()

    /** 首次啟動時顯示台灣本島全圖, 於版面確定後進行. */
    private var needsOverview = camera == null

    /** 收到下一個定位時, 把現在位置移到畫面中央一次. 由定位鍵, 或錄製開始, 繼續與畫面重建時設定 (PES 表 4-2, 表 4-3). */
    private var isCenterPending = false
    private var kept: Kept? = null
    private var isVisible = false
    private var query: Job? = null

    private var pathsKey: PathsKey? = null

    /** 本次錄製以外的路線. */
    private var paintedRoutes = emptyList<PaintedPath>()

    /** 本次錄製, 以及原路返回起點的路線. */
    private var paintedRecording = emptyList<PaintedPath>()
    private val painted get() = paintedRoutes + paintedRecording
    private val recorded = RecordedLine()
    private val photoMarkers = PhotoMarkers(scope, thumbnail, onThumbnail = ::updatePaths)
    private var link: ProvisionalLink? = null

    private var recordingState = RecState.IDLE
    private val follow = LocationFollow()
    private var ownMove: OwnMove? = null

    /** 坡度開關開啟時, 路線經過之處的高程資料可以讀取. */
    private var isElevationReadable = true
    private var elevationCheck: Job? = null

    /** 使用者剛開啟坡度開關, 沒有高程資料時須告知. */
    private var mustTellNoElevation = false

    /** [ascent] 所計算的路線. */
    private var measured: OpenedPath? = null
    private var measuring: Job? = null
    private var planMode: PlanMode? = null
    private var pointCount = 0
    private var opening: Job? = null

    init {
        // shown 於 paths 之後發出, 因此先收集 paths.
        scope.launch { opened.paths.collect { paths -> update(_ui.value.routesChanged(paths.mapTo(mutableSetOf()) { it.id })) } }
        scope.launch { opened.shown.collect(::onShown) }
        scope.launch { plan.state.collect { onPlanChanged() } }
        scope.launch { MapDataManifest.generation.collect { onMapDataChanged() } }
        scope.launch { RecordingStatus.state.collect(::onRecordingStateChanged) }
        scope.launch {
            with(RecordingStatus) { combine(recId, parts, photos, provisional, info) { _, _, _, _, _ -> } }
                .collect { onRecordingChanged() }
        }
        scope.launch {
            // 剩餘距離隨每個定位改變, 而地圖只須得知對象與路線.
            RecordingStatus.guidance
                .map { it?.target to it?.route }
                .distinctUntilChanged()
                .collect { onRecordingChanged() }
        }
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
        updatePaths()
        showPaths()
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
        followLocation()
    }

    fun onLayout(new: MapLayout) {
        if (layout == new) return
        _placement.value = new
        showOverviewIfNeeded()
        kept?.let(::keepInSight)
        centerIfPending()
        updateMarkerOnScreen()
        followLocation()
    }

    fun onCameraChanged(byUser: Boolean) {
        if (byUser) {
            isCenterPending = false
            kept = null
            ownMove = null
        }
        _rotation.value = map?.projection?.camera?.rotation ?: 0f
        updateMarkerOnScreen()
        // 縮放與旋轉改變照片的合一.
        if (arePhotosShown()) updatePaths()
    }

    fun onCameraIdle() {
        when (ownMove) {
            OwnMove.CENTER -> follow.reset()
            OwnMove.TURN -> map?.let { follow.rotated(it.projection.camera) }
            null -> Unit
        }
        ownMove = null
        updatePhotoSpots()
        followLocation()
        followHeading()
    }

    fun onTap(
        x: Float,
        y: Float,
    ) {
        val at = map?.projection?.toLatLong(x.toDouble(), y.toDouble()) ?: return
        when (_mode.value) {
            MapMode.MAP -> {
                // 按鍵隱藏時亦同, 按鍵維持隱藏 (PES 表 11-5).
                photoAt(x, y)?.let { return openPhotos(it) }
                update(_ui.value.tapped(hitAt(x, y)))
            }
            MapMode.SYMBOL -> identify(at)
            // 依準心操作 (PES 表 11-5).
            MapMode.EDITING, MapMode.MEASURE -> Unit
        }
    }

    fun onLongPress(
        x: Float,
        y: Float,
    ) {
        if (_mode.value != MapMode.MAP) return
        val at = map?.projection?.toLatLong(x.toDouble(), y.toDouble()) ?: return
        val current = _ui.value
        val next = current.longPressed(at, isOnMarker(x, y))
        if (next == current) return
        update(next)
        keepVisible(at)
    }

    fun onDrawn() {
        _isDrawn.value = true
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
        // 搜尋檢視蓋住編輯與量測的畫面, 因此先關閉它.
        if (!_ui.value.isSearchOpen && plan.back()) return true
        update(_ui.value.back() ?: return false)
        return true
    }

    /** 結束量測或符號說明, 回到地圖狀態. 供匯入其他 App 傳來的檔案之前使用 (PIS §6.4). */
    fun leaveMode() {
        plan.endMeasure()
        // 收集 plan.state 的工作可能尚未執行.
        onPlanChanged()
        if (_ui.value.isIdentifying) update(_ui.value.identifyKeyPressed())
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
        if (next == MapOrientation.NORTH_UP) map?.let { turn(it, 0f, visibleLocation()) } else followHeading()
    }

    /** 選擇搜尋的結果 (PES 表 4-7 步驟 3). 編輯與量測中使準心對準該點, 不顯示地點卡. */
    fun pick(place: PickedPlace) {
        isCenterPending = false
        if (_mode.value == MapMode.MAP) {
            update(_ui.value.picked(place))
            kept = Kept.Point(place.at, isCentered = true)
        } else {
            update(_ui.value.pickedWhilePlanning(place))
            kept = null
        }
        val handle = map ?: return
        ownMove = null
        val needed =
            when (place) {
                is PickedPlace.Named -> PlaceKind.fromCode(place.place.kind)?.labelMinZoom?.toDouble() ?: 0.0
                is PickedPlace.Typed -> zoomForScale(place.at, TRAIL_SCALE, xdpi, handle.projection.tileSize)
            }
        handle.moveTo(place.at, target(handle), maxOf(handle.projection.camera.zoom, needed))
    }

    fun openLocationSettings() = host.openLocationSettings()

    fun openNotificationSettings() = host.openNotificationSettings()

    // 已開啟的路線.

    fun onRoutesKey() = update(_ui.value.routesKeyPressed())

    /** 由 "選擇路線" 對話框選擇一條. */
    fun chooseRoute(id: Long) = update(_ui.value.routeSelected(id))

    fun closeChoices() = update(_ui.value.copy(choices = emptyList()))

    /** 點選路線清單的一列. 框住該路線並顯示路線卡. */
    fun openRoute(id: Long) = showRoute(id, isFromList = true)

    fun closeRoute() {
        selected()?.let { opened.close(it.file) }
    }

    fun closeAllRoutes() = opened.closeAll()

    fun nextPass() {
        selected()?.let { opened.nextPass(it.file) }
    }

    fun openRouteStats() {
        val id = selected()?.id ?: return
        // 要求權限期間路線可能已改名, 因此之後才取得檔名.
        withFiles {
            opened.paths.value
                .firstOrNull { it.id == id }
                ?.let { host.openStats(StatsTarget.Saved(it.file)) }
        }
    }

    fun openFiles() = withFiles(host::openFiles)

    fun onSlopeKey() {
        val on = !_showSlope.value
        _showSlope.value = on
        settings.showSlope = on
        mustTellNoElevation = on
        showPaths()
        checkElevation()
    }

    fun onTrailsKey() {
        val on = !_showTrailsOnTop.value
        _showTrailsOnTop.value = on
        settings.showTrailsOnTop = on
        showPaths()
    }

    fun onMileageKey() {
        val on = !_showMileage.value
        _showMileage.value = on
        settings.showDistanceMarkers = on
        showPaths()
    }

    fun onPhotosKey() {
        val on = !_showPhotos.value
        _showPhotos.value = on
        settings.showPhotoMarkers = on
        updatePaths()
        showPaths()
    }

    // 錄製與導引.

    /** 按錄製狀態列, 開啟或收起錄製面板. */
    fun onRecordingBar() = update(_ui.value.recordingBarPressed())

    /** 接續路線卡所說明的錄製軌跡. */
    fun continueRoute() {
        selected()?.let { recording.askContinue(it.file, it.path.name) }
    }

    /** 導引至路線卡所說明的路線. */
    fun guideRoute() {
        selected()?.let { recording.guide(it, located()) }
    }

    /** 由 "導引" 對話框選擇一條已開啟的路線. */
    fun guideTo(id: Long) {
        opened.paths.value
            .firstOrNull { it.id == id }
            ?.let { recording.guide(it, located()) }
    }

    fun openRecordingStats() = host.openStats(StatsTarget.Recording)

    // 編輯與量測.

    fun startPlan() = plan.startNew()

    fun editRoute() {
        selected()?.let { plan.startEdit(it.file) }
    }

    fun startMeasure() = plan.startMeasure()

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
        val mode = next.mode(planMode)
        val isModeChanged = mode != _mode.value
        _ui.value = next
        _mode.value = mode
        if (isModeChanged) {
            isCenterPending = false
            kept = null
            query?.cancel()
        }
        if (next.card != previous.card || next.symbol != previous.symbol) kept = null
        map?.gesturesEnabled = next.symbol == null
        updateMarks()
        updatePaths()
        updateAscent()
        if (isModeChanged) followHeading()
    }

    private fun onRecordingStateChanged(state: RecState) {
        if (state == RecState.RECORDING && recordingState != state && _mode.value == MapMode.MAP) {
            kept = null
            isCenterPending = true
            follow.reset()
        }
        recordingState = state
        if (state == RecState.IDLE) update(_ui.value.recordingEnded())
        updateLink()
        centerIfPending()
    }

    /** 每寫入一點時呼叫. 其他路線的內容不重新產生. */
    private fun onRecordingChanged() {
        val cells = recorded.cellCount
        recorded.update(RecordingStatus.parts.value)
        updatePaths()
        updateLink()
        if (recorded.cellCount > cells) checkElevation()
    }

    /** 暫定的連線, 由最後寫入的點, 或寫入第一點之前的暫定起點連到現在位置 (UX §5.4). */
    private fun updateLink() {
        val from =
            when {
                recordingState != RecState.RECORDING -> null
                RecordingStatus.info.value.runningSince == null -> RecordingStatus.provisional.value
                else -> recorded.parts.lastOrNull()?.lastOrNull()
            }
        val to = located()
        val new = if (from == null || to == null) null else ProvisionalLink(from, to)
        if (new == link) return
        link = new
        showPaths()
    }

    private fun onPlanChanged() {
        val current = plan.state.value
        val count = current?.doc?.waypoints?.size ?: 0
        val isPointAdded = count > pointCount
        pointCount = count
        _planView.value =
            current?.let { PlanView(it.mode, it.keys, it.totals, it.isComputing) }
        if (current?.mode != planMode) {
            planMode = current?.mode
            update(_ui.value.planningChanged())
        } else if (isPointAdded && _ui.value.pin != null) {
            update(_ui.value.copy(pin = null))
        } else {
            updateMarks()
            updatePaths()
        }
    }

    private fun onShown(file: String) {
        val path = opened.paths.value.firstOrNull { it.file == file } ?: return
        isCenterPending = false
        showRoute(path.id)
    }

    private fun showRoute(
        id: Long,
        isFromList: Boolean = false,
    ) {
        val path = opened.paths.value.firstOrNull { it.id == id } ?: return
        update(_ui.value.routeSelected(id, isFromList))
        frame(path.parts.flatten())
    }

    private fun frame(points: List<LatLong>) {
        isCenterPending = false
        Kept.Path(points).let {
            kept = it
            keepInSight(it)
        }
    }

    /** 路線卡所說明的路線, 即選擇中的路線 (PES §11.4). */
    private fun selected(): OpenedPath? {
        val card = _ui.value.card as? MapCard.RouteCard ?: return null
        return opened.paths.value.firstOrNull { it.id == card.id }
    }

    /** 有檔案存取權, 或使用者授予後進行 [action]. 要求期間不重複進行. */
    private fun withFiles(action: () -> Unit) {
        if (opening?.isActive == true) return
        opening = scope.launch { if (host.requireFiles()) action() }
    }

    private fun updatePaths() {
        val editing = plan.state.value
        val groups = updatePhotoGroups(editing?.editedFile)
        val guidance = RecordingStatus.guidance.value
        val key =
            PathsKey(
                opened = opened.paths.value,
                selected = selected()?.id,
                guided = guidedPath(opened.paths.value, guidance?.target)?.id,
                editedFile = editing?.editedFile,
                mode = editing?.mode,
                doc = editing?.doc,
                photos = groups.filterKeys { it != null },
            )
        val previous = pathsKey
        val recording =
            listOfNotNull(
                recorded.parts.takeIf { it.isNotEmpty() }?.let {
                    PaintedPath(PathStyleKind.RECORDING, it, photos = groups[null].orEmpty())
                },
                guidance?.takeIf { it.target == GuidanceTarget.Backtrack }?.let { PaintedPath(PathStyleKind.GUIDANCE, it.route) },
            )
        if (key == previous && recording == paintedRecording) return
        paintedRecording = recording
        _guided.value = key.guided
        if (key != previous) {
            pathsKey = key
            paintedRoutes =
                key.opened.filter { it.file != key.editedFile }.map {
                    it.painted(it.id == key.selected, it.id == key.guided, key.photos[it.file].orEmpty())
                } + listOfNotNull(editing?.painted)
        }
        _hasPaths.value = painted.any { it.parts.isNotEmpty() || it.points.isNotEmpty() }
        showPaths()
        updatePhotoSpots()
        if (key.opened != previous?.opened || key.doc != previous.doc) checkElevation()
    }

    /** 各錄製軌跡的照片標記, 以檔名為鍵, 本次錄製為 null. 不顯示時為空. 照片開關關閉時縮圖隨之捨棄. */
    private fun updatePhotoGroups(editedFile: String?): Map<String?, List<PhotoGroup>> {
        val tracks =
            opened.paths.value.filter { it.file != editedFile }.mapNotNull { path ->
                val recId = path.path.recId
                if (recId == null || path.path.photos.isEmpty()) null else PhotoTrack(path.file, recId, path.path.photos)
            }
        val own = RecordingStatus.photos.value
        _hasPhotos.value = _mode.value == MapMode.MAP && (tracks.isNotEmpty() || own.isNotEmpty())
        val handle = map
        val density = layout?.density
        if (!_showPhotos.value) photoMarkers.clear()
        if (!arePhotosShown() || handle == null || density == null) return emptyMap()
        val all =
            tracks +
                listOfNotNull(
                    RecordingStatus.recId.value
                        ?.takeIf { own.isNotEmpty() }
                        ?.let { PhotoTrack(null, it, own) },
                )
        return all.map { it.file }.zip(photoMarkers.update(all, handle.projection, density)).toMap()
    }

    private fun arePhotosShown() = _showPhotos.value && _hasPhotos.value

    private fun photoAt(
        x: Float,
        y: Float,
    ): PhotoHit? {
        val density = layout?.density ?: return null
        return map?.takeIf { arePhotosShown() }?.let { photoMarkers.hit(x.toDouble(), y.toDouble(), it.projection, density) }
    }

    private fun updatePhotoSpots() {
        val handle = map?.takeUnless { it.isMoving } ?: return
        val spots =
            painted.flatMap { it.photos }.map { group ->
                val first = group.photos.first()
                PhotoSpot(handle.projection.toScreen(first.at), group.photos.size, first.takenAt)
            }
        _photoSpots.value = spots.filter { layout?.shows(it.at) == true }
    }

    private fun openPhotos(hit: PhotoHit) = withFiles { host.openPhotos(hit.file, hit.photos.map { it.file }) }

    private fun showPaths() {
        map?.showPaths(painted, paintOptions())
    }

    private fun paintOptions() =
        PaintOptions(
            slope = _showSlope.value && isElevationReadable,
            trailsOnTop = _showTrailsOnTop.value,
            distanceMarkers = _showMileage.value,
            photoMarkers = _showPhotos.value,
            provisional = link,
        )

    /** 高程資料無法讀取時路線維持種類的顏色 (PES §7). */
    private fun checkElevation() {
        elevationCheck?.cancel()
        if (!_showSlope.value || !_hasPaths.value) return
        elevationCheck =
            scope.launch {
                isElevationReadable = queries.canReadElevation(painted.flatMap { it.parts })
                showPaths()
                if (!isElevationReadable && mustTellNoElevation) host.showMessage(Messages.MapRoutes.NO_DEM_FOR_SLOPE)
                mustTellNoElevation = false
            }
    }

    private fun updateAscent() {
        val path = selected()
        if (path?.parts === measured?.parts) return
        measured = path
        measuring?.cancel()
        _ascent.value = null
        if (path != null) measuring = scope.launch { _ascent.value = queries.ascent(path.parts) }
    }

    /** 改用新的高程資料. */
    private fun onMapDataChanged() {
        checkElevation()
        measured = null
        updateAscent()
    }

    private fun hitAt(
        x: Float,
        y: Float,
    ): MapHit {
        if (isOnMarker(x, y)) return MapHit.Marker
        // 疊圖可能仍為選擇改變之前的內容, 但各路線的折線為同一個物件.
        val routes =
            map?.pathsAt(x, y, TAP_TOLERANCE_DP.toDouble()).orEmpty().mapNotNull { path ->
                opened.paths.value
                    .firstOrNull { it.parts === path.parts }
                    ?.id
            }
        return if (routes.isEmpty()) MapHit.Blank else MapHit.Routes(routes)
    }

    /** 現在位置. 沒有定位或位置過舊時為 null. */
    private fun located(): LatLong? =
        device.fix.value
            ?.at
            ?.takeUnless { isStale() }

    private fun onDeviceChanged() {
        updateMarks()
        updateLink()
        centerIfPending()
        followLocation()
        followHeading()
    }

    private fun updateMarks() {
        val current = _ui.value
        val card = current.card
        val picked = (card as? MapCard.PlaceCard)?.picked ?: current.pin
        val new =
            MapMarks(
                location = locationMarker(),
                pin = (card as? MapCard.Pinned)?.at ?: picked?.at,
                pinName = (picked as? PickedPlace.Named)?.place?.name,
                identified = current.symbol?.at,
                candidates = current.candidates.map { it.at },
                hasCrosshair = _mode.value != MapMode.MAP,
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
        ownMove = OwnMove.CENTER
        handle.moveTo(fix.at, target(handle))
    }

    /** 錄製中看得到現在位置時, 使它留在畫面上 (PES 表 4-3, PIS §5.15). */
    private fun followLocation() {
        val handle = map ?: return
        val current = layout ?: return
        val isFollowing = recordingState == RecState.RECORDING && isVisible && _mode.value == MapMode.MAP
        if (!isFollowing || isCenterPending || handle.isMoving) return
        val fix = device.fix.value?.takeUnless { isStale() } ?: return
        val onScreen = handle.projection.toScreen(fix.at)
        if (follow.judge(handle.projection.camera, current.shows(onScreen), current.isNearEdge(onScreen))) centerOn(fix)
    }

    private fun turn(
        handle: MapHandle,
        rotation: Float,
        pivot: LatLong?,
    ) {
        ownMove = OwnMove.TURN
        handle.rotateTo(rotation, pivot)
    }

    /** 編輯與量測中為準心, 其餘依版面 (PIS §5.15). */
    private fun target(handle: MapHandle): Point =
        layout?.target()?.takeIf { planMode == null } ?: handle.projection.let { Point(it.width / 2.0, it.height / 2.0) }

    private fun keepVisible(at: LatLong) =
        Kept.Point(at, isCentered = false).let {
            kept = it
            keepInSight(it)
        }

    private fun keepInSight(kept: Kept) {
        val handle = map ?: return
        val current = layout ?: return
        ownMove = null
        val point =
            when (kept) {
                is Kept.Path -> {
                    handle.fitTo(kept.points, current.visibleArea(), isPath = true)
                    return
                }
                is Kept.Point -> kept
            }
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
        if (_orientation.value != MapOrientation.HEADING_UP || _mode.value != MapMode.MAP) return
        val handle = map ?: return
        if (handle.isMoving) return
        val pivot = visibleLocation() ?: return
        val heading = travelDirection() ?: return
        val rotation = normalizeDegrees(-heading)
        if (abs(turn(handle.projection.camera.rotation, rotation)) >= MIN_TURN_DEG) turn(handle, rotation, pivot)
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

    /** 編輯與量測對地圖的操作. */
    private inner class PlanMap : PlanHost {
        override fun crosshair(): Crosshair? {
            val density = layout?.density ?: return null
            return map?.let { Crosshair.of(it.projection, density) }
        }

        override fun frame(points: List<LatLong>) {
            // 收集 plan.state 的工作可能尚未執行, 而進入編輯時會捨棄先前框住的內容.
            onPlanChanged()
            this@MapScreenState.frame(points)
        }

        override fun openStats() = host.openStats(StatsTarget.Editing)

        override fun onEditStarted(file: String) {
            opened.paths.value
                .firstOrNull { it.file == file }
                ?.let(recording::routeLeft)
        }

        override suspend fun requireFiles(): Boolean = host.requireFiles()

        override fun showMessage(text: String) = host.showMessage(text)
    }

    private fun savedCamera(): MapCamera? {
        val lat = settings.mapLat ?: return null
        val lon = settings.mapLon ?: return null
        return MapCamera(LatLong(lat, lon), settings.mapZoom ?: return null)
    }

    private companion object {
        /** 選擇座標後, 看得清步道的比例尺為 1:25,000 (PIS §5.15). */
        const val TRAIL_SCALE = 25_000.0

        /** 單擊現在位置標記與路線的容差 (PIS §5.9). */
        const val TAP_TOLERANCE_DP = 24

        /** 行進方向朝上時, 方向的改變小於此值不旋轉, 避免地圖隨感測器的雜訊持續轉動. */
        const val MIN_TURN_DEG = 2f

        /** 台灣本島的西南角與東北角. */
        val MAIN_ISLAND = listOf(LatLong(21.89, 120.03), LatLong(25.31, 122.01))

        val unreadableNoticeShown = AtomicBoolean()
    }
}

internal val LocationFix.at: LatLong get() = LatLong(lat, lon)

private fun OpenedPath.painted(
    isSelected: Boolean,
    isGuided: Boolean,
    photos: List<PhotoGroup>,
): PaintedPath {
    val isPlan = path.kind == PathKind.PLAN
    return PaintedPath(
        kind = if (isPlan) PathStyleKind.PLAN else PathStyleKind.TRACK,
        parts = parts,
        points = if (isPlan) path.waypoints.map { PathPoint(it) } else emptyList(),
        photos = photos,
        isSelected = isSelected,
        isGuided = isGuided,
        topPass = topPass,
    )
}

private const val DEFAULT_SPREAD_DEG = 60
private const val MIN_SPREAD_DEG = 30
private const val MAX_SPREAD_DEG = 90

/** 方向扇形的張角, 涵蓋朝向兩側的誤差 (PIS §4.2.8). 沒有誤差的估計值時為預設值. */
internal fun headingSpread(accuracyDeg: Float?): Int =
    accuracyDeg?.let { (2 * it).roundToInt().coerceIn(MIN_SPREAD_DEG, MAX_SPREAD_DEG) } ?: DEFAULT_SPREAD_DEG
