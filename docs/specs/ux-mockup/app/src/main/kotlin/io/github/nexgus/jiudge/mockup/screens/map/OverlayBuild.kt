package io.github.nexgus.jiudge.mockup.screens.map

import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.PathKind
import io.github.nexgus.jiudge.mockup.data.PathPoint
import io.github.nexgus.jiudge.mockup.data.PathRecord
import io.github.nexgus.jiudge.mockup.data.SamplePhoto
import io.github.nexgus.jiudge.mockup.screens.map.basemap.OverlayCrosshair
import io.github.nexgus.jiudge.mockup.screens.map.basemap.OverlayFix
import io.github.nexgus.jiudge.mockup.screens.map.basemap.OverlayLocation
import io.github.nexgus.jiudge.mockup.screens.map.basemap.OverlayPhoto
import io.github.nexgus.jiudge.mockup.screens.map.basemap.OverlayRoute
import io.github.nexgus.jiudge.mockup.screens.map.basemap.OverlayRouteKind
import io.github.nexgus.jiudge.mockup.screens.map.basemap.OverlayScene
import io.github.nexgus.jiudge.mockup.screens.map.basemap.OverlayWaypoint
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.state.FixSource
import io.github.nexgus.jiudge.mockup.state.GuidancePhase
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.state.RecordingPhase

/** 疊圖中錄製中的錄製軌跡, 返回起點的路線, 編輯中與量測的路線的 id. */
internal const val ROUTE_ID_RECORDING = "overlay-recording"
internal const val ROUTE_ID_RETURN = "overlay-return"
internal const val ROUTE_ID_EDITING = "overlay-editing"
internal const val ROUTE_ID_MEASURE = "overlay-measure"

/** 依導引方向排列的點列: 反向導引時部分與各部分的點皆反轉. */
internal fun directed(
    parts: List<List<PathPoint>>,
    reversed: Boolean,
): List<List<PathPoint>> = if (reversed) parts.reversed().map { it.reversed() } else parts

/** 原路返回起點的路線: 本次錄製由現在位置倒回起點 (PES §9.8). 空殼的範例沒有繞行, 不另行略過. */
internal fun returnRoute(
    s: MockState,
    from: MapPoint?,
): List<List<PathPoint>> {
    val pts = s.liveParts.flatten().reversed()
    if (pts.isEmpty()) return emptyList()
    val head = if (from != null) listOf(PathPoint(from.x, from.y, null)) else emptyList()
    return listOf(head + pts)
}

/** 已開啟的規劃路線上使用者放下的點 (PES §7). */
private fun planWaypoints(p: PathRecord): List<OverlayWaypoint> =
    p.waypoints.mapNotNull { w -> p.parts.getOrNull(w.part)?.getOrNull(w.index)?.let { OverlayWaypoint(it.p, fixed = false) } }

/** 照片開關開啟時, 一條錄製軌跡的照片標記; 只在地圖狀態顯示, 編輯, 量測與符號說明模式中不擋住操作. */
private fun photoMarkers(
    s: MockState,
    ui: MapLocal,
    photos: List<SamplePhoto>,
    camera: MapCamera,
): List<OverlayPhoto> =
    if (s.photosOn && ui.mode == MapMode.MAP) groupPhotos(photos, camera).map { OverlayPhoto(it.first, Format.clock(it.first.time).take(5), it.count) } else emptyList()

/**
 * 整理地圖畫面要畫的疊圖 (UX 第 5 章). 上下順序由 MapOverlays 依 UX §5.7 決定; routes 依開啟的先後排列.
 *
 * @param target 編輯與量測中準心所在之處.
 * @param camera 目前的視角, 決定準心的位置與哪些照片合為一個標記.
 */
