package io.github.nexgus.jiudge.mockup.screens.map

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import io.github.nexgus.jiudge.mockup.SnackbarOffset
import io.github.nexgus.jiudge.mockup.components.ConfirmDialog
import io.github.nexgus.jiudge.mockup.components.DangerConfirmDialog
import io.github.nexgus.jiudge.mockup.components.GlobalBannerColumn
import io.github.nexgus.jiudge.mockup.components.MapFab
import io.github.nexgus.jiudge.mockup.components.NameFieldDialog
import io.github.nexgus.jiudge.mockup.components.RecordingBadge
import io.github.nexgus.jiudge.mockup.components.RecordingStatusInfo
import io.github.nexgus.jiudge.mockup.components.animationsDisabled
import io.github.nexgus.jiudge.mockup.components.rememberRecordingStatusInfo
import io.github.nexgus.jiudge.mockup.data.PathKind
import io.github.nexgus.jiudge.mockup.data.PathStats
import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.flows.GlobalDialog
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.nav.StatsFrom
import io.github.nexgus.jiudge.mockup.nav.StatsTarget
import io.github.nexgus.jiudge.mockup.screens.map.basemap.BaseMapView
import io.github.nexgus.jiudge.mockup.screens.map.basemap.MapOverlays
import io.github.nexgus.jiudge.mockup.screens.map.basemap.repeatsPlace
import io.github.nexgus.jiudge.mockup.state.FixSource
import io.github.nexgus.jiudge.mockup.state.GuidancePhase
import io.github.nexgus.jiudge.mockup.state.IdentifyHintBanner
import io.github.nexgus.jiudge.mockup.state.LocalMock
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.state.RecordingPhase
import io.github.nexgus.jiudge.mockup.state.globalBanners
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym
import kotlinx.coroutines.delay

/**
 * 地圖畫面 (PES §11.4).
 *
 * 排列: 地圖鋪滿整個畫面; banner 疊在地圖上方; 左上為主選單鍵, 符號說明鍵與搜尋鍵, 右下為里程開關, 坡度開關,
 * 方向鍵與定位鍵; 下方為按鍵列; 卡片與面板出現在按鍵列之上. 橫式時卡片靠左, banner 在左上按鍵右側.
 *
 * @param args 情境指定的局部狀態參數, 見 [MapArgs].
 */
