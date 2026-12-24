package io.github.nexgus.jiudge.feature.files

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.core.paths.Listing
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.storage.JiudgeDirs
import io.github.nexgus.jiudge.core.storage.ManagerSort
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.PathSummary
import io.github.nexgus.jiudge.feature.transfer.ExportCoordinator
import io.github.nexgus.jiudge.feature.transfer.ImportCoordinator
import io.github.nexgus.jiudge.feature.transfer.ImportDialog
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightDarkPreview
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.distanceText

/** 高度低於此值時縮小標題列, 並使資料夾的位置隨清單捲動 (橫式手機). */
private val COMPACT_HEIGHT = 520.dp

/** 寬度達到此值時, 搜尋欄與排序並排. */
private val WIDE_WIDTH = 600.dp
private val MAX_CONTENT_WIDTH = 720.dp
private const val DISABLED_ALPHA = 0.38f

/** 字級放大到此倍數時, 排序的兩個選項需要全部的寬度. */
private const val LARGE_FONT_SCALE = 1.5f

/** 一列的操作. */
private class RowActions(
    val onOpen: (PathSummary) -> Unit = {},
    val onStats: (PathSummary) -> Unit = {},
    val onContinue: (PathSummary) -> Unit = {},
    val onRename: (PathSummary) -> Unit = {},
    val onExport: (PathSummary) -> Unit = {},
    val onShare: (PathSummary) -> Unit = {},
    val onDelete: (PathSummary) -> Unit = {},
)

/** 清單的操作. */
private class ListActions(
    val onQuery: (String) -> Unit = {},
    val onKind: (PathKind) -> Unit = {},
    val onSort: (ManagerSort) -> Unit = {},
)

/**
 * 檔案管理畫面 (PES §11.5). 返回鍵由呼叫端的畫面堆疊處理.
 *
 * @param onImport 開啟檔案挑選器.
 * @param onContinue 對一條錄製軌跡選擇 "接續錄製".
 */
