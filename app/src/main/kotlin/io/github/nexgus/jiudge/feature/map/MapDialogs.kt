package io.github.nexgus.jiudge.feature.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.core.location.SignalRating
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.storage.ScreenOrientation
import io.github.nexgus.jiudge.service.download.ItemStatus
import io.github.nexgus.jiudge.ui.DialogFilledButton
import io.github.nexgus.jiudge.ui.DialogTextButton
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeDialog
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages
import org.mapsforge.core.model.LatLong

/** "設定" 對話框 (PES §11.2). 選擇後立即生效. */
@Composable
internal fun SettingsDialog(
    orientation: ScreenOrientation,
    keepScreenOn: Boolean,
    onOrientation: (ScreenOrientation) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    JiudgeDialog(
        onDismissRequest = onClose,
        title = Messages.MainMenu.SETTINGS_TITLE,
        confirmButton = { DialogTextButton(Messages.MainMenu.CLOSE, onClose) },
    ) {
        Text(
            Messages.MainMenu.ORIENTATION,
            style = Jiudge.textStyles.label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.selectableGroup()) {
            for (option in ScreenOrientation.entries) {
                val isSelected = option == orientation
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onOrientation(option) },
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = isSelected, onClick = null)
                    Text(option.label, style = Jiudge.textStyles.body, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(value = keepScreenOn, role = Role.Switch, onValueChange = onKeepScreenOn),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                Messages.MainMenu.KEEP_SCREEN_ON,
                Modifier.weight(1f),
                style = Jiudge.textStyles.body,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Switch(checked = keepScreenOn, onCheckedChange = null)
        }
    }
}

private val ScreenOrientation.label: String
    get() =
        when (this) {
            ScreenOrientation.AUTO -> Messages.MainMenu.ORIENTATION_AUTO
            ScreenOrientation.PORTRAIT -> Messages.MainMenu.ORIENTATION_PORTRAIT
            ScreenOrientation.LANDSCAPE -> Messages.MainMenu.ORIENTATION_LANDSCAPE
        }

/** "關於" 對話框 (PES §11.4). [mapVersion] 為 null 時顯示沒有資料. */
@Composable
internal fun AboutDialog(
    appVersion: String,
    mapVersion: String?,
    onClose: () -> Unit,
) {
    JiudgeDialog(
        onDismissRequest = onClose,
        title = Messages.MainMenu.ABOUT_TITLE,
        confirmButton = { DialogTextButton(Messages.MainMenu.CLOSE, onClose) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AboutRow(Messages.MainMenu.ABOUT_VERSION, appVersion)
            AboutRow(Messages.MainMenu.ABOUT_MAP_VERSION, mapVersion ?: Messages.Common.NO_DATA)
            AboutRow(
                Messages.MainMenu.ABOUT_SOURCES,
                Messages.MainMenu.SOURCE_MAP,
                Messages.MainMenu.SOURCE_MAP_DATA,
                Messages.MainMenu.SOURCE_ROUTING,
                Messages.MainMenu.SOURCE_ELEVATION,
                Messages.MainMenu.SOURCE_STYLE,
            )
        }
    }
}

