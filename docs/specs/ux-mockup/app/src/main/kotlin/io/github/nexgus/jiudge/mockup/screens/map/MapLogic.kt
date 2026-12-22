package io.github.nexgus.jiudge.mockup.screens.map

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.MutableState
import io.github.nexgus.jiudge.mockup.data.AreaMap
import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.PathKind
import io.github.nexgus.jiudge.mockup.data.PathRecord
import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.flows.GlobalDialog
import io.github.nexgus.jiudge.mockup.flows.PermissionItem
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.nav.StatsFrom
import io.github.nexgus.jiudge.mockup.nav.StatsTarget
import io.github.nexgus.jiudge.mockup.state.FailureKind
import io.github.nexgus.jiudge.mockup.state.FixSource
import io.github.nexgus.jiudge.mockup.state.GuidancePhase
import io.github.nexgus.jiudge.mockup.state.ImportFailure
import io.github.nexgus.jiudge.mockup.state.LocationPermission
import io.github.nexgus.jiudge.mockup.state.MockController
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.state.RecordingPhase
import io.github.nexgus.jiudge.mockup.state.RouteFailure
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.text.Snack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.Serializable
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin

/** 現在位置距可見地圖的邊緣不足寬度或高度的此倍數時, 視為走近邊緣. */
private const val EDGE_MARGIN = 0.15

/** 卡片與畫面中央相距不足此長度 (dp) 時, 視為遮住中央的現在位置標記. */
private const val CENTER_CLEARANCE_DP = 32f

/** 路線計算期間的長度 (空殼的模擬). */
private const val ROUTING_MS = 600L

/** 準心 "落在" 點或路線上的距離: 畫面上 2 mm (PIS §5.3), 1 dp 約 0.15875 mm. */
private const val SNAP_DP = 2.0 / 0.15875

/** 地圖上標記的點選範圍半徑 (UX §4.10 的 48 dp). */
private const val HIT_DP = 24.0

/**
 * 地圖畫面的行為. 局部狀態放在 [uiState] 與 [camState] (由畫面以 rememberSaveable 保存),
 * 全域狀態經 [mock] 讀寫. 畫面每次組合時更新視窗的尺寸與現在位置.
 */
