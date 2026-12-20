package io.github.nexgus.jiudge.mockup.screens.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.flows.PermissionItem
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.scene.Scene
import io.github.nexgus.jiudge.mockup.state.DownloadFailure
import io.github.nexgus.jiudge.mockup.state.DownloadPhase
import io.github.nexgus.jiudge.mockup.state.LocalMock
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym
import io.github.nexgus.jiudge.mockup.theme.tabular
import kotlinx.coroutines.delay

private fun downloadScene(
    id: String,
    title: String,
    args: Map<String, String> = emptyMap(),
    state: (MockState) -> MockState = { it },
) = Scene("download-$id", title, listOf(Screen.Download), args) { state(it.copy(mapDataInstalled = false)) }

private fun failedScene(
    id: String,
    title: String,
    reason: DownloadFailure,
    item: Int = 1,
    percent: Int = 64,
) = downloadScene(id, title) {
    it.copy(downloadPhase = DownloadPhase.FAILED, downloadFailure = reason, downloadItem = item, downloadPercent = percent)
}

/**
 * 下載畫面的情境清單. 代號一律以 "download-" 開頭; 由本檔維護, 登錄處 (scene/SceneRegistry.kt) 自動彙整.
 * 局部狀態參數 auto 為 "1" 時, 畫面一開啟即以計時模擬下載的進度, 直到完成.
 */
val downloadScenes: List<Scene> =
    listOf(
        downloadScene("not-started", "下載: 尚未開始 (首次下載)"),
        downloadScene("no-space", "下載: 空間不足, 開始下載停用") { it.copy(downloadPhase = DownloadPhase.NO_SPACE) },
        downloadScene("downloading", "下載: 下載中 (底圖 42%, 第 1 項)") {
            it.copy(downloadPhase = DownloadPhase.DOWNLOADING, downloadItem = 0, downloadPercent = 42, downloadInstalling = false)
        },
        downloadScene("downloading-item3", "下載: 下載中 (高程資料 18%, 第 3 項)") {
            it.copy(downloadPhase = DownloadPhase.DOWNLOADING, downloadItem = 2, downloadPercent = 18, downloadInstalling = false)
        },
        downloadScene("installing", "下載: 安裝中 (底圖 60%, 第 1 項)") {
            it.copy(downloadPhase = DownloadPhase.DOWNLOADING, downloadItem = 0, downloadPercent = 60, downloadInstalling = true)
        },
        downloadScene("auto", "下載: 進度自動推進, 完成後開啟出發前檢查畫面", mapOf("auto" to "1")) {
            it.copy(downloadPhase = DownloadPhase.DOWNLOADING, downloadItem = 0, downloadPercent = 0, downloadInstalling = false)
        },
        downloadScene("auto-refill", "下載: 補下載, 進度自動推進, 完成後進入地圖畫面", mapOf("auto" to "1")) {
            it.copy(
                firstDownload = false,
                downloadPhase = DownloadPhase.DOWNLOADING,
                downloadItem = 2,
                downloadPercent = 0,
                downloadInstalling = false,
            )
        },
        downloadScene("refill", "下載: 補下載 (資料遺失或損毀), 尚未開始") { it.copy(firstDownload = false) },
        downloadScene("notifications-off", "下載: 尚未開始, 通知未授予 (按開始下載先要求通知權限)") { it.copy(notifications = false) },
        downloadScene("notifications-denied", "下載: 尚未開始, 通知被拒且系統不再詢問") {
            it.copy(notifications = false, permissionsDeniedForever = true)
        },
        failedScene("failed-cannot-connect", "下載失敗: 無法連線", DownloadFailure.CANNOT_CONNECT),
        failedScene("failed-server-error", "下載失敗: 網站回應錯誤", DownloadFailure.SERVER_ERROR),
        failedScene("failed-interrupted", "下載失敗: 下載中斷", DownloadFailure.INTERRUPTED),
        failedScene("failed-corrupted", "下載失敗: 檔案損毀 (地圖樣式)", DownloadFailure.CORRUPTED, item = 1),
        failedScene("failed-no-space", "下載失敗: 儲存空間不足", DownloadFailure.NO_SPACE),
    )

/**
 * 下載畫面 (PES §11.3, 表 11-2). 依 [MockState.downloadPhase] 顯示四種時機.
 *
 * 排列: 內容置中成一欄, 寬度至多 480 dp. 直式由上而下為標題與說明, 下載內容 (四項與大小) 或進度,
 * 主要按鍵固定在下方拇指可及處; 橫式左欄為標題與說明, 右欄為項目, 進度與按鍵.
 * 按 "開始下載" 與 "重試" 後, 進度由畫面內的計時模擬推進; 由狀態面板直接設定的時機維持原狀不推進.
 *
 * @param args 情境指定的局部狀態參數; auto 為 "1" 時一開啟即模擬進度.
 */