@Composable
fun MapScreen(args: Map<String, String>) {
    val mock = LocalMock.current
    val s = mock.state
    val uiState = rememberSaveable { mutableStateOf(MapLocal()) }
    val camState = rememberSaveable { mutableStateOf<MapCamera?>(null) }
    val scope = rememberCoroutineScope()
    val focusState = rememberSaveable { mutableStateOf<FocusReq?>(null) }
    val logic = remember(mock) { MapLogic(mock, uiState, camState, focusState, scope) }
    val ui = uiState.value

    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            tick++
        }
    }
    val loc = SimLocation.at(s, tick * (args["speed"]?.toLongOrNull() ?: 1L))
    logic.loc = loc
    logic.animations = !animationsDisabled()
    val clipboard = LocalClipboardManager.current
    logic.copy = { text ->
        clipboard.setText(AnnotatedString(text))
        mock.showMessage(Msg.Coordinate.copied)
    }
    val info = rememberRecordingStatusInfo(s)

    // 地圖永遠是淺色 (PES §11.2): 地圖畫面顯示時狀態列圖示一律為深色, 離開後恢復依佈景.
    val dark = Jiudge.isDark
    val view = LocalView.current
    LaunchedEffect(dark) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = true
        // 佈景變更時根畫面會重設系統列, 稍後再設定一次.
        delay(150)
        controller.isAppearanceLightStatusBars = true
    }
    DisposableEffect(dark) {
        onDispose {
            val window = (view.context as? Activity)?.window
            if (window != null) WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val landscape = maxWidth > maxHeight
        val statusTopDp = WindowInsets.statusBars.getTop(density) / density.density
        val navBottomDp = WindowInsets.navigationBars.getBottom(density) / density.density
        logic.widthDp = maxWidth.value
        logic.heightDp = maxHeight.value
        logic.density = density.density
        logic.topOccDp = statusTopDp + 56f
        if (camState.value == null) camState.value = MapArgs.initialCamera(args, s, loc, logic)

        // 進入地圖畫面: 未儲存的錄製與規劃, 情境的局部狀態與動作 (只做一次).
        LaunchedEffect(Unit) {
            if (logic.ui.entryDone) {
                // 旋轉或由其他畫面返回: 先前的路線計算與讀取已隨畫面結束, 該次操作不生效.
                if (args["busy"] != "1") logic.ui = logic.ui.copy(busy = false, reading = false)
            } else {
                logic.ui = logic.ui.copy(entryDone = true)
                logic.handleUnreadable()
                logic.handleUnsaved()
                MapArgs.apply(args, logic)
                if (logic.s.recording.isRecording && logic.ui.mode == MapMode.MAP) logic.onRecordingStarted()
            }
        }
        LaunchedEffect(s.recording) { if (s.recording == RecordingPhase.UNSAVED) logic.handleUnsaved() }
        LaunchedEffect(s.mapDataUnreadable, s.planDraftUnreadable) { logic.handleUnreadable() }
        LaunchedEffect(s.planDraftPending) { if (s.planDraftPending) logic.handleUnsaved() }
        LaunchedEffect(ui.dialog, mock.dialog) { logic.showPendingPlan() }
        LaunchedEffect(s.incomingGpx, mock.dialog, ui.dialog, ui.busy, ui.reading, ui.mode, s.fileAccess, ui.searchOpen) { logic.handleIncoming() }
        LaunchedEffect(s.frameRequestPathId) { logic.handleFrameRequest() }
        LaunchedEffect(s.guidance, s.guidanceTarget, s.openedPathIds, s.recording) { logic.checkGuidance() }
        LaunchedEffect(tick) { logic.locationTick() }
        LaunchedEffect(s.openedPathIds, s.recording, ui.card) { logic.validateCard() }
        LaunchedEffect(s.locationPermission, s.effectiveFix) { logic.onLocationAvailable() }
        // 保存離開地圖畫面時的狀態, 使在檔案管理畫面開始接續錄製後, 回到地圖時仍移到現在位置.
        var prevRec by rememberSaveable { mutableStateOf(s.recording) }
        LaunchedEffect(s.recording) {
            val started =
                (prevRec == RecordingPhase.IDLE && s.recording.isRecording) || (prevRec == RecordingPhase.PAUSED && s.recording == RecordingPhase.RECORDING)
            prevRec = s.recording
            if (started) logic.onRecordingStarted()
        }

        BackHandler(enabled = logic.backEnabled) { logic.onBack() }

        val cam = logic.camera
        val target = logic.target()
        val scene = buildOverlay(s, ui, loc, cam, target)
        val routesOnMap = hasRoutesOnMap(scene)

        BaseMapView(
            camera = cam,
            onCameraChange = { logic.onCameraChange(it) },
            gesturesEnabled = ui.symbol == null,
            onTap = { p, _ -> logic.onTap(p) },
            onLongPress = { p, _ -> logic.onLongPress(p) },
            onGestureEnd = { logic.onGestureEnd() },
            drawLabels = false,
            overlay = { proj -> MapOverlays(proj, scene) },
        )

        val extra = if (ui.mode == MapMode.IDENTIFY) listOf(IdentifyHintBanner) else emptyList()
        val hasBanners = s.globalBanners().isNotEmpty() || extra.isNotEmpty()
        val infoItems = infoBarItems(ui, s)

        // 上方: banner, 左上的按鍵與資訊列. 量得的位置供卡片避開 (高度不足時卡片先縮短, 再於卡片內捲動).
        var leftBottomPx by remember { mutableStateOf(0f) }
        var bannerBottomPx by remember { mutableStateOf(0f) }
        var rightKeysPx by remember { mutableStateOf(0) }
        var barPx by remember { mutableStateOf(0) }
        var sheetPx by remember { mutableStateOf(0) }
        val topInsets = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        val bannerModifier = Modifier.onGloballyPositioned { bannerBottomPx = it.boundsInRoot().bottom }
        // 橫式時左側的按鍵避開鏡頭開孔, 卡片與小型標示須隨之右移, 否則蓋住按鍵.
        val startInset = WindowInsets.safeDrawing.asPaddingValues().calculateStartPadding(LocalLayoutDirection.current)
        val leftModifier = Modifier.padding(start = FAB_EDGE).onGloballyPositioned { leftBottomPx = it.boundsInRoot().bottom }
        if (!landscape) {
            Column(topInsets.fillMaxWidth()) {
                if (hasBanners) GlobalBannerColumn(bannerModifier.padding(start = 8.dp, end = 8.dp, top = 8.dp).fillMaxWidth(), extra)
                Box(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    if (!ui.hidden) LeftKeys(logic, ui, leftModifier)
                    if (infoItems != null) InfoBar(infoItems, Modifier.align(Alignment.TopCenter).padding(top = 4.dp, start = 52.dp, end = 52.dp))
                }
            }
        } else {
            Row(topInsets.fillMaxWidth().padding(top = 4.dp)) {
                if (!ui.hidden) LeftKeys(logic, ui, leftModifier)
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    if (hasBanners) {
                        GlobalBannerColumn(bannerModifier.padding(start = 4.dp, top = 4.dp).widthIn(max = BANNER_MAX_WIDTH).fillMaxWidth(), extra)
                    }
                    if (infoItems != null) {
                        Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) { InfoBar(infoItems) }
                    }
                }
            }
        }

        // 下方: 右下的按鍵, 卡片與面板, 按鍵列.
        val px = density.density
        val h = maxHeight.value
        val barDp = barPx / px
        val bannerBottomDp = if (hasBanners) bannerBottomPx / px else statusTopDp
        val leftBottomDp = if (ui.hidden) statusTopDp else leftBottomPx / px
        val sheetMaxDp =
            if (!landscape) {
                minOf(h * 0.5f, h - barDp - leftBottomDp - 8f, h - barDp - rightKeysPx / px - bannerBottomDp - 12f)
            } else {
                h - barDp - bannerBottomDp - 8f
            }.coerceAtLeast(120f)
        val stackDp = (barPx + sheetPx) / px
        logic.bottomOccDp = if (ui.hidden) navBottomDp else stackDp
        logic.barDp = if (ui.hidden) navBottomDp else barDp
        logic.bottomCoverDp = if (ui.hidden || landscape) logic.barDp else stackDp
        SnackbarOffset(if (ui.hidden) 0.dp else ((stackDp - navBottomDp).coerceAtLeast(0f) + 8f).dp)
        val showBadge = s.recording.isRecordingPeriod && (ui.hidden || ui.mode != MapMode.MAP)
        val card: CardParts? = if (ui.hidden) null else sheetContent(logic, ui, s, info, loc)
        if (card == null && sheetPx != 0) sheetPx = 0
        val cardStart = startInset.value + 56f
        val cardEnd = cardStart + minOf(CARD_MAX_WIDTH.value, maxWidth.value - cardStart)
        logic.leftCoverDp = if (landscape && card != null) cardEnd else 0f
        val sheetSize = Modifier.onSizeChanged { sheetPx = it.height }
        val rightModifier = Modifier.onSizeChanged { rightKeysPx = it.height }

        // 座標卡, 地點卡, 由路線清單開啟的路線卡, 以及開啟或匯入路線後的路線卡: 把對象移到卡片上方 (landscape 為卡片右方), banner 與左上按鍵以外的可見區域中央.
        val focus = logic.focusState.value
        LaunchedEffect(focus, ui.card, sheetPx, barPx, bannerBottomPx, leftBottomPx, landscape, maxWidth, maxHeight) {
            val req = focus ?: return@LaunchedEffect
            if (req.card != ui.card) {
                logic.focusState.value = null
                return@LaunchedEffect
            }
            if (sheetPx <= 0 || barPx <= 0) return@LaunchedEffect
            val w = maxWidth.value
            val top = maxOf(bannerBottomDp, if (landscape) 0f else leftBottomDp) + 8f
            if (!landscape) {
                // 右下角的按鍵直排在卡片上方, 寬約 72 dp; 對象避開這一欄, 不被按鍵蓋住.
                logic.applyFocus(req, 8f, top, w - 72f, h - barDp - sheetPx / px - 8f)
            } else {
                val left = cardEnd + 8f
                val right = w - 56f
                if (right - left >= 120f) {
                    logic.applyFocus(req, left, top, right, h - barDp - 8f)
                } else {
                    logic.applyFocus(req, 0f, top, w, h - barDp - sheetPx / px - 8f)
                }
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            if (!landscape) {
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
                    if (showBadge) RecordingBadge(info, Modifier.padding(start = 8.dp, bottom = 4.dp))
                    Spacer(Modifier.weight(1f))
                    if (!ui.hidden) RightKeys(logic, ui, s, routesOnMap, rightModifier.padding(end = FAB_EDGE))
                }
                if (card != null) MapSheet(sheetMaxDp.dp, sheetSize.fillMaxWidth(), card.buttons) { card.body() }
            } else {
                Box(Modifier.fillMaxWidth()) {
                    if (showBadge) RecordingBadge(info, Modifier.align(Alignment.BottomStart).padding(start = startInset + 8.dp, bottom = 8.dp))
                    if (card != null) {
                        MapSheet(sheetMaxDp.dp, sheetSize.align(Alignment.BottomStart).padding(start = startInset + 56.dp).widthIn(max = CARD_MAX_WIDTH).fillMaxWidth(), card.buttons) { card.body() }
                    }
                    if (!ui.hidden) {
                        RightKeys(logic, ui, s, routesOnMap, rightModifier.align(Alignment.BottomEnd).padding(end = FAB_EDGE, bottom = 4.dp))
                    }
                }
            }
            if (ui.hidden) {
                if (barPx != 0) barPx = 0
                Spacer(Modifier.navigationBarsPadding())
            } else {
                Box(Modifier.onSizeChanged { barPx = it.height }) {
                    MapButtonBar(barSlots(logic, ui, s, info, landscape), compact = landscape)
                }
            }
        }

        if (ui.reading) {
            Surface(Modifier.align(Alignment.Center), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 3.dp) {
                CircularProgressIndicator(Modifier.padding(20.dp).size(40.dp))
            }
        }

        if (ui.searchOpen) {
            SearchView(
                initialQuery = ui.searchQuery,
                index = s.placeIndex,
                onQueryChange = { q -> logic.ui = logic.ui.copy(searchQuery = q) },
                onPick = { logic.pickSearch(it) },
                onClose = { logic.ui = logic.ui.copy(searchOpen = false) },
            )
        }
    }

    MapDialogs(logic, ui, s, loc)
}

