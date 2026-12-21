package io.github.nexgus.jiudge.mockup.screens.files

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.components.DISABLED_CONTENT_ALPHA
import io.github.nexgus.jiudge.mockup.components.DangerConfirmDialog
import io.github.nexgus.jiudge.mockup.components.FailureDialog
import io.github.nexgus.jiudge.mockup.components.ImportTag
import io.github.nexgus.jiudge.mockup.components.NameFieldDialog
import io.github.nexgus.jiudge.mockup.components.RecordingTag
import io.github.nexgus.jiudge.mockup.data.PathKind
import io.github.nexgus.jiudge.mockup.data.PathRecord
import io.github.nexgus.jiudge.mockup.data.PathStats
import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.nav.StatsFrom
import io.github.nexgus.jiudge.mockup.nav.StatsTarget
import io.github.nexgus.jiudge.mockup.state.FailureKind
import io.github.nexgus.jiudge.mockup.state.ImportFailure
import io.github.nexgus.jiudge.mockup.state.LocalMock
import io.github.nexgus.jiudge.mockup.state.RecordingPhase
import io.github.nexgus.jiudge.mockup.text.DialogText
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym
import kotlinx.coroutines.delay

/** 讀取 GPX 檔的處理中標示持續的時間 (毫秒). */
private const val READING_MS = 1200L

/** 寬度達此值時為橫式排列: 搜尋列與排序並排, 清單置中. */
private val WIDE_BREAKPOINT = 600.dp

/** 清單置中時的最大寬度. */
private val CONTENT_MAX_WIDTH = 720.dp

/** 高度低於此值時, 資料夾位置與無法讀取的檔案數併入清單, 隨清單捲動. */
private val SHORT_HEIGHT = 520.dp

