package io.github.nexgus.jiudge.mockup.screens.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.components.FailureDialog
import io.github.nexgus.jiudge.mockup.components.NameFieldDialog
import io.github.nexgus.jiudge.mockup.data.PathKind
import io.github.nexgus.jiudge.mockup.data.PathPoint
import io.github.nexgus.jiudge.mockup.data.PathStats
import io.github.nexgus.jiudge.mockup.data.Place
import io.github.nexgus.jiudge.mockup.data.PlaceEdits
import io.github.nexgus.jiudge.mockup.data.ProfileAxes
import io.github.nexgus.jiudge.mockup.data.ProfileAxis
import io.github.nexgus.jiudge.mockup.data.ProfileMark
import io.github.nexgus.jiudge.mockup.data.ProfilePlaces
import io.github.nexgus.jiudge.mockup.data.ProfileSample
import io.github.nexgus.jiudge.mockup.data.RoutePoint
import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.nav.StatsTarget
import io.github.nexgus.jiudge.mockup.screens.files.ShareSheetSimDialog
import io.github.nexgus.jiudge.mockup.state.FailureKind
import io.github.nexgus.jiudge.mockup.state.LocalMock
import io.github.nexgus.jiudge.mockup.state.PlaceIndexState
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.SlopeGrade
import io.github.nexgus.jiudge.mockup.theme.Sym
import io.github.nexgus.jiudge.mockup.theme.tabular
import kotlinx.coroutines.delay

/** 統計計算的處理中標示持續的時間 (毫秒). */
private const val CALC_MS = 700L

/** 寬度達此值時為橫式排列: 剖面圖在左, 統計數據在右. */
private val WIDE_BREAKPOINT = 600.dp

/** 高度低於此值時縮小頂端應用程式列. */
private val SHORT_HEIGHT = 520.dp


/**
 * 直式時剖面圖與統計數據分配標題與摘要之下的高度, 剖面圖佔 50% (在一般的直式螢幕約為畫面高度的 40%).
 * 以比例分配使標題較長或螢幕較矮時兩者同步縮小, 統計數據仍有可見的空間.
 */
private const val PORTRAIT_CHART_WEIGHT = 0.5f

/** 橫式時剖面圖佔內容寬度的比例 (約 55%). */
private const val LANDSCAPE_CHART_FRACTION = 0.55f

private class StatsData(
    val title: String,
    val stats: PathStats,
    val pts: List<ProfileSample>,
    val isTrack: Boolean,
    val route: List<RoutePoint>,
    /** 各取樣點的經過時間 (秒). */
    val elapsed: DoubleArray,
    val distanceAxis: ProfileAxis,
    /** 時間橫軸; 規劃路線與總時間為零的錄製軌跡為 null. */
    val timeAxis: ProfileAxis?,
)