/** 資訊列的內容 (規劃路線的編輯: 總距離與總爬升; 量測: 總距離, 累計爬升與累計下降). */
private fun infoBarItems(
    ui: MapLocal,
    s: MockState,
): List<Pair<String, String>>? {
    val doc =
        when (ui.mode) {
            MapMode.EDIT -> ui.edit?.doc
            MapMode.MEASURE -> ui.measure
            else -> null
        } ?: return null
    val parts = doc.pathParts().filter { it.isNotEmpty() }
    val st = if (parts.isEmpty()) null else PathStats.of(parts, false, demAvailable = s.demAvailable)
    val zero = if (s.demAvailable) Format.meters(0.0) else Format.NONE
    val dist = MapStrings.TOTAL_DISTANCE to Format.distance(st?.distanceM ?: 0.0)
    val ascent = st?.let { Format.meters(it.ascentM) } ?: zero
    val descent = st?.let { Format.meters(it.descentM) } ?: zero
    return if (ui.mode == MapMode.EDIT) {
        listOf(dist, MapStrings.TOTAL_ASCENT to ascent)
    } else {
        listOf(dist, MapStrings.ASCENT to ascent, MapStrings.DESCENT to descent)
    }
}

/** 左上的按鍵 (PES §11.4): 地圖狀態為主選單, 符號說明, 搜尋; 編輯與量測只有搜尋 (移動一點時不顯示); 符號說明模式只有符號說明. */
@Composable
private fun LeftKeys(
    logic: MapLogic,
    ui: MapLocal,
    modifier: Modifier,
) {
    val a = Labels.A11y
    Column(modifier, verticalArrangement = Arrangement.spacedBy(FAB_LAYOUT_GAP)) {
        if (ui.mode == MapMode.MAP) {
            Box {
                MapFab(Sym.MENU, a.MAIN_MENU, on = false, onClick = { logic.ui = logic.ui.copy(menuOpen = true) })
                MainMenu(logic, ui.menuOpen)
            }
        }
        if (ui.mode == MapMode.MAP || ui.mode == MapMode.IDENTIFY) {
            MapFab(
                Sym.HELP,
                a.IDENTIFY,
                on = ui.mode == MapMode.IDENTIFY,
                onClick = { logic.onIdentifyKey() },
                stateDescription = if (ui.mode == MapMode.IDENTIFY) a.ON else a.OFF,
            )
        }
        val searchVisible = ui.mode == MapMode.MAP || ((ui.mode == MapMode.EDIT || ui.mode == MapMode.MEASURE) && ui.moving == null)
        if (searchVisible) MapFab(Sym.SEARCH, a.SEARCH, on = false, onClick = { logic.openSearch() })
    }
}

