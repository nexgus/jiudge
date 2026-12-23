package io.github.nexgus.jiudge.feature.transfer

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import io.github.nexgus.jiudge.ui.FailureDialog
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightDarkPreview
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.NameDialog

/** 顯示匯入的對話框與讀取期間的處理中標示. 放在主 Activity 的最上層, 只放一份. */
@Composable
fun ImportDialogs(importer: ImportCoordinator) {
    val dialog by importer.dialog.collectAsState()
    ImportDialogContent(
        dialog,
        onCancelReading = importer::cancelReading,
        onConfirm = importer::confirm,
        onCancel = importer::cancel,
        onDismissFailure = importer::dismissFailure,
    )
}

/** 顯示匯出的失敗. 放在主 Activity 的最上層, 只放一份. */
@Composable
fun ExportDialogs(exporter: ExportCoordinator) {
    val failure by exporter.failure.collectAsState()
    failure?.let { FailureDialog(Messages.Export.FAILED_TITLE, it, exporter::dismissFailure) }
}

@Composable
private fun ImportDialogContent(
    dialog: ImportDialog?,
    onCancelReading: () -> Unit,
    onConfirm: (String) -> Unit,
    onCancel: () -> Unit,
    onDismissFailure: () -> Unit,
) {
    when (dialog) {
        null -> Unit
        ImportDialog.Reading -> ReadingIndicator(onCancelReading)
        is ImportDialog.Name ->
            NameDialog(
                title = Messages.Import.TITLE,
                fieldLabel = Messages.Common.NAME_FIELD,
                initialName = dialog.name,
                confirmLabel = Messages.Import.CONFIRM,
                dismissLabel = Messages.Common.CANCEL,
                onConfirm = onConfirm,
                onDismiss = onCancel,
                confirmEnabled = !dialog.isSaving,
                isError = dialog.isError,
            )
        is ImportDialog.Failed -> FailureDialog(dialog.title, dialog.message, onDismissFailure)
    }
}

/** 處理中的標示 (UX §4.6). 以對話框的視窗顯示, 使期間不能操作其下的畫面. */
@Composable
private fun ReadingIndicator(onCancel: () -> Unit) {
    Dialog(onCancel, DialogProperties(dismissOnClickOutside = false)) {
        // 較小的檔案立即讀完, 其下的畫面變暗再恢復會造成閃爍.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.large,
            shadowElevation = 6.dp,
        ) {
            CircularProgressIndicator(Modifier.padding(24.dp))
        }
    }
}

@LightDarkPreview
@Composable
private fun ReadingPreview() {
    JiudgeTheme { ImportDialogContent(ImportDialog.Reading, {}, {}, {}, {}) }
}

@LightDarkPreview
@Composable
private fun ImportNamePreview() {
    JiudgeTheme { ImportDialogContent(ImportDialog.Name("合歡山北峰步道"), {}, {}, {}, {}) }
}

@LightDarkPreview
@Composable
private fun ImportFailurePreview() {
    JiudgeTheme {
        ImportDialogContent(ImportDialog.Failed(Messages.Import.FAILED_TITLE, Messages.Import.TOO_LARGE), {}, {}, {}, {})
    }
}