@Composable
fun FileManagerScreen(
    state: FileManagerState,
    importer: ImportCoordinator,
    exporter: ExportCoordinator,
    onImport: () -> Unit,
    onContinue: (PathSummary) -> Unit,
    onClose: () -> Unit,
) {
    val list by state.list.collectAsState()
    val importDialog by importer.dialog.collectAsState()
    val isExporting by exporter.busy.collectAsState()
    val recordingState by RecordingStatus.state.collectAsState()
    val recordingSource by RecordingStatus.sourceFile.collectAsState()
    val listActions = remember(state) { ListActions(state::search, state::selectKind, state::selectSort) }
    val rowActions =
        remember(state, exporter, onContinue) {
            RowActions(
                onOpen = state::open,
                onStats = state::openStats,
                onContinue = onContinue,
                onRename = state::askRename,
                onExport = { exporter.exportGpx(it.file) },
                onShare = { exporter.shareGpx(it.file) },
                onDelete = state::askDelete,
            )
        }
    FileManagerContent(
        list = list,
        location = JiudgeDirs.displayPath(null),
        scroll = state.scroll,
        canImport = importDialog != ImportDialog.Reading,
        rows = RowConditions(isExporting, recordingState, recordingSource),
        listActions = listActions,
        rowActions = rowActions,
        onImport = onImport,
        onClose = onClose,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileManagerContent(
    list: FileList,
    location: String,
    scroll: LazyListState,
    canImport: Boolean,
    rows: RowConditions,
    listActions: ListActions,
    rowActions: RowActions,
    onImport: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val isWide = maxWidth >= WIDE_WIDTH
            val isCompact = maxHeight < COMPACT_HEIGHT
            Column(Modifier.fillMaxSize()) {
                TopAppBar(
                    title = { Text(Messages.Files.TITLE, style = Jiudge.textStyles.appBarTitle) },
                    navigationIcon = {
                        IconButton(onClick = onClose) {
                            JiudgeIcon(JiudgeIcons.CLOSE, contentDescription = Messages.Accessibility.CLOSE)
                        }
                    },
                    actions = {
                        TextButton(onClick = onImport, enabled = canImport) {
                            JiudgeIcon(JiudgeIcons.FILE_OPEN, contentDescription = null, size = IconSize.SMALL)
                            Spacer(Modifier.width(8.dp))
                            Text(Messages.Files.IMPORT, style = Jiudge.textStyles.button)
                        }
                    },
                    expandedHeight = if (isCompact) 48.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
                    windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(Modifier.widthIn(max = MAX_CONTENT_WIDTH).fillMaxSize()) {
                        if (!isCompact) FolderInfo(location, list.unreadable)
                        Controls(list, isWide, listActions)
                        KindTabs(list, listActions.onKind)
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            state = scroll,
                            // 包含鍵盤的高度, 使搜尋時最後一列仍可捲動到鍵盤之上.
                            contentPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues(),
                        ) {
                            if (isCompact) {
                                item(key = "folder") {
                                    FolderInfo(location, list.unreadable)
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                            items(list.rows, key = { it.file }) { path ->
                                PathRow(path, list.sort, rows, rowActions)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            if (list.isLoading || list.note != null) item(key = "note") { Note(list.note) }
                        }
                    }
                }
            }
        }
    }
}

/** 資料夾的位置與無法讀取的檔案數 (PES §6.5, §6.1). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderInfo(
    location: String,
    unreadable: Int,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        InfoLine(JiudgeIcons.FOLDER, Messages.Files.location(location), variant, variant)
        if (unreadable > 0) InfoLine(JiudgeIcons.WARNING, Messages.Files.unreadable(unreadable), Jiudge.extendedColors.warning, onSurface)
    }
}

@Composable
private fun InfoLine(
    icon: JiudgeIcons,
    text: String,
    iconColor: Color,
    textColor: Color,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        JiudgeIcon(icon, contentDescription = null, tint = iconColor, size = IconSize.SMALL)
        Text(text, style = Jiudge.textStyles.secondary, color = textColor)
    }
}

@Composable
private fun Controls(
    list: FileList,
    isWide: Boolean,
    actions: ListActions,
) {
    val padding = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    if (isWide) {
        Row(padding, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            SearchField(list.query, actions.onQuery, Modifier.weight(1f))
            SortChoice(list.sort, actions.onSort, Modifier.weight(1f))
        }
    } else {
        Column(padding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchField(list.query, actions.onQuery, Modifier.fillMaxWidth())
            SortChoice(list.sort, actions.onSort, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQuery: (String) -> Unit,
    modifier: Modifier,
) {
    // 游標與組字的狀態由畫面持有, 搜尋的文字由狀態持有者保存, 由統計畫面返回時沿用.
    var value by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    val focus = LocalFocusManager.current
    val change = { new: TextFieldValue ->
        value = new
        onQuery(new.text)
    }
    TextField(
        value = value,
        onValueChange = change,
        modifier = modifier,
        textStyle = Jiudge.textStyles.body,
        placeholder = { Text(Messages.Files.SEARCH_HINT, style = Jiudge.textStyles.body) },
        leadingIcon = { JiudgeIcon(JiudgeIcons.SEARCH, contentDescription = null) },
        trailingIcon =
            if (value.text.isEmpty()) {
                null
            } else {
                {
                    IconButton(onClick = { change(TextFieldValue()) }) {
                        JiudgeIcon(JiudgeIcons.CLOSE, contentDescription = Messages.Accessibility.CLEAR)
                    }
                }
            },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        // 清單隨輸入更新, 搜尋鍵只收起鍵盤.
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        shape = CircleShape,
        colors =
            MaterialTheme.colorScheme.surfaceContainerHigh.let {
                TextFieldDefaults.colors(
                    focusedContainerColor = it,
                    unfocusedContainerColor = it,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                )
            },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortChoice(
    sort: ManagerSort,
    onSort: (ManagerSort) -> Unit,
    modifier: Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        // 大字級時省略圖示以增加寬度, 並縮小圓角, 使勾號不碰到邊緣.
        val isLarge = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
        if (!isLarge) {
            JiudgeIcon(JiudgeIcons.SORT, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val baseShape = if (isLarge) MaterialTheme.shapes.medium else SegmentedButtonDefaults.baseShape
        SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
            ManagerSort.entries.forEachIndexed { index, choice ->
                SegmentedButton(
                    selected = choice == sort,
                    onClick = { onSort(choice) },
                    shape = SegmentedButtonDefaults.itemShape(index, ManagerSort.entries.size, baseShape),
                ) {
                    Text(
                        when (choice) {
                            ManagerSort.ADDED -> Messages.Files.BY_ADDED
                            ManagerSort.ACTIVITY -> Messages.Files.BY_ACTIVITY
                        },
                        style = Jiudge.textStyles.button,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KindTabs(
    list: FileList,
    onKind: (PathKind) -> Unit,
) {
    val kinds = listOf(PathKind.TRACK to Messages.Files.TRACKS, PathKind.PLAN to Messages.Files.PLANS)
    PrimaryTabRow(selectedTabIndex = kinds.indexOfFirst { it.first == list.kind }) {
        kinds.forEach { (kind, name) ->
            Tab(
                selected = kind == list.kind,
                onClick = { onKind(kind) },
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                text = { Text(tabText(name, list, kind), style = Jiudge.textStyles.button) },
            )
        }
    }
}

/** 無法讀取路線子資料夾或尚未掃描完成時, 不附數量. */
private fun tabText(
    name: String,
    list: FileList,
    kind: PathKind,
): String = if (list.isLoading || list.isFailed) name else "$name ${list.counts[kind] ?: 0}"

@Composable
private fun PathRow(
    path: PathSummary,
    sort: ManagerSort,
    conditions: RowConditions,
    actions: RowActions,
) {
    // 不使用 ListItem, 因為它把含有標籤的第二行視為多行, 使該列的下方多出空白.
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { actions.onOpen(path) }
            .heightIn(min = 72.dp)
            .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                path.name,
                style = Jiudge.textStyles.body,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            PathDetails(path, sort, conditions.isRecording(path))
        }
        MoreButton(path, conditions, actions)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PathDetails(
    path: PathSummary,
    sort: ManagerSort,
    isRecording: Boolean,
) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val centered = Modifier.align(Alignment.CenterVertically)
        Text(dateText(path.dateOf(sort)), centered, style = Jiudge.textStyles.secondary, color = color)
        Text(distanceText(path.distanceM), centered, style = Jiudge.textStyles.secondary, color = color)
        if (path.origin == SavedPath.ORIGIN_IMPORT) ImportedTag(centered)
        if (isRecording) RecordingTag(centered)
    }
}