@Composable
fun DownloadScreen(
    args: Map<String, String>,
) {
    val mock = LocalMock.current
    val s = mock.state
    var running by rememberSaveable { mutableStateOf(args["auto"] == "1") }
    var pendingStart by rememberSaveable { mutableStateOf(false) }

    val startDownload = {
        mock.update { it.copy(downloadPhase = DownloadPhase.DOWNLOADING, downloadItem = 0, downloadPercent = 0, downloadInstalling = false) }
        running = true
    }
    val onStart = {
        if (s.notifications) {
            startDownload()
        } else {
            pendingStart = true
            mock.requestPermission(PermissionItem.NOTIFICATIONS)
        }
    }
    val onRetry = {
        mock.update {
            val redo = it.downloadFailure == DownloadFailure.CORRUPTED
            it.copy(
                downloadPhase = DownloadPhase.DOWNLOADING,
                downloadPercent = if (redo) 0 else it.downloadPercent,
                downloadInstalling = if (redo) false else it.downloadInstalling,
            )
        }
        running = true
    }
    val onCancel = {
        running = false
        mock.update { it.copy(downloadPhase = DownloadPhase.NOT_STARTED, downloadItem = 0, downloadPercent = 0, downloadInstalling = false) }
    }

    // 通知權限的對話框關閉後繼續下載; 不論是否允許, 下載皆照常進行 (PES §2.3).
    LaunchedEffect(pendingStart, mock.dialog) {
        if (pendingStart && mock.dialog == null) {
            pendingStart = false
            startDownload()
        }
    }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (true) {
            delay(DownloadSample.TICK_MS)
            val cur = mock.state
            if (cur.downloadPhase != DownloadPhase.DOWNLOADING) break
            val next = cur.downloadPercent + DownloadSample.TICK_PERCENT
            when {
                next < 100 -> mock.update { it.copy(downloadPercent = next) }
                !cur.downloadInstalling -> mock.update { it.copy(downloadPercent = 0, downloadInstalling = true) }
                cur.downloadItem < Labels.MapData.ALL.lastIndex ->
                    mock.update { it.copy(downloadItem = it.downloadItem + 1, downloadPercent = 0, downloadInstalling = false) }
                else -> {
                    mock.completeDownload()
                    break
                }
            }
        }
        running = false
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val wide = maxWidth > maxHeight && maxWidth >= 560.dp
            val actions = DownloadActions(onStart, onCancel, onRetry)
            if (wide) {
                Row(
                    Modifier.align(Alignment.TopCenter).widthIn(max = 920.dp).fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    Column(Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                        Header(s)
                    }
                    Column(Modifier.weight(1f).fillMaxSize()) {
                        Column(
                            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center,
                        ) { Body(s) }
                        Spacer(Modifier.height(16.dp))
                        ActionButton(s, actions)
                    }
                }
            } else {
                Column(
                    Modifier.align(Alignment.TopCenter).widthIn(max = 480.dp).fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
                ) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                        Header(s)
                        Spacer(Modifier.height(24.dp))
                        Body(s)
                    }
                    Spacer(Modifier.height(16.dp))
                    ActionButton(s, actions)
                }
            }
        }
    }
}

private class DownloadActions(
    val onStart: () -> Unit,
    val onCancel: () -> Unit,
    val onRetry: () -> Unit,
)

private val MockState.showsDescription: Boolean
    get() = downloadPhase != DownloadPhase.FAILED

