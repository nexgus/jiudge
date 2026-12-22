package io.github.nexgus.jiudge.mockup.screens.map

import io.github.nexgus.jiudge.mockup.data.AreaMap
import io.github.nexgus.jiudge.mockup.data.LineKind
import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.state.MockState

/**
 * 情境的局部狀態參數 (Scene.args). 進入地圖畫面時套用一次, 使情境直接開到對應的狀態, 卡片或對話框.
 *
 * - "cam": "x,y,每 dp 公尺數[,旋轉角度]", 地圖的視角 (編輯與量測中即準心的位置).
 * - "frame": "all" 框住全部已開啟的路線與本次錄製, 或路線的 id.
 * - "mode": "edit", "measure", "identify".
 * - "edit": 編輯的規劃路線 id, "new" 為新規劃, "draft" 為有三點的新規劃.
 * - "points": 量測的各點 "x,y;x,y".
 * - "moving": 移動中的點 "部分,索引".
 * - "busy": "1" 路線計算中 (持續到按返回鍵).
 * - "symbol": 符號說明 "single" (只有一個符號), "multi" (數個候選), "unknown" (未知的符號).
 * - "card": "route", "routes", "panel", "place", "coord"; "path" 為路線卡的路線, "fromList" 為 "1" 時由路線清單開啟,
 *   "place" 為地點名稱或座標, "at" 為座標卡的位置 "x,y".
 * - "dialog": "menu", "settings", "about", "locinfo", "search", "guide", "guide-dir", "pause", "end", "end-error",
 *   "discard", "plan-save", "plan-save-error", "plan-discard", "choose", "import-error"; "query" 為搜尋的關鍵字.
 * - "hidden": "1" 按鍵隱藏. "speed": 模擬走動的倍數.
 * - "action": 進入後執行一次的操作: "add", "confirm-move", "identify-blank", "slope", "hide", "plan", "save",
 *   "save-dup", "pick" (以 "place" 指定的地點選擇搜尋結果), "open:路線 id".
 */
internal object MapArgs {
    private fun point(v: String?): MapPoint? {
        val n = v?.split(',')?.mapNotNull { it.trim().toDoubleOrNull() } ?: return null
        return if (n.size >= 2) MapPoint(n[0], n[1]) else null
    }

    private fun cam(v: String?): MapCamera? {
        val n = v?.split(',')?.mapNotNull { it.trim().toDoubleOrNull() } ?: return null
        if (n.size < 3) return null
        return MapCamera(MapPoint(n[0], n[1]), n[2], n.getOrNull(3)?.toFloat() ?: 0f)
    }

    fun initialCamera(
        args: Map<String, String>,
        s: MockState,
        loc: SimFix?,
        logic: MapLogic,
    ): MapCamera {
        cam(args["cam"])?.let { return it }
        when (val f = args["frame"]) {
            null -> Unit
            "all" -> {
                val pts = s.openedPaths.flatMap { it.allPoints } + s.liveParts.flatten()
                if (pts.isNotEmpty()) return logic.framed(pts.map { it.p })
            }
            else -> s.path(f)?.let { return logic.framed(it.allPoints.map { p -> p.p }) }
        }
        if (loc != null) return MapCamera(loc.at, if (s.recording.isRecordingPeriod) 2.5 else MapCamera.METERS_PER_DP_1_25000)
        return MapCamera.Initial
    }

    fun apply(
        args: Map<String, String>,
        logic: MapLogic,
    ) {
        if (args.isEmpty()) return
        logic.focusInstantUntil = System.currentTimeMillis() + 1_500L
        when (args["mode"]) {
            "edit" ->
                when (val e = args["edit"]) {
                    null, "new" -> logic.enterEdit(null)
                    "draft" -> logic.enterEdit(null, SampleDrafts.newPlanDraft)
                    else -> logic.enterEdit(e)
                }
            "measure" -> {
                val pts = args["points"]?.split(';')?.mapNotNull { point(it) }
                logic.enterMeasure()
                if (pts != null) logic.ui = logic.ui.copy(measure = PlanDoc.routed(pts))
            }
            "identify" -> logic.onIdentifyKey()
        }
        cam(args["cam"])?.let { logic.setCamera(it) }
        point(args["at"])?.let { if (args["cam"] == null) logic.setCamera(logic.camera.copy(center = it)) }
        args["moving"]?.split(',')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 }?.let { (pi, idx) ->
            val d = logic.doc
            if (d != null && pi < d.parts.size && idx < d.parts[pi].wps.size) {
                logic.ui = logic.ui.copy(moving = Moving(pi, idx, d))
            }
        }
        if (args["busy"] == "1") logic.ui = logic.ui.copy(busy = true)
        args["symbol"]?.let { symbolScene(it, logic) }
        if (args["hidden"] == "1") logic.ui = logic.ui.copy(hidden = true)

