package io.github.nexgus.jiudge.feature.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import io.github.nexgus.jiudge.feature.stats.dateTimeText
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.ui.ConfirmDialog
import io.github.nexgus.jiudge.ui.DangerConfirmDialog
import io.github.nexgus.jiudge.ui.FailureDialog
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.NameDialog
import io.github.nexgus.jiudge.ui.distanceText
import java.time.ZoneId

/** 錄製的對話框. 接續錄製可由檔案管理畫面開始, 因此不限於地圖畫面. */
@Composable
internal fun RecordingDialogHost(control: RecordingControl) {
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
    val canSave = hasEnoughPoints(parts)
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
                confirmEnabled = !dialog.isSaving && canSave,
                dismissEnabled = !dialog.isSaving,
                isError = dialog.isNameTaken,
                hint = Messages.Recording.NOTHING_TO_SAVE.takeUnless { canSave },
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