/**
 * 統計畫面 (PES §11.6, 第 8 章). 顯示開啟當下的內容.
 *
 * [args] 供情境指定初始狀態:
 * - "cursor": 游標的初始位置, 為 0 至 1 的比例 (沿全程距離).
 * - "mark": 游標的初始位置為該名稱的地點 (優先於 "cursor").
 * - "zoom": 橫軸可見範圍的初始值, 為 "起點比例-終點比例", 例 "0.3-0.5"; 比例相對於初始橫軸的全程.
 * - "calc": 為 "hold" 時計算中的標示不結束.
 * - "dialog": 初始顯示的對話框, "add" 為加入地點, "rename" 為地點改名 (游標須在自行加入的地點上), "write-failed" 為地點寫入失敗.
 * - "do": 為 "remove" 時, 計算完成後移除游標所在的地點.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    screen: Screen.Stats,
    args: Map<String, String>,
) {
    val mock = LocalMock.current
    val state = mock.state
    val target = screen.target
    val demAvailable = state.demAvailable

    val data =
        remember(target, demAvailable) {
            when (target) {
                is StatsTarget.Saved -> {
                    val p = mock.state.path(target.pathId)
                    if (p == null) {
                        null
                    } else {
                        build(p.name, p.parts, p.kind == PathKind.TRACK, p.segmentEnds, demAvailable)
                    }
                }
                StatsTarget.CurrentRecording ->
                    build(Msg.Stats.TITLE_CURRENT_RECORDING, mock.state.liveParts, true, emptyList(), demAvailable)
                is StatsTarget.EditingPlan -> {
                    val name = mock.state.path(target.originalPathId)?.name ?: Msg.Stats.TITLE_NEW_PLAN
                    build(name, target.parts, false, emptyList(), demAvailable)
                }
            }
        }
    if (data == null) {
        LaunchedEffect(Unit) { mock.back() }
        return
    }

    // 計算的進程: 0 計算中, 1 完成, 2 失敗 (顯示失敗對話框, 不顯示任何結果).
    var phase by rememberSaveable { mutableIntStateOf(0) }
    var failureShown by rememberSaveable { mutableStateOf(false) }
    val ready = phase == 1
    var shareOpen by rememberSaveable { mutableStateOf(false) }
    var exportFailed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (phase == 0 && args["calc"] != "hold") {
            delay(CALC_MS)
            if (mock.state.failing(FailureKind.STATS)) {
                phase = 2
                failureShown = true
            } else {
                phase = 1
            }
        }
    }

    // 地點的增減依路線區分; 本次錄製接續錄製時為原錄製軌跡的增減 (PES §8.4).
    val editKey: String? =
        when (target) {
            is StatsTarget.Saved -> target.pathId
            StatsTarget.CurrentRecording -> state.continuingPathId
            is StatsTarget.EditingPlan -> target.originalPathId
        }
    // 統計的對象為本次錄製, 編輯中的規劃路線或接續錄製中的錄製軌跡時, 檔案尚未定案, 三個按鍵停用.
    val canEditPlaces = target is StatsTarget.Saved && target.pathId != state.continuingId
    val placeEdits = editKey?.let { state.placeEdits[it] } ?: PlaceEdits()
    val indexReady = state.placeIndex == PlaceIndexState.READY
    val marks =
        remember(data, placeEdits, indexReady) {
            ProfilePlaces.marks(data.route, DoubleArray(data.pts.size) { data.pts[it].dist }, SampleData.places, placeEdits, indexReady)
        }

    // 橫軸: Jiudge 記住最後選擇的橫軸; 規劃路線與總時間為零的錄製軌跡只有距離.
    var axisTime by rememberSaveable { mutableStateOf(state.profileAxisTime) }
    val axis = if (axisTime && data.timeAxis != null) data.timeAxis else data.distanceAxis

    val total = data.stats.distanceM
    val markArg = args["mark"]?.let { n -> marks.firstOrNull { it.name == n } }
    var cursor by rememberSaveable {
        mutableIntStateOf(markArg?.sampleIdx ?: args["cursor"]?.toDoubleOrNull()?.let { f -> nearestIndex(data.pts, f * total) } ?: -1)
    }
    var cursorMarkId by rememberSaveable { mutableStateOf(markArg?.key) }
    val setCursor: (Int, String?) -> Unit = { i, k ->
        cursor = i
        cursorMarkId = k
    }
    val zoomArg = args["zoom"]?.split('-')?.mapNotNull { it.toDoubleOrNull() }
    var viewStart by rememberSaveable { mutableFloatStateOf(zoomArg?.getOrNull(0)?.let { (it * axis.total).toFloat() } ?: 0f) }
    var viewEnd by rememberSaveable { mutableFloatStateOf(zoomArg?.getOrNull(1)?.let { (it * axis.total).toFloat() } ?: -1f) }

    // 游標在地點上: 游標所在的取樣點有地點標示, 以點選的地點優先.
    val here = if (cursor >= 0) marks.filter { it.sampleIdx == cursor } else emptyList()
    val cursorMark = here.firstOrNull { it.key == cursorMarkId } ?: here.firstOrNull()

    // 已移除的自動標示的地點, 供 "更多" 選單的 "已移除的地點" 恢復 (PES §8.4).
    val removedPlaces = SampleData.places.filter { ProfilePlaces.placeKey(it) in placeEdits.removedAuto }
    var menuOpen by remember { mutableStateOf(false) }
    var removedOpen by rememberSaveable { mutableStateOf(false) }

    var placeDialog by rememberSaveable { mutableIntStateOf(if (args["dialog"] == "add") 1 else if (args["dialog"] == "rename") 2 else 0) }
    var placeFailed by rememberSaveable { mutableStateOf(args["dialog"] == "write-failed") }

    // 寫入失敗時以對話框顯示原因, 地點維持原狀 (PES §8.4).
    fun writeEdits(change: (PlaceEdits) -> PlaceEdits): Boolean {
        val key = editKey ?: return false
        if (mock.state.failing(FailureKind.PLACE_WRITE)) {
            placeFailed = true
            return false
        }
        mock.update { s -> s.copy(placeEdits = s.placeEdits + (key to change(s.placeEdits[key] ?: PlaceEdits()))) }
        return true
    }

    fun removePlace() {
        val m = cursorMark ?: return
        val key = editKey ?: return
        val custom = placeEdits.custom.firstOrNull { it.id == m.customId }
        val undo: (PlaceEdits) -> PlaceEdits =
            if (m.custom && custom != null) {
                { e -> e.restoreCustom(custom) }
            } else {
                { e -> e.restoreAuto(m.placeKey) }
            }
        if (writeEdits { e -> if (m.custom) e.removeCustom(m.customId) else e.removeAuto(m.placeKey) }) {
            mock.showMessage(Msg.Stats.placeRemoved(m.name)) {
                mock.update { s -> s.copy(placeEdits = s.placeEdits + (key to undo(s.placeEdits[key] ?: PlaceEdits()))) }
            }
        }
    }

    var autoDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (ready && !autoDone && args["do"] == "remove") {
            autoDone = true
            removePlace()
        }
    }

    val actions =
        PlaceActions(
            enabled = canEditPlaces && ready,
            onAdd = { placeDialog = 1 },
            onRename = { placeDialog = 2 },
            onRemove = { removePlace() },
        )

    var infoExternal by remember { mutableStateOf(false) }
    val externalInfo = infoExternal && cursor >= 0 && ready
    val infoPanel: @Composable (Modifier, Boolean) -> Unit = { m, card ->
        val fields = cursorFields(data.pts, cursor, data.isTrack, data.elapsed)
        if (card) {
            CursorInfoPanel(
                fields,
                cursorMark,
                actions,
                onClose = { setCursor(-1, null) },
                modifier = m,
                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.medium,
                elevation = 2.dp,
            )
        } else {
            CursorInfoPanel(fields, cursorMark, actions, onClose = { setCursor(-1, null) }, modifier = m)
        }
    }

    val selectAxis: (Boolean) -> Unit = { t ->
        axisTime = t
        viewStart = 0f
        viewEnd = -1f
        mock.update { it.copy(profileAxisTime = t) }
    }
    val chartAvailable = demAvailable && data.pts.size >= 2

    val canSaveImage = target is StatsTarget.Saved && ready
    val saveImage = {
        if (mock.state.failing(FailureKind.EXPORT)) {
            exportFailed = true
        } else {
            mock.showMessage(
                Msg.Export.exported(mock.exportLocation(data.title, "png"), withShare = true),
            ) { shareOpen = true }
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= WIDE_BREAKPOINT
            val shortScreen = maxHeight < SHORT_HEIGHT
            val chart: @Composable () -> Unit = {
                ChartArea(
                    data = data,
                    axis = axis,
                    marks = marks,
                    demAvailable = demAvailable,
                    phase = phase,
                    cursor = cursor,
                    cursorMark = cursorMark,
                    onCursor = setCursor,
                    viewStart = viewStart,
                    viewEnd = viewEnd,
                    actions = actions,
                    onInfoExternal = { infoExternal = it },
                ) { s, e ->
                    viewStart = s
                    viewEnd = e
                }
            }
            val axisSwitch: @Composable () -> Unit = {
                if (data.isTrack) {
                    AxisSwitch(
                        timeSelected = axis.time,
                        timeEnabled = data.timeAxis != null,
                        enabled = ready && chartAvailable,
                        onSelect = selectAxis,
                    )
                }
            }
            Column(Modifier.fillMaxSize()) {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = { mock.back() }) { JIcon(Sym.CLOSE, Labels.A11y.CLOSE) }
                    },
                    actions = {
                        TextButton(onClick = saveImage, enabled = canSaveImage) {
                            JIcon(Sym.IMAGE, null, small = true)
                            Spacer(Modifier.width(8.dp))
                            Text(Labels.Stats.SAVE_IMAGE, style = Jiudge.type.button)
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) { JIcon(Sym.MORE_VERT, Labels.A11y.MORE) }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(Labels.Stats.REMOVED_PLACES, style = Jiudge.type.body) },
                                    leadingIcon = { JIcon(Sym.UNDO, null) },
                                    enabled = canEditPlaces && ready && removedPlaces.isNotEmpty(),
                                    onClick = {
                                        menuOpen = false
                                        removedOpen = true
                                    },
                                )
                            }
                        }
                    },
                    expandedHeight = if (shortScreen) 48.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
                )
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
                ) {
                    if (wide) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                data.title,
                                style = Jiudge.type.appBarTitle,
                                modifier = Modifier.weight(1f),
                            )
                            Summary(data.stats, ready, Modifier.weight(1f))
                            axisSwitch()
                        }
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            Box(Modifier.weight(LANDSCAPE_CHART_FRACTION).fillMaxHeight()) { chart() }
                            Box(Modifier.weight(1f - LANDSCAPE_CHART_FRACTION).fillMaxHeight()) {
                                StatsBody(data, ready)
                                if (externalInfo) infoPanel(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(8.dp), true)
                            }
                        }
                    } else {
                        Box(Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(data.title, style = Jiudge.type.appBarTitle, modifier = Modifier.weight(1f))
                                    if (data.isTrack) Spacer(Modifier.width(8.dp))
                                    axisSwitch()
                                }
                                Spacer(Modifier.height(8.dp))
                                Summary(data.stats, ready, Modifier.fillMaxWidth())
                            }
                        }
                        Box(Modifier.fillMaxWidth().weight(PORTRAIT_CHART_WEIGHT)) { chart() }
                        Box(Modifier.weight(1f - PORTRAIT_CHART_WEIGHT).fillMaxWidth()) {
                            StatsBody(data, ready)
                            // 游標資訊放不進繪圖區時疊在統計數據的上方, 與橫式相同, 使標題與橫軸的切換鍵保持可見.
                            if (externalInfo) infoPanel(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(8.dp), true)
                        }
                    }
                }
            }
        }
    }

    if (failureShown) {
        FailureDialog(
            Msg.Stats.calcFailed(Labels.SampleReason.FILE_DAMAGED),
            onDismiss = {
                failureShown = false
                mock.back()
            },
        )
    }
    if (exportFailed) {
        FailureDialog(Msg.Export.failed(Labels.SampleReason.STORAGE_FULL), onDismiss = { exportFailed = false })
    }
    if (shareOpen) ShareSheetSimDialog(onDismiss = { shareOpen = false })
    if (placeDialog == 1) {
        NameFieldDialog(
            text = Msg.Stats.addPlace,
            initialName = "",
            onConfirm = { name ->
                placeDialog = 0
                val c = data.pts.getOrNull(cursor)
                if (c != null) {
                    val id = placeEdits.nextId
                    if (writeEdits { it.add(name, c.at, c.dist) }) cursorMarkId = "c$id"
                }
            },
            onDismiss = { placeDialog = 0 },
            key = "add-place",
        )
    }
    if (placeDialog == 2 && cursorMark != null && cursorMark.custom) {
        NameFieldDialog(
            text = Msg.Stats.renamePlace,
            initialName = cursorMark.name,
            onConfirm = { name ->
                placeDialog = 0
                writeEdits { it.rename(cursorMark.customId, name) }
            },
            onDismiss = { placeDialog = 0 },
            key = "rename-place",
        )
    }
    if (removedOpen) {
        RemovedPlacesDialog(
            places = removedPlaces,
            onRestore = { p -> writeEdits { it.restoreAuto(ProfilePlaces.placeKey(p)) } },
            onDismiss = { removedOpen = false },
        )
    }
    if (placeFailed) {
        FailureDialog(Msg.Stats.placeWriteFailed(Labels.SampleReason.STORAGE_FULL), onDismiss = { placeFailed = false })
    }
}

/**
 * "已移除的地點" 對話框 (PES §8.4): 列出已移除的自動標示的地點, 每列有 "恢復" 鍵. 最後一個恢復後, 對話框自動關閉.
 */