/** 主選單 (PES §11.4): 出發前檢查, 設定, 地圖更新, 關於. */
@Composable
private fun MainMenu(
    logic: MapLogic,
    open: Boolean,
) {
    val m = Msg.MainMenu
    val close = { logic.ui = logic.ui.copy(menuOpen = false) }
    DropdownMenu(expanded = open, onDismissRequest = close) {
        listOf(
            Triple(Sym.PLAYLIST_ADD_CHECK, m.PREFLIGHT) { logic.mock.navigate(Screen.Preflight) },
            Triple(Sym.SETTINGS, m.SETTINGS) { logic.ui = logic.ui.copy(dialog = MapDialog.Settings) },
            Triple(Sym.UPDATE, m.MAP_UPDATE) { logic.mock.showDialog(GlobalDialog.MapUpdate) },
            Triple(Sym.INFO, m.ABOUT) { logic.ui = logic.ui.copy(dialog = MapDialog.About) },
        ).forEach { (icon, label, action) ->
            DropdownMenuItem(
                text = { Text(label, style = Jiudge.type.body) },
                leadingIcon = { JIcon(icon, null) },
                onClick = {
                    close()
                    action()
                },
            )
        }
    }
}

/** 右下的按鍵 (PES §11.4): 照片 (地圖狀態中有照片時), 里程, 坡度 (地圖上有路線時), 方向, 定位. 符號說明模式中不顯示. */
@Composable
private fun RightKeys(
    logic: MapLogic,
    ui: MapLocal,
    s: MockState,
    routesOnMap: Boolean,
    modifier: Modifier,
) {
    if (ui.mode == MapMode.IDENTIFY) return
    val a = Labels.A11y
    Column(modifier, verticalArrangement = Arrangement.spacedBy(FAB_LAYOUT_GAP), horizontalAlignment = Alignment.End) {
        if (ui.mode == MapMode.MAP && (s.openedPaths.any { it.photos.isNotEmpty() } || s.recordingPhotos.isNotEmpty())) {
            MapFab(Sym.IMAGE, a.PHOTOS, on = s.photosOn, onClick = { logic.onPhotosKey() }, stateDescription = if (s.photosOn) a.ON else a.OFF, filledWhenOn = false)
        }
        if (routesOnMap) {
            MapFab(Sym.LINEAR_SCALE, a.MILEAGE, on = s.mileageOn, onClick = { logic.onMileageKey() }, stateDescription = if (s.mileageOn) a.ON else a.OFF)
            MapFab(Sym.SLOPE, a.SLOPE, on = s.slopeOn, onClick = { logic.onSlopeKey() }, stateDescription = if (s.slopeOn) a.ON else a.OFF)
        }
        MapFab(
            Sym.NAVIGATION,
            if (s.headingUp) a.ORIENTATION_HEADING_UP else a.ORIENTATION_NORTH_UP,
            on = s.headingUp,
            onClick = { logic.onDirectionKey() },
            iconRotation = -logic.camera.bearingDeg,
        )
        val icon =
            when {
                s.locationUnavailable -> Sym.LOCATION_DISABLED
                s.effectiveFix == FixSource.NONE -> Sym.LOCATION_SEARCHING
                else -> Sym.MY_LOCATION
            }
        MapFab(
            icon,
            a.MY_LOCATION,
            on = false,
            onClick = { logic.onLocationKey() },
        )
    }
}

