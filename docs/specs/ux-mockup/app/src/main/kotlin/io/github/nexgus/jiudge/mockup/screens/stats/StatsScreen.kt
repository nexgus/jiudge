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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.components.FailureDialog
import io.github.nexgus.jiudge.mockup.data.PathKind
import io.github.nexgus.jiudge.mockup.data.PathStats
import io.github.nexgus.jiudge.mockup.data.ProfileSample
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.nav.StatsTarget
import io.github.nexgus.jiudge.mockup.screens.files.ShareSheetSimDialog
import io.github.nexgus.jiudge.mockup.state.FailureKind
import io.github.nexgus.jiudge.mockup.state.LocalMock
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
)

/**
 * 統計畫面 (PES §11.6, 第 8 章). 顯示開啟當下的內容.
 *
 * [args] 供情境指定初始狀態:
 * - "cursor": 游標的初始位置, 為 0 至 1 的比例 (沿全程距離).
 * - "zoom": 橫軸可見範圍的初始值, 為 "起點比例-終點比例", 例 "0.3-0.5".
 * - "calc": 為 "hold" 時計算中的標示不結束.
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

    val total = data.stats.distanceM
    var cursor by rememberSaveable {
        mutableIntStateOf(args["cursor"]?.toDoubleOrNull()?.let { f -> nearestIndex(data.pts, f * total) } ?: -1)
    }
    val zoomArg = args["zoom"]?.split('-')?.mapNotNull { it.toDoubleOrNull() }
    var viewStart by rememberSaveable { mutableFloatStateOf(zoomArg?.getOrNull(0)?.let { (it * total).toFloat() } ?: 0f) }
    var viewEnd by rememberSaveable { mutableFloatStateOf(zoomArg?.getOrNull(1)?.let { (it * total).toFloat() } ?: -1f) }

    var infoExternal by remember { mutableStateOf(false) }
    val externalInfo = infoExternal && cursor >= 0 && ready
    val infoRow: @Composable (Modifier) -> Unit = { m ->
        CursorInfoRow(data.pts, cursor, data.isTrack, onClose = { cursor = -1 }, modifier = m)
    }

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
                    },
                    expandedHeight = if (shortScreen) 48.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
                )
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                ) {
                    if (wide) {
                        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    data.title,
                                    style = Jiudge.type.appBarTitle,
                                    modifier = Modifier.weight(1f),
                                )
                                Summary(data.stats, ready, Modifier.weight(1f))
                            }
                            if (externalInfo) infoRow(Modifier.matchParentSize().padding(start = 16.dp))
                        }
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            Box(Modifier.weight(LANDSCAPE_CHART_FRACTION).fillMaxHeight()) {
                                ChartArea(data, state.demAvailable, phase, cursor, { cursor = it }, viewStart, viewEnd, { infoExternal = it }) { s, e ->
                                    viewStart = s
                                    viewEnd = e
                                }
                            }
                            Box(Modifier.weight(1f - LANDSCAPE_CHART_FRACTION).fillMaxHeight()) {
                                StatsBody(data, ready)
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                            Text(data.title, style = Jiudge.type.appBarTitle)
                            Spacer(Modifier.height(8.dp))
                            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                                Summary(data.stats, ready, Modifier.fillMaxWidth())
                                if (externalInfo) infoRow(Modifier.matchParentSize())
                            }
                        }
                        Box(Modifier.fillMaxWidth().weight(PORTRAIT_CHART_WEIGHT)) {
                            ChartArea(data, state.demAvailable, phase, cursor, { cursor = it }, viewStart, viewEnd, { infoExternal = it }) { s, e ->
                                viewStart = s
                                viewEnd = e
                            }
                        }
                        Box(Modifier.weight(1f - PORTRAIT_CHART_WEIGHT).fillMaxWidth()) { StatsBody(data, ready) }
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
}

private fun build(
    title: String,
    parts: List<List<io.github.nexgus.jiudge.mockup.data.PathPoint>>,
    isTrack: Boolean,
    segmentEnds: List<Long?>,
    demAvailable: Boolean,
): StatsData {
    val stats = PathStats.of(parts, isTrack, segmentEnds, demAvailable)
    val pts = if (demAvailable) PathStats.profile(parts).filter { it.ele != null } else emptyList()
    return StatsData(title, stats, pts, isTrack)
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
    demAvailable: Boolean,
    phase: Int,
    cursor: Int,
    onCursor: (Int) -> Unit,
    viewStart: Float,
    viewEnd: Float,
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
                    total = data.stats.distanceM,
                    isTrack = data.isTrack,
                    cursor = cursor,
                    onCursor = onCursor,
                    viewStart = viewStart,
                    viewEnd = viewEnd,
                    onView = onView,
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