/**
 * 檔案管理畫面 (PES §11.5).
 *
 * 局部狀態以 rememberSaveable 保存. [args] 供情境指定初始狀態:
 * - "search": 搜尋欄的內容.
 * - "menu": 開啟 "更多" 選單的路線 id.
 * - "dialog": 開啟中的對話框, 見 [FilesDialog].
 * - "text": 名稱對話框預填的名稱 (取代預設).
 * - "dup": 為 "1" 時名稱對話框以名稱重複的狀態開啟.
 * - "unselected": "製作影片" 對話框開啟時未選取的照片, 以逗號分隔的順序 (由 0 起), 或 "all".
 * - "many": 為 "1" 時 "製作影片" 對話框的照片重複為多張, 供檢視捲動.
 * - "hold": 為 "1" 時讀取 GPX 檔的處理中標示不結束.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilesScreen(
    args: Map<String, String>,
) {
    val mock = LocalMock.current
    val state = mock.state

    var query by rememberSaveable { mutableStateOf(args["search"].orEmpty()) }
    var menuId by rememberSaveable { mutableStateOf(args["menu"]) }
    var dialogCode by rememberSaveable { mutableStateOf(args["dialog"].orEmpty()) }
    var dupError by rememberSaveable { mutableStateOf(args["dup"] == "1") }
    var introDone by rememberSaveable { mutableStateOf(false) }
    var argsUsed by rememberSaveable { mutableStateOf(false) }
    val dialog = FilesDialog.parse(dialogCode)

    LaunchedEffect(Unit) {
        if (!introDone && dupError) mock.showMessage(Msg.Common.duplicateName)
        introDone = true
    }

    // 讀取 GPX 檔: 處理中的標示結束後, 依匯入失敗的模擬進入名稱對話框或失敗對話框 (PES 表 6-1).
    LaunchedEffect(dialogCode) {
        if (dialog is FilesDialog.Reading && !(args["hold"] == "1" && !argsUsed && dialogCode == args["dialog"])) {
            delay(READING_MS)
            val f = mock.state.importFailure
            dialogCode =
                if (f != null && f != ImportFailure.WRITE) {
                    FilesDialog.Failure("import:${f.name}").code
                } else {
                    FilesDialog.ImportName(dialog.index).code
                }
        }
    }

    val tabPlans = state.fileTabPlans
    val kind = if (tabPlans) PathKind.PLAN else PathKind.TRACK
    val sortByActivity = state.fileSortByActivity
    val allOfKind = state.paths.filter { it.kind == kind }
    val shown =
        allOfKind
            .filter { query.isEmpty() || it.name.contains(query, ignoreCase = true) }
            .sortedByDescending { if (sortByActivity) it.activityAt else it.addedAt }
    val reading = dialog is FilesDialog.Reading

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= WIDE_BREAKPOINT
            val shortScreen = maxHeight < SHORT_HEIGHT
            Column(Modifier.fillMaxSize()) {
                TopAppBar(
                    title = { Text(Labels.Files.TITLE, style = Jiudge.type.appBarTitle) },
                    navigationIcon = {
                        IconButton(onClick = { mock.back() }) {
                            JIcon(Sym.CLOSE, Labels.A11y.CLOSE)
                        }
                    },
                    actions = {
                        TextButton(onClick = { dialogCode = FilesDialog.Picker.code }, enabled = !reading) {
                            JIcon(Sym.FILE_OPEN, null, small = true)
                            Spacer(Modifier.width(8.dp))
                            Text(Labels.Files.IMPORT_GPX, style = Jiudge.type.button)
                        }
                    },
                    expandedHeight = if (shortScreen) 48.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(Modifier.widthIn(max = CONTENT_MAX_WIDTH).fillMaxSize()) {
                        if (!shortScreen) InfoLines(state.unreadableFileCount)
                        ControlRow(
                            wide = wide,
                            query = query,
                            onQuery = { query = it },
                            sortByActivity = sortByActivity,
                            onSort = { v -> mock.update { it.copy(fileSortByActivity = v) } },
                        )
                        PrimaryTabRow(selectedTabIndex = if (tabPlans) 1 else 0, containerColor = MaterialTheme.colorScheme.surface) {
                            Tab(
                                selected = !tabPlans,
                                onClick = { mock.update { it.copy(fileTabPlans = false) } },
                                text = { Text("${Labels.Files.TAB_TRACKS} ${state.count(PathKind.TRACK)}", style = Jiudge.type.button) },
                            )
                            Tab(
                                selected = tabPlans,
                                onClick = { mock.update { it.copy(fileTabPlans = true) } },
                                text = { Text("${Labels.Files.TAB_PLANS} ${state.count(PathKind.PLAN)}", style = Jiudge.type.button) },
                            )
                        }
                        val bottom = WindowInsets.navigationBars.asPaddingValuesBottom()
                        val menuIndex = shown.indexOfFirst { it.id == args["menu"] }.coerceAtLeast(0) + (if (shortScreen) 1 else 0)
                        val listState = rememberLazyListState(initialFirstVisibleItemIndex = menuIndex)
                        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(bottom = bottom)) {
                            if (shortScreen) item { InfoLines(state.unreadableFileCount) }
                            if (shown.isEmpty()) {
                                item {
                                    EmptyNote(
                                        when {
                                            allOfKind.isEmpty() -> if (tabPlans) Msg.Manage.NO_PLANS else Msg.Manage.NO_TRACKS
                                            else -> Msg.Manage.NO_MATCH
                                        },
                                    )
                                }
                            }
                            items(shown, key = { it.id }) { p ->
                                PathRow(
                                    path = p,
                                    showActivity = sortByActivity,
                                    recordingNow = p.id == state.continuingId,
                                    menuOpen = menuId == p.id,
                                    onOpen = { mock.openPath(p.id) },
                                    onMore = { menuId = p.id },
                                    onDismissMenu = { menuId = null },
                                    onAction = { action ->
                                        menuId = null
                                        when (action) {
                                            MenuAction.STATS ->
                                                mock.navigate(Screen.Stats(StatsTarget.Saved(p.id), StatsFrom.FILES))
                                            MenuAction.CONTINUE -> mock.confirmContinueRecording(p.id)
                                            MenuAction.RENAME -> {
                                                dupError = false
                                                dialogCode = FilesDialog.Rename(p.id).code
                                            }
                                            MenuAction.EXPORT_GPX ->
                                                if (mock.state.failing(FailureKind.EXPORT)) {
                                                    dialogCode = FilesDialog.Failure("export").code
                                                } else {
                                                    mock.showMessage(Msg.Export.exported(mock.exportLocation(p.name, "gpx")))
                                                }
                                            MenuAction.SHARE_GPX ->
                                                dialogCode =
                                                    if (mock.state.failing(FailureKind.EXPORT)) {
                                                        FilesDialog.Failure("export").code
                                                    } else {
                                                        FilesDialog.Share.code
                                                    }
                                            MenuAction.SAVE_IMAGE ->
                                                if (mock.state.failing(FailureKind.EXPORT)) {
                                                    dialogCode = FilesDialog.Failure("export").code
                                                } else {
                                                    mock.showMessage(
                                                        Msg.Export.exported(mock.exportLocation(p.name, "png"), withShare = true),
                                                    ) { dialogCode = FilesDialog.Share.code }
                                                }
                                            MenuAction.MAKE_VIDEO ->
                                                if (p.photos.isEmpty()) mock.startVideo(p.id) else dialogCode = FilesDialog.VideoPhotos(p.id).code
                                            MenuAction.DELETE -> dialogCode = FilesDialog.Delete(p.id).code
                                        }
                                    },
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
            if (reading) ReadingOverlay()
            if (dialog is FilesDialog.VideoPhotos) {
                val own = state.path(dialog.id)?.photos.orEmpty().sortedBy { it.time }
                val photos = if (args["many"] == "1") (0 until 5).flatMap { n -> own.map { it.copy(id = "${it.id}-$n", time = it.time + n * 60_000L) } }.sortedBy { it.time } else own
                VideoPhotosView(
                    photos = photos,
                    initiallyUnselected =
                        when (val u = args["unselected"].takeUnless { argsUsed }) {
                            null -> emptySet()
                            "all" -> photos.map { it.id }.toSet()
                            else -> u.split(',').mapNotNull { photos.getOrNull(it.toInt())?.id }.toSet()
                        },
                    onStart = {
                        argsUsed = true
                        dialogCode = ""
                        mock.startVideo(dialog.id)
                    },
                    onCancel = {
                        argsUsed = true
                        dialogCode = ""
                    },
                )
            }
        }
    }

    FilesDialogs(
        dialog = dialog,
        presetText = if (!argsUsed && dialogCode == args["dialog"]) args["text"] else null,
        dupError = dupError,
        onDupError = { dupError = it },
        onDialog = { dialogCode = it.code },
        onClose = {
            dupError = false
            argsUsed = true
            dialogCode = ""
        },
    )
}

/** 檔案管理畫面的對話框. [code] 供 rememberSaveable 保存. */
private sealed interface FilesDialog {
    val code: String

