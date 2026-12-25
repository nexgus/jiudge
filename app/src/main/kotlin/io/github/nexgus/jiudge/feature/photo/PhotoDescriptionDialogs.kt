package io.github.nexgus.jiudge.feature.photo

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nexgus.jiudge.ui.DialogFilledButton
import io.github.nexgus.jiudge.ui.DialogTextButton
import io.github.nexgus.jiudge.ui.FailureDialog
import io.github.nexgus.jiudge.ui.JiudgeDialog
import io.github.nexgus.jiudge.ui.Messages

/** 輸入欄最多顯示的行數, 超過時在欄內捲動 (PIS §6.7). */
private const val MAX_LINES = 5

/** "照片描述" 對話框與它的儲存失敗告知. 全部的畫面共用一處. */
@Composable
fun PhotoDescriptionDialogs(editor: PhotoDescriptionEditor) {
    val dialog by editor.dialog.collectAsStateWithLifecycle()
    dialog?.let { PhotoDescriptionDialog(it, editor::save, editor::cancel, editor::dismissFailure) }
}

/** 儲存失敗的告知取代對話框, 關閉後回到對話框, 保留輸入的文字. 畫面上同時只有一個對話框. */
@Composable
internal fun PhotoDescriptionDialog(
    dialog: DescriptionDialog,
    onSave: (String) -> Unit,
    onCancel: () -> Unit,
    onDismissFailure: () -> Unit,
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(dialog.text, TextRange(dialog.text.length)))
    }
    // 最後一次組字完成的內容, 作為字數限制的比較基準.
    var committed by rememberSaveable { mutableStateOf(dialog.text) }

    if (dialog.failure != null) {
        FailureDialog(
            title = Messages.Common.SAVE_FAILED_TITLE,
            message = Messages.Common.saveFailedBody(dialog.failure.reason),
            onDismiss = onDismissFailure,
        )
        return
    }

    // 組字中按下儲存時, 尚未套用上限.
    val save = { onSave(DescriptionInput.limit(committed, value.text)) }
    val focusRequester = remember { FocusRequester() }
    JiudgeDialog(
        onDismissRequest = onCancel,
        title = Messages.Photos.DESCRIPTION_TITLE,
        confirmButton = { DialogFilledButton(Messages.Photos.SAVE, save, enabled = !dialog.isSaving) },
        dismissButtons = { DialogTextButton(Messages.Photos.CANCEL, onCancel, enabled = !dialog.isSaving) },
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { new ->
                val text = DescriptionInput.singleLine(new.text)
                val typed =
                    if (text == new.text) {
                        new
                    } else {
                        val cursor = DescriptionInput.singleLine(new.text.substring(0, new.selection.end)).length
                        TextFieldValue(text, TextRange(cursor))
                    }
                // 組字中 (例如注音符號) 不限制, 否則接近上限時無法輸入中文.
                value =
                    if (typed.composition != null) {
                        typed
                    } else {
                        val accepted = DescriptionInput.limit(committed, typed.text)
                        committed = accepted
                        if (accepted == typed.text) {
                            typed
                        } else {
                            // 游標停在插入部分被截短之處.
                            val cursor = typed.selection.end - (typed.text.length - accepted.length)
                            TextFieldValue(accepted, TextRange(cursor.coerceIn(0, accepted.length)))
                        }
                    }
            },
            readOnly = dialog.isSaving,
            label = { Text(Messages.Photos.DESCRIPTION_FIELD) },
            maxLines = MAX_LINES,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        )
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
    }
}