@Composable
private fun ImportedTag(modifier: Modifier) {
    Surface(
        modifier,
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(Messages.Files.IMPORTED_TAG, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = Jiudge.textStyles.label)
    }
}

/** 接續錄製中的註明 (UX §4.9). */
@Composable
private fun RecordingTag(modifier: Modifier) {
    Row(modifier.padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        JiudgeIcon(
            JiudgeIcons.FIBER_MANUAL_RECORD,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            filled = true,
            size = IconSize.SMALL,
            tint = Jiudge.extendedColors.record,
        )
        Text(
            Messages.Files.RECORDING_TAG,
            Modifier.padding(start = 4.dp),
            style = Jiudge.textStyles.label,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MoreButton(
    path: PathSummary,
    conditions: RowConditions,
    actions: RowActions,
) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isOpen = true }) {
            JiudgeIcon(
                JiudgeIcons.MORE_VERT,
                contentDescription = Messages.Accessibility.MORE,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            val onChoose = { action: (PathSummary) -> Unit ->
                isOpen = false
                action(path)
            }
            MoreMenuItems(path, conditions, actions, onChoose)
        }
    }
}

/** "更多" 選單的各項 (PES 表 11-7). */
@Composable
private fun MoreMenuItems(
    path: PathSummary,
    conditions: RowConditions,
    actions: RowActions,
    onChoose: ((PathSummary) -> Unit) -> Unit,
) {
    val danger = MaterialTheme.colorScheme.error
    MenuItem(Messages.Files.STATS, JiudgeIcons.ELEVATION) { onChoose(actions.onStats) }
    if (conditions.canContinue(path)) {
        MenuItem(
            Messages.Files.CONTINUE_RECORDING,
            JiudgeIcons.FIBER_MANUAL_RECORD,
            isFilled = true,
            iconColor = Jiudge.extendedColors.record,
        ) { onChoose(actions.onContinue) }
    }
    MenuItem(Messages.Files.RENAME, JiudgeIcons.RENAME, enabled = conditions.canChange(path)) { onChoose(actions.onRename) }
    MenuItem(Messages.Files.EXPORT_GPX, JiudgeIcons.DOWNLOAD, enabled = conditions.canExport) { onChoose(actions.onExport) }
    MenuItem(Messages.Files.SHARE_GPX, JiudgeIcons.SHARE, enabled = conditions.canExport) { onChoose(actions.onShare) }
    MenuItem(Messages.Files.SAVE_IMAGE, JiudgeIcons.IMAGE, enabled = false) {}
    if (path.kind == PathKind.TRACK) MenuItem(Messages.Files.MAKE_VIDEO, JiudgeIcons.MOVIE, enabled = false) {}
    MenuItem(Messages.Files.DELETE, JiudgeIcons.DELETE, enabled = conditions.canChange(path), textColor = danger, iconColor = danger) {
        onChoose(actions.onDelete)
    }
}