    data object None : FilesDialog {
        override val code = ""
    }

    data object Picker : FilesDialog {
        override val code = "picker"
    }

    data object Share : FilesDialog {
        override val code = "share"
    }

    data class Rename(val id: String) : FilesDialog {
        override val code get() = "rename:$id"
    }

    data class Delete(val id: String) : FilesDialog {
        override val code get() = "delete:$id"
    }

    /** "製作影片" 對話框, 由 [VideoPhotosView] 顯示. */
    data class VideoPhotos(val id: String) : FilesDialog {
        override val code get() = "video:$id"
    }

    data class Reading(val index: Int) : FilesDialog {
        override val code get() = "reading:$index"
    }

    data class ImportName(val index: Int) : FilesDialog {
        override val code get() = "name:$index"
    }

    data class Failure(val what: String) : FilesDialog {
        override val code get() = "fail:$what"
    }

    companion object {
        fun parse(code: String): FilesDialog {
            val head = code.substringBefore(':')
            val rest = code.substringAfter(':', "")
            return when (head) {
                "picker" -> Picker
                "share" -> Share
                "rename" -> Rename(rest)
                "delete" -> Delete(rest)
                "video" -> VideoPhotos(rest)
                "reading" -> Reading(rest.toIntOrNull() ?: 0)
                "name" -> ImportName(rest.toIntOrNull() ?: 0)
                "fail" -> Failure(rest)
                else -> None
            }
        }
    }
}