@Composable
private fun Header(s: MockState) {
    Text(Msg.Download.TITLE, style = Jiudge.type.appBarTitle, color = MaterialTheme.colorScheme.onSurface)
    if (s.showsDescription) {
        Spacer(Modifier.height(12.dp))
        Text(
            Msg.Download.description(DownloadSample.TOTAL),
            style = Jiudge.type.body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Body(s: MockState) {
    when (s.downloadPhase) {
        DownloadPhase.NOT_STARTED -> ItemsCard(ItemsProgress.None)
        DownloadPhase.NO_SPACE -> {
            ItemsCard(ItemsProgress.None)
            Spacer(Modifier.height(16.dp))
            ErrorMessage(Msg.Download.noSpace(DownloadSample.NEED_SPACE, DownloadSample.LEFT_SPACE))
        }
        DownloadPhase.DOWNLOADING -> {
            ProgressText(s)
            Spacer(Modifier.height(16.dp))
            ItemsCard(ItemsProgress.Running(s.downloadItem, s.downloadPercent))
        }
        DownloadPhase.FAILED -> {
            ErrorMessage(Msg.Download.failed(failureReason(s)))
            Spacer(Modifier.height(16.dp))
            ItemsCard(ItemsProgress.Failed(s.downloadItem, s.downloadPercent))
        }
    }
}

private fun failureReason(s: MockState): String =
    when (s.downloadFailure) {
        DownloadFailure.CANNOT_CONNECT -> Msg.Download.Reason.CANNOT_CONNECT
        DownloadFailure.SERVER_ERROR -> Msg.Download.Reason.serverError(DownloadSample.SERVER_ERROR_CODE)
        DownloadFailure.INTERRUPTED -> Msg.Download.Reason.INTERRUPTED
        DownloadFailure.CORRUPTED -> Msg.Download.Reason.corrupted(Labels.MapData.ALL[s.downloadItem.coerceIn(0, Labels.MapData.ALL.lastIndex)])
        DownloadFailure.NO_SPACE -> Msg.Download.Reason.NO_SPACE
    }

/** 四項資料的卡片所呈現的進度; 項目的索引與 [Labels.MapData.ALL] 同序. */
private sealed interface ItemsProgress {
    data object None : ItemsProgress

    class Running(val item: Int, val percent: Int) : ItemsProgress

    class Failed(val item: Int, val percent: Int) : ItemsProgress
}

@Composable
private fun ItemsCard(progress: ItemsProgress) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Labels.MapData.ALL.forEachIndexed { i, name ->
                val current =
                    when (progress) {
                        ItemsProgress.None -> -1
                        is ItemsProgress.Running -> progress.item.coerceIn(0, Labels.MapData.ALL.lastIndex)
                        is ItemsProgress.Failed -> progress.item.coerceIn(0, Labels.MapData.ALL.lastIndex)
                    }
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(name, style = Jiudge.type.body, color = MaterialTheme.colorScheme.onSurface)
                        when {
                            progress == ItemsProgress.None || i > current ->
                                Text(DownloadSample.itemSizes[i], style = Jiudge.type.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            i < current ->
                                JIcon(Sym.CHECK_CIRCLE, contentDescription = null, filled = true, tint = MaterialTheme.colorScheme.primary)
                            progress is ItemsProgress.Failed ->
                                JIcon(Sym.ERROR, contentDescription = null, filled = true, tint = MaterialTheme.colorScheme.error)
                            progress is ItemsProgress.Running ->
                                Text(
                                    "${progress.percent.coerceIn(0, 100)}%",
                                    style = Jiudge.type.body.tabular(),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                        }
                    }
                    if (progress is ItemsProgress.Running && i == current) {
                        LinearProgressIndicator(
                            progress = { progress.percent.coerceIn(0, 100) / 100f },
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressText(s: MockState) {
    val items = Labels.MapData.ALL
    val index = s.downloadItem.coerceIn(0, items.lastIndex)
    val percent = s.downloadPercent.coerceIn(0, 100)
    val text =
        if (s.downloadInstalling) {
            Msg.Download.installing(items[index], "$percent%", index + 1, items.size)
        } else {
            Msg.Download.downloading(items[index], "$percent%", index + 1, items.size)
        }
    Text(text, style = Jiudge.type.body, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun ErrorMessage(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        JIcon(Sym.ERROR, contentDescription = null, filled = true, tint = MaterialTheme.colorScheme.error)
        Text(text, style = Jiudge.type.body, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ActionButton(
    s: MockState,
    actions: DownloadActions,
) {
    val modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
    when (s.downloadPhase) {
        DownloadPhase.NOT_STARTED, DownloadPhase.NO_SPACE ->
            Button(onClick = actions.onStart, enabled = s.downloadPhase == DownloadPhase.NOT_STARTED, modifier = modifier) {
                Text(Msg.Download.startButton(DownloadSample.TOTAL), style = Jiudge.type.button)
            }
        DownloadPhase.DOWNLOADING ->
            OutlinedButton(onClick = actions.onCancel, modifier = modifier) {
                Text(Labels.Download.CANCEL, style = Jiudge.type.button)
            }
        DownloadPhase.FAILED ->
            Button(onClick = actions.onRetry, modifier = modifier) {
                Text(Labels.Download.RETRY, style = Jiudge.type.button)
            }
    }
}