@Composable
private fun RemovedPlacesDialog(
    places: List<Place>,
    onRestore: (Place) -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(places.isEmpty()) { if (places.isEmpty()) onDismiss() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Labels.Stats.REMOVED_PLACES, style = Jiudge.type.dialogTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (p in places) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = Jiudge.type.body)
                            Text(p.category.label, style = Jiudge.type.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { onRestore(p) }) { Text(Labels.Stats.RESTORE_PLACE, style = Jiudge.type.button) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(Labels.Stats.CLOSE, style = Jiudge.type.button) } },
    )
}

/**
 * 剖面圖橫軸的分段按鍵 (PES §8.3, UX 表 4-1), 放在路線名稱的同一列右側. 頂端應用程式列在 360 dp 寬時已有關閉鍵與 "存成圖片", 字級放大後放不下.
 * 總時間為零時 "時間" 停用.
 */
@Composable
private fun AxisSwitch(
    timeSelected: Boolean,
    timeEnabled: Boolean,
    enabled: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(Modifier.semantics { contentDescription = Labels.A11y.PROFILE_AXIS }) {
        SegmentedButton(
            selected = !timeSelected,
            onClick = { onSelect(false) },
            shape = SegmentedButtonDefaults.itemShape(0, 2),
            enabled = enabled,
            label = { Text(Labels.Stats.AXIS_DISTANCE, style = Jiudge.type.button, maxLines = 1) },
        )
        SegmentedButton(
            selected = timeSelected,
            onClick = { onSelect(true) },
            shape = SegmentedButtonDefaults.itemShape(1, 2),
            enabled = enabled && timeEnabled,
            label = { Text(Labels.Stats.AXIS_TIME, style = Jiudge.type.button, maxLines = 1) },
        )
    }
}

