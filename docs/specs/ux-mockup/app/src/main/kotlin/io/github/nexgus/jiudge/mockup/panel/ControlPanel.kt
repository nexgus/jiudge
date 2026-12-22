package io.github.nexgus.jiudge.mockup.panel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.nav.StatsFrom
import io.github.nexgus.jiudge.mockup.nav.StatsTarget
import io.github.nexgus.jiudge.mockup.scene.SceneRegistry
import io.github.nexgus.jiudge.mockup.screens.photo.samplePhotoGroup
import io.github.nexgus.jiudge.mockup.state.Dataset
import io.github.nexgus.jiudge.mockup.state.DownloadFailure
import io.github.nexgus.jiudge.mockup.state.DownloadPhase
import io.github.nexgus.jiudge.mockup.state.FailureKind
import io.github.nexgus.jiudge.mockup.state.FixSource
import io.github.nexgus.jiudge.mockup.state.GuidancePhase
import io.github.nexgus.jiudge.mockup.state.ImportFailure
import io.github.nexgus.jiudge.mockup.state.LocationPermission
import io.github.nexgus.jiudge.mockup.state.MapUpdateCheck
import io.github.nexgus.jiudge.mockup.state.MapUpdateProgress
import io.github.nexgus.jiudge.mockup.state.MockController
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.state.PlaceIndexState
import io.github.nexgus.jiudge.mockup.state.RecordingPhase
import io.github.nexgus.jiudge.mockup.state.RouteFailure
import io.github.nexgus.jiudge.mockup.state.ThemeMode
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg
import kotlin.math.roundToInt

private val PERCENTS = listOf(0, 15, 42, 75, 100)

/**
 * 狀態面板 (UX 技能 H.5): 切換空殼中由產品狀態造成的情形. 不是產品畫面.
 * 收合時只剩畫面右緣中央的把手 (可上下拖曳); 啟動參數 `--ez panel false` 時連把手也不顯示.
 */
@Composable
fun ControlPanelOverlay(mock: MockController) {
    if (!mock.panelEnabled) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxH = maxHeight
        if (mock.panelOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(PanelColors.scrim)
                    .clickable { mock.panelOpen = false },
            )
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .width(min(380.dp, maxWidth * 0.92f))
                    .fillMaxHeight()
                    .hazardStripes()
                    .padding(6.dp)
                    .background(PanelColors.background),
            ) {
                PanelContent(mock)
            }
        } else {
            val density = LocalDensity.current
            val handleH = 72.dp
            val travel = with(density) { (maxH - handleH).toPx() }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, (travel * mock.handleFraction).roundToInt()) }
                    .size(width = 22.dp, height = handleH)
                    .hazardStripes(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))
                    .pointerInput(travel) {
                        detectVerticalDragGestures { _, dy ->
                            if (travel > 0) mock.handleFraction = (mock.handleFraction + dy / travel).coerceIn(0f, 1f)
                        }
                    }.clickable { mock.panelOpen = true },
            )
        }
    }
}

/** 黑黃斜紋, 標示非產品畫面. */
private fun Modifier.hazardStripes(shape: RoundedCornerShape = RoundedCornerShape(0.dp)): Modifier =
    this
        .border(BorderStroke(1.dp, PanelColors.stripeDark), shape)
        .clipToBounds()
        .drawBehind {
            drawRect(PanelColors.stripeLight)
            val step = 12.dp.toPx()
            var x = -size.height
            while (x < size.width) {
                drawLine(PanelColors.stripeDark, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = step / 2)
                x += step
            }
        }

