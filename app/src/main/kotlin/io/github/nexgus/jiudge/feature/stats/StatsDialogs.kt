package io.github.nexgus.jiudge.feature.stats

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.core.paths.HiddenPlace
import io.github.nexgus.jiudge.ui.DialogTextButton
import io.github.nexgus.jiudge.ui.FailureDialog
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeDialog
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.NameDialog

/** 統計畫面的對話框 (PES §8.4). 計算失敗的對話框關閉後, 統計畫面隨之關閉. */
@Composable
internal fun StatsDialogs(
    ui: StatsUi,
    actions: StatsActions,
) {
    when (val dialog = ui.dialog) {
        is StatsDialog.Add ->
            NameDialog(
                title = Messages.Stats.ADD_PLACE,
                fieldLabel = Messages.Common.NAME_FIELD,
                initialName = "",
                confirmLabel = Messages.Stats.ADD,
                dismissLabel = Messages.Common.CANCEL,
                onConfirm = actions.onName,
                onDismiss = actions.onDismissDialog,
            )

        is StatsDialog.Rename ->
            NameDialog(
                title = Messages.Stats.RENAME_PLACE_TITLE,
                fieldLabel = Messages.Common.NAME_FIELD,
                initialName = dialog.name,
                confirmLabel = Messages.Common.OK,
                dismissLabel = Messages.Common.CANCEL,
                onConfirm = actions.onName,
                onDismiss = actions.onDismissDialog,
            )

        StatsDialog.Hidden -> HiddenPlacesDialog(ui.hidden, actions.onRestore, actions.onDismissDialog)

        null -> Unit
    }
    if (ui.failure != null) FailureDialog(Messages.Stats.FAILED_TITLE, ui.failure, onDismiss = actions.onClose)
}

/** 地點寫入失敗. 統計畫面關閉後按 "復原" 也可能失敗, 因此須顯示於任一個畫面之上. */
@Composable
internal fun PlaceFailureDialog(state: StatsScreenState) {
    val reason by state.placeFailure.collectAsState()
    reason?.let { FailureDialog(Messages.Stats.PLACE_FAILED_TITLE, it, onDismiss = state::dismissPlaceFailure) }
}

@Composable
private fun HiddenPlacesDialog(
    places: List<HiddenPlace>,
    onRestore: (HiddenPlace) -> Unit,
    onDismiss: () -> Unit,
) {
    JiudgeDialog(
        onDismissRequest = onDismiss,
        title = Messages.Stats.HIDDEN_PLACES,
        confirmButton = { DialogTextButton(Messages.Stats.CLOSE, onDismiss) },
    ) {
        for (place in places) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(place.name, style = Jiudge.textStyles.body, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        placeKindName(place.kind),
                        style = Jiudge.textStyles.secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DialogTextButton(Messages.Stats.RESTORE, { onRestore(place) })
            }
        }
    }
}
