package io.github.nexgus.jiudge.feature.map

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import io.github.nexgus.jiudge.BuildConfig
import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.app.PermissionStatus
import io.github.nexgus.jiudge.core.map.CameraListener
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.MapTapListener
import io.github.nexgus.jiudge.core.map.RudyMapView
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.map.UnreadableListener
import io.github.nexgus.jiudge.core.places.PlaceIndexState
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.feature.planning.PlanKey
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.service.video.VideoState
import io.github.nexgus.jiudge.service.video.VideoStatus
import io.github.nexgus.jiudge.ui.FailureDialog
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.flow.StateFlow

/**
 * 地圖畫面 (PES §11.4). 返回鍵由呼叫端以 [MapScreenState.back] 處理.
 *
 * @param exporting 正在匯出或分享, 這時不能存成圖片.
 * @param onScreenOrientation 使用者變更畫面方向的設定後呼叫.
 * @param onKeepScreenOn 使用者變更 "錄製時螢幕保持開啟" 的設定後呼叫.
 */
@Composable
internal fun MapScreen(
    state: MapScreenState,
    search: PlaceSearchState,
    update: MapUpdateState,
    device: MapDevice,
    permissions: StateFlow<PermissionStatus>,
    placeIndex: StateFlow<PlaceIndexState>,
    settings: AppSettings,
    exporting: StateFlow<Boolean>,
    onScreenOrientation: () -> Unit,
    onKeepScreenOn: () -> Unit,
    onOpenPreflight: () -> Unit,
    onCancelVideo: () -> Unit,
) {
    val ui by state.ui.collectAsState()
    val mode by state.mode.collectAsState()
    val plan by state.planView.collectAsState()
    val isStarting by state.plan.isStarting.collectAsState()
    val routes by state.routes.collectAsState()
    val hasPaths by state.hasPaths.collectAsState()
    val showMileage by state.showMileage.collectAsState()
    val showSlope by state.showSlope.collectAsState()
    val showTrailsOnTop by state.showTrailsOnTop.collectAsState()
    val ascent by state.ascent.collectAsState()
    val permission by permissions.collectAsState()
    val access = permission.location
    val index by placeIndex.collectAsState()
    val updateJob by update.update.collectAsState()
    val isUpdateReady by update.isReady.collectAsState()
    val orientation by state.orientation.collectAsState()
    val rotation = state.rotation.collectAsState()
    val marker = state.markerOnScreen.collectAsState()
    val fix by device.fix.collectAsState()
    val isServiceEnabled by device.serviceEnabled.collectAsState()

    val showPhotos by state.showPhotos.collectAsState()
    val hasPhotos by state.hasPhotos.collectAsState()
    val photoSpots = state.photoSpots.collectAsState()
    val photos by state.photos.opened.collectAsState()
    val shownRoute = (ui.card as? MapCard.RouteCard)?.let { card -> routes.firstOrNull { it.id == card.id } }
    val recordingState by RecordingStatus.state.collectAsState()
    val alerts by RecordingStatus.alerts.collectAsState()
    val videoState by VideoStatus.state.collectAsState()
    val isExporting by exporting.collectAsState()
    // 每寫入一點即改變, 因此只由顯示它的元件讀取.
    val recording =
        remember(state) {
            recordingViews(state.photos.recording)
        }.collectAsState(currentRecordingView(state.photos.recording.value))

    val actions =
        remember(state, update, onOpenPreflight, onCancelVideo) { ScreenActions(state, update, onOpenPreflight, onCancelVideo) }
    val banners =
        remember(access, index, updateJob, isUpdateReady, mode, recordingState, alerts, permission.notifications, videoState) {
            mapBanners(access, index, updateJob, isUpdateReady, mode, recordingState, alerts, permission.notifications, videoState)
        }
    MapScreenContent(
        model =
            MapScreenModel(
                ui = ui,
                mode = mode,
                banners = banners,
                orientation = orientation,
                locationIcon =
                    when {
                        access == LocationAccess.DENIED || !isServiceEnabled -> LocationKeyIcon.UNAVAILABLE
                        fix == null -> LocationKeyIcon.SEARCHING
                        else -> LocationKeyIcon.READY
                    },
                switches = if (hasPaths) MapSwitches(showMileage, showSlope, showTrailsOnTop) else null,
                routes = routes,
                card = cardDetails(state, ui.card).copy(ascentM = ascent, photoCount = photos[shownRoute?.file]?.size ?: 0),
                plan = plan,
                isStarting = isStarting,
                recordingState = recordingState,
                isPhotosOn = showPhotos.takeIf { hasPhotos },
                canExport = !isExporting,
                canMakeVideo = videoState !is VideoState.Running,
            ),
        recording = { recording.value },
        rotation = { rotation.value },
        markerOnScreen = { marker.value },
        photoSpots = { photoSpots.value },
        onPhotoSpot = { state.onTap(it.at.x.toFloat(), it.at.y.toFloat()) },
        actions = actions,
        onLayout = state::onLayout,
    ) { MapView(state) }

    when {
        ui.dialog == MapDialog.LOCATION_INFO -> LocationInfo(state, device, onClose = state::closeDialog)
        ui.dialog == MapDialog.SETTINGS -> Settings(settings, onScreenOrientation, onKeepScreenOn, onClose = state::closeDialog)
        ui.dialog == MapDialog.ABOUT -> {
            val label by update.label.collectAsState()
            AboutDialog(APP_VERSION, label, onClose = state::closeDialog)
        }
    }
    // 對話框顯示期間路線可能已關閉.
    val choices = ui.choices.mapNotNull { id -> routes.firstOrNull { it.id == id } }
    if (choices.isNotEmpty()) ChooseRouteDialog(choices, state::chooseRoute, state::closeChoices)
    if (ui.candidates.isNotEmpty()) CandidatesDialog(ui.candidates, state::selectCandidate, state::closeCandidates)

    if (ui.isSearchOpen) {
        val content by search.content.collectAsState()
        LaunchedEffect(search) { search.run() }
        PlaceSearchView(search.query.value, content, search::setQuery, state::pick, state::closeSearch)
    }

    val isUnreadableShown by state.isUnreadableShown.collectAsState()
    if (isUnreadableShown) {
        FailureDialog(Messages.MapData.UNREADABLE_TITLE, Messages.MapData.UNREADABLE_BODY, state::dismissUnreadable)
    }
}

