package io.github.nexgus.jiudge.feature.planning

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.nexgus.jiudge.ui.ChoiceRow
import io.github.nexgus.jiudge.ui.ConfirmDialog
import io.github.nexgus.jiudge.ui.DangerConfirmDialog
import io.github.nexgus.jiudge.ui.DialogTextButton
import io.github.nexgus.jiudge.ui.FailureDialog
import io.github.nexgus.jiudge.ui.JiudgeDialog
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.NameDialog

@Composable
internal fun PlanDialogHost(editor: PlanEditor) {
    val dialog by editor.dialog.collectAsState()
    dialog?.let {
        PlanDialogContent(
            it,
            onResumeDraft = editor::resumeDraft,
            onDiscardDraft = editor::discardDraft,
            onConfirmDiscard = editor::confirmDiscard,
            onOverwrite = editor::overwrite,
            onSaveAs = editor::askCopyName,
            onSave = editor::save,
            onClose = editor::closeDialog,
        )
    }
}

@Composable
internal fun PlanDialogContent(
    dialog: PlanDialog,
    onResumeDraft: () -> Unit,
    onDiscardDraft: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onOverwrite: () -> Unit,
    onSaveAs: () -> Unit,
    onSave: (String) -> Unit,
    onClose: () -> Unit,
) {
    when (dialog) {
        PlanDialog.Draft ->
            ConfirmDialog(
                title = Messages.Planning.DRAFT_TITLE,
                message = Messages.Planning.DRAFT_BODY,
                confirmLabel = Messages.Planning.KEEP_EDITING,
                dismissLabel = Messages.Planning.DISCARD,
                dangerDismiss = true,
                onConfirm = onResumeDraft,
                onDismiss = onDiscardDraft,
                // 返回鍵不等同放棄, 避免誤觸而刪除草稿.
                onDismissRequest = onClose,
            )
        PlanDialog.Discard ->
            DangerConfirmDialog(
                title = Messages.Planning.DISCARD_TITLE,
                message = Messages.Planning.DISCARD_BODY,
                confirmLabel = Messages.Planning.DISCARD,
                dismissLabel = Messages.Planning.KEEP_EDITING,
                onConfirm = onConfirmDiscard,
                onDismiss = onClose,
            )
        is PlanDialog.Choose ->
            JiudgeDialog(
                onDismissRequest = onClose,
                title = Messages.Planning.SAVE_TITLE,
                confirmButton = { DialogTextButton(Messages.Common.CANCEL, onClose, enabled = !dialog.isSaving) },
            ) {
                val enabled = !dialog.isSaving
                ChoiceRow(Messages.Planning.OVERWRITE, Messages.Planning.overwriteNote(dialog.name), onOverwrite, enabled)
                ChoiceRow(Messages.Planning.SAVE_AS, Messages.Planning.saveAsNote(dialog.name), onSaveAs, enabled)
            }
        is PlanDialog.Save ->
            NameDialog(
                title = if (dialog.isCopy) Messages.Planning.SAVE_AS else Messages.Planning.SAVE_TITLE,
                fieldLabel = Messages.Common.NAME_FIELD,
                initialName = dialog.name,
                confirmLabel = Messages.Planning.SAVE,
                dismissLabel = Messages.Common.CANCEL,
                confirmEnabled = !dialog.isSaving,
                dismissEnabled = !dialog.isSaving,
                isError = dialog.isNameTaken,
                onConfirm = onSave,
                onDismiss = onClose,
            )
        is PlanDialog.Failure -> FailureDialog(title = dialog.title, message = dialog.message, onDismiss = onClose)
    }
}
