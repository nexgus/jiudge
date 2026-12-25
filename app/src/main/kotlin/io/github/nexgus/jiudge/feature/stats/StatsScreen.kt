package io.github.nexgus.jiudge.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.core.places.ProfileMark
import io.github.nexgus.jiudge.core.profile.Axis
import io.github.nexgus.jiudge.core.profile.ElevationProfileChart
import io.github.nexgus.jiudge.feature.transfer.ExportCoordinator
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages

/** 橫式時, 寬度達此值才把剖面圖與統計數據左右並列. */
private val WIDE_WIDTH = 560.dp

/** 高度低於此值時縮小頂端應用程式列. */
private val SHORT_HEIGHT = 520.dp
private val SHORT_BAR_HEIGHT = 48.dp

/** 直式時剖面圖佔標題以下高度的比例. */
private const val TALL_CHART_SHARE = 0.5f

/** 橫式時剖面圖佔寬度的比例. */
private const val WIDE_CHART_SHARE = 0.55f

/** 標題以下的高度不足此值時, 整個畫面一起捲動, 使名稱很長或字級放大時剖面圖仍有足夠的高度. */
private val MIN_TALL_HEIGHT = 440.dp
private val MIN_WIDE_HEIGHT = 180.dp

/** 統計畫面的操作. */
internal class StatsActions(
    val onClose: () -> Unit = {},
    val onAxis: (Axis) -> Unit = {},
    val onCursor: (Int?) -> Unit = {},
    val onMark: (ProfileMark) -> Unit = {},
    val onRemove: () -> Unit = {},
    val onSaveImage: () -> Unit = {},
)

/** 統計畫面 (PES §11.6). 返回鍵由呼叫端的畫面堆疊處理. */
@Composable
internal fun StatsScreen(
    state: StatsScreenState,
    exporter: ExportCoordinator,
    onClose: () -> Unit,
) {
    val ui by state.ui.collectAsState()
    val isExporting by exporter.busy.collectAsState()
    val actions =
        remember(state, exporter, onClose) {
            StatsActions(
                onClose = onClose,
                onAxis = state::selectAxis,
                onCursor = state::moveCursor,
                onMark = state::moveCursorTo,
                onRemove = state::removePlace,
                onSaveImage = { state.savedTarget?.let(exporter::saveImage) },
            )
        }
    StatsContent(ui, actions, canSaveImage = ui.isSaved && !isExporting)
    StatsFailureDialog(ui, actions)
}