internal fun buildOverlay(
    s: MockState,
    ui: MapLocal,
    loc: SimFix?,
    camera: MapCamera,
    target: CrossTarget,
): OverlayScene {
    val center = camera.center
    val operating = ui.mode == MapMode.EDIT || ui.mode == MapMode.MEASURE
    val routes = ArrayList<OverlayRoute>()
    val selectedId = (ui.card as? MapCard.Route)?.pathId?.takeIf { ui.mode == MapMode.MAP }
    val guidedId = if (s.guidance != GuidancePhase.NONE && s.recording.isRecordingPeriod) s.guidanceTarget else null

    for (p in s.openedPaths) {
        if (ui.edit?.originalId == p.id) continue
        val guided = p.id == guidedId
        routes +=
            OverlayRoute(
                id = p.id,
                kind = if (p.kind == PathKind.TRACK) OverlayRouteKind.TRACK else OverlayRouteKind.PLAN,
                parts = directed(p.parts, guided && s.guidanceReversed),
                waypoints = if (p.kind == PathKind.PLAN) planWaypoints(p) else emptyList(),
                photos = photoMarkers(s, ui, p.photos, camera),
                guided = guided,
                selected = p.id == selectedId,
                swapTurn = s.routeSwaps[p.id] ?: 0,
                dimmed = operating || (selectedId != null && p.id != selectedId && !guided),
            )
    }
    val live = s.liveParts
    if (live.isNotEmpty() && s.recording != RecordingPhase.IDLE) {
        routes +=
            OverlayRoute(
                id = ROUTE_ID_RECORDING,
                kind = OverlayRouteKind.RECORDING,
                parts = live,
                photos = photoMarkers(s, ui, s.recordingPhotos, camera),
                dimmed = operating,
            )
    }
    if (guidedId == MockState.RETURN_TO_START && live.isNotEmpty()) {
        routes +=
            OverlayRoute(
                id = ROUTE_ID_RETURN,
                kind = OverlayRouteKind.RETURN_TO_START,
                parts = returnRoute(s, loc?.at),
                guided = true,
                dimmed = operating,
            )
    }
    ui.measure?.takeIf { ui.mode == MapMode.MEASURE }?.let { doc ->
        routes += docRoute(ROUTE_ID_MEASURE, OverlayRouteKind.MEASURE, doc, ui, target, center)
    }
    ui.edit?.takeIf { ui.mode == MapMode.EDIT }?.let { e ->
        routes += docRoute(ROUTE_ID_EDITING, OverlayRouteKind.PLAN_EDITING, e.doc, ui, target, center)
    }

    val provisional =
        when {
            loc == null -> null
            s.recording == RecordingPhase.LOCATING -> SimLocation.provisionalStart()
            s.recording == RecordingPhase.RECORDING -> live.lastOrNull()?.lastOrNull()?.p
            else -> null
        }
    val location =
        loc?.let {
            OverlayLocation(
                at = it.at,
                fix =
                    when (it.fix) {
                        FixSource.GPS -> OverlayFix.GPS
                        FixSource.NETWORK -> OverlayFix.NETWORK
                        else -> OverlayFix.STALE
                    },
                headingDeg = it.headingDeg,
                accuracyM = it.accuracyM,
            )
        }
    val crosshair =
        when (ui.mode) {
            MapMode.EDIT, MapMode.MEASURE ->
                OverlayCrosshair(snapped = ui.moving == null && target != CrossTarget.None, busy = ui.busy)
            MapMode.IDENTIFY -> OverlayCrosshair()
            MapMode.MAP -> null
        }
    return OverlayScene(
        routes = routes,
        slopeOn = s.slopeOn && s.demAvailable,
        mileageOn = s.mileageOn,
        provisionalFrom = provisional,
        location = location,
        pin = ui.pin,
        pinLabel = ui.pinLabel,
        identified = ui.symbol?.at,
        candidates = if (ui.symbol == null) ui.candidates.map { it.at } else emptyList(),
        crosshair = crosshair,
    )
}

/** 編輯中或量測的路線. 移動中的點畫在準心處, 準心所在的點以實心顯示. */
private fun docRoute(
    id: String,
    kind: OverlayRouteKind,
    doc: PlanDoc,
    ui: MapLocal,
    target: CrossTarget,
    center: MapPoint,
): OverlayRoute {
    val mv = ui.moving
    val wps =
        doc.parts.flatMapIndexed { pi, part ->
            part.wps.mapIndexed { i, w ->
                val selected = mv == null && target is CrossTarget.OnPoint && target.part == pi && target.idx == i
                val isMoving = mv != null && mv.part == pi && mv.idx == i
                OverlayWaypoint(if (isMoving) center else w.at, fixed = w.fixed && kind == OverlayRouteKind.PLAN_EDITING, selected = selected)
            }
        }
    return OverlayRoute(
        id = id,
        kind = kind,
        parts = doc.pathParts(),
        waypoints = wps,
        movingWaypoint = mv?.let { doc.flatIndex(it.part, it.idx) },
    )
}

/** 地圖上是否有路線 (里程開關與坡度開關只在此時顯示, PES §11.4). */
internal fun hasRoutesOnMap(scene: OverlayScene): Boolean = scene.routes.any { r -> r.parts.any { it.size >= 2 } }
