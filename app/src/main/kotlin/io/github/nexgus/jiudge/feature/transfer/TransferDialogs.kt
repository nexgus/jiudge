package io.github.nexgus.jiudge.feature.transfer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import io.github.nexgus.jiudge.core.paths.TimeProblem
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.ui.ChoiceRow
import io.github.nexgus.jiudge.ui.DialogTextButton
import io.github.nexgus.jiudge.ui.FailureDialog
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeDialog
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightDarkPreview
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.NameDialog
import io.github.nexgus.jiudge.ui.RadioRow

/** 顯示匯入的對話框與讀取期間的處理中標示. 放在主 Activity 的最上層, 只放一份. */
@Composable
fun ImportDialogs(importer: ImportCoordinator) {
    val dialog by importer.dialog.collectAsState()
    ImportDialogContent(
        dialog,
        onCancelReading = importer::cancelReading,
        onSelect = importer::select,
        onConfirm = importer::confirm,
        onCancel = importer::cancel,
        onDismissFailure = importer::dismissFailure,
    )
}

/** 顯示匯出與影片製作的失敗, 以及檔名已存在時的選擇. 放在主 Activity 的最上層, 只放一份. */
@Composable
fun ExportDialogs(exporter: ExportCoordinator) {
    val failure by exporter.failure.collectAsState()
    val dialog by exporter.dialog.collectAsState()
    val videoFailure by exporter.videoFailure.collectAsState()
    videoFailure?.let { FailureDialog(Messages.MakeVideo.FAILED_TITLE, it, exporter::dismissVideoFailure) }
    failure?.let {
        val title = if (it.isSharing) Messages.Export.SHARE_FAILED_TITLE else Messages.Export.FAILED_TITLE
        FailureDialog(title, it.reason, exporter::dismissFailure)
    }
    when (val shown = dialog) {
        null -> Unit
        is ExportDialog.Exists ->
            ExistsDialog(shown, exporter::replace, exporter::autoNumber, exporter::askName, exporter::cancel)
        is ExportDialog.Rename ->
            NameDialog(
                title = Messages.Export.RENAME,
                fieldLabel = Messages.Export.RENAME_FIELD,
                initialName = shown.name,
                confirmLabel = Messages.Export.RENAME_CONFIRM,
                dismissLabel = Messages.Common.CANCEL,
                onConfirm = exporter::rename,
                onDismiss = exporter::cancel,
                isError = shown.isError,
                errorText = Messages.Export.NAME_TAKEN,
            )
    }
}

/** 匯出的檔名已存在時的選擇 (PES 第 10 章). 各選項附上結果, 使用者不必猜測. */
@Composable
private fun ExistsDialog(
    dialog: ExportDialog.Exists,
    onReplace: () -> Unit,
    onNumber: () -> Unit,
    onRename: () -> Unit,
    onCancel: () -> Unit,
) {
    JiudgeDialog(
        onDismissRequest = onCancel,
        title = Messages.Export.EXISTS_TITLE,
        confirmButton = { DialogTextButton(Messages.Common.CANCEL, onCancel) },
    ) {
        Text(Messages.Export.existsBody(dialog.fileName), Modifier.padding(bottom = 8.dp), style = Jiudge.textStyles.body)
        ChoiceRow(Messages.Export.REPLACE, Messages.Export.REPLACE_NOTE, onReplace, danger = true)
        ChoiceRow(Messages.Export.AUTO_NUMBER, Messages.Export.autoNumberNote(dialog.numbered), onNumber)
        ChoiceRow(Messages.Export.RENAME, Messages.Export.RENAME_NOTE, onRename)
    }
}

@Composable
private fun ImportDialogContent(
    dialog: ImportDialog?,
    onCancelReading: () -> Unit = {},
    onSelect: (PathKind) -> Unit = {},
    onConfirm: (String) -> Unit = {},
    onCancel: () -> Unit = {},
    onDismissFailure: () -> Unit = {},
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
                dismissEnabled = !dialog.isSaving,
                isError = dialog.isError,
                isFocused = dialog.isError,
            ) { KindChoice(dialog, onSelect) }
        is ImportDialog.Failed -> FailureDialog(dialog.title, dialog.message, onDismissFailure)
    }
}

/** 匯入的種類 (PES §6.4). 不能選擇錄製軌跡時, 原因顯示於選項之下. */
@Composable
private fun KindChoice(
    dialog: ImportDialog.Name,
    onSelect: (PathKind) -> Unit,
) {
    Column(Modifier.padding(top = 8.dp).selectableGroup()) {
        for (kind in listOf(PathKind.TRACK, PathKind.PLAN)) {
            RadioRow(
                label = if (kind == PathKind.TRACK) Messages.MapRoutes.TRACK else Messages.MapRoutes.PLAN,
                isSelected = dialog.kind == kind,
                onSelect = { onSelect(kind) },
                enabled = !dialog.isSaving && (kind == PathKind.PLAN || dialog.problem == null),
            )
        }
    }
    if (dialog.problem != null) {
        Text(
            when (dialog.problem) {
                TimeProblem.NONE -> Messages.Import.NO_TIME
                TimeProblem.PARTIAL -> Messages.Import.PARTIAL_TIME
                TimeProblem.REVERSED -> Messages.Import.REVERSED_TIME
            },
            Modifier.padding(top = 4.dp),
            style = Jiudge.textStyles.secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
    JiudgeTheme { ImportDialogContent(ImportDialog.Reading) }
}

@LightDarkPreview
@Preview(name = "橫式", widthDp = 740, heightDp = 360)
@Preview(name = "鍵盤開啟", widthDp = 360, heightDp = 320)
@Composable
private fun ImportNamePreview() {
    JiudgeTheme { ImportDialogContent(ImportDialog.Name("合歡山北峰步道")) }
}

@LightDarkPreview
@Preview(name = "橫式", widthDp = 740, heightDp = 360)
@Preview(name = "鍵盤開啟", widthDp = 360, heightDp = 320)
@Composable
private fun ImportPlanOnlyPreview() {
    JiudgeTheme {
        ImportDialogContent(ImportDialog.Name("合歡山北峰步道", PathKind.PLAN, TimeProblem.REVERSED, isError = true))
    }
}

@LightDarkPreview
@Composable
private fun ImportFailurePreview() {
    JiudgeTheme {
        ImportDialogContent(ImportDialog.Failed(Messages.Import.FAILED_TITLE, Messages.Import.TOO_LARGE))
    }
}

@LightDarkPreview
@Composable
private fun ExportExistsPreview() {
    JiudgeTheme { ExistsDialog(ExportDialog.Exists("玉山.gpx", "玉山 (2).gpx"), {}, {}, {}, {}) }
}