        val place = args["place"]?.let { placeHit(it) }
        when (args["card"]) {
            "route" ->
                args["path"]?.let { id ->
                    val card = MapCard.Route(id, args["fromList"] == "1")
                    logic.ui = logic.ui.copy(card = card)
                    val pts =
                        when (val f = args["frame"]) {
                            null -> emptyList()
                            "all" -> logic.s.openedPaths.flatMap { it.allPoints }
                            else -> logic.s.path(f)?.allPoints.orEmpty()
                        }
                    if (pts.isNotEmpty()) logic.focusState.value = FocusReq(card, pts.map { it.p }, null)
                }
            "routes" -> logic.ui = logic.ui.copy(card = MapCard.RouteList)
            "panel" -> logic.ui = logic.ui.copy(card = MapCard.RecordingPanel)
            "place" -> place?.let { logic.pickSearch(it) }
            "coord" -> point(args["at"])?.let { logic.onLongPress(it) }
        }
        val dialog: MapDialog? =
            when (args["dialog"]) {
                "settings" -> MapDialog.Settings
                "about" -> MapDialog.About
                "locinfo" -> MapDialog.LocationInfo
                "guide" -> MapDialog.Guidance
                "guide-dir" -> args["path"]?.let { MapDialog.GuidanceDirection(it) }
                "pause" -> MapDialog.PauseConfirm
                "end" -> MapDialog.EndRecording()
                "end-error" -> MapDialog.EndRecording(error = true, name = SampleData.tracks.first().name)
                "discard" -> MapDialog.EndRecording(discardAsk = true)
                "plan-save" -> MapDialog.PlanSave()
                "plan-save-error" -> MapDialog.PlanSave(error = true, name = SampleData.tracks.first().name)
                "plan-discard" -> MapDialog.PlanDiscard
                "choose" -> MapDialog.ChooseRoute(logic.s.openedPathIds.reversed())
                "import-error" -> MapDialog.ImportName(0, error = true, name = SampleData.tracks.first().name)
                else -> null
            }
        if (dialog != null) logic.ui = logic.ui.copy(dialog = dialog)
        when (args["dialog"]) {
            "menu" -> logic.ui = logic.ui.copy(menuOpen = true)
            "search" -> logic.ui = logic.ui.copy(searchOpen = true, searchQuery = args["query"].orEmpty())
        }

        val action = args["action"] ?: return
        when {
            action == "add" -> logic.onAdd()
            action == "confirm-move" -> logic.onConfirmMove()
            action == "identify-blank" -> blankSpot(logic.camera.center, logic)?.let { p ->
                logic.setCamera(logic.camera.copy(center = p))
                logic.onQuery()
            }
            action == "slope" -> logic.onSlopeKey()
            action == "hide" -> logic.hideButtons()
            action == "plan" -> logic.enterEdit(null)
            action == "measure-to" -> point(args["at"])?.let { logic.measureTo(it) }
            action == "resume" -> logic.onResume()
            action == "save" -> logic.savePlan(args["name"] ?: "燦光寮山規劃")
            action == "save-dup" -> logic.savePlan(SampleData.tracks.first().name)
            action == "pick" -> place?.let { logic.pickSearch(it) }
            action.startsWith("open:") -> logic.mock.openPath(action.removePrefix("open:"))
        }
    }

    private fun placeHit(v: String): PlaceHit? {
        Coordinates.parse(v).firstOrNull()?.let { return PlaceHit.of(it) }
        return SampleData.places.firstOrNull { it.name == v }?.let { PlaceHit.of(it) }
    }

    /** 符號說明的情境: 沿某種線找出符合條件的位置, 置中後辨識. */
    private fun symbolScene(
        kind: String,
        logic: MapLogic,
    ) {
        val r = Identify.radius(logic.camera.metersPerDp, logic.density)
        val (lines, ok) =
            when (kind) {
                "single" -> AreaMap.roads.filter { it.kind == LineKind.ROAD_SECONDARY } to { h: List<SymbolHit> -> h.size == 1 }
                "unknown" -> listOf(Identify.unknownLine) to { h: List<SymbolHit> -> h.size == 1 && h[0].symbolName == null }
                else -> AreaMap.trails.filter { it.kind == LineKind.STEPS } to { h: List<SymbolHit> -> h.size >= 2 }
            }
        val c = logic.camera.center
        val pts = lines.filter { kind == "unknown" || it.near(c, 1500.0) }.flatMap { dense(it.points) }.sortedBy { it.distanceTo(c) }
        val spot = pts.firstOrNull { ok(Identify.find(it, r, logic.camera.metersPerDp)) } ?: return
        logic.setCamera(logic.camera.copy(center = spot))
        logic.identifyAt(spot)
    }

    /** [near] 附近沒有任何符號的位置. */
    private fun blankSpot(
        near: MapPoint,
        logic: MapLogic,
    ): MapPoint? {
        val r = Identify.radius(logic.camera.metersPerDp, logic.density)
        for (ring in 0..40) {
            for (k in 0 until maxOf(1, ring * 8)) {
                val a = 2 * Math.PI * k / maxOf(1, ring * 8)
                val p = MapPoint(near.x + ring * 15 * kotlin.math.cos(a), near.y + ring * 15 * kotlin.math.sin(a))
                if (Identify.find(p, r, logic.camera.metersPerDp).isEmpty()) return p
            }
        }
        return null
    }

    private fun dense(pts: List<MapPoint>): List<MapPoint> {
        val out = ArrayList<MapPoint>()
        for (i in 1 until pts.size) {
            val a = pts[i - 1]
            val b = pts[i]
            val n = maxOf(1, (a.distanceTo(b) / 5).toInt())
            for (k in 0 until n) out += MapPoint(a.x + (b.x - a.x) * k / n, a.y + (b.y - a.y) * k / n)
        }
        return out
    }
}
