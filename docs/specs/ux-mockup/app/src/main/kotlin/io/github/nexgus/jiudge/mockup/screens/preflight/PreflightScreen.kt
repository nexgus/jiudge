package io.github.nexgus.jiudge.mockup.screens.preflight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.flows.GlobalDialog
import io.github.nexgus.jiudge.mockup.flows.MapUpdateSample
import io.github.nexgus.jiudge.mockup.flows.PermissionItem
import io.github.nexgus.jiudge.mockup.flows.mapUpdateProgressText
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.scene.Scene
import io.github.nexgus.jiudge.mockup.state.LocalMock
import io.github.nexgus.jiudge.mockup.state.LocationPermission
import io.github.nexgus.jiudge.mockup.state.MapUpdateCheck
import io.github.nexgus.jiudge.mockup.state.MapUpdateProgress
import io.github.nexgus.jiudge.mockup.state.MockController
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull

private val allDone: (MockState) -> MockState = { it.copy(mapUpdateCheck = MapUpdateCheck.ALL_LATEST) }

private val nothingDone: (MockState) -> MockState = {
    it.copy(
        fileAccess = false,
        locationPermission = LocationPermission.DENIED,
        backgroundLocation = false,
        notifications = false,
        batteryUnrestricted = false,
        locationService = false,
    )
}

private fun preflightScene(
    id: String,
    title: String,
    state: (MockState) -> MockState,
) = Scene("preflight-$id", title, listOf(Screen.Map, Screen.Preflight), state = state)

/**
 * 狀態檢查畫面的情境清單. 代號一律以 "preflight-" 開頭; 由本檔維護, 登錄處 (scene/SceneRegistry.kt) 自動彙整.
 */
val preflightScenes: List<Scene> =
    listOf(
        preflightScene("all-done", "狀態檢查: 全部完成, 地圖已是最新版", allDone),
        preflightScene("required-done", "狀態檢查: 必要項目完成, 通知與電池用量限制未完成, 地圖有新版") {
            it.copy(notifications = false, batteryUnrestricted = false)
        },
        preflightScene("none-done", "狀態檢查: 全部未完成", nothingDone),
        preflightScene("approximate", "狀態檢查: 只允許概略位置, 背景定位的 \"允許\" 停用") {
            it.copy(locationPermission = LocationPermission.APPROXIMATE, backgroundLocation = false)
        },
        preflightScene("location-service-off", "狀態檢查: 手機的定位功能已關閉") { it.copy(locationService = false) },
        preflightScene("legacy-android", "狀態檢查: Android 9 以下, 精確定位未允許, 背景定位不顯示按鍵") {
            nothingDone(it).copy(legacyAndroid = true, locationService = true)
        },
        preflightScene("legacy-android-approximate", "狀態檢查: Android 9 以下, 只允許概略位置") {
            it.copy(legacyAndroid = true, locationPermission = LocationPermission.APPROXIMATE, backgroundLocation = false)
        },
        preflightScene("legacy-android-done", "狀態檢查: Android 9 以下, 必要項目完成", allDone),
        preflightScene("map-version-unknown", "狀態檢查: 地圖版本無法確認") {
            it.copy(mapUpdateCheck = MapUpdateCheck.UNKNOWN_ONLY)
        },
        preflightScene("map-version-unreadable", "狀態檢查: 讀不到地圖版本") { it.copy(mapVersionReadable = false) },
        preflightScene("map-updating", "狀態檢查: 地圖更新下載中") { it.copy(mapUpdateProgress = MapUpdateProgress.DOWNLOADING) },
        preflightScene("map-update-ready", "狀態檢查: 新版地圖已下載完成") { it.copy(mapUpdateProgress = MapUpdateProgress.READY_TO_APPLY) },
        preflightScene("denied-forever", "狀態檢查: 全部未完成, 權限被拒且系統不再詢問") {
            nothingDone(it).copy(permissionsDeniedForever = true)
        },
    )

/** 項目的標記: 對應 UX 表 2-1 的圖示與顏色. */
private enum class Mark { DONE, ERROR, WARNING, NEW_VERSION, NONE }

private class CheckItem(
    val name: String,
    val status: String,
    val mark: Mark,
    val markDescription: String? = null,
    val button: String? = null,
    val buttonEnabled: Boolean = true,
    /** 更新進行中的百分比. */
    val percent: Int? = null,
    val onButton: () -> Unit = {},
)