@Composable
private fun PanelContent(mock: MockController) {
    val s = mock.state
    val set: ((MockState) -> MockState) -> Unit = { f -> mock.update(f) }
    Column(
        Modifier
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "空殼控制 (非產品畫面)",
                color = PanelColors.text,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.weight(1f),
            )
            ActionButton("收合") { mock.panelOpen = false }
        }
        Text("本面板不屬於 Jiudge, 只用於切換空殼中的產品狀態.", color = PanelColors.textDim, fontSize = 12.sp)

        Section("情境", initiallyOpen = true) {
            SceneRegistry.all.forEach { sc ->
                Text(
                    "${sc.id}  ${sc.title}",
                    color = PanelColors.text,
                    fontSize = 13.sp,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                mock.applyScene(sc)
                                mock.panelOpen = false
                            }.padding(vertical = 6.dp),
                )
            }
        }

        Section("跳到畫面") {
            FlowChips {
                ActionButton("下載畫面") { mock.resetStack(listOf(Screen.Download)) }
                ActionButton("地圖畫面") { mock.resetStack(listOf(Screen.Map)) }
                ActionButton("檔案管理畫面") { mock.resetStack(listOf(Screen.Map, Screen.Files)) }
                ActionButton("統計畫面") {
                    mock.resetStack(
                        listOf(Screen.Map, Screen.Files, Screen.Stats(StatsTarget.Saved(SampleData.PHOTO_TRACK_ID), StatsFrom.FILES)),
                    )
                }
                ActionButton("照片檢視畫面") { mock.resetStack(listOf(Screen.Map, Screen.Photo(SampleData.PHOTO_TRACK_ID, samplePhotoGroup))) }
                ActionButton("出發前檢查畫面") { mock.resetStack(listOf(Screen.Map, Screen.Preflight)) }
            }
        }

        Section("外觀") {
            Choice("深淺色", ThemeMode.entries, s.themeMode, { it.label }) { v -> set { it.copy(themeMode = v) } }
        }

        Section("錄製") {
            Choice("錄製的狀態", RecordingPhase.entries, s.recording, { it.label }) { v -> set { it.copy(recording = v) } }
            Toggle("接續錄製 (${SampleData.paths.first { it.id == SampleData.CONTINUING_TRACK_ID }.name})", s.continuingPathId != null) { on ->
                set {
                    it.copy(
                        continuingPathId = if (on) SampleData.CONTINUING_TRACK_ID else null,
                        openedPathIds = if (on) it.openedPathIds - SampleData.CONTINUING_TRACK_ID else it.openedPathIds,
                    )
                }
            }
            Choice("定位中的精度", listOf<Int?>(null, 12, 48, 95), s.locatingAccuracyM, { it?.let { a -> "$a 公尺" } ?: "尚未收到" }) { v ->
                set { it.copy(locatingAccuracyM = v) }
            }
        }

        Section("錄製中的異常 (PES 表 9-4)") {
            Toggle("定位功能關閉", !s.locationService) { on -> set { it.copy(locationService = !on) } }
            Toggle("定位訊號中斷", s.signalLost) { on -> set { it.copy(signalLost = on) } }
            Choice("收不到訊號的分鐘數", listOf(5, 7, 23), s.signalLostMinutes, { "$it 分鐘" }) { v -> set { it.copy(signalLostMinutes = v) } }
            Toggle("通知未授予", !s.notifications) { on -> set { it.copy(notifications = !on) } }
            ActionButton("觸發: 寫入失敗 (錄製中時)") {
                mock.panelOpen = false
                mock.simulateWriteFailure()
            }
        }

        Section("導引") {
            Choice("導引的情形", GuidancePhase.entries, s.guidance, { it.label }) { v ->
                set {
                    val target = it.guidanceTarget ?: it.openedPathIds.lastOrNull() ?: MockState.RETURN_TO_START
                    if (v == GuidancePhase.NONE) it.copy(guidance = v, guidanceTarget = null) else it.copy(guidance = v, guidanceTarget = target)
                }
            }
            val targets = listOf<String?>(MockState.RETURN_TO_START, "pln-teapot", SampleData.OUT_AND_BACK_TRACK_ID)
            Choice(
                "導引的對象",
                targets,
                s.guidanceTarget,
                { id -> if (id == MockState.RETURN_TO_START) Msg.Guidance.RETURN_TO_START else s.path(id)?.name ?: id.orEmpty() },
            ) { v ->
                set {
                    it.copy(
                        guidanceTarget = v,
                        openedPathIds =
                            if (v != null && v != MockState.RETURN_TO_START && v !in it.openedPathIds) it.openedPathIds + v else it.openedPathIds,
                    )
                }
            }
            Toggle("依反方向導引", s.guidanceReversed) { on -> set { it.copy(guidanceReversed = on) } }
            Choice("剩餘距離", listOf(380, 2350, 12480), s.guidanceRemainingM, { "$it m" }) { v -> set { it.copy(guidanceRemainingM = v) } }
            Choice("偏離的距離", listOf(52, 86, 640), s.offRouteM, { "$it m" }) { v -> set { it.copy(offRouteM = v) } }
        }

        Section("定位") {
            Choice("最近一次定位", FixSource.entries, s.fix, { it.label }) { v -> set { it.copy(fix = v) } }
            Toggle("有方向感測器", s.hasCompass) { on -> set { it.copy(hasCompass = on) } }
            Text("實際的標記: ${s.effectiveFix.label}", color = PanelColors.textDim, fontSize = 12.sp)
        }

        Section("權限與手機設定 (出發前檢查)") {
            Toggle("所有檔案存取權", s.fileAccess) { on -> set { it.copy(fileAccess = on) } }
            Choice("位置權限", LocationPermission.entries, s.locationPermission, { it.label }) { v -> set { it.copy(locationPermission = v) } }
            Toggle("背景定位 (一律允許)", s.backgroundLocation) { on -> set { it.copy(backgroundLocation = on) } }
            Toggle("通知", s.notifications) { on -> set { it.copy(notifications = on) } }
            Toggle("已解除電池用量限制", s.batteryUnrestricted) { on -> set { it.copy(batteryUnrestricted = on) } }
            Toggle("手機的定位功能", s.locationService) { on -> set { it.copy(locationService = on) } }
            Toggle("Android 10 以下", s.legacyAndroid) { on -> set { it.copy(legacyAndroid = on) } }
            Toggle("權限被拒且系統不再詢問", s.permissionsDeniedForever) { on -> set { it.copy(permissionsDeniedForever = on) } }
        }

        Section("地圖資料與下載畫面") {
            Toggle("地圖資料齊全 (否則啟動時進入下載畫面)", s.mapDataInstalled) { on -> set { it.copy(mapDataInstalled = on) } }
            Toggle("首次下載 (完成後開啟出發前檢查)", s.firstDownload) { on -> set { it.copy(firstDownload = on) } }
            Choice("下載畫面的時機", DownloadPhase.entries, s.downloadPhase, { it.label }) { v -> set { it.copy(downloadPhase = v) } }
            Choice("下載失敗的原因", DownloadFailure.entries, s.downloadFailure, { it.label }) { v -> set { it.copy(downloadFailure = v) } }
            Choice("下載中的項目", (0..3).toList(), s.downloadItem, { Labels.MapData.ALL[it] }) { v -> set { it.copy(downloadItem = v) } }
            Choice("下載中的百分比", PERCENTS, s.downloadPercent, { "$it%" }) { v -> set { it.copy(downloadPercent = v) } }
            Toggle("安裝中 (解壓縮)", s.downloadInstalling) { on -> set { it.copy(downloadInstalling = on) } }
            ActionButton("觸發: 下載完成") {
                mock.panelOpen = false
                mock.completeDownload()
            }
            Toggle("高程資料可讀取", s.demAvailable) { on -> set { it.copy(demAvailable = on) } }
            Toggle("路網資料可讀取", s.routingDataReadable) { on -> set { it.copy(routingDataReadable = on) } }
            Toggle("底圖或地圖樣式在使用中無法讀取 (顯示對話框)", s.mapDataUnreadable) { on -> set { it.copy(mapDataUnreadable = on) } }
            Toggle("讀得到地圖版本", s.mapVersionReadable) { on -> set { it.copy(mapVersionReadable = on) } }
            Choice("地點索引", PlaceIndexState.entries, s.placeIndex, { it.label }) { v -> set { it.copy(placeIndex = v) } }
            Choice("地點索引的百分比", PERCENTS, s.placeIndexPercent, { "$it%" }) { v -> set { it.copy(placeIndexPercent = v) } }
        }

        Section("地圖更新 (PES §3.3)") {
            Choice("檢查的結果", MapUpdateCheck.entries, s.mapUpdateCheck, { it.label }) { v -> set { it.copy(mapUpdateCheck = v) } }
            Choice("背景中的更新", MapUpdateProgress.entries, s.mapUpdateProgress, { it.label }) { v -> set { it.copy(mapUpdateProgress = v) } }
            Choice("下載中的項目", (0..3).toList(), s.mapUpdateItem, { Labels.MapData.ALL[it] }) { v -> set { it.copy(mapUpdateItem = v) } }
            Choice("下載中的百分比", PERCENTS, s.mapUpdatePercent, { "$it%" }) { v -> set { it.copy(mapUpdatePercent = v) } }
        }

        Section("影片 (PES §10.4)") {
            Toggle("製作中", s.videoMaking) { on ->
                set { it.copy(videoMaking = on, videoPathId = if (on) SampleData.PHOTO_TRACK_ID else null) }
            }
            Choice("製作的百分比", PERCENTS, s.videoPercent, { "$it%" }) { v -> set { it.copy(videoPercent = v) } }
        }

        Section("操作失敗的模擬") {
            FailureKind.entries.forEach { k ->
                Toggle(k.label, k in s.failures) { on -> set { it.copy(failures = if (on) it.failures + k else it.failures - k) } }
            }
            Choice("匯入 GPX", listOf<ImportFailure?>(null) + ImportFailure.entries, s.importFailure, { it?.label ?: "成功" }) { v ->
                set { it.copy(importFailure = v) }
            }
            Choice("路線計算", listOf<RouteFailure?>(null) + RouteFailure.entries, s.routeFailure, { it?.label ?: "成功" }) { v ->
                set { it.copy(routeFailure = v) }
            }
        }

        Section("事件") {
            ActionButton("其他 App 以 Jiudge 開啟 GPX 檔") {
                mock.panelOpen = false
                mock.receiveGpx()
            }
            Toggle("有未儲存的規劃草稿 (進入地圖畫面時詢問)", s.planDraftPending) { on -> set { it.copy(planDraftPending = on) } }
            Toggle("規劃草稿無法讀取 (進入地圖畫面時以限時訊息告知)", s.planDraftUnreadable) { on -> set { it.copy(planDraftUnreadable = on) } }
            ActionButton("照片未能加入 (限時訊息)") {
                mock.panelOpen = false
                mock.showMessage(Msg.Photo.notAdded(2, Labels.SampleReason.PHOTO_STORAGE_FULL))
            }
        }

        Section("範例資料") {
            Choice("檔案管理畫面的資料", Dataset.entries, s.dataset, { it.label }) { v -> set { it.copy(dataset = v) } }
            Text("已開啟的路線 (最後勾選者在最上層)", color = PanelColors.text, fontSize = 13.sp)
            s.paths.forEach { p ->
                Toggle(p.name, p.id in s.openedPathIds) { on ->
                    set { it.copy(openedPathIds = if (on) it.openedPathIds - p.id + p.id else it.openedPathIds - p.id) }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Section(
    title: String,
    initiallyOpen: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable(title) { mutableStateOf(initiallyOpen) }
    Column(Modifier.fillMaxWidth().border(1.dp, PanelColors.chipBorder, RoundedCornerShape(6.dp))) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(PanelColors.header, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .clickable { open = !open }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = PanelColors.text, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(if (open) "收合" else "展開", color = PanelColors.textDim, fontSize = 12.sp)
        }
        if (open) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowChips(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

@Composable
private fun <T> Choice(
    label: String,
    options: List<T>,
    selected: T,
    text: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Text(label, color = PanelColors.text, fontSize = 13.sp)
    FlowChips {
        options.forEach { o ->
            val on = o == selected
            Text(
                text(o),
                color = if (on) PanelColors.onAccent else PanelColors.text,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .background(if (on) PanelColors.accent else PanelColors.chip, RoundedCornerShape(4.dp))
                        .border(1.dp, if (on) PanelColors.accent else PanelColors.chipBorder, RoundedCornerShape(4.dp))
                        .clickable { onSelect(o) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun Toggle(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = PanelColors.text, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors =
                SwitchDefaults.colors(
                    checkedTrackColor = PanelColors.accent,
                    checkedThumbColor = PanelColors.onAccent,
                    uncheckedTrackColor = PanelColors.chip,
                    uncheckedThumbColor = PanelColors.chipBorder,
                    uncheckedBorderColor = PanelColors.chipBorder,
                ),
        )
    }
}

@Composable
private fun ActionButton(
    label: String,
    onClick: () -> Unit,
) {
    Text(
        label,
        color = PanelColors.onAction,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        modifier =
            Modifier
                .background(PanelColors.action, RoundedCornerShape(4.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}