private enum class MenuAction { STATS, CONTINUE, RENAME, EXPORT_GPX, SHARE_GPX, SAVE_IMAGE, MAKE_VIDEO, DELETE }

@Composable
private fun WindowInsets.asPaddingValuesBottom(): Dp =
    with(androidx.compose.ui.platform.LocalDensity.current) { getBottom(this).toDp() }

/** 資料夾位置與無法讀取的檔案數 (PES §6.1, §6.5, 表 2-3 的警示圖示加文字). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InfoLines(unreadable: Int) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            JIcon(Sym.FOLDER, null, small = true, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Text(Msg.Manage.FILE_LOCATION, style = Jiudge.type.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (unreadable > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                JIcon(Sym.WARNING, null, small = true, tint = Jiudge.ext.warning)
                Spacer(Modifier.width(6.dp))
                Text(Msg.Manage.unreadable(unreadable), style = Jiudge.type.secondary, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/** 搜尋欄與排序的選擇; 橫式時並排成一列. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ControlRow(
    wide: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    sortByActivity: Boolean,
    onSort: (Boolean) -> Unit,
) {
    val search: @Composable (Modifier) -> Unit = { m ->
        SearchBar(
            inputField = {
                SearchBarDefaults.InputField(
                    query = query,
                    onQueryChange = onQuery,
                    onSearch = {},
                    expanded = false,
                    onExpandedChange = {},
                    placeholder = { Text(Msg.Manage.SEARCH_HINT) },
                    leadingIcon = { JIcon(Sym.SEARCH, null) },
                    trailingIcon =
                        if (query.isNotEmpty()) {
                            { IconButton(onClick = { onQuery("") }) { JIcon(Sym.CLOSE, Labels.A11y.CLOSE) } }
                        } else {
                            null
                        },
                )
            },
            expanded = false,
            onExpandedChange = {},
            modifier = m,
            windowInsets = WindowInsets(0, 0, 0, 0),
        ) {}
    }
    val sort: @Composable (Modifier) -> Unit = { m ->
        Row(m, verticalAlignment = Alignment.CenterVertically) {
            JIcon(Sym.SORT, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                SegmentedButton(
                    selected = !sortByActivity,
                    onClick = { onSort(false) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) { Text(Msg.Manage.SORT_BY_ADDED, style = Jiudge.type.button) }
                SegmentedButton(
                    selected = sortByActivity,
                    onClick = { onSort(true) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) { Text(Msg.Manage.SORT_BY_ACTIVITY, style = Jiudge.type.button) }
            }
        }
    }
    if (wide) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            search(Modifier.weight(1f))
            sort(Modifier.weight(1f))
        }
    } else {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            search(Modifier.fillMaxWidth())
            sort(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun EmptyNote(text: String) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 48.dp), contentAlignment = Alignment.Center) {
        Text(text, style = Jiudge.type.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 清單的一列 (PES §11.5): 名稱, 日期, 距離, "匯入" 與 "錄製中" 標籤, "更多" 鍵與選單. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PathRow(
    path: PathRecord,
    showActivity: Boolean,
    recordingNow: Boolean,
    menuOpen: Boolean,
    onOpen: () -> Unit,
    onMore: () -> Unit,
    onDismissMenu: () -> Unit,
    onAction: (MenuAction) -> Unit,
) {
    val mock = LocalMock.current
    val distance = remember(path.id) { Format.distance(PathStats.of(path, true).distanceM) }
    ListItem(
        modifier = Modifier.clickable(onClick = onOpen),
        headlineContent = { Text(path.name, style = Jiudge.type.body, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val mid = Modifier.align(Alignment.CenterVertically)
                Text(Format.date(if (showActivity) path.activityAt else path.addedAt), style = Jiudge.type.secondary, modifier = mid)
                Text(distance, style = Jiudge.type.secondary, modifier = mid)
                if (path.imported) ImportTag(mid)
                if (recordingNow) RecordingTag(mid)
            }
        },
        trailingContent = {
            Box {
                IconButton(onClick = onMore) { JIcon(Sym.MORE_VERT, Labels.A11y.MORE) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = onDismissMenu) {
                    val s = mock.state
                    item(Labels.Files.MENU_STATS, Sym.ELEVATION) { onAction(MenuAction.STATS) }
                    if (path.kind == PathKind.TRACK && s.recording == RecordingPhase.IDLE) {
                        item(Labels.Files.MENU_CONTINUE, Sym.FIBER_MANUAL_RECORD, tint = Jiudge.ext.record, filled = true) {
                            onAction(MenuAction.CONTINUE)
                        }
                    }
                    item(Labels.Files.MENU_RENAME, Sym.DRIVE_FILE_RENAME_OUTLINE, enabled = !recordingNow) { onAction(MenuAction.RENAME) }
                    item(Labels.Files.MENU_EXPORT_GPX, Sym.DOWNLOAD) { onAction(MenuAction.EXPORT_GPX) }
                    item(Labels.Files.MENU_SHARE_GPX, Sym.SHARE) { onAction(MenuAction.SHARE_GPX) }
                    item(Labels.Files.MENU_SAVE_IMAGE, Sym.IMAGE) { onAction(MenuAction.SAVE_IMAGE) }
                    if (path.kind == PathKind.TRACK) {
                        item(Labels.Files.MENU_MAKE_VIDEO, Sym.MOVIE, enabled = !s.videoMaking) { onAction(MenuAction.MAKE_VIDEO) }
                    }
                    item(Labels.Files.MENU_DELETE, Sym.DELETE, enabled = !recordingNow, danger = true) { onAction(MenuAction.DELETE) }
                }
            }
        },
    )
}

/** "更多" 選單的一項: 前置圖示加文字; 危險操作以錯誤色顯示圖示與文字 (UX §4.2). */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.item(
    label: String,
    icon: Sym,
    enabled: Boolean = true,
    danger: Boolean = false,
    tint: androidx.compose.ui.graphics.Color? = null,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else DISABLED_CONTENT_ALPHA
    val color = (if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface).copy(alpha = alpha)
    val iconColor =
        (tint ?: if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = alpha)
    DropdownMenuItem(
        text = { Text(label, style = Jiudge.type.body, color = color) },
        leadingIcon = { JIcon(icon, null, filled = filled, tint = iconColor) },
        enabled = enabled,
        onClick = onClick,
    )
}

