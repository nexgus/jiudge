package io.github.nexgus.jiudge.feature.preflight

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.ScrollState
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.app.PermissionStatus
import io.github.nexgus.jiudge.core.location.GpsSource
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.service.download.JobState
import io.github.nexgus.jiudge.service.download.Phase
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightDarkPreview
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull

/** 高度低於此值時隱藏分組標題 (橫式手機). */
private val COMPACT_HEIGHT = 500.dp
private val MAX_CONTENT_WIDTH = 640.dp
private const val SCROLL_FOLLOW_MS = 1_000L

/**
 * 狀態檢查畫面 (PES §11.8). 返回鍵由呼叫端的畫面堆疊處理.
 *
 * @param mapVersion 最近一次地圖更新檢查的結果.
 * @param isUpdateReady 新版地圖已下載完成而尚未套用.
 */
@Composable
fun PreflightScreen(
    state: PreflightState,
    mapVersion: MapVersionStatus,
    update: JobState,
    isUpdateReady: Boolean,
    onMapVersion: (MapVersionAction) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val permissions by state.permissions.collectAsState()
    val serviceEnabled by state.serviceEnabled.collectAsState()
    val mapLabel by state.mapLabel.collectAsState()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        GpsSource.refreshPermissionState(context)
        state.refresh()
    }

    val model = preflightModel(permissions, serviceEnabled, mapLabel, mapVersion, update, isUpdateReady, Build.VERSION.SDK_INT)
    PreflightContent(
        model = model,
        onButton = { id ->
            when (id) {
                PreflightItemId.LOCATION_SERVICE -> {
                    context.openSettings(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }

                PreflightItemId.MAP_VERSION -> {
                    onMapVersion(model.mapAction)
                }

                // Android 12 以下沒有通知的權限可要求, 只能由使用者在系統設定中開啟.
                PreflightItemId.NOTIFICATIONS if Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> {
                    context.openSettings(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                }

                else -> {
                    state.allow(id)
                }
            }
        },
        onClose = onClose,
    )
}

private fun Context.openSettings(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // 手機沒有該設定頁時不進行任何操作.
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PreflightContent(
    model: PreflightModel,
    onButton: (PreflightItemId) -> Unit,
    onClose: () -> Unit,
) {
    val scroll = rememberScrollState()
    ShowUpdateProgress(model.mapAction, scroll)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val showHeaders = maxHeight >= COMPACT_HEIGHT
            Column(Modifier.fillMaxSize()) {
                TopAppBar(
                    title = { Text(Messages.Preflight.TITLE, style = Jiudge.textStyles.appBarTitle) },
                    navigationIcon = {
                        IconButton(onClick = onClose) {
                            JiudgeIcon(JiudgeIcons.CLOSE, contentDescription = Messages.Accessibility.CLOSE)
                        }
                    },
                    windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                )
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        Modifier
                            .widthIn(max = MAX_CONTENT_WIDTH)
                            .fillMaxWidth()
                            .verticalScroll(scroll)
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                            ).padding(bottom = 16.dp),
                    ) {
                        if (model.requiredDone) RequiredDoneBlock()
                        Group(Messages.Preflight.GROUP_REQUIRED, model.required, showHeaders, onButton)
                        Group(Messages.Preflight.GROUP_RECOMMENDED, model.recommended, showHeaders, onButton)
                        Group(Messages.Preflight.GROUP_MAP, model.map, showHeaders, onButton)
                    }
                }
            }
        }
    }
}

/** 更新開始時, 地圖版本一列加入進度而變高. 該列為最後一列, 因此捲動到底使進度完整顯示. */
@Composable
private fun ShowUpdateProgress(
    action: MapVersionAction,
    scroll: ScrollState,
) {
    var shown by rememberSaveable { mutableStateOf(action) }
    LaunchedEffect(action) {
        val hasStarted = action == MapVersionAction.CANCEL && shown != MapVersionAction.CANCEL
        shown = action
        // 捲動的範圍於新的高度完成排版後才更新, 因此依範圍的改變繼續捲動.
        if (hasStarted) withTimeoutOrNull(SCROLL_FOLLOW_MS) { snapshotFlow { scroll.maxValue }.collectLatest(scroll::animateScrollTo) }
    }
}

@Composable
private fun RequiredDoneBlock() {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JiudgeIcon(JiudgeIcons.CHECK_CIRCLE, contentDescription = null, filled = true)
            Text(Messages.Preflight.REQUIRED_DONE, style = Jiudge.textStyles.body)
        }
    }
}