/** 按鍵列 (PES 表 11-3, 表 5-1). */
private fun barSlots(
    logic: MapLogic,
    ui: MapLocal,
    s: MockState,
    info: RecordingStatusInfo,
    landscape: Boolean,
): List<BarSlot> {
    val b = Labels.Bar
    val r = Msg.Routing
    val out = ArrayList<BarSlot>()
    when (ui.mode) {
        MapMode.MAP -> {
            if (s.recording.isRecordingPeriod) {
                val w = if (landscape) 4f else 3.5f
                out += BarSlot.Status(info, w) { logic.toggleCard(MapCard.RecordingPanel) }
            } else {
                out += BarSlot.Button(Sym.FIBER_MANUAL_RECORD, b.RECORD, { logic.onRecord() }, record = true)
            }
            out += BarSlot.Button(Sym.EDIT_ROAD, b.PLAN, { logic.enterEdit(null) })
            out += BarSlot.Button(Sym.STRAIGHTEN, b.MEASURE, { logic.enterMeasure() })
            out += BarSlot.Button(Sym.FOLDER, b.FILES, { logic.onFiles() })
            if (s.openedPaths.isNotEmpty()) out += BarSlot.Button(Sym.LAYERS, b.ROUTES, { logic.toggleCard(MapCard.RouteList) })
        }
        MapMode.EDIT, MapMode.MEASURE -> {
            val doc = logic.doc ?: PlanDoc()
            val idle = !ui.busy
            if (ui.moving != null) {
                out += BarSlot.Button(Sym.CHECK, r.CONFIRM_MOVE, { logic.onConfirmMove() }, enabled = idle)
                out += BarSlot.Button(Sym.UNDO, r.CANCEL_MOVE, { logic.onCancelMove() }, enabled = idle)
                return out
            }
            when (val t = logic.target()) {
                is CrossTarget.OnPoint -> {
                    val fixed = doc.parts[t.part].wps[t.idx].fixed
                    out += BarSlot.Button(Sym.OPEN_WITH, r.MOVE_POINT, { logic.onMovePoint() }, enabled = idle && !fixed)
                    out += BarSlot.Button(Sym.REMOVE_CIRCLE, r.REMOVE_POINT, { logic.onRemovePoint() }, enabled = idle && !fixed)
                }
                is CrossTarget.OnLeg -> {
                    val imported = doc.parts[t.part].legs[t.leg].imported
                    out += BarSlot.Button(Sym.ADD_CIRCLE, r.INSERT_POINT, { logic.onInsertPoint() }, enabled = idle && !imported)
                }
                CrossTarget.None -> out += BarSlot.Button(Sym.ADD, b.ADD, { logic.onAdd() }, enabled = idle)
            }
            out += BarSlot.Button(Sym.REMOVE, b.REMOVE_LAST, { logic.onRemoveLast() }, enabled = idle && doc.canRemoveLast)
            if (ui.mode == MapMode.EDIT) {
                out += BarSlot.Button(Sym.ELEVATION, b.STATS, { logic.onEditStats() }, enabled = idle && doc.pointCount >= 2)
                out += BarSlot.Button(Sym.SAVE, b.SAVE, { logic.ui = logic.ui.copy(dialog = MapDialog.PlanSave()) }, enabled = idle && doc.pointCount >= 2)
                out += BarSlot.Button(Sym.CLOSE, b.CANCEL, { logic.onEditCancel() }, enabled = idle)
            } else {
                out += BarSlot.Button(Sym.CLOSE, b.END_MEASURE, { logic.endMeasure() }, enabled = idle)
            }
        }
        MapMode.IDENTIFY -> {
            out += BarSlot.Button(Sym.HELP, b.QUERY, { logic.onQuery() }, enabled = ui.symbol == null)
            out += BarSlot.Button(Sym.CLOSE, b.CANCEL, { logic.exitIdentify() })
        }
    }
    return out
}