/** 地圖更新的對話框, 由地圖畫面與狀態檢查畫面共用. */
@Composable
internal fun MapUpdateDialogs(update: MapUpdateState) {
    val isOpen by update.isOpen.collectAsState()
    if (isOpen) {
        val label by update.label.collectAsState()
        val job by update.update.collectAsState()
        val isReady by update.isReady.collectAsState()
        val check by update.check.collectAsState()
        val available by update.availableBytes.collectAsState()
        MapUpdateDialog(
            model = mapUpdateModel(label, job, isReady, check, available),
            onUpdate = update::start,
            onRetry = update::retryCheck,
            onCancelUpdate = update::cancel,
            onApply = update::apply,
            onClose = update::close,
        )
    }
    val failure by update.failure.collectAsState()
    failure?.let {
        FailureDialog(Messages.MapUpdate.FAILED_TITLE, it, update::dismissFailure)
    }
}

@Composable
private fun MapView(state: MapScreenState) {
    AndroidView(
        factory = { context ->
            RudyMapView(context).apply {
                unreadableListener = UnreadableListener { state.onUnreadable() }
                drawnListener = state::onDrawn
                cameraListener =
                    object : CameraListener {
                        override fun onCameraChanged(
                            camera: MapCamera,
                            byUser: Boolean,
                        ) = state.onCameraChanged(byUser)

                        override fun onCameraIdle(byUser: Boolean) = state.onCameraIdle()
                    }
                tapListener =
                    object : MapTapListener {
                        override fun onTap(
                            x: Float,
                            y: Float,
                        ) = state.onTap(x, y)

                        override fun onLongPress(
                            x: Float,
                            y: Float,
                        ) = state.onLongPress(x, y)
                    }
                state.attach(RudyMapHandle(this))
            }
        },
        modifier = Modifier.fillMaxSize(),
        onRelease = { view ->
            state.detach()
            view.destroyAll()
        },
    )
}

/** 查得卡片的內容. 尚未查得時先顯示其餘內容. */
@Composable
private fun cardDetails(
    state: MapScreenState,
    card: MapCard?,
): CardDetails =
    key(card) {
        val elevation by produceState<Float?>(null) {
            if (card is MapCard.CoordinateCard) value = state.elevationAt(card.at)
        }
        val picked = (card as? MapCard.PlaceCard)?.picked
        val settlement by produceState<String?>(null) {
            if (picked is PickedPlace.Typed) value = state.settlementAt(picked.at)
        }
        CardDetails(elevation, settlement)
    }

