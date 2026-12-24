package io.github.nexgus.jiudge.feature.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.feature.stats.dateTimeText
import io.github.nexgus.jiudge.service.recording.GuidanceTarget
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.ui.ConfirmDialog
import io.github.nexgus.jiudge.ui.DangerConfirmDialog
import io.github.nexgus.jiudge.ui.DialogTextButton
import io.github.nexgus.jiudge.ui.FailureDialog
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeDialog
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.NameDialog
import io.github.nexgus.jiudge.ui.distanceText
import java.time.ZoneId

/** 錄製與導引的對話框. 接續錄製可由檔案管理畫面開始, 因此不限於地圖畫面. */
@Composable
internal fun RecordingDialogHost(state: MapScreenState) {
    val control = state.recording
    val dialog by control.dialog.collectAsState()
    val failure by control.failure.collectAsState()
    when (val shown = dialog) {
        is RecordingDialog.Continue ->
            ConfirmDialog(
                title = Messages.Recording.CONTINUE_TITLE,
                message = Messages.Recording.continueBody(shown.name),
                confirmLabel = Messages.Recording.CONTINUE_CONFIRM,
                dismissLabel = Messages.Recording.CANCEL,
                onConfirm = control::confirmContinue,
                onDismiss = control::closeDialog,
            )
        is RecordingDialog.End -> EndDialogs(shown, isFailureShown = failure != null, control)
        is RecordingDialog.Recovered ->
            ConfirmDialog(
                title = Messages.Recording.RECOVERED_TITLE,
                message =
                    Messages.Recording.recoveredBody(
                        dateTimeText(shown.info.startedAt, ZoneId.systemDefault()),
                        distanceText(shown.info.distanceM),
                    ),
                confirmLabel = Messages.Recording.RESUME,
                dismissLabel = Messages.Recording.RECOVERED_END,
                onConfirm = control::resume,
                onDismiss = control::askEnd,
                // 返回鍵只關閉對話框, 錄製維持已暫停 (PES §9.4).
                onDismissRequest = control::closeDialog,
            )
        RecordingDialog.Guidance -> {
            val routes by state.routes.collectAsState()
            val guidance by RecordingStatus.guidance.collectAsState()
            val parts by RecordingStatus.parts.collectAsState()
            GuidanceDialog(
                routes = routes,
                target = guidance?.target,
                canBacktrack = hasEnoughPoints(parts),
                onRoute = state::guideTo,
                onBacktrack = control::backtrack,
                onReverse = control::reverseGuidance,
                onEnd = control::endGuidance,
                onClose = control::closeDialog,
            )
        }
        is RecordingDialog.Direction ->
            ConfirmDialog(
                title = Messages.Guidance.DIRECTION_TITLE,
                message = Messages.Guidance.directionBody(shown.target.name),
                confirmLabel = Messages.Guidance.DIRECTION_REVERSED,
                dismissLabel = Messages.Guidance.DIRECTION_ORIGINAL,
                onConfirm = { control.chooseDirection(reversed = true) },
                onDismiss = { control.chooseDirection(reversed = false) },
                // 返回鍵不等同選擇一個方向, 導引維持不變.
                onDismissRequest = control::closeDialog,
            )
        null -> Unit
    }
    failure?.let { FailureDialog(it.title, it.message, control::dismissFailure) }
}

/**
 * 顯示不儲存的確認或失敗的說明時, 收起名稱欄的對話框, 使畫面上只有一個對話框. 返回時名稱欄仍為原本的輸入.
 */
@Composable
private fun EndDialogs(
    dialog: RecordingDialog.End,
    isFailureShown: Boolean,
    control: RecordingControl,
) {
    val parts by RecordingStatus.parts.collectAsState()
    val source by RecordingStatus.sourceFile.collectAsState()
    val sourceName by RecordingStatus.name.collectAsState()
    val inputs = rememberSaveableStateHolder()
    if (!dialog.isDiscarding && !isFailureShown) {
        inputs.SaveableStateProvider(RecordingDialog.End::class.java.name) {
            NameDialog(
                title = Messages.Recording.END_TITLE,
                fieldLabel = Messages.Common.NAME_FIELD,
                initialName = dialog.name,
                confirmLabel = Messages.Recording.SAVE,
                dismissLabel = Messages.Recording.CANCEL,
                neutralLabel = Messages.Recording.DISCARD,
                onNeutral = control::askDiscard,
                confirmEnabled = !dialog.isSaving && hasEnoughPoints(parts),
                isError = dialog.isNameTaken,
                onConfirm = control::save,
                onDismiss = control::closeDialog,
            )
        }
    }
    if (dialog.isDiscarding) {
        DangerConfirmDialog(
            title = Messages.Recording.DISCARD_TITLE,
            message = if (source == null) Messages.Recording.DISCARD_NEW else Messages.Recording.discardContinued(sourceName),
            confirmLabel = Messages.Recording.DISCARD,
            dismissLabel = Messages.Recording.CANCEL,
            onConfirm = control::confirmDiscard,
            onDismiss = control::cancelDiscard,
        )
    }
}

/**
 * 選擇導引的對象 (PES §9.8). 選擇一項即生效.
 *
 * @param routes 已開啟的路線, 由下層到上層.
 * @param target 目前的對象, 沒有導引時為 null.
 */
@Composable
internal fun GuidanceDialog(
    routes: List<OpenedPath>,
    target: GuidanceTarget?,
    canBacktrack: Boolean,
    onRoute: (Long) -> Unit,
    onBacktrack: () -> Unit,
    onReverse: () -> Unit,
    onEnd: () -> Unit,
    onClose: () -> Unit,
) {
    val guided = guidedPath(routes, target)
    val isBacktracking = target == GuidanceTarget.Backtrack
    JiudgeDialog(
        onDismissRequest = onClose,
        title = Messages.Guidance.TITLE,
        confirmButton = { DialogTextButton(Messages.Guidance.CLOSE, onClose) },
    ) {
        for (route in routes.asReversed()) {
            val isCurrent = route === guided
            GuidanceRow(route.path.name, { onRoute(route.id) }, isCurrent = isCurrent) {
                KindLabel(route.path.kind, Modifier.padding(top = 2.dp), isGuided = isCurrent)
            }
        }
        GuidanceRow(Messages.Guidance.BACKTRACK, onBacktrack, isCurrent = isBacktracking, isEnabled = canBacktrack)
        if (target != null) {
            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
            GuidanceRow(Messages.Guidance.REVERSE, onReverse, isEnabled = !isBacktracking)
            GuidanceRow(Messages.Guidance.END, onEnd)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuidanceRow(
    label: String,
    onClick: () -> Unit,
    isCurrent: Boolean = false,
    isEnabled: Boolean = true,
    detail: @Composable () -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = isEnabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp)
            .alpha(if (isEnabled) 1f else DISABLED_ALPHA),
        verticalArrangement = Arrangement.Center,
    ) {
        val color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        // 名稱過長時截斷, 而註明完整顯示. 同一行放不下時註明移到下一行.
        FlowRow {
            Text(
                label,
                style = Jiudge.textStyles.body,
                color = color,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (isCurrent) Text(Messages.Guidance.CURRENT_MARK, style = Jiudge.textStyles.body, color = color, maxLines = 1)
        }
        detail()
    }
}