/** 目前的卡片或面板的內容與按鍵; 沒有時為 null. 符號卡屬於符號說明模式 (PES §4.6). */
private fun sheetContent(
    logic: MapLogic,
    ui: MapLocal,
    s: MockState,
    info: RecordingStatusInfo,
    loc: SimFix?,
): CardParts? {
    if (ui.mode == MapMode.IDENTIFY) {
        val h = ui.symbol ?: return null
        return CardParts({ SymbolCardContent(h) }) { CardButton(Sym.CLOSE, Msg.Identify.CLOSE, { logic.closeSymbol() }) }
    }
    if (ui.mode != MapMode.MAP) return null
    val c = Msg.Cards
    return when (val card = ui.card) {
        null -> null
        is MapCard.Route -> {
            val p = s.path(card.pathId) ?: return null
            val guided = s.guidance != GuidancePhase.NONE && s.guidanceTarget == p.id
            CardParts({ RouteCardContent(p, s.demAvailable, guided) }) {
                CardButton(Sym.ELEVATION, c.ROUTE_STATS, { logic.routeStats(p.id) })
                if (repeatsPlace(p.parts)) CardButton(Sym.SWAP_VERT, c.ROUTE_SWAP, { logic.swapPass(p.id) })
                if (s.recording.isRecordingPeriod) CardButton(Sym.ROUTE, c.ROUTE_GUIDE, { logic.pickGuideRoute(p.id) })
                if (p.kind == PathKind.PLAN) CardButton(Sym.EDIT_ROAD, c.ROUTE_EDIT, { logic.enterEdit(p.id) })
                if (p.kind == PathKind.TRACK && s.recording == RecordingPhase.IDLE) {
                    CardButton(Sym.FIBER_MANUAL_RECORD, c.ROUTE_CONTINUE, { logic.mock.confirmContinueRecording(p.id) }, tint = Jiudge.ext.record, filledIcon = true)
                }
                CardButton(Sym.CLOSE, c.ROUTE_CLOSE, { logic.closeRoute(p.id, card.fromList) })
            }
        }
        MapCard.RouteList -> {
            if (s.openedPaths.isEmpty()) return null
            CardParts({ RouteListContent(s.openedPaths, { logic.openRouteFromList(it) }) }) {
                CardButton(Sym.CLOSE, Msg.MapRoutes.CLOSE_ALL, { logic.closeAllRoutes() })
            }
        }
        MapCard.RecordingPanel -> {
            if (!s.recording.isRecordingPeriod) return null
            CardParts({ RecordingPanelContent(info, s.recordingPhotos.size) }) {
                if (s.recording == RecordingPhase.PAUSED) {
                    CardButton(Sym.FIBER_MANUAL_RECORD, c.REC_RESUME, { logic.onResume() }, primary = true, filledIcon = true)
                } else {
                    CardButton(Sym.PAUSE, c.REC_PAUSE, { logic.ui = logic.ui.copy(dialog = MapDialog.PauseConfirm) })
                }
                CardButton(Sym.STOP, c.REC_END, { logic.ui = logic.ui.copy(dialog = MapDialog.EndRecording()) })
                CardButton(Sym.ROUTE, c.REC_GUIDE, { logic.ui = logic.ui.copy(dialog = MapDialog.Guidance) })
                CardButton(
                    Sym.ELEVATION,
                    c.REC_STATS,
                    { logic.mock.navigate(Screen.Stats(StatsTarget.CurrentRecording, StatsFrom.MAP)) },
                    enabled = s.livePointCount >= 2,
                )
            }
        }
        is MapCard.PlaceCard -> {
            val hit = card.hit
            val dist =
                if (loc != null && s.hasUsableFix) {
                    Msg.Search.placeCardDistance(Format.distance(loc.at.distanceTo(hit.point)), Coordinates.direction(loc.at, hit.point))
                } else {
                    null
                }
            CardParts({ PlaceCardContent(hit, dist) }) {
                CardButton(Sym.STRAIGHTEN, c.PLACE_MEASURE, { logic.measureTo(hit.point) }, enabled = s.hasUsableFix)
                CardButton(Sym.SEARCH, c.PLACE_BACK_TO_RESULTS, { logic.backToResults() })
                CardButton(Sym.CLOSE, c.PLACE_CLOSE, { logic.closeCard() })
            }
        }
        is MapCard.CoordCard ->
            CardParts({ CoordCardContent(card.at, s.demAvailable, logic.copy) }) {
                CardButton(Sym.STRAIGHTEN, c.COORD_MEASURE, { logic.measureTo(card.at) }, enabled = s.hasUsableFix)
                CardButton(Sym.CLOSE, c.COORD_CLOSE, { logic.closeCard() })
            }
    }
}