internal class MapLogic(
    val mock: MockController,
    private val uiState: MutableState<MapLocal>,
    private val camState: MutableState<MapCamera?>,
    /** 卡片開啟後要移到卡片上方可見區域的目標 (PES 表 11-4); 使用者拖曳地圖或卡片變更時失效, 手機旋轉後依新的尺寸重新移動. */
    val focusState: MutableState<FocusReq?>,
    private val scope: CoroutineScope,
) {
    var ui: MapLocal
        get() = uiState.value
        set(v) {
            uiState.value = v
        }

    val s: MockState get() = mock.state

    val camera: MapCamera get() = camState.value ?: MapCamera.Initial

    /** 地圖元件的大小 (dp), 頂端與底部被遮住的高度 (dp), 每 dp 的像素數. */
    var widthDp = 400f
    var heightDp = 800f
    var topOccDp = 80f
    var bottomOccDp = 120f

    /** 下緣的按鍵列, 按鍵列與卡片 (直式), 以及左側的卡片 (橫式) 遮住的長度 (dp). */
    var barDp = 80f
    var bottomCoverDp = 80f
    var leftCoverDp = 0f
    var density = 2.75f
    var animations = true
    var loc: SimFix? = null
    var copy: (String) -> Unit = {}

    /** 手勢移動了地圖 (自手勢開始). */
    var gestureMoved = false

    /** 在此時刻之前的移動不使用動畫 (情境開啟時直接呈現移動後的結果). */
    var focusInstantUntil = 0L

    private var animJob: Job? = null
    private var busyJob: Job? = null

    // 視角.

    fun setCamera(c: MapCamera) {
        animJob?.cancel()
        camState.value = c
    }

    /** 以 300 毫秒的動畫移到 [target] (UX §3.9); 系統要求移除動畫時直接移到. 有 [pivot] 時, 該點在移動中維持於畫面上的位置. */
    fun animateTo(
        target: MapCamera,
        pivot: MapPoint? = null,
    ) {
        animJob?.cancel()
        val from = camera
        if (!animations) {
            camState.value = target
            return
        }
        animJob =
            scope.launch {
                val db = ((target.bearingDeg - from.bearingDeg + 540f) % 360f) - 180f
                val at = pivot?.let { MapProjectionLite(from).screenDp(it) }
                animate(0f, 1f, animationSpec = tween(300)) { f, _ ->
                    if (pivot != null && at != null) {
                        camState.value = cameraWith(pivot, at.first, at.second, from.bearingDeg + db * f, from.metersPerDp)
                        return@animate
                    }
                    camState.value =
                        MapCamera(
                            MapPoint(from.center.x + (target.center.x - from.center.x) * f, from.center.y + (target.center.y - from.center.y) * f),
                            exp(ln(from.metersPerDp) + (ln(target.metersPerDp) - ln(from.metersPerDp)) * f),
                            from.bearingDeg + db * f,
                        )
                }
                camState.value = target
            }
    }

    /** 框住 [points], 使其落在按鍵與卡片以外的可見範圍中央. */
    fun framed(points: List<MapPoint>): MapCamera {
        val visH = (heightDp - topOccDp - bottomOccDp).coerceAtLeast(120f)
        val c = MapCamera.framing(points, widthDp, visH, 40f, camera.bearingDeg)
        val off = (bottomOccDp - topOccDp) / 2.0 * c.metersPerDp
        val b = Math.toRadians(c.bearingDeg.toDouble())
        return c.copy(center = MapPoint(c.center.x - off * sin(b), c.center.y - off * cos(b)))
    }

    /**
     * 把 [req] 的對象移到可見區域 (單位 dp, 相對於地圖元件的左上角) 的中央. 只有一點時保持 [FocusReq.mpd] 的比例,
     * 否則以該區域框住全部的點.
     */
    fun applyFocus(
        req: FocusReq,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ) {
        val w = (right - left).coerceAtLeast(120f)
        val h = (bottom - top).coerceAtLeast(120f)
        val base = MapCamera.framing(req.points, w, h, 40f, camera.bearingDeg)
        val mpd = req.mpd ?: base.metersPerDp
        // 可見區域的中央相對於地圖元件中央的偏移 (dp), 換算為地圖座標的位移.
        val rx = (left + right) / 2.0 - widthDp / 2.0
        val ry = (top + bottom) / 2.0 - heightDp / 2.0
        val b = Math.toRadians(camera.bearingDeg.toDouble())
        val dxM = rx * cos(b) - ry * sin(b)
        val dyS = rx * sin(b) + ry * cos(b)
        val target = MapCamera(MapPoint(base.center.x - dxM * mpd, base.center.y + dyS * mpd), mpd, camera.bearingDeg)
        if (System.currentTimeMillis() < focusInstantUntil) setCamera(target) else animateTo(target)
    }

    fun frame(points: List<MapPoint>) {
        if (points.isNotEmpty()) animateTo(framed(points))
    }

    fun framePath(id: String) {
        s.path(id)?.let { frame(it.allPoints.map { p -> p.p }) }
    }

    private fun centerOn(
        p: MapPoint,
        mpd: Double = camera.metersPerDp,
    ) = animateTo(camera.copy(center = p, metersPerDp = mpd))

    /** 畫面上 [a] 與 [b] 相距幾 dp. */
    private fun dpBetween(
        a: MapPoint,
        b: MapPoint,
    ): Double = a.distanceTo(b) / camera.metersPerDp

    // 定位鍵, 錄製時的自動移動與地圖的旋轉.

    /** 使 [p] 位於距地圖元件中央 ([sx], [sy]) dp 處的視角. */
    private fun cameraWith(
        p: MapPoint,
        sx: Double,
        sy: Double,
        bearing: Float,
        mpd: Double = camera.metersPerDp,
    ): MapCamera {
        val b = Math.toRadians(bearing.toDouble())
        return MapCamera(
            MapPoint(p.x - (sx * cos(b) - sy * sin(b)) * mpd, p.y + (sx * sin(b) + sy * cos(b)) * mpd),
            mpd,
            bearing,
        )
    }

    /** [p] 與可見地圖 (按鍵列以外) 邊緣的距離不足寬度或高度的 [margin] 倍. [margin] 為 0 時表示 [p] 在畫面外. */
    private fun beyondEdge(
        p: MapPoint,
        margin: Double,
    ): Boolean {
        val (sx, sy) = MapProjectionLite(camera).screenDp(p)
        val h = heightDp - barDp
        return abs(sx) > widthDp * (0.5 - margin) || sy < -heightDp / 2 + h * margin || sy > heightDp / 2 - barDp - h * margin
    }

    private fun inView(p: MapPoint): Boolean = !beyondEdge(p, 0.0)

    /** 行進方向朝上時地圖應有的角度; 沒有方向時維持目前的角度. */
    private fun wantedBearing(l: SimFix): Float = if (s.headingUp) l.travelDeg ?: camera.bearingDeg else 0f

    /** 現在位置位於畫面中央的視角; 中央被卡片遮住時, 改為卡片以外的可見範圍的中央. */
    private fun centeredOn(l: SimFix): MapCamera {
        val sx = if (leftCoverDp > widthDp / 2 - CENTER_CLEARANCE_DP) leftCoverDp / 2.0 else 0.0
        val sy = if (bottomCoverDp > heightDp / 2 - CENTER_CLEARANCE_DP) (topOccDp - bottomCoverDp) / 2.0 else 0.0
        return cameraWith(l.at, sx, sy, wantedBearing(l))
    }

    /** 把地圖移到現在位置一次; 尚未取得定位時, 於取得後移動一次. */
    private fun centerOnLocation() {
        val l = loc
        if (l == null) {
            ui = ui.copy(centerPending = true)
            return
        }
        ui = ui.copy(centerPending = false)
        if (ui.mode != MapMode.MAP) {
            // 規劃與量測的準心在畫面正中央.
            centerOn(l.at)
            return
        }
        focusState.value = null
        moveWatched(centeredOn(l))
    }

    /** 移動地圖並記住移動後看得到現在位置, 使該次移動不被視為使用者移動了地圖. */
    private fun moveWatched(
        target: MapCamera,
        pivot: MapPoint? = null,
        nearEdge: Boolean = false,
    ) {
        ui = ui.copy(watch = LocationWatch(target, seen = true, placedNearEdge = nearEdge))
        animateTo(target, pivot)
    }

    /**
     * 每秒: 錄製中看得到現在位置時, 使它一直留在畫面內, 走近邊緣即移回中央. 使用者把地圖移到看不到現在位置之處時, 地圖不自行移動.
     * 使用者把現在位置放在邊緣附近時 (查看前方), 等它走出畫面才移回. 行進方向朝上時, 看得到現在位置才以它為軸心旋轉地圖.
     */
    fun locationTick() {
        val l = loc ?: return
        if (ui.mode != MapMode.MAP || gestureMoved || animJob?.isActive == true) return
        val visible = inView(l.at)
        val near = beyondEdge(l.at, EDGE_MARGIN)
        val before = ui.watch
        val sameView = before != null && before.camera == camera
        if (sameView && s.recording.isRecording && before.seen && (!visible || (near && !before.placedNearEdge))) {
            focusState.value = null
            moveWatched(centeredOn(l))
            return
        }
        val seen = visible || (sameView && s.recording.isRecording && before.seen)
        val placed = near && (!sameView || before.placedNearEdge)
        val bearing = wantedBearing(l)
        if (s.headingUp && visible && bearing != camera.bearingDeg) {
            val (sx, sy) = MapProjectionLite(camera).screenDp(l.at)
            moveWatched(cameraWith(l.at, sx, sy, bearing), pivot = l.at, nearEdge = placed)
            return
        }
        val now = LocationWatch(camera, seen, placed)
        if (now != before) ui = ui.copy(watch = now)
    }

    /** 開始或繼續錄製: 地圖移到現在位置一次; 規劃, 量測與符號說明中不移動. */
    fun onRecordingStarted() {
        if (ui.mode == MapMode.MAP) centerOnLocation()
    }

    /** 定位鍵: 把現在位置移到畫面中央, 沒有開啟與關閉的狀態. */
    fun onLocationKey() {
        when {
            s.locationPermission == LocationPermission.DENIED -> {
                ui = ui.copy(centerPending = true)
                mock.requestPermission(PermissionItem.PRECISE_LOCATION)
            }
            !s.locationService -> mock.requestPermission(PermissionItem.LOCATION_SERVICE)
            else -> {
                if (s.effectiveFix == FixSource.NONE) mock.showMessage(Msg.Location.locating)
                centerOnLocation()
            }
        }
    }

    /** 授予位置權限或取得第一個定位後, 完成先前按下定位鍵時未能進行的移動. */
    fun onLocationAvailable() {
        if (ui.centerPending && loc != null && ui.mode != MapMode.IDENTIFY) centerOnLocation()
    }

    fun onDirectionKey() {
        val up = !s.headingUp
        mock.update { it.copy(headingUp = up) }
        val l = loc?.takeIf { ui.mode == MapMode.MAP && inView(it.at) }
        val bearing = if (up) l?.travelDeg ?: return else 0f
        if (l == null) {
            animateTo(camera.copy(bearingDeg = bearing))
        } else {
            val (sx, sy) = MapProjectionLite(camera).screenDp(l.at)
            moveWatched(cameraWith(l.at, sx, sy, bearing), pivot = l.at, nearEdge = beyondEdge(l.at, EDGE_MARGIN))
        }
    }

    fun onSlopeKey() {
        val on = !s.slopeOn
        mock.update { it.copy(slopeOn = on) }
        if (on && !s.demAvailable) mock.showMessage(Msg.MapRoutes.noDemForSlope)
    }

    fun onPhotosKey() = mock.update { it.copy(photosOn = !it.photosOn) }

    fun onMileageKey() = mock.update { it.copy(mileageOn = !it.mileageOn) }

    // 手勢.

    fun onCameraChange(c: MapCamera) {
        animJob?.cancel()
        focusState.value = null
        gestureMoved = true
        if (ui.centerPending) ui = ui.copy(centerPending = false)
        camState.value = c
    }

    fun onGestureEnd() {
        gestureMoved = false
    }

    fun onTap(p: MapPoint) {
        when (ui.mode) {
            MapMode.EDIT, MapMode.MEASURE -> Unit
            MapMode.IDENTIFY -> if (ui.symbol == null && ui.dialog == null) identifyAt(p)
            MapMode.MAP -> tapMap(p)
        }
    }

    private fun tapMap(p: MapPoint) {
        // 使用者開啟照片開關才顯示照片標記, 因此先判斷照片標記, 按鍵隱藏時亦同; 剛拍的照片常與現在位置標記重疊.
        photoAt(p)?.let { (pathId, group) ->
            mock.navigate(Screen.Photo(pathId, group.photos.map { it.id }))
            return
        }
        if (ui.hidden) {
            ui = ui.copy(hidden = false)
            return
        }
        val l = loc
        if (l != null && dpBetween(p, l.at) <= HIT_DP) {
            ui = ui.copy(dialog = MapDialog.LocationInfo)
            return
        }
        val hits = s.openedPaths.filter { r -> r.parts.any { part -> (nearestOnPolyline(p, part.map { it.p })?.second ?: Double.MAX_VALUE) / camera.metersPerDp <= HIT_DP } }
        when {
            hits.size == 1 -> ui = ui.copy(card = MapCard.Route(hits[0].id, false), pin = null, pinLabel = null)
            hits.size > 1 -> ui = ui.copy(dialog = MapDialog.ChooseRoute(hits.reversed().map { it.id }))
            ui.card != null -> closeCard()
            else -> hideButtons()
        }
    }

    /** 隱藏地圖畫面上的按鍵; 第一次隱藏時說明再點一下地圖即可恢復 (只出現一次). */
    fun hideButtons() {
        ui = ui.copy(hidden = true, card = null, menuOpen = false)
        if (!s.hideTipShown) {
            mock.update { it.copy(hideTipShown = true) }
            mock.showMessage(Msg.MapRoutes.firstHide)
        }
    }

    /** 點選處最近的照片標記: (錄製軌跡, 標記代表的照片). */
    private fun photoAt(p: MapPoint): Pair<String, PhotoGroup>? {
        if (!s.photosOn) return null
        val sources = listOf(Screen.CURRENT_RECORDING to s.recordingPhotos) + s.openedPaths.map { it.id to it.photos }
        return sources
            .flatMap { (id, photos) -> groupPhotos(photos, camera).map { id to it } }
            .map { (id, group) -> Triple(id, group, screenGap(p, group.at, camera)) }
            .filter { it.third <= PHOTO_HIT_DP }
            .minByOrNull { it.third }
            ?.let { (id, group, _) -> id to group }
    }

    fun onLongPress(p: MapPoint) {
        if (ui.mode != MapMode.MAP) return
        val l = loc
        if (l != null && dpBetween(p, l.at) <= HIT_DP) return
        val card = MapCard.CoordCard(p)
        focusState.value = FocusReq(card, listOf(p), camera.metersPerDp)
        ui = ui.copy(hidden = false, card = card, pin = p, pinLabel = null)
    }

    // 卡片與面板.

    fun collapseCard() {
        val c = ui.card
        ui =
            if (c is MapCard.Route && c.fromList && s.openedPaths.isNotEmpty()) {
                ui.copy(card = MapCard.RouteList)
            } else {
                ui.copy(card = null, pin = if (c is MapCard.PlaceCard || c is MapCard.CoordCard) null else ui.pin, pinLabel = null)
            }
    }

    /** 卡片的對象已不在地圖上 (例如開始接續錄製, 在檔案管理畫面刪除) 或錄製已結束時, 收起該卡片. */
    fun validateCard() {
        val c = ui.card ?: return
        val stale =
            when (c) {
                is MapCard.Route -> c.pathId !in s.openedPathIds
                MapCard.RouteList -> s.openedPathIds.isEmpty()
                MapCard.RecordingPanel -> !s.recording.isRecordingPeriod
                else -> false
            }
        if (stale) collapseCard()
    }

    fun closeCard() {
        ui = ui.copy(card = null, pin = null, pinLabel = null)
    }

    fun openRouteFromList(id: String) {
        val card = MapCard.Route(id, true)
        ui = ui.copy(card = card)
        ui = ui.copy(centerPending = false)
        s.path(id)?.let { focusState.value = FocusReq(card, it.allPoints.map { p -> p.p }, null) }
    }

    fun closeRoute(
        id: String,
        fromList: Boolean,
    ) {
        mock.update { it.copy(openedPathIds = it.openedPathIds - id) }
        ui = ui.copy(card = if (fromList && s.openedPathIds.isNotEmpty()) MapCard.RouteList else null)
    }

    fun closeAllRoutes() {
        mock.update { it.copy(openedPathIds = emptyList()) }
        ui = ui.copy(card = null)
    }

    fun routeStats(id: String) = mock.navigate(Screen.Stats(StatsTarget.Saved(id), StatsFrom.MAP))

    fun swapPass(id: String) = mock.swapRoutePass(id)

    fun toggleCard(card: MapCard) {
        ui = ui.copy(card = if (ui.card == card) null else card, pin = null, pinLabel = null)
    }

    // 按鍵列 (地圖狀態).

    fun onRecord() = mock.startRecording(null)

    fun onFiles() = mock.openFiles()

    private fun routingUnreadable(): Boolean {
        if (s.routingDataReadable) return false
        mock.showDialog(GlobalDialog.Failure(Msg.Routing.routingDataUnreadable))
        return true
    }

    // 規劃路線的編輯 (PES §5.2).

    fun enterEdit(
        id: String?,
        draft: PlanDoc? = null,
    ) {
        if (routingUnreadable()) return
        val rec = id?.let { s.path(it) }
        val doc = draft ?: rec?.let { PlanDoc.from(it) } ?: PlanDoc()
        val idx = if (id == null) -1 else s.openedPathIds.indexOf(id)
        if (id != null) mock.update { it.copy(openedPathIds = it.openedPathIds - id) }
        ui =
            ui.copy(
                mode = MapMode.EDIT,
                edit = EditSession(id, doc, changed = draft != null, originalIndex = idx),
                card = null,
                pin = null,
                pinLabel = null,
                hidden = false,
                centerPending = false,
                moving = null,
                menuOpen = false,
            )
        if (rec != null) frame(doc.flatWps.map { it.at } + doc.pathParts().flatten().map { it.p })
    }

    val doc: PlanDoc?
        get() =
            when (ui.mode) {
                MapMode.EDIT -> ui.edit?.doc
                MapMode.MEASURE -> ui.measure
                else -> null
            }

    private fun setDoc(
        d: PlanDoc,
        changed: Boolean = true,
    ) {
        ui =
            when (ui.mode) {
                MapMode.EDIT -> ui.copy(edit = ui.edit?.copy(doc = d, changed = (ui.edit?.changed ?: false) || changed))
                MapMode.MEASURE -> ui.copy(measure = d)
                else -> ui
            }
    }

    fun target(): CrossTarget = doc?.target(camera.center, SNAP_DP * camera.metersPerDp) ?: CrossTarget.None

    private fun failureSnack(r: RouteFailure): Snack =
        when (r) {
            RouteFailure.NO_ROAD_NEARBY -> Msg.Routing.noRoadNearby
            RouteFailure.NOT_FOUND -> Msg.Routing.notFound
            RouteFailure.TIMEOUT -> Msg.Routing.timeout
            RouteFailure.TOO_CLOSE -> Msg.Routing.tooClose
        }

    /** 路線計算: 計算中準心顯示處理中, 按鍵列停用; 失敗時該次操作不生效並顯示原因 (PES §5.1). */
    private fun routing(
        compute: () -> EditResult,
        onOk: (PlanDoc) -> Unit,
    ) {
        busyJob?.cancel()
        ui = ui.copy(busy = true)
        busyJob =
            scope.launch {
                delay(ROUTING_MS)
                val r = compute()
                ui = ui.copy(busy = false)
                when (r) {
                    is EditResult.Ok -> onOk(r.doc)
                    is EditResult.Fail -> mock.showMessage(failureSnack(r.reason))
                }
            }
    }

    /** 計算中按返回鍵: 停止計算, 該次操作不生效. */
    private fun stopRouting() {
        busyJob?.cancel()
        ui = ui.copy(busy = false)
    }

    fun onAdd() {
        val d = doc ?: return
        val c = camera.center
        val forced = s.routeFailure
        if (d.isEmpty) {
            when (val r = d.add(c, forced)) {
                is EditResult.Ok -> {
                    setDoc(r.doc)
                    ui = ui.copy(pin = null, pinLabel = null)
                }
                is EditResult.Fail -> mock.showMessage(failureSnack(r.reason))
            }
            return
        }
        routing({ d.add(c, forced) }) {
            setDoc(it)
            ui = ui.copy(pin = null, pinLabel = null)
        }
    }

    fun onRemoveLast() {
        val d = doc ?: return
        if (d.canRemoveLast) setDoc(d.removeLast())
    }

    fun onRemovePoint() {
        val d = doc ?: return
        val t = target() as? CrossTarget.OnPoint ?: return
        val forced = s.routeFailure
        val part = d.parts[t.part]
        if (t.idx == 0 || t.idx == part.wps.lastIndex) {
            (d.removePoint(t.part, t.idx, forced) as? EditResult.Ok)?.let { setDoc(it.doc) }
        } else {
            routing({ d.removePoint(t.part, t.idx, forced) }) { setDoc(it) }
        }
    }

    fun onMovePoint() {
        val d = doc ?: return
        val t = target() as? CrossTarget.OnPoint ?: return
        ui = ui.copy(moving = Moving(t.part, t.idx, d))
        animateTo(camera.copy(center = d.parts[t.part].wps[t.idx].at))
    }

    fun onInsertPoint() {
        val d = doc ?: return
        val t = target() as? CrossTarget.OnLeg ?: return
        val nd = d.insert(t.part, t.leg, t.at)
        setDoc(nd, changed = false)
        ui = ui.copy(moving = Moving(t.part, t.leg + 1, d))
        animateTo(camera.copy(center = t.at))
    }

    fun onConfirmMove() {
        val d = doc ?: return
        val m = ui.moving ?: return
        val c = camera.center
        val forced = s.routeFailure
        routing({ d.move(m.part, m.idx, c, forced) }) {
            setDoc(it)
            ui = ui.copy(moving = null)
        }
    }

    fun onCancelMove() {
        val m = ui.moving ?: return
        setDoc(m.before, changed = false)
        ui = ui.copy(moving = null)
    }

    fun onEditStats() {
        val e = ui.edit ?: return
        mock.navigate(Screen.Stats(StatsTarget.EditingPlan(e.originalId, e.doc.pathParts()), StatsFrom.MAP))
    }

    fun onEditCancel() {
        val e = ui.edit ?: return
        if (e.changed) ui = ui.copy(dialog = MapDialog.PlanDiscard) else discardEdit()
    }

    fun discardEdit() {
        val e = ui.edit
        if (e?.originalId != null && s.path(e.originalId) != null && e.originalId !in s.openedPathIds) {
            mock.update {
                val list = it.openedPathIds.toMutableList()
                list.add(e.originalIndex.coerceIn(0, list.size), e.originalId)
                it.copy(openedPathIds = list.toList())
            }
        }
        leaveToMap()
    }

    fun savePlan(name: String) {
        val e = ui.edit ?: return
        if (s.isDuplicateName(name, e.originalId)) {
            mock.showMessage(Msg.Common.duplicateName)
            ui = ui.copy(dialog = MapDialog.PlanSave(error = true, name = name))
            return
        }
        if (s.failing(FailureKind.SAVE)) {
            ui = ui.copy(dialog = null)
            mock.showDialog(GlobalDialog.Failure(Msg.Common.saveFailed(Labels.SampleReason.STORAGE_FULL)))
            return
        }
        val original = e.originalId?.let { s.path(it) }
        val id = newId()
        val rec = e.doc.toRecord(id, name, original?.imported ?: false, original?.addedAt ?: SampleData.NOW)
        mock.update {
            it.copy(
                addedPaths = it.addedPaths + rec,
                deletedPathIds = if (original != null) it.deletedPathIds + original.id else it.deletedPathIds,
                openedPathIds = it.openedPathIds - setOfNotNull(e.originalId) + id,
            )
        }
        leaveToMap()
        mock.showMessage(Msg.Plan.saved(name))
    }

    private fun leaveToMap() {
        busyJob?.cancel()
        ui = ui.copy(mode = MapMode.MAP, edit = null, measure = null, moving = null, pin = null, pinLabel = null, dialog = null, busy = false)
    }

    // 量測 (PES §5.3).

    /** "量測": 以現在位置為第一點. 現在位置附近沒有步道或道路時, 照常進入量測而不放第一點. */
    fun enterMeasure() {
        if (routingUnreadable()) return
        val l = loc
        var d = PlanDoc()
        if (l != null && s.hasUsableFix) {
            when (val r = d.add(l.at, s.routeFailure)) {
                is EditResult.Ok -> d = r.doc
                is EditResult.Fail -> mock.showMessage(Msg.Routing.measureStartNoRoad)
            }
        }
        ui = ui.copy(mode = MapMode.MEASURE, measure = d, card = null, pin = null, pinLabel = null, hidden = false, centerPending = false, moving = null)
    }

    /**
     * "量測到此": 以現在位置為第一點, 該處為第二點, 立即計算兩者之間的路線.
     * 任一處附近沒有步道或道路時, 不進入量測, 卡片維持顯示.
     */
    fun measureTo(p: MapPoint) {
        if (routingUnreadable()) return
        val l = loc ?: return
        val start = PlanDoc().add(l.at, s.routeFailure)
        if (start !is EditResult.Ok) {
            mock.showMessage(Msg.Routing.measureToHereNoRoad)
            return
        }
        if (PlanDoc().add(p, null) !is EditResult.Ok) {
            mock.showMessage(Msg.Routing.measureToPlaceNoRoad)
            return
        }
        val d = start.doc
        ui = ui.copy(mode = MapMode.MEASURE, measure = d, card = null, pin = null, pinLabel = null, hidden = false, centerPending = false, moving = null)
        val forced = s.routeFailure
        routing({ d.add(p, forced) }) { setDoc(it) }
    }

    fun endMeasure() = leaveToMap()

    // 符號說明模式 (PES §4.6).

    fun onIdentifyKey() {
        if (ui.mode == MapMode.IDENTIFY) {
            exitIdentify()
        } else {
            ui = ui.copy(mode = MapMode.IDENTIFY, card = null, pin = null, pinLabel = null, centerPending = false, hidden = false, menuOpen = false)
        }
    }

    fun exitIdentify() {
        ui = ui.copy(mode = MapMode.MAP, symbol = null, candidates = emptyList(), dialog = null)
    }

    fun identifyAt(p: MapPoint) {
        val hits = Identify.find(p, Identify.radius(camera.metersPerDp, density), camera.metersPerDp)
        ui =
            when (hits.size) {
                0 -> {
                    mock.showMessage(Msg.Identify.noSymbol)
                    ui
                }
                1 -> ui.copy(symbol = hits[0], candidates = emptyList())
                else -> ui.copy(candidates = hits, dialog = MapDialog.Candidates(hits))
            }
    }

    fun onQuery() = identifyAt(camera.center)

    fun pickCandidate(h: SymbolHit) {
        ui = ui.copy(symbol = h, candidates = emptyList(), dialog = null)
    }

    fun dismissCandidates() {
        ui = ui.copy(candidates = emptyList(), dialog = null)
    }

    fun closeSymbol() {
        ui = ui.copy(symbol = null)
    }

    // 搜尋 (PES §4.5).

    fun openSearch() {
        ui = ui.copy(searchOpen = true, menuOpen = false)
    }

    fun pickSearch(hit: PlaceHit) {
        val mpd =
            if (hit.coord != null) {
                minOf(camera.metersPerDp, MapCamera.METERS_PER_DP_1_25000)
            } else {
                minOf(camera.metersPerDp, 6.0)
            }
        ui =
            if (ui.mode == MapMode.MAP) {
                val card = MapCard.PlaceCard(hit)
                focusState.value = FocusReq(card, listOf(hit.point), mpd)
                ui.copy(searchOpen = false, pin = hit.point, pinLabel = hit.label, card = card, centerPending = false, hidden = false)
            } else {
                animateTo(camera.copy(center = hit.point, metersPerDp = mpd))
                ui.copy(searchOpen = false, pin = hit.point, pinLabel = hit.label)
            }
    }

    fun backToResults() {
        ui = ui.copy(card = null, pin = null, pinLabel = null, searchOpen = true)
    }

    // 錄製 (PES §9.3).

    fun onPauseConfirmed() {
        mock.update { it.copy(recording = RecordingPhase.PAUSED) }
        ui = ui.copy(dialog = null)
    }

    fun onResume() = mock.resumeRecording()

    /** 結束錄製的名稱欄預填: 新錄製為開始的時刻, 接續錄製為原名 (PES §9.3). */
    fun endDefaultName(): String = s.path(s.continuingPathId)?.name ?: Format.recordingDefaultName(SampleData.liveRecordingStart)

    fun saveRecording(name: String) {
        if (s.isDuplicateName(name, s.continuingPathId)) {
            mock.showMessage(Msg.Common.duplicateName)
            ui = ui.copy(dialog = MapDialog.EndRecording(error = true, name = name))
            return
        }
        if (s.failing(FailureKind.SAVE)) {
            ui = ui.copy(dialog = null)
            mock.showDialog(GlobalDialog.Failure(Msg.Common.saveFailed(Labels.SampleReason.STORAGE_FULL)))
            return
        }
        val original = s.path(s.continuingPathId)
        val parts = s.liveParts
        val id = newId()
        val rec =
            PathRecord(
                id = id,
                name = name,
                kind = PathKind.TRACK,
                imported = original?.imported ?: false,
                addedAt = original?.addedAt ?: SampleData.NOW,
                activityAt = parts.first().first().time ?: SampleData.NOW,
                parts = parts,
                segmentEnds = parts.map { it.last().time },
                photos = (original?.photos ?: emptyList()) + s.livePhotos,
            )
        val guided = s.guidance != GuidancePhase.NONE
        mock.update {
            it.copy(
                recording = RecordingPhase.IDLE,
                continuingPathId = null,
                guidance = GuidancePhase.NONE,
                guidanceTarget = null,
                guidanceReversed = false,
                addedPaths = it.addedPaths + rec,
                deletedPathIds = if (original != null) it.deletedPathIds + original.id else it.deletedPathIds,
                openedPathIds = it.openedPathIds - setOfNotNull(original?.id) + id,
            )
        }
        ui = ui.copy(dialog = null, card = null)
        messages(Msg.Recording.saved(name), if (guided) Msg.Guidance.ended else null)
    }

    fun discardRecording() {
        val original = s.continuingPathId
        val guided = s.guidance != GuidancePhase.NONE
        mock.update {
            it.copy(
                recording = RecordingPhase.IDLE,
                continuingPathId = null,
                guidance = GuidancePhase.NONE,
                guidanceTarget = null,
                guidanceReversed = false,
                openedPathIds = if (original != null && original !in it.openedPathIds) it.openedPathIds + original else it.openedPathIds,
            )
        }
        ui = ui.copy(dialog = null, card = null)
        if (guided) mock.showMessage(Msg.Guidance.ended)
    }

    /** 依序顯示兩則限時訊息. */
    private fun messages(
        first: Snack,
        second: Snack?,
    ) {
        mock.showMessage(first)
        if (second != null) {
            scope.launch {
                delay(4_200)
                mock.showMessage(second)
            }
        }
    }

    // 導引 (PES §9.8).

    fun pickGuideRoute(id: String) {
        val p = s.path(id) ?: return
        val l = loc
        ui = ui.copy(dialog = null)
        if (l != null && s.hasUsableFix && l.at.distanceTo(p.end.p) < l.at.distanceTo(p.start.p)) {
            ui = ui.copy(dialog = MapDialog.GuidanceDirection(id))
        } else {
            setGuide(id, false)
        }
    }

    fun setGuide(
        target: String,
        reversed: Boolean,
    ) {
        mock.update { it.copy(guidance = GuidancePhase.GUIDING, guidanceTarget = target, guidanceReversed = reversed) }
        ui = ui.copy(dialog = null)
    }

    fun reverseGuide() {
        mock.update { it.copy(guidanceReversed = !it.guidanceReversed) }
        ui = ui.copy(dialog = null)
    }

    fun endGuide() {
        mock.update { it.copy(guidance = GuidancePhase.NONE, guidanceTarget = null, guidanceReversed = false) }
        ui = ui.copy(dialog = null)
    }

    /** 導引的路線被關閉, 刪除或進入編輯, 或錄製轉為未錄製時, 導引結束並告知 (PES §9.8). */
    fun checkGuidance() {
        if (s.guidance == GuidancePhase.NONE) return
        val t = s.guidanceTarget
        val recordingGone = !s.recording.isRecordingPeriod && s.recording != RecordingPhase.UNSAVED
        val targetGone = t == null || (t != MockState.RETURN_TO_START && t !in s.openedPathIds)
        if (recordingGone || targetGone) {
            mock.update { it.copy(guidance = GuidancePhase.NONE, guidanceTarget = null, guidanceReversed = false) }
            mock.showMessage(Msg.Guidance.ended)
        }
    }

    // 未儲存的錄製與規劃 (PES §5.2, §9.4).

    /** 進入地圖畫面時, 底圖或地圖樣式無法讀取以對話框告知, 規劃草稿無法讀取以限時訊息告知 (PES §3.1, §5.2). */
    fun handleUnreadable() {
        if (s.mapDataUnreadable) {
            mock.update { it.copy(mapDataUnreadable = false) }
            mock.showDialog(GlobalDialog.Failure(Msg.MapData.mapUnreadable))
        }
        if (s.planDraftUnreadable) {
            mock.update { it.copy(planDraftUnreadable = false) }
            mock.showMessage(Msg.Plan.draftUnreadable)
        }
    }

    fun handleUnsaved() {
        if (s.recording == RecordingPhase.UNSAVED) {
            val plan = s.planDraftPending
            val planOrig = s.planDraftOriginalId
            mock.update { it.copy(recording = RecordingPhase.PAUSED, planDraftPending = false) }
            ui =
                ui.copy(
                    dialog = MapDialog.UnsavedRecording,
                    pendingUnsavedPlan = ui.pendingUnsavedPlan || plan,
                    planDraftOriginalId = if (plan) planOrig else ui.planDraftOriginalId,
                )
            return
        }
        if (s.planDraftPending) {
            val planOrig = s.planDraftOriginalId
            mock.update { it.copy(planDraftPending = false) }
            ui = ui.copy(pendingUnsavedPlan = true, planDraftOriginalId = planOrig)
        }
        showPendingPlan()
    }

    /** 未儲存的錄製的對話框處理完後, 接著顯示未儲存的規劃的對話框. */
    fun showPendingPlan() {
        if (ui.pendingUnsavedPlan && ui.dialog == null && mock.dialog == null) {
            ui = ui.copy(pendingUnsavedPlan = false, dialog = MapDialog.UnsavedPlan)
        }
    }

    fun continueDraft() {
        val orig = ui.planDraftOriginalId
        ui = ui.copy(dialog = null, planDraftOriginalId = null)
        val draft = orig?.let { s.path(it) }?.let { PlanDoc.from(it) } ?: SampleDrafts.newPlanDraft
        enterEdit(orig, draft)
    }

    fun discardDraft() {
        val orig = ui.planDraftOriginalId
        if (orig != null && s.path(orig) != null && orig !in s.openedPathIds) mock.update { it.copy(openedPathIds = it.openedPathIds + orig) }
        mock.update { it.copy(planDraftOriginalId = null) }
        ui = ui.copy(dialog = null, planDraftOriginalId = null)
    }

    // 匯入 GPX (PES §6.4, 表 11-5).

    /** 收到其他 App 的 GPX 檔: 對話框與路線計算結束後, 依地圖畫面的狀態處理. */
    fun handleIncoming() {
        if (!s.incomingGpx) return
        if (mock.dialog != null || ui.dialog != null || ui.busy || ui.reading || ui.searchOpen) return
        when (ui.mode) {
            MapMode.EDIT -> {
                mock.update { it.copy(incomingGpx = false) }
                mock.showMessage(Msg.Import.whileEditing)
                return
            }
            MapMode.MEASURE -> leaveToMap()
            MapMode.IDENTIFY -> exitIdentify()
            MapMode.MAP -> Unit
        }
        if (!s.fileAccess) {
            if (ui.askedFileForImport) {
                mock.update { it.copy(incomingGpx = false) }
                ui = ui.copy(askedFileForImport = false)
            } else {
                ui = ui.copy(askedFileForImport = true)
                mock.requestPermission(PermissionItem.FILE_ACCESS)
            }
            return
        }
        mock.update { it.copy(incomingGpx = false) }
        ui = ui.copy(reading = true, askedFileForImport = false, card = null, menuOpen = false)
        scope.launch {
            delay(ROUTING_MS)
            ui = ui.copy(reading = false)
            val f = s.importFailure
            if (f != null && f != ImportFailure.WRITE) {
                mock.showDialog(GlobalDialog.Failure(Msg.Import.failed(importReason(f))))
            } else {
                ui = ui.copy(dialog = MapDialog.ImportName(ui.importSample % SampleData.importableGpx.size))
            }
        }
    }

    private fun importReason(f: ImportFailure): String =
        when (f) {
            ImportFailure.TOO_LARGE -> Msg.Import.Reason.TOO_LARGE
            ImportFailure.INVALID -> Msg.Import.Reason.INVALID
            ImportFailure.TOO_FEW_POINTS -> Msg.Import.Reason.TOO_FEW_POINTS
            ImportFailure.UNREADABLE -> Msg.Import.Reason.UNREADABLE
            ImportFailure.WRITE -> Labels.SampleReason.STORAGE_FULL
        }

    fun importName(sample: Int): String {
        val g = SampleData.importableGpx[sample]
        return g.gpxName ?: g.fileName.substringBeforeLast('.')
    }

    fun confirmImport(
        sample: Int,
        name: String,
    ) {
        if (s.isDuplicateName(name)) {
            mock.showMessage(Msg.Common.duplicateName)
            ui = ui.copy(dialog = MapDialog.ImportName(sample, error = true, name = name))
            return
        }
        ui = ui.copy(dialog = null, importSample = sample + 1)
        if (s.importFailure == ImportFailure.WRITE) {
            mock.showDialog(GlobalDialog.Failure(Msg.Import.failed(Labels.SampleReason.STORAGE_FULL)))
            return
        }
        ui = ui.copy(centerPending = false)
        mock.addImported(SampleData.importableGpx[sample].record, name)
    }

    /**
     * 開啟或匯入的路線: 顯示該路線的路線卡, 地圖把路線框在卡片以外的可見區域 (PES §6.2).
     * 地圖不在地圖狀態時不顯示卡片, 只框住路線.
     */
    fun handleFrameRequest() {
        val id = s.frameRequestPathId ?: return
        mock.update { it.copy(frameRequestPathId = null) }
        ui = ui.copy(centerPending = false)
        val path = s.path(id)
        if (ui.mode != MapMode.MAP || path == null) {
            ui = ui.copy(card = null, hidden = false)
            framePath(id)
            return
        }
        val card = MapCard.Route(id, false)
        ui = ui.copy(card = card, hidden = false, pin = null, pinLabel = null)
        focusState.value = FocusReq(card, path.allPoints.map { p -> p.p }, null)
    }

    // 返回鍵 (PES 表 11-5).

    val backEnabled: Boolean get() = ui.mode != MapMode.MAP || ui.card != null || ui.hidden

    fun onBack() {
        when (ui.mode) {
            MapMode.MAP ->
                when {
                    ui.card != null -> collapseCard()
                    ui.hidden -> ui = ui.copy(hidden = false)
                }
            MapMode.EDIT ->
                when {
                    ui.busy -> stopRouting()
                    ui.moving != null -> onCancelMove()
                    else -> onEditCancel()
                }
            MapMode.MEASURE ->
                when {
                    ui.busy -> stopRouting()
                    ui.moving != null -> onCancelMove()
                    else -> endMeasure()
                }
            MapMode.IDENTIFY -> if (ui.symbol != null) closeSymbol() else exitIdentify()
        }
    }

    companion object {
        private var counter = 0

        fun newId(): String = "added-${System.currentTimeMillis()}-${counter++}"
    }
}

/** 卡片開啟後的移動目標: [points] 要落在可見區域的中央; [mpd] 為 null 時改以框住全部的點決定比例. */
internal class FocusReq(
    val card: MapCard,
    val points: List<MapPoint>,
    val mpd: Double?,
) : Serializable

/** 地圖座標換算為相對於地圖元件中央的 dp (不需畫面像素的簡化投影). */
internal class MapProjectionLite(
    private val c: MapCamera,
) {
    fun screenDp(p: MapPoint): Pair<Double, Double> {
        val dx = (p.x - c.center.x) / c.metersPerDp
        val dy = -(p.y - c.center.y) / c.metersPerDp
        val b = Math.toRadians(c.bearingDeg.toDouble())
        return (dx * cos(b) + dy * sin(b)) to (-dx * sin(b) + dy * cos(b))
    }
}

/** 規劃草稿與情境的範例內容. */
internal object SampleDrafts {
    /** 未儲存的新規劃: 由草山戰備道沿燦光寮古道, 再上燦光寮山. */
    val newPlanDraft: PlanDoc by lazy {
        PlanDoc.routed(listOf(AreaMap.leg("draft").first(), AreaMap.leg("draft").last(), AreaMap.leg("draft", 1).last()))
    }
}
