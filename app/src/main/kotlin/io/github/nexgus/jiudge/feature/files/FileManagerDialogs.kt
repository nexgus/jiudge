package io.github.nexgus.jiudge.feature.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import io.github.nexgus.jiudge.ui.DangerConfirmDialog
import io.github.nexgus.jiudge.ui.FailureDialog
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightDarkPreview
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.NameDialog

/** 顯示檔案管理畫面的對話框. 放在主 Activity 的最上層, 只放一份. */
@Composable
fun FileManagerDialogs(state: FileManagerState) {
    val dialog by state.dialog.collectAsState()
    FileManagerDialog(dialog, onRename = state::rename, onDelete = state::delete, onDismiss = state::dismissDialog)
}

@Composable
private fun FileManagerDialog(
    dialog: FileDialog?,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        null -> Unit
        is FileDialog.Rename ->
            key(dialog.file) {
                NameDialog(
                    title = Messages.Files.RENAME_TITLE,
                    fieldLabel = Messages.Common.NAME_FIELD,
                    initialName = dialog.name,
                    confirmLabel = Messages.Common.OK,
                    dismissLabel = Messages.Common.CANCEL,
                    onConfirm = onRename,
                    onDismiss = onDismiss,
                    confirmEnabled = !dialog.isBusy,
                    dismissEnabled = !dialog.isBusy,
                    isError = dialog.isError,
                )
            }
        is FileDialog.Delete ->
            DangerConfirmDialog(
                title = Messages.Files.DELETE_TITLE,
                message = dialog.message(),
                confirmLabel = Messages.Files.DELETE,
                dismissLabel = Messages.Common.CANCEL,
                onConfirm = onDelete,
                onDismiss = onDismiss,
            )
        is FileDialog.Failed -> FailureDialog(dialog.title, dialog.message, onDismiss)
    }
}

internal fun FileDialog.Delete.message(): String =
    buildString {
        append(Messages.Files.deleteBody(name))
        if (isOpened) append(Messages.Files.DELETE_ON_MAP)
        if (hasPhotos) append(Messages.Files.DELETE_PHOTOS)
    }

@LightDarkPreview
@Composable
private fun RenameDuplicatePreview() {
    JiudgeTheme { FileManagerDialog(FileDialog.Rename("a", "大崙頭山打卡", isError = true), {}, {}, {}) }
}

@LightDarkPreview
@Composable
private fun DeletePreview() {
    JiudgeTheme { FileManagerDialog(FileDialog.Delete("a", "燦光寮古道-本山-貂山古道", isOpened = true, hasPhotos = true), {}, {}, {}) }
}

@LightDarkPreview
@Composable
private fun FileFailurePreview() {
    JiudgeTheme {
        FileManagerDialog(FileDialog.Failed(Messages.Files.OPEN_FAILED_TITLE, "這個檔案無法讀取。"), {}, {}, {})
    }
}