private fun build(
    title: String,
    parts: List<List<PathPoint>>,
    isTrack: Boolean,
    segmentEnds: List<Long?>,
    demAvailable: Boolean,
): StatsData {
    val stats = PathStats.of(parts, isTrack, segmentEnds, demAvailable)
    val pts = if (demAvailable) PathStats.profile(parts).filter { it.ele != null } else emptyList()
    val route = ProfilePlaces.routePoints(parts)
    val elapsed = ProfileAxes.elapsed(pts, parts, segmentEnds)
    val timeAxis = if (isTrack && pts.size >= 2) ProfileAxes.time(pts, route, parts, segmentEnds, elapsed) else null
    return StatsData(title, stats, pts, isTrack, route, elapsed, ProfileAxes.distance(pts), timeAxis)
}

private fun nearestIndex(
    pts: List<ProfileSample>,
    d: Double,
): Int = if (pts.isEmpty()) -1 else pts.indices.minBy { kotlin.math.abs(pts[it].dist - d) }

/** 標題下方的摘要: 距離, 累計爬升, 累計下降 (PES §11.6). */
@Composable
private fun Summary(
    stats: PathStats,
    ready: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SummaryItem(Labels.Stats.DISTANCE, if (ready) Format.distance(stats.distanceM) else Format.NONE, Modifier.weight(1f))
        SummaryItem(Labels.Stats.ASCENT, if (ready) Format.meters(stats.ascentM) else Format.NONE, Modifier.weight(1f))
        SummaryItem(Labels.Stats.DESCENT, if (ready) Format.meters(stats.descentM) else Format.NONE, Modifier.weight(1f))
    }
}

