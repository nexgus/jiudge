package io.github.nexgus.jiudge.feature.planning

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.nexgus.jiudge.ui.ConfirmDialog
import io.github.nexgus.jiudge.ui.DangerConfirmDialog
import io.github.nexgus.jiudge.ui.FailureDialog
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
        is PlanDialog.Save ->
            NameDialog(
                title = Messages.Planning.SAVE_TITLE,
                fieldLabel = Messages.Common.NAME_FIELD,
                initialName = dialog.name,
                confirmLabel = Messages.Planning.SAVE,
                dismissLabel = Messages.Planning.CANCEL,
                confirmEnabled = !dialog.isSaving,
                isError = dialog.isNameTaken,
                onConfirm = onSave,
                onDismiss = onClose,
            )
        is PlanDialog.Failure -> FailureDialog(title = dialog.title, message = dialog.message, onDismiss = onClose)
    }
}
