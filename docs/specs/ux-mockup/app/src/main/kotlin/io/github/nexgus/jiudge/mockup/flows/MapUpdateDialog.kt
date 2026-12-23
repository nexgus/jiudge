package io.github.nexgus.jiudge.mockup.flows

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.state.MapUpdateCheck
import io.github.nexgus.jiudge.mockup.state.MapUpdateProgress
import io.github.nexgus.jiudge.mockup.state.MockController
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym
import kotlinx.coroutines.delay

/** 空殼的地圖版本與範例數值. */
object MapUpdateSample {
    const val CURRENT_VERSION = "v2026.12.11"
    const val NEW_DATE = "2026-12-18"
    const val UPDATE_SIZE = "312 MB"
    const val REDOWNLOAD_SIZE = "28 MB"
    const val NEED_SPACE = "940 MB"
    const val LEFT_SPACE = "512 MB"
}

private enum class ItemState { LATEST, NEWER, UNKNOWN, FAILED }

/** 更新進行中的進度, 由對話框與狀態檢查畫面共用. */
fun mapUpdateProgressText(s: MockState): String =
    Msg.MapUpdate.downloading(Labels.MapData.ALL[s.mapUpdateItem.coerceIn(0, 3)], "${s.mapUpdatePercent}%")

/** "地圖更新" 對話框 (PES §3.3, 表 3-3, 表 3-4). 檢查的結果依 MockState.mapUpdateCheck. */
@Composable
fun MapUpdateDialog(mock: MockController) {
    val s = mock.state
    var attempt by rememberSaveable { mutableIntStateOf(0) }
    var checking by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(attempt) {
        if (checking) {
            delay(1_500)
            checking = false
            if (mock.state.mapUpdateProgress == MapUpdateProgress.NONE) mock.update { it.copy(mapVersionChecked = true) }
        }
    }
    val versionLine =
        if (s.mapVersionReadable) Msg.MapUpdate.currentVersion(MapUpdateSample.CURRENT_VERSION) else Msg.MapUpdate.CURRENT_VERSION_UNREADABLE
    val close = { mock.dismissDialog() }
    val inBackground = s.mapUpdateProgress != MapUpdateProgress.NONE
    val check = s.mapUpdateCheck
    val items: List<ItemState> =
        when (check) {
            MapUpdateCheck.HAS_UPDATE, MapUpdateCheck.NO_SPACE ->
                listOf(ItemState.NEWER, ItemState.NEWER, ItemState.LATEST, ItemState.UNKNOWN)
            MapUpdateCheck.UNKNOWN_ONLY -> listOf(ItemState.LATEST, ItemState.LATEST, ItemState.LATEST, ItemState.UNKNOWN)
            MapUpdateCheck.ALL_LATEST -> List(4) { ItemState.LATEST }
            MapUpdateCheck.PARTIAL_FAILED -> listOf(ItemState.NEWER, ItemState.NEWER, ItemState.FAILED, ItemState.LATEST)
            MapUpdateCheck.CHECK_FAILED -> emptyList()
        }
    val showResult = !inBackground && !checking
    val retry: () -> Unit = {
        checking = true
        attempt++
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(Msg.MapUpdate.TITLE, style = Jiudge.type.dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(versionLine, style = Jiudge.type.body)
                when {
                    s.mapUpdateProgress == MapUpdateProgress.DOWNLOADING -> {
                        Text(mapUpdateProgressText(s), style = Jiudge.type.body)
                        LinearProgressIndicator({ s.mapUpdatePercent / 100f }, Modifier.fillMaxWidth())
                    }
                    s.mapUpdateProgress == MapUpdateProgress.READY_TO_APPLY ->
                        Text(Msg.MapUpdate.READY_NOT_APPLIED, style = Jiudge.type.body)
                    checking ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(Msg.MapUpdate.CHECKING, style = Jiudge.type.body)
                        }
                    check == MapUpdateCheck.CHECK_FAILED -> Text(Msg.MapUpdate.checkFailed.body.orEmpty(), style = Jiudge.type.body)
                    else -> {
                        items.forEachIndexed { i, st -> ItemRow(Labels.MapData.ALL[i], st) }
                        if (check == MapUpdateCheck.ALL_LATEST) Text(Msg.MapUpdate.ALL_LATEST, style = Jiudge.type.body)
                        if (check == MapUpdateCheck.NO_SPACE) {
                            Text(
                                Msg.MapUpdate.noSpace(MapUpdateSample.NEED_SPACE, MapUpdateSample.LEFT_SPACE),
                                style = Jiudge.type.body,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (s.mapUpdateProgress == MapUpdateProgress.READY_TO_APPLY) {
                Button(
                    onClick = {
                        close()
                        mock.applyMapUpdate()
                    },
                ) { Text(Msg.MapUpdate.APPLY, style = Jiudge.type.button) }
            }
            if (showResult) {
                when (check) {
                    MapUpdateCheck.CHECK_FAILED ->
                        Button(onClick = retry) { Text(Msg.MapUpdate.checkFailed.confirm.orEmpty(), style = Jiudge.type.button) }
                    MapUpdateCheck.ALL_LATEST -> Unit
                    else -> {
                        val label =
                            if (check == MapUpdateCheck.UNKNOWN_ONLY) {
                                Msg.MapUpdate.redownloadButton(MapUpdateSample.REDOWNLOAD_SIZE)
                            } else {
                                Msg.MapUpdate.updateButton(MapUpdateSample.UPDATE_SIZE)
                            }
                        Button(
                            onClick = {
                                mock.dismissDialog()
                                mock.startMapUpdate()
                            },
                            enabled = check != MapUpdateCheck.NO_SPACE,
                        ) { Text(label, style = Jiudge.type.button) }
                    }
                }
            }
        },
        dismissButton = {
            Row {
                if (showResult && check == MapUpdateCheck.PARTIAL_FAILED) {
                    TextButton(onClick = retry) { Text(Msg.MapUpdate.checkFailed.confirm.orEmpty(), style = Jiudge.type.button) }
                }
                if (s.mapUpdateProgress == MapUpdateProgress.DOWNLOADING) {
                    TextButton(
                        onClick = {
                            close()
                            mock.cancelMapUpdate()
                        },
                    ) { Text(Msg.MapUpdate.CANCEL_UPDATE, style = Jiudge.type.button) }
                }
                TextButton(onClick = close) { Text(Msg.MapUpdate.CLOSE, style = Jiudge.type.button) }
            }
        },
    )
}

@Composable
private fun ItemRow(
    item: String,
    st: ItemState,
) {
    val (icon, tint, text) =
        when (st) {
            ItemState.LATEST -> Triple(Sym.CHECK_CIRCLE, MaterialTheme.colorScheme.primary, Msg.MapUpdate.itemLatest(item))
            ItemState.NEWER ->
                Triple(Sym.NEW_RELEASES, MaterialTheme.colorScheme.tertiary, Msg.MapUpdate.itemNewer(item, MapUpdateSample.NEW_DATE))
            ItemState.UNKNOWN -> Triple(null, Color.Unspecified, Msg.MapUpdate.itemUnknown(item))
            ItemState.FAILED -> Triple(Sym.ERROR, MaterialTheme.colorScheme.error, Msg.MapUpdate.itemCheckFailed(item))
        }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            JIcon(icon, null, small = true, tint = tint)
        } else {
            Spacer(Modifier.width(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            style = Jiudge.type.body,
            color = if (st == ItemState.UNKNOWN) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
    }
}