/**
 * 狀態檢查畫面 (PES §11.8, 表 11-8).
 *
 * 排列: 頂端為小型應用程式列 (關閉鍵與標題), 其下為必要項目是否完成的狀態區塊 (皆完成時才出現),
 * 再下為清單, 每列為狀態圖示, 項目名稱, 目前狀態與列尾按鍵. 必要項目在前, 建議項目其次, 地圖版本最後,
 * 各組以分組標題區分; 高度不足時先隱藏分組標題. 橫式時清單置中, 寬度至多 640 dp.
 *
 * @param args 情境指定的局部狀態參數; 一般為空.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreflightScreen(
    args: Map<String, String>,
) {
    val mock = LocalMock.current
    val s = mock.state
    val preciseOk = s.locationPermission == LocationPermission.GRANTED
    val backgroundOk = if (s.legacyAndroid) preciseOk else s.backgroundLocation
    val requiredDone = s.fileAccess && preciseOk && backgroundOk && s.locationService

    val required =
        listOf(
            CheckItem(
                name = Msg.Preflight.ITEM_FILE_ACCESS,
                status = if (s.fileAccess) Msg.Preflight.ALLOWED else Msg.Preflight.NOT_ALLOWED,
                mark = if (s.fileAccess) Mark.DONE else Mark.ERROR,
                button = if (s.fileAccess) null else Msg.Preflight.BTN_ALLOW,
                onButton = { mock.requestPermission(PermissionItem.FILE_ACCESS) },
            ),
            CheckItem(
                name = Msg.Preflight.ITEM_PRECISE_LOCATION,
                status = preciseStatus(s.locationPermission),
                mark = if (preciseOk) Mark.DONE else Mark.ERROR,
                button = if (preciseOk) null else Msg.Preflight.BTN_ALLOW,
                onButton = { mock.requestPermission(PermissionItem.PRECISE_LOCATION) },
            ),
            if (s.legacyAndroid) {
                CheckItem(
                    name = Msg.Preflight.ITEM_BACKGROUND_LOCATION,
                    status = preciseStatus(s.locationPermission),
                    mark = if (preciseOk) Mark.DONE else Mark.ERROR,
                )
            } else {
                CheckItem(
                    name = Msg.Preflight.ITEM_BACKGROUND_LOCATION,
                    status = if (s.backgroundLocation) Msg.Preflight.ALLOWED else Msg.Preflight.NOT_ALLOWED,
                    mark = if (s.backgroundLocation) Mark.DONE else Mark.ERROR,
                    button = if (s.backgroundLocation) null else Msg.Preflight.BTN_ALLOW,
                    buttonEnabled = preciseOk,
                    onButton = { mock.requestPermission(PermissionItem.BACKGROUND_LOCATION) },
                )
            },
            CheckItem(
                name = Msg.Preflight.ITEM_LOCATION_SERVICE,
                status = if (s.locationService) Msg.Preflight.ON else Msg.Preflight.OFF,
                mark = if (s.locationService) Mark.DONE else Mark.ERROR,
                button = if (s.locationService) null else Msg.Preflight.BTN_TURN_ON,
                onButton = { mock.requestPermission(PermissionItem.LOCATION_SERVICE) },
            ),
        )
    val recommended =
        listOf(
            CheckItem(
                name = Msg.Preflight.ITEM_NOTIFICATIONS,
                status = if (s.notifications) Msg.Preflight.ALLOWED else Msg.Preflight.NOT_ALLOWED,
                mark = if (s.notifications) Mark.DONE else Mark.WARNING,
                button = if (s.notifications) null else Msg.Preflight.BTN_ALLOW,
                onButton = { mock.requestPermission(PermissionItem.NOTIFICATIONS) },
            ),
            CheckItem(
                name = Msg.Preflight.ITEM_BATTERY,
                status = if (s.batteryUnrestricted) Msg.Preflight.UNRESTRICTED else Msg.Preflight.RESTRICTED,
                mark = if (s.batteryUnrestricted) Mark.DONE else Mark.WARNING,
                button = if (s.batteryUnrestricted) null else Msg.Preflight.BTN_UNRESTRICT,
                onButton = { mock.requestPermission(PermissionItem.BATTERY) },
            ),
        )
    val map =
        listOf(
            mapVersionItem(mock),
        )

    // 更新開始時捲動到底, 使最後一列的進度完整顯示. 該列加入進度後變高, 因此依捲動範圍的改變繼續捲動.
    val scroll = rememberScrollState()
    var shownProgress by rememberSaveable { mutableStateOf(s.mapUpdateProgress) }
    LaunchedEffect(s.mapUpdateProgress) {
        val hasStarted = s.mapUpdateProgress == MapUpdateProgress.DOWNLOADING && shownProgress != MapUpdateProgress.DOWNLOADING
        shownProgress = s.mapUpdateProgress
        if (hasStarted) withTimeoutOrNull(1_000) { snapshotFlow { scroll.maxValue }.collectLatest { scroll.animateScrollTo(it) } }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 500.dp
            Column(Modifier.fillMaxSize()) {
                TopAppBar(
                    title = { Text(Msg.Preflight.TITLE, style = Jiudge.type.appBarTitle) },
                    navigationIcon = {
                        IconButton(onClick = { mock.backToMap() }) {
                            JIcon(Sym.CLOSE, contentDescription = Labels.A11y.CLOSE)
                        }
                    },
                )
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .verticalScroll(scroll)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                            .padding(bottom = 16.dp),
                    ) {
                        if (requiredDone) RequiredDoneBlock()
                        Group(PreflightGroups.GROUP_REQUIRED, required, showHeader = !compact)
                        Group(PreflightGroups.GROUP_RECOMMENDED, recommended, showHeader = !compact)
                        Group(PreflightGroups.GROUP_MAP, map, showHeader = !compact)
                    }
                }
            }
        }
    }
}

private fun preciseStatus(p: LocationPermission): String =
    when (p) {
        LocationPermission.GRANTED -> Msg.Preflight.ALLOWED
        LocationPermission.APPROXIMATE -> Msg.Preflight.APPROXIMATE_ONLY
        LocationPermission.DENIED -> Msg.Preflight.NOT_ALLOWED
    }

/** 地圖版本一列, 隨更新的階段改變內容與按鍵 (PES §11.8). */
private fun mapVersionItem(mock: MockController): CheckItem {
    val s = mock.state
    return when (s.mapUpdateProgress) {
        MapUpdateProgress.DOWNLOADING ->
            CheckItem(
                name = Msg.Preflight.ITEM_MAP_VERSION,
                status = mapUpdateProgressText(s),
                mark = Mark.NONE,
                button = Msg.Preflight.BTN_CANCEL_UPDATE,
                percent = s.mapUpdatePercent,
                onButton = { mock.cancelMapUpdate() },
            )
        MapUpdateProgress.READY_TO_APPLY ->
            CheckItem(
                name = Msg.Preflight.ITEM_MAP_VERSION,
                status = Msg.MapUpdate.READY_NOT_APPLIED,
                mark = Mark.NEW_VERSION,
                markDescription = "有新版",
                button = Msg.MapUpdate.APPLY,
                onButton = { mock.applyMapUpdate() },
            )
        MapUpdateProgress.NONE ->
            CheckItem(
                name = Msg.Preflight.ITEM_MAP_VERSION,
                status =
                    if (s.mapVersionReadable) {
                        Msg.MapUpdate.currentVersion(MapUpdateSample.CURRENT_VERSION)
                    } else {
                        Msg.MapUpdate.CURRENT_VERSION_UNREADABLE
                    },
                mark = mapMark(s),
                markDescription = if (mapMark(s) == Mark.NEW_VERSION) "有新版" else null,
                button = Msg.Preflight.BTN_CHECK_UPDATE,
                onButton = { mock.showDialog(GlobalDialog.MapUpdate) },
            )
    }
}