@Composable
private fun SummaryItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(label, style = Jiudge.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = Jiudge.type.cardTitle.tabular(), color = MaterialTheme.colorScheme.onSurface)
    }
}

/** 剖面圖的區域: 計算中顯示處理中標示, 沒有高程資料時顯示說明, 否則顯示剖面圖. */
@Composable
private fun ChartArea(
    data: StatsData,
    axis: ProfileAxis,
    marks: List<ProfileMark>,
    demAvailable: Boolean,
    phase: Int,
    cursor: Int,
    cursorMark: ProfileMark?,
    onCursor: (Int, String?) -> Unit,
    viewStart: Float,
    viewEnd: Float,
    actions: PlaceActions,
    onInfoExternal: (Boolean) -> Unit,
    onView: (Float, Float) -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            phase == 0 -> CircularProgressIndicator()
            phase == 2 -> Unit
            !demAvailable || data.pts.size < 2 ->
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    JIcon(Sym.INFO, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Text(Msg.Stats.NO_DEM, style = Jiudge.type.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            else ->
                ElevationProfile(
                    pts = data.pts,
                    axis = axis,
                    marks = marks,
                    elapsed = data.elapsed,
                    isTrack = data.isTrack,
                    cursor = cursor,
                    cursorMark = cursorMark,
                    onCursor = onCursor,
                    viewStart = viewStart,
                    viewEnd = viewEnd,
                    onView = onView,
                    actions = actions,
                    modifier = Modifier.fillMaxSize(),
                    onInfoExternal = onInfoExternal,
                )
        }
    }
}