@Composable
private fun AboutRow(
    label: String,
    vararg values: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = Jiudge.textStyles.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        for (value in values) Text(value, style = Jiudge.textStyles.body, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** "定位資訊" 對話框 (PES §4.2). */
@Composable
internal fun LocationInfoDialog(
    at: LatLong,
    rows: List<LocationInfoRow>,
    onCopy: (String) -> Unit,
    onClose: () -> Unit,
) {
    JiudgeDialog(
        onDismissRequest = onClose,
        title = Messages.Location.INFO_TITLE,
        confirmButton = { DialogTextButton(Messages.Location.CLOSE, onClose) },
    ) {
        CoordinateRows(at, onCopy)
        HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
        for (row in rows) LabeledValue(row.label, row.value, trailing = row.rating?.let { { SignalMark(it) } })
    }
}

@Composable
private fun SignalMark(rating: SignalRating) {
    val color = if (rating == SignalRating.WEAK) Jiudge.extendedColors.warning else MaterialTheme.colorScheme.onSurface
    val (icon, text) =
        when (rating) {
            SignalRating.GOOD -> JiudgeIcons.SIGNAL_GOOD to Messages.Location.SIGNAL_GOOD
            SignalRating.FAIR -> JiudgeIcons.SIGNAL_FAIR to Messages.Location.SIGNAL_FAIR
            SignalRating.WEAK -> JiudgeIcons.SIGNAL_WEAK to Messages.Location.SIGNAL_WEAK
        }
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        JiudgeIcon(icon, contentDescription = null, size = IconSize.SMALL, tint = color)
        Text(text, style = Jiudge.textStyles.secondary, color = color)
    }
}

/** 候選清單 (PES §4.6). */
@Composable
internal fun CandidatesDialog(
    candidates: List<SymbolCandidate>,
    onSelect: (SymbolCandidate) -> Unit,
    onDismiss: () -> Unit,
) {
    JiudgeDialog(
        onDismissRequest = onDismiss,
        title = Messages.Identify.candidates(candidates.size),
        confirmButton = { DialogTextButton(Messages.Identify.CANCEL, onDismiss) },
    ) {
        for (candidate in candidates) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onSelect(candidate) }
                    .heightIn(min = 56.dp)
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val icon = candidate.icon
                // 沒有圖示時留出相同的寬度, 使各列的名稱對齊.
                if (icon != null) SymbolImage(icon, 40.dp) else Spacer(Modifier.width(40.dp))
                Column(Modifier.weight(1f)) {
                    Text(candidate.displayName, style = Jiudge.textStyles.body, color = MaterialTheme.colorScheme.onSurface)
                    candidate.featureName?.let {
                        Text(it, style = Jiudge.textStyles.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** 地圖更新對話框 (PES §3.3). */
@Composable
internal fun MapUpdateDialog(
    model: MapUpdateModel,
    onUpdate: (List<String>) -> Unit,
    onRetry: () -> Unit,
    onCancelUpdate: () -> Unit,
    onApply: () -> Unit,
    onClose: () -> Unit,
) {
    // 沒有任何項目時, 重試是唯一的主要操作.
    val isRetryMain = model.canRetry && model.button == null
    JiudgeDialog(
        onDismissRequest = onClose,
        title = Messages.MapUpdate.TITLE,
        confirmButton = {
            when {
                model.button != null ->
                    DialogFilledButton(model.button.label, { onUpdate(model.button.items) }, model.button.isEnabled)
                isRetryMain -> DialogFilledButton(Messages.MapUpdate.RETRY, onRetry)
                model.canApply -> DialogFilledButton(Messages.MapUpdate.APPLY, onApply)
            }
        },
        dismissButtons = {
            if (model.canRetry && !isRetryMain) DialogTextButton(Messages.MapUpdate.RETRY, onRetry)
            if (model.percent != null) DialogTextButton(Messages.MapUpdate.CANCEL_UPDATE, onCancelUpdate)
            DialogTextButton(Messages.MapUpdate.CLOSE, onClose)
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BodyText(model.version)
            for (row in model.rows) MapUpdateItem(row)
            model.message?.let { message ->
                if (model.isChecking) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        BodyText(message)
                    }
                } else {
                    BodyText(message)
                }
            }
            model.percent?.let { percent -> LinearProgressIndicator({ percent / 100f }, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun MapUpdateItem(row: MapUpdateRow) {
    val scheme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        when (row.status) {
            ItemStatus.UP_TO_DATE -> StatusIcon(JiudgeIcons.CHECK_CIRCLE, scheme.primary)
            ItemStatus.NEWER -> StatusIcon(JiudgeIcons.NEW_RELEASES, scheme.tertiary)
            ItemStatus.CHECK_FAILED -> StatusIcon(JiudgeIcons.ERROR, scheme.error)
            ItemStatus.UNKNOWN -> Spacer(Modifier.width(20.dp))
        }
        Text(
            row.text,
            style = Jiudge.textStyles.body,
            color = if (row.status == ItemStatus.UNKNOWN) scheme.onSurfaceVariant else scheme.onSurface,
        )
    }
}

@Composable
private fun StatusIcon(
    icon: JiudgeIcons,
    tint: Color,
) = JiudgeIcon(icon, contentDescription = null, size = IconSize.SMALL, tint = tint)

@Composable
private fun BodyText(text: String) = Text(text, style = Jiudge.textStyles.body, color = MaterialTheme.colorScheme.onSurface)