private fun mapMark(s: MockState): Mark =
    when {
        !s.mapVersionReadable || !s.mapVersionChecked -> Mark.NONE
        s.mapUpdateCheck == MapUpdateCheck.ALL_LATEST -> Mark.DONE
        s.mapUpdateCheck == MapUpdateCheck.UNKNOWN_ONLY || s.mapUpdateCheck == MapUpdateCheck.CHECK_FAILED -> Mark.NONE
        else -> Mark.NEW_VERSION
    }

@Composable
private fun RequiredDoneBlock() {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JIcon(Sym.CHECK_CIRCLE, contentDescription = null, filled = true, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(Msg.Preflight.REQUIRED_DONE, style = Jiudge.type.body, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun Group(
    title: String,
    items: List<CheckItem>,
    showHeader: Boolean,
) {
    if (showHeader) {
        Text(
            title,
            style = Jiudge.type.button,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        )
    } else {
        Spacer(Modifier.size(4.dp))
    }
    items.forEach { ItemRow(it) }
}

@Composable
private fun ItemRow(item: CheckItem) {
    val color = markColor(item.mark)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val sym = markSym(item.mark)
        if (sym != null) {
            JIcon(sym, contentDescription = item.markDescription, filled = true, tint = color)
        } else {
            Spacer(Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(item.name, style = Jiudge.type.body, color = MaterialTheme.colorScheme.onSurface)
            Text(item.status, style = Jiudge.type.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant)
            item.percent?.let { percent ->
                LinearProgressIndicator({ percent / 100f }, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp))
            }
        }
        if (item.button != null) {
            OutlinedButton(onClick = item.onButton, enabled = item.buttonEnabled, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(item.button, style = Jiudge.type.button)
            }
        }
    }
}

@Composable
private fun markColor(mark: Mark): Color =
    when (mark) {
        Mark.DONE -> MaterialTheme.colorScheme.primary
        Mark.ERROR -> MaterialTheme.colorScheme.error
        Mark.WARNING -> Jiudge.ext.warning
        Mark.NEW_VERSION -> MaterialTheme.colorScheme.tertiary
        Mark.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

private fun markSym(mark: Mark): Sym? =
    when (mark) {
        Mark.DONE -> Sym.CHECK_CIRCLE
        Mark.ERROR -> Sym.ERROR
        Mark.WARNING -> Sym.WARNING
        Mark.NEW_VERSION -> Sym.NEW_RELEASES
        Mark.NONE -> null
    }