private class StatItem(
    val label: String,
    val value: String,
    val arrow: Sym? = null,
    val arrowGrade: SlopeGrade = SlopeGrade.UP,
)

/** 統計數據, 依 PES 表 8-1 分組; 時間與速度兩組只適用於錄製軌跡. */
private fun groups(data: StatsData): List<Pair<String, List<StatItem>>> {
    val s = data.stats
    val out = ArrayList<Pair<String, List<StatItem>>>()
    out +=
        Labels.Stats.GROUP_DISTANCE to
            listOf(
                StatItem(Labels.Stats.DISTANCE, Format.distance(s.distanceM)),
                StatItem(Labels.Stats.ASCENT, Format.meters(s.ascentM), Sym.ARROW_UPWARD, SlopeGrade.UP),
                StatItem(Labels.Stats.DESCENT, Format.meters(s.descentM), Sym.ARROW_DOWNWARD, SlopeGrade.DOWN),
                StatItem(Labels.Stats.UPHILL, Format.distance(s.uphillM), Sym.ARROW_UPWARD, SlopeGrade.UP),
                StatItem(Labels.Stats.DOWNHILL, Format.distance(s.downhillM), Sym.ARROW_DOWNWARD, SlopeGrade.DOWN),
                StatItem(Labels.Stats.MAX_ELE, Format.meters(s.maxEleM)),
                StatItem(Labels.Stats.MIN_ELE, Format.meters(s.minEleM)),
                StatItem(Labels.Stats.RANGE, Format.meters(s.rangeM)),
            )
    if (data.isTrack) {
        out +=
            Labels.Stats.GROUP_TIME to
                listOf(
                    StatItem(Labels.Stats.START, Format.dateTime(s.startTime)),
                    StatItem(Labels.Stats.END, Format.dateTime(s.endTime)),
                    StatItem(Labels.Stats.TOTAL, Format.duration(s.totalS)),
                    StatItem(Labels.Stats.MOVING, Format.duration(s.movingS)),
                    StatItem(Labels.Stats.STILL, Format.duration(s.stillS)),
                )
        out +=
            Labels.Stats.GROUP_SPEED to
                listOf(
                    StatItem(Labels.Stats.AVG, Format.speed(s.avgKmh)),
                    StatItem(Labels.Stats.MOVING_AVG, Format.speed(s.movingAvgKmh)),
                    StatItem(Labels.Stats.MAX_SPEED, Format.speed(s.maxKmh)),
                )
    }
    return out
}

/** 統計數據: 外框卡片分組 (UX 表 4-1), 可捲動; 計算中顯示處理中標示. */
@Composable
private fun StatsBody(
    data: StatsData,
    ready: Boolean,
) {
    if (!ready) return
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for ((title, items) in groups(data)) {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(title, style = Jiudge.type.cardTitle, color = MaterialTheme.colorScheme.onSurface)
                    for (row in items.chunked(2)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (item in row) StatCell(item, Modifier.weight(1f))
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(
    item: StatItem,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (item.arrow != null) {
                JIcon(item.arrow, null, small = true, tint = Jiudge.slope.of(item.arrowGrade))
                Spacer(Modifier.width(2.dp))
            }
            Text(item.label, style = Jiudge.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(item.value, style = Jiudge.type.number, color = MaterialTheme.colorScheme.onSurface)
    }
}