@Composable
private fun Group(
    title: String,
    items: List<PreflightItem>,
    showHeader: Boolean,
    onButton: (PreflightItemId) -> Unit,
) {
    if (showHeader) {
        Text(
            title,
            style = Jiudge.textStyles.button,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        )
    } else {
        Spacer(Modifier.size(4.dp))
    }
    items.forEach { ItemRow(it, onButton) }
}

@Composable
private fun ItemRow(
    item: PreflightItem,
    onButton: (PreflightItemId) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MarkIcon(item.mark, contentDescription = mapVersionDescription(item))
        Column(Modifier.weight(1f)) {
            Text(item.name, style = Jiudge.textStyles.body, color = MaterialTheme.colorScheme.onSurface)
            Text(item.status, style = Jiudge.textStyles.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant)
            item.percent?.let { percent ->
                LinearProgressIndicator({ percent / 100f }, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp))
            }
        }
        item.button?.let { label ->
            OutlinedButton(
                onClick = { onButton(item.id) },
                enabled = item.buttonEnabled,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(label, style = Jiudge.textStyles.button)
            }
        }
    }
}

/** 沒有標記的列保留圖示的位置, 使各列的文字對齊. */
@Composable
private fun MarkIcon(
    mark: PreflightMark,
    contentDescription: String?,
) {
    val (icon, color) =
        when (mark) {
            PreflightMark.DONE -> JiudgeIcons.CHECK_CIRCLE to MaterialTheme.colorScheme.primary
            PreflightMark.ERROR -> JiudgeIcons.ERROR to MaterialTheme.colorScheme.error
            PreflightMark.WARNING -> JiudgeIcons.WARNING to Jiudge.extendedColors.warning
            PreflightMark.NEW_VERSION -> JiudgeIcons.NEW_RELEASES to MaterialTheme.colorScheme.tertiary
            PreflightMark.NONE -> return Spacer(Modifier.size(IconSize.STANDARD.dp))
        }
    JiudgeIcon(icon, contentDescription, filled = true, tint = color)
}

/** 其他項目的狀態另有文字, 只有地圖是否有新版僅以圖示表示. */
private fun mapVersionDescription(item: PreflightItem): String? =
    when {
        item.id != PreflightItemId.MAP_VERSION -> null
        item.mark == PreflightMark.DONE -> Messages.Accessibility.MAP_LATEST
        item.mark == PreflightMark.NEW_VERSION -> Messages.Accessibility.MAP_NEWER
        else -> null
    }

private fun previewModel(
    done: Boolean,
    mapVersion: MapVersionStatus,
    update: JobState = JobState.Idle,
    isUpdateReady: Boolean = false,
) = preflightModel(
    permissions =
        PermissionStatus(
            files = done,
            location = if (done) LocationAccess.PRECISE else LocationAccess.APPROXIMATE,
            background = done,
            notifications = done,
            batteryUnrestricted = done,
        ),
    serviceEnabled = done,
    mapLabel = "v2026.12.01",
    mapVersion = mapVersion,
    update = update,
    isUpdateReady = isUpdateReady,
    sdkInt = Build.VERSION_CODES.VANILLA_ICE_CREAM,
)

@Composable
private fun PreviewContent(model: PreflightModel) {
    JiudgeTheme { PreflightContent(model, onButton = {}, onClose = {}) }
}

@LightDarkPreview
@Composable
private fun PreflightDonePreview() {
    PreviewContent(previewModel(done = true, MapVersionStatus.UP_TO_DATE))
}

@LightDarkPreview
@Composable
private fun PreflightMissingPreview() {
    PreviewContent(previewModel(done = false, MapVersionStatus.NEWER))
}

@LightDarkPreview
@Preview(name = "字級放大", fontScale = 2f)
@Composable
private fun PreflightUpdatingPreview() {
    val update = JobState.Running(MapDataManifest.BASEMAP, Phase.DOWNLOADING, percent = 42, index = 1, total = 2)
    PreviewContent(previewModel(done = true, MapVersionStatus.NEWER, update))
}

@LightDarkPreview
@Composable
private fun PreflightUpdateReadyPreview() {
    PreviewContent(previewModel(done = true, MapVersionStatus.NEWER, isUpdateReady = true))
}

@Preview(name = "橫式", widthDp = 800, heightDp = 360)
@Preview(name = "字級放大", fontScale = 2f)
@Composable
private fun PreflightLayoutPreview() {
    PreviewContent(previewModel(done = false, MapVersionStatus.UNKNOWN))
}