@Composable
internal fun StatsContent(
    ui: StatsUi,
    actions: StatsActions,
    canSaveImage: Boolean = ui.isSaved,
) {
    var infoFits by remember { mutableStateOf(true) }
    // 旋轉時移到另一個位置而不重建, 使剖面圖的縮放不變 (PES §11.2).
    val chart =
        remember {
            movableContentOf<StatsUi, StatsActions, Modifier> { shown, on, modifier -> ChartArea(shown, on, { infoFits = it }, modifier) }
        }
    val pageScroll = rememberScrollState()
    val bodyScroll = rememberScrollState()
    var headerHeight by remember { mutableIntStateOf(0) }
    val showPanel = ui.cursorSample != null && ui.hasElevation && !infoFits
    // 不含鍵盤, 使輸入地點的名稱時剖面圖不改變大小.
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val isWide = maxWidth > maxHeight && maxWidth >= WIDE_WIDTH
            val isShort = maxHeight < SHORT_HEIGHT
            Column(Modifier.fillMaxSize()) {
                StatsBar(actions, canSaveImage, isShort, insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                BoxWithConstraints(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
                ) {
                    val remaining = maxHeight - with(LocalDensity.current) { headerHeight.toDp() }
                    val height = maxOf(remaining, if (isWide) MIN_WIDE_HEIGHT else MIN_TALL_HEIGHT)
                    val viewport = constraints.maxHeight
                    val chartHeight = if (isWide) 0 else with(LocalDensity.current) { (height * TALL_CHART_SHARE).roundToPx() }
                    // 資訊方塊的上緣至畫面下緣的高度. 整頁捲動時隨捲動的位置改變.
                    val panelLimit = Modifier.maxVisibleHeight { viewport - (headerHeight + chartHeight - pageScroll.value) }
                    Column(Modifier.verticalScroll(pageScroll)) {
                        StatsHeader(ui, actions.onAxis, isWide, Modifier.onSizeChanged { headerHeight = it.height })
                        if (isWide) {
                            Row(Modifier.height(height)) {
                                chart(ui, actions, Modifier.weight(WIDE_CHART_SHARE).fillMaxHeight())
                                Box(Modifier.weight(1 - WIDE_CHART_SHARE).fillMaxHeight()) {
                                    StatsBody(ui, Modifier.verticalScroll(bodyScroll))
                                    if (showPanel) CursorPanel(ui, actions, Modifier.align(Alignment.TopCenter).then(panelLimit))
                                }
                            }
                        } else {
                            val pageScrolls = height > remaining
                            chart(ui, actions, Modifier.fillMaxWidth().height(height * TALL_CHART_SHARE))
                            Box(if (pageScrolls) Modifier else Modifier.height(height * (1 - TALL_CHART_SHARE))) {
                                StatsBody(ui, if (pageScrolls) Modifier else Modifier.verticalScroll(bodyScroll))
                                if (showPanel) CursorPanel(ui, actions, Modifier.align(Alignment.TopCenter).then(panelLimit))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 高度不超過 [visible] 像素與父層的限制, 使內容不超出畫面. [visible] 於版面計算時讀取. */
private fun Modifier.maxVisibleHeight(visible: () -> Int): Modifier =
    layout { measurable, constraints ->
        val limit = visible().coerceIn(0, constraints.maxHeight)
        val placeable = measurable.measure(constraints.copy(minHeight = minOf(constraints.minHeight, limit), maxHeight = limit))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatsBar(
    actions: StatsActions,
    canSaveImage: Boolean,
    isShort: Boolean,
    insets: WindowInsets,
) {
    TopAppBar(
        title = {},
        navigationIcon = {
            IconButton(onClick = actions.onClose) {
                JiudgeIcon(JiudgeIcons.CLOSE, contentDescription = Messages.Accessibility.CLOSE)
            }
        },
        actions = {
            // 較低的頂端應用程式列放不下預設的上下間距與放大的文字.
            TextButton(onClick = actions.onSaveImage, enabled = canSaveImage, contentPadding = PaddingValues(horizontal = 12.dp)) {
                JiudgeIcon(JiudgeIcons.IMAGE, contentDescription = null, size = IconSize.SMALL)
                Spacer(Modifier.width(8.dp))
                Text(Messages.Files.SAVE_IMAGE, style = Jiudge.textStyles.button)
            }
        },
        expandedHeight = if (isShort) SHORT_BAR_HEIGHT else TopAppBarDefaults.TopAppBarExpandedHeight,
        windowInsets = insets,
    )
}

/** 剖面圖, 或在同一處顯示計算中, 或沒有高程資料. */
@Composable
private fun ChartArea(
    ui: StatsUi,
    actions: StatsActions,
    onInfoFits: (Boolean) -> Unit,
    modifier: Modifier,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            ui.failure != null -> Unit

            ui.stats == null -> CircularProgressIndicator()

            !ui.hasElevation -> NoElevation()

            else ->
                ProfileTheme {
                    // 圖面的底色與四角. 不加外框.
                    Surface(Modifier.fillMaxSize(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
                        ElevationProfileChart(
                            stats = ui.stats,
                            marks = ui.marks,
                            axis = ui.axis,
                            cursor = ui.cursor,
                            colors = ProfileChartColors,
                            onCursor = actions.onCursor,
                            onMarkTap = actions.onMark,
                            markDescription = { Messages.Accessibility.placeMark(it.name) },
                            onInfoFits = onInfoFits,
                            modifier = Modifier.fillMaxSize(),
                        ) { CursorBox(ui, actions) }
                    }
                }
        }
    }
}

@Composable
private fun NoElevation() {
    Row(
        Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        JiudgeIcon(JiudgeIcons.INFO, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(Messages.Stats.NO_DEM, style = Jiudge.textStyles.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