@Composable
private fun LocationInfo(
    state: MapScreenState,
    device: MapDevice,
    onClose: () -> Unit,
) {
    val fix = device.fix.collectAsState().value ?: return
    val isStale by device.fixStale.collectAsState()
    val isServiceEnabled by device.serviceEnabled.collectAsState()
    val gnss by device.gnss.collectAsState()
    val elevation by produceState<Float?>(null, fix.at) { value = state.elevationAt(fix.at) }
    LocationInfoDialog(
        at = fix.at,
        rows = locationInfoRows(fix, isStale, isServiceEnabled, gnss, elevation),
        onCopy = state::copyCoordinate,
        onClose = onClose,
    )
}

@Composable
private fun Settings(
    settings: AppSettings,
    onScreenOrientation: () -> Unit,
    onKeepScreenOn: () -> Unit,
    onClose: () -> Unit,
) {
    var orientation by remember { mutableStateOf(settings.screenOrientation) }
    var keepScreenOn by remember { mutableStateOf(settings.keepScreenOn) }
    SettingsDialog(
        orientation = orientation,
        keepScreenOn = keepScreenOn,
        onOrientation = {
            orientation = it
            settings.screenOrientation = it
            onScreenOrientation()
        },
        onKeepScreenOn = {
            keepScreenOn = it
            settings.keepScreenOn = it
            onKeepScreenOn()
        },
        onClose = onClose,
    )
}

/** 版本與建置時的提交碼, 工作目錄有未提交的變更時註明 (PES §11.9). */
private val APP_VERSION =
    "${BuildConfig.VERSION_NAME}+${BuildConfig.GIT_HASH}${if (BuildConfig.GIT_DIRTY) "-dirty" else ""}"

private class ScreenActions(
    private val state: MapScreenState,
    private val update: MapUpdateState,
    private val onOpenPreflight: () -> Unit,
    private val onCancelVideo: () -> Unit,
) : MapActions {
    override fun openMenu() = state.openMenu()

    override fun closeMenu() = state.closeMenu()

    override fun openPreflight() {
        state.closeMenu()
        onOpenPreflight()
    }

    override fun openMapUpdate() {
        state.closeMenu()
        update.open()
    }

    override fun openDialog(dialog: MapDialog) = state.openDialog(dialog)

    override fun onIdentifyKey() = state.onIdentifyKey()

    override fun openSearch() = state.openSearch()

    override fun onPhotosKey() = state.onPhotosKey()

    override fun onMileageKey() = state.onMileageKey()

    override fun onSlopeKey() = state.onSlopeKey()

    override fun onTrailsKey() = state.onTrailsKey()

    override fun onDirectionKey() = state.onDirectionKey()

    override fun onLocationKey() = state.onLocationKey()

    override fun startRecording() = state.recording.startNew()

    override fun onRecordingBar() = state.onRecordingBar()

    override fun pauseRecording() = state.recording.pause()

    override fun resumeRecording() = state.recording.resume()

    override fun endRecording() = state.recording.askEnd()

    override fun openRecordingStats() = state.openRecordingStats()

    override fun startPlan() {
        state.startPlan()
    }

    override fun startMeasure() {
        state.startMeasure()
    }

    override fun openFiles() = state.openFiles()

    override fun onRoutesKey() = state.onRoutesKey()

    override fun onPlanKey(key: PlanKey) = state.plan.onKey(key)

    override fun identify() = state.identifyAtCrosshair()

    override fun selectCandidate(candidate: SymbolCandidate) = state.selectCandidate(candidate)

    override fun closeSymbol() = state.closeSymbol()

    override fun closeCard() = state.closeCard()

    override fun backToResults() = state.backToResults()

    override fun openRouteStats() = state.openRouteStats()

    override fun nextPass() = state.nextPass()

    override fun saveRouteImage() = state.saveRouteImage()

    override fun makeRouteVideo() = state.makeRouteVideo()

    override fun editRoute() = state.editRoute()

    override fun continueRoute() = state.continueRoute()

    override fun closeRoute() = state.closeRoute()

    override fun openRoute(id: Long) = state.openRoute(id)

    override fun closeAllRoutes() = state.closeAllRoutes()

    override fun copyCoordinate(text: String) = state.copyCoordinate(text)

    override fun onBanner(kind: MapBannerKind) {
        when (kind) {
            MapBannerKind.LOCATION_OFF -> state.openLocationSettings()
            MapBannerKind.NOTIFICATIONS -> state.openNotificationSettings()
            MapBannerKind.LOCATION_ACCESS -> state.requestLocation()
            MapBannerKind.UPDATE_READY -> update.apply()
            else -> Unit
        }
    }

    override fun cancelUpdate() = update.cancel()

    override fun cancelVideo() = onCancelVideo()
}
