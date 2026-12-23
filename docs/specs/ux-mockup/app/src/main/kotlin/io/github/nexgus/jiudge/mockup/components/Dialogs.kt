package io.github.nexgus.jiudge.mockup.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import io.github.nexgus.jiudge.mockup.text.DialogText
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym

/** 名稱最長 50 字 (PES §6.1). */
const val NAME_MAX_LENGTH = 50

/**
 * 危險確認對話框 (UX §4.2): 確認刪除, 不儲存, 從軌跡移除, 取消有變更的編輯.
 * 確認按鍵以錯誤色填色, 文字為錯誤色上的文字; 取消按鍵為文字按鍵.
 * 文字取自 [text] 的 title, body, confirm 與 dismiss.
 */
@Composable
fun DangerConfirmDialog(
    text: DialogText,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = text.title?.let { { Text(it, style = Jiudge.type.dialogTitle) } },
        text = text.body?.let { { Text(it, style = Jiudge.type.body) } },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
            ) { Text(text.confirm.orEmpty(), style = Jiudge.type.button) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(text.dismiss.orEmpty(), style = Jiudge.type.button) } },
    )
}

/**
 * 失敗對話框 (UX §4.6): 頂端為錯誤色的錯誤圖示. 用於資料未能寫入或讀取, 或工作失敗.
 * 文字取自 [text] 的 title, body 與 confirm ("確定").
 */
@Composable
fun FailureDialog(
    text: DialogText,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { JIcon(Sym.ERROR, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = text.title?.let { { Text(it, style = Jiudge.type.dialogTitle) } },
        text = text.body?.let { { Text(it, style = Jiudge.type.body) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(text.confirm ?: "確定", style = Jiudge.type.button) } },
    )
}

/**
 * 一般的確認對話框 (UX §4.2): 主要操作為填色按鍵, 其餘為文字按鍵.
 * [dangerDismiss] 為 true 時取消側的按鍵以錯誤色文字顯示 (例 "未儲存的規劃" 的 "放棄").
 */
@Composable
fun ConfirmDialog(
    text: DialogText,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onDismissRequest: () -> Unit = onDismiss,
    dangerDismiss: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = text.title?.let { { Text(it, style = Jiudge.type.dialogTitle) } },
        text = text.body?.let { { Text(it, style = Jiudge.type.body) } },
        confirmButton = { Button(onClick = onConfirm) { Text(text.confirm.orEmpty(), style = Jiudge.type.button) } },
        dismissButton =
            text.dismiss?.let {
                {
                    TextButton(onClick = onDismiss) {
                        Text(
                            it,
                            style = Jiudge.type.button,
                            color = if (dangerDismiss) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            },
    )
}

/**
 * 名稱欄對話框 (UX §4.8): 儲存規劃路線, 改名, 匯入 GPX, 結束錄製.
 *
 * 名稱欄在對話框開啟時取得焦點並顯示鍵盤; 輸入欄不接受超過 50 字; 名稱前後空白去除後為空白時確認鍵停用 (PES §6.1).
 * 名稱重複時由呼叫端重新顯示對話框並傳 [isError] = true, 名稱欄以錯誤樣式顯示, 訊息在欄位下方, 修改名稱後消失.
 * 輸入內容跨旋轉保留.
 *
 * @param text 標題, 欄位名稱 (field), 確認鍵 (confirm), 取消鍵 (dismiss), 第三個按鍵 (neutral, 結束錄製的 "不儲存").
 * @param initialName 預填的名稱; 超過 50 字時只預填前 50 字.
 * @param onConfirm 以去除前後空白的名稱回呼.
 * @param confirmEnabled 其他停用確認鍵的條件 (例: 本次錄製少於 2 點時 "儲存" 停用).
 * @param key 對話框重新開啟時重設輸入的鍵; 同一個 key 期間保留輸入.
 */
@Composable
fun NameFieldDialog(
    text: DialogText,
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    onNeutral: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    isError: Boolean = false,
    key: String = "name-dialog",
) {
    var value by rememberSaveable(key, stateSaver = TextFieldValue.Saver) {
        val init = initialName.take(NAME_MAX_LENGTH)
        androidx.compose.runtime.mutableStateOf(TextFieldValue(init, TextRange(init.length)))
    }
    var submitted by rememberSaveable(key) { androidx.compose.runtime.mutableStateOf(initialName.trim()) }
    val focus = remember { FocusRequester() }
    val trimmed = value.text.trim()
    val showsError = isError && trimmed == submitted
    AlertDialog(
        onDismissRequest = onDismiss,
        title = text.title?.let { { Text(it, style = Jiudge.type.dialogTitle) } },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { v -> value = if (v.text.length <= NAME_MAX_LENGTH) v else v.copy(text = v.text.take(NAME_MAX_LENGTH)) },
                    label = text.field?.let { { Text(it) } },
                    singleLine = true,
                    isError = showsError,
                    supportingText = if (showsError) ({ Text(Msg.Common.DUPLICATE_NAME) }) else null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                // 在對話框自己的組合中, 名稱欄放置後才要求焦點.
                LaunchedEffect(key, isError) { focus.requestFocus() }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    submitted = trimmed
                    onConfirm(trimmed)
                },
                enabled = confirmEnabled && trimmed.isNotEmpty(),
            ) {
                Text(text.confirm.orEmpty(), style = Jiudge.type.button)
            }
        },
        dismissButton = {
            Row {
                if (onNeutral != null && text.neutral != null) {
                    TextButton(onClick = onNeutral) { Text(text.neutral, style = Jiudge.type.button) }
                }
                TextButton(onClick = onDismiss) { Text(text.dismiss.orEmpty(), style = Jiudge.type.button) }
            }
        },
    )
}