/** 地圖畫面自己的對話框. */
@Composable
private fun MapDialogs(
    logic: MapLogic,
    ui: MapLocal,
    s: MockState,
    loc: SimFix?,
) {
    val dismiss = { logic.ui = logic.ui.copy(dialog = null) }
    when (val d = ui.dialog) {
        null -> Unit
        MapDialog.Settings ->
            SettingsDialog(
                s,
                { v -> logic.mock.update { it.copy(orientation = v) } },
                { v -> logic.mock.update { it.copy(keepScreenOn = v) } },
                dismiss,
            )
        MapDialog.About -> AboutDialog(s, dismiss)
        MapDialog.LocationInfo -> LocationInfoDialog(s, loc, logic.copy, dismiss)
        MapDialog.Guidance ->
            GuidanceDialog(
                s,
                onRoute = { logic.pickGuideRoute(it) },
                onReturn = { logic.setGuide(MockState.RETURN_TO_START, false) },
                onReverse = { logic.reverseGuide() },
                onEnd = { logic.endGuide() },
                onAlert = { v -> logic.mock.update { it.copy(offRouteAlert = v) } },
                onClose = dismiss,
            )
        is MapDialog.GuidanceDirection -> {
            val name = s.path(d.pathId)?.name.orEmpty()
            ConfirmDialog(
                text = Msg.Guidance.directionAsk(name),
                onConfirm = { logic.setGuide(d.pathId, true) },
                onDismiss = { logic.setGuide(d.pathId, false) },
                onDismissRequest = dismiss,
            )
        }
        MapDialog.PauseConfirm -> ConfirmDialog(Msg.Recording.pauseConfirm, onConfirm = { logic.onPauseConfirmed() }, onDismiss = dismiss)
        is MapDialog.EndRecording -> {
            NameFieldDialog(
                text = Msg.Recording.endDialog,
                initialName = d.name ?: logic.endDefaultName(),
                onConfirm = { logic.saveRecording(it) },
                onDismiss = dismiss,
                onNeutral = { logic.ui = logic.ui.copy(dialog = d.copy(discardAsk = true)) },
                confirmEnabled = s.livePointCount >= 2,
                isError = d.error,
                key = "end-recording",
            )
            if (d.discardAsk) {
                val text =
                    s.path(s.continuingPathId)?.let { Msg.Recording.discardContinuing(it.name) } ?: Msg.Recording.discardNew
                DangerConfirmDialog(text, onConfirm = { logic.discardRecording() }, onDismiss = { logic.ui = logic.ui.copy(dialog = d.copy(discardAsk = false)) })
            }
        }
        MapDialog.UnsavedRecording -> {
            val st = s.liveStats
            ConfirmDialog(
                text = Msg.Recording.unsaved(Format.dateTime(SampleData.liveRecordingStart), Format.distance(st?.distanceM ?: 0.0)),
                onConfirm = {
                    dismiss()
                    logic.onResume()
                },
                onDismiss = { logic.ui = logic.ui.copy(dialog = MapDialog.EndRecording()) },
                onDismissRequest = dismiss,
            )
        }
        MapDialog.UnsavedPlan ->
            ConfirmDialog(
                text = Msg.Plan.unsavedPlan,
                onConfirm = { logic.continueDraft() },
                onDismiss = { logic.discardDraft() },
                onDismissRequest = { logic.discardDraft() },
                dangerDismiss = true,
            )
        is MapDialog.PlanSave ->
            NameFieldDialog(
                text = Msg.Plan.saveDialog,
                initialName = d.name ?: ui.edit?.originalId?.let { s.path(it)?.name }.orEmpty(),
                onConfirm = { logic.savePlan(it) },
                onDismiss = dismiss,
                isError = d.error,
                key = "plan-save",
            )
        MapDialog.PlanDiscard -> DangerConfirmDialog(Msg.Plan.discardChanges, onConfirm = { logic.discardEdit() }, onDismiss = dismiss)
        is MapDialog.ImportName ->
            NameFieldDialog(
                text = Msg.Import.nameDialog,
                initialName = d.name ?: logic.importName(d.sample),
                onConfirm = { logic.confirmImport(d.sample, it) },
                onDismiss = dismiss,
                isError = d.error,
                key = "import-${d.sample}",
            )
        is MapDialog.ChooseRoute ->
            ChooseRouteDialog(
                d.ids.mapNotNull { s.path(it) },
                onPick = { logic.ui = logic.ui.copy(dialog = null, card = MapCard.Route(it, false), pin = null, pinLabel = null) },
                onDismiss = dismiss,
            )
        is MapDialog.Candidates -> CandidatesDialog(d.hits, onPick = { logic.pickCandidate(it) }, onDismiss = { logic.dismissCandidates() })
    }
}