@Composable
private fun MenuItem(
    text: String,
    icon: JiudgeIcons,
    enabled: Boolean = true,
    isFilled: Boolean = false,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    iconColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else DISABLED_ALPHA
    DropdownMenuItem(
        text = { Text(text, style = Jiudge.textStyles.body, color = textColor.copy(alpha = alpha)) },
        onClick = onClick,
        leadingIcon = { JiudgeIcon(icon, contentDescription = null, filled = isFilled, tint = iconColor.copy(alpha = alpha)) },
        enabled = enabled,
    )
}

/** 清單沒有任何項目時的說明. [text] 為 null 時為掃描中. */
@Composable
private fun Note(text: String?) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 48.dp), contentAlignment = Alignment.Center) {
        if (text == null) {
            CircularProgressIndicator()
        } else {
            Text(text, style = Jiudge.textStyles.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun previewPath(
    index: Int,
    name: String,
    kind: PathKind = PathKind.TRACK,
    distanceM: Double = 8_430.0,
    origin: String = SavedPath.ORIGIN_JIUDGE,
): PathSummary {
    val time = 1_797_000_000_000L - index * 400_000_000L
    return PathSummary("$index", name, kind, origin, time, time - 86_400_000L * index, distanceM)
}

private val PREVIEW_PATHS =
    listOf(
        previewPath(0, "燦光寮古道-本山-貂山古道", distanceM = 12_840.0),
        previewPath(1, "玉山主峰線與南橫公路支線縱走行程第三日排雲山莊至塔塔加登山口及東埔山莊的完整紀錄", distanceM = 23_410.0),
        previewPath(2, "合歡山北峰步道", distanceM = 4_060.0, origin = SavedPath.ORIGIN_IMPORT),
        previewPath(3, "2026-12-05_063012", distanceM = 860.0),
        previewPath(4, "大崙頭山打卡"),
        previewPath(5, "新竹火車站-麥當勞", distanceM = 1_920.0),
        previewPath(6, "姜子寮山", distanceM = 6_770.0),
        previewPath(7, "枕頭山", distanceM = 3_150.0),
        previewPath(8, "南子吝步道", kind = PathKind.PLAN),
    )

private fun previewList(
    unreadable: Int = 0,
    query: String = "",
    kind: PathKind = PathKind.TRACK,
    paths: List<PathSummary> = PREVIEW_PATHS,
) = fileListOf(Listing(paths, unreadable), null, kind, ManagerSort.ADDED, query)

@Composable
private fun PreviewScreen(
    list: FileList,
    conditions: RowConditions = RowConditions(),
) {
    JiudgeTheme {
        FileManagerContent(list, "文件／Jiudge", rememberLazyListState(), true, conditions, ListActions(), RowActions(), {}, {})
    }
}

@LightDarkPreview
@Preview(widthDp = 800, heightDp = 360)
@Preview(widthDp = 320, heightDp = 640)
@Preview(fontScale = 2f)
@Composable
private fun FileManagerPreview() = PreviewScreen(previewList(unreadable = 2))

@LightDarkPreview
@Composable
private fun FileManagerNoMatchPreview() = PreviewScreen(previewList(query = "嘉明湖"))

@LightDarkPreview
@Composable
private fun FileManagerEmptyPreview() = PreviewScreen(previewList(kind = PathKind.PLAN, paths = emptyList()))

@LightDarkPreview
@Composable
private fun FileManagerNoAccessPreview() =
    PreviewScreen(fileListOf(null, Messages.Permission.NO_FILE_ACCESS, PathKind.TRACK, ManagerSort.ADDED, ""))

/** 接續錄製中的原檔. */
@LightDarkPreview
@Preview(fontScale = 2f)
@Composable
private fun RecordingSourcePreview() =
    PreviewScreen(
        previewList(),
        RowConditions(recording = RecState.RECORDING, source = PREVIEW_PATHS.first { it.kind == PathKind.TRACK }.file),
    )

@LightDarkPreview
@Preview(fontScale = 2f)
@Composable
private fun MoreMenuPreview() {
    JiudgeTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(
                Modifier.width(240.dp),
            ) { MoreMenuItems(PREVIEW_PATHS.first { it.kind == PathKind.TRACK }, RowConditions(), RowActions()) {} }
        }
    }
}