/** 讀取 GPX 檔期間的處理中標示 (UX §4.6); 蓋住畫面, 期間按鍵不可操作. */
@Composable
private fun ReadingOverlay() {
    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.large,
            shadowElevation = 6.dp,
        ) {
            CircularProgressIndicator(Modifier.padding(24.dp))
        }
    }
}

/** 依 [dialog] 顯示對話框. */
@Composable
private fun FilesDialogs(
    dialog: FilesDialog,
    presetText: String?,
    dupError: Boolean,
    onDupError: (Boolean) -> Unit,
    onDialog: (FilesDialog) -> Unit,
    onClose: () -> Unit,
) {
    val mock = LocalMock.current
    when (dialog) {
        FilesDialog.None, is FilesDialog.Reading, is FilesDialog.VideoPhotos -> Unit
        FilesDialog.Share -> ShareSheetSimDialog(onDismiss = onClose)
        FilesDialog.Picker ->
            AlertDialog(
                onDismissRequest = onClose,
                title = { Text(FilesText.PICKER_TITLE, style = Jiudge.type.dialogTitle) },
                text = {
                    Column {
                        SampleData.importableGpx.forEachIndexed { i, g ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onDialog(FilesDialog.Reading(i)) }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                JIcon(Sym.FILE_OPEN, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(16.dp))
                                Text(g.fileName, style = Jiudge.type.body)
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = onClose) { Text(FilesText.CANCEL, style = Jiudge.type.button) } },
            )
        is FilesDialog.Rename -> {
            val p = mock.state.path(dialog.id)
            if (p == null) {
                onClose()
            } else {
                NameFieldDialog(
                    text = Msg.Manage.renameDialog,
                    initialName = presetText ?: p.name,
                    key = "rename-${p.id}",
                    isError = dupError,
                    onDismiss = onClose,
                    onConfirm = { name ->
                        when {
                            mock.state.isDuplicateName(name, p.id) -> {
                                onDupError(true)
                                mock.showMessage(Msg.Common.duplicateName)
                            }
                            mock.state.failing(FailureKind.RENAME) -> onDialog(FilesDialog.Failure("rename"))
                            else -> {
                                mock.update { it.copy(renamedPaths = it.renamedPaths + (p.id to name)) }
                                onClose()
                                mock.showMessage(Msg.Manage.renamed(name))
                            }
                        }
                    },
                )
            }
        }
        is FilesDialog.Delete -> {
            val p = mock.state.path(dialog.id)
            if (p == null) {
                onClose()
            } else {
                DangerConfirmDialog(
                    text = Msg.Manage.deleteConfirm(p.name, opened = p.id in mock.state.openedPathIds, hasPhotos = p.photos.isNotEmpty()),
                    onDismiss = onClose,
                    onConfirm = {
                        if (mock.state.failing(FailureKind.DELETE)) {
                            onDialog(FilesDialog.Failure("delete"))
                        } else {
                            mock.update {
                                it.copy(
                                    deletedPathIds = it.deletedPathIds + p.id,
                                    openedPathIds = it.openedPathIds - p.id,
                                    guidance = if (it.guidanceTarget == p.id) io.github.nexgus.jiudge.mockup.state.GuidancePhase.NONE else it.guidance,
                                    guidanceTarget = if (it.guidanceTarget == p.id) null else it.guidanceTarget,
                                )
                            }
                            onClose()
                            mock.showMessage(Msg.Manage.deleted(p.name))
                        }
                    },
                )
            }
        }
        is FilesDialog.ImportName -> {
            val g = SampleData.importableGpx.getOrNull(dialog.index)
            if (g == null) {
                onClose()
            } else {
                NameFieldDialog(
                    text = Msg.Import.nameDialog,
                    initialName = presetText ?: (g.gpxName ?: g.fileName.substringBeforeLast('.')),
                    key = "import-${dialog.index}",
                    isError = dupError,
                    onDismiss = onClose,
                    onConfirm = { name ->
                        when {
                            mock.state.isDuplicateName(name) -> {
                                onDupError(true)
                                mock.showMessage(Msg.Common.duplicateName)
                            }
                            mock.state.importFailure == ImportFailure.WRITE -> onDialog(FilesDialog.Failure("import:${ImportFailure.WRITE.name}"))
                            else -> {
                                onClose()
                                mock.addImported(g.record, name)
                            }
                        }
                    },
                )
            }
        }
        is FilesDialog.Failure -> FailureDialog(failureText(dialog.what), onDismiss = onClose)
    }
}

/** 失敗對話框的文字. [what] 為 "rename", "delete", "export" 或 "import:<ImportFailure 名稱>". PES 未規定原因, 以範例代入. */
private fun failureText(what: String): DialogText =
    when (what) {
        "rename" -> Msg.Manage.renameFailed(Labels.SampleReason.STORAGE_FULL)
        "delete" -> Msg.Manage.deleteFailed(Labels.SampleReason.FILE_DAMAGED)
        "export" -> Msg.Export.failed(Labels.SampleReason.STORAGE_FULL)
        else ->
            Msg.Import.failed(
                when (what.substringAfter("import:")) {
                    ImportFailure.TOO_LARGE.name -> Msg.Import.Reason.TOO_LARGE
                    ImportFailure.INVALID.name -> Msg.Import.Reason.INVALID
                    ImportFailure.TOO_FEW_POINTS.name -> Msg.Import.Reason.TOO_FEW_POINTS
                    ImportFailure.UNREADABLE.name -> Msg.Import.Reason.UNREADABLE
                    else -> Labels.SampleReason.STORAGE_FULL
                },
            )
    }
