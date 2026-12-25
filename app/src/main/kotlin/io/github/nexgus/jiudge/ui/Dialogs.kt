package io.github.nexgus.jiudge.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import kotlin.math.min

/** M3 停用的文字的不透明度. */
private const val DISABLED_ALPHA = 0.38f

/** 一組按鍵中的主要操作. */
@Composable
fun DialogFilledButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Button(onClick = onClick, enabled = enabled) { Text(label, style = Jiudge.textStyles.button) }
}

/**
 * 次要操作.
 *
 * @param danger 以錯誤色文字顯示, 用於與繼續並列的放棄 (UX §4.2).
 */
@Composable
fun DialogTextButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val colors =
        if (danger) {
            ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
        } else {
            ButtonDefaults.textButtonColors()
        }
    TextButton(onClick = onClick, enabled = enabled, colors = colors) { Text(label, style = Jiudge.textStyles.button) }
}

/**
 * 對話框中的一個選項, [note] 說明選擇後的結果 (UX §4.2).
 *
 * @param danger 以錯誤色顯示名稱, 用於不可復原的選項.
 */
@Composable
fun ChoiceRow(
    label: String,
    note: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(label, style = Jiudge.textStyles.button, color = color)
        Text(note, style = Jiudge.textStyles.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 單選項的一列, 整列皆可點選. 各列須放在帶有 `selectableGroup` 的容器中. */
@Composable
fun RadioRow(
    label: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
    enabled: Boolean = true,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = isSelected, enabled = enabled, role = Role.RadioButton, onClick = onSelect),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = isSelected, onClick = null, enabled = enabled)
        Text(
            label,
            style = Jiudge.textStyles.body,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else DISABLED_ALPHA),
        )
    }
}

/** 不可復原操作的確認按鍵, 以錯誤色填色. */
@Composable
fun DialogDangerButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
    ) { Text(label, style = Jiudge.textStyles.button) }
}

/**
 * 各對話框的基礎. 標題與內容放在同一個可捲動的區域, 字級放大或橫式時長標題也不被截斷.
 *
 * @param dismissButtons 數個按鍵時直接並列, 不以 Row 包住, M3 才能在放不下時改為上下排列.
 * @param canDismiss 按返回鍵與點選對話框外是否有作用.
 */
@Composable
fun JiudgeDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: (@Composable () -> Unit)? = null,
    dismissButtons: (@Composable () -> Unit)? = null,
    canDismiss: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        confirmButton = confirmButton,
        dismissButton = dismissButtons,
        icon = icon,
        properties = DialogProperties(dismissOnBackPress = canDismiss, dismissOnClickOutside = canDismiss),
        text = {
            val scroll = rememberScrollState()
            Column {
                Column(Modifier.weight(1f, fill = false).verticalScroll(scroll)) {
                    if (title != null) {
                        // 有圖示時標題置中, 同 M3 的排列.
                        Text(
                            text = title,
                            style = Jiudge.textStyles.dialogTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = if (icon != null) TextAlign.Center else TextAlign.Start,
                            modifier =
                                (if (icon != null) Modifier.fillMaxWidth() else Modifier)
                                    .semantics { heading() },
                        )
                        if (content != null) Spacer(Modifier.height(16.dp))
                    }
                    content?.invoke(this)
                }
                // 表示內容未完全顯示.
                if (scroll.canScrollForward || scroll.canScrollBackward) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        },
    )
}

/**
 * 一般的對話框. 只有 [confirmLabel] 時為單一按鍵的告知.
 *
 * @param onDismiss 按下 [dismissLabel] 時呼叫.
 * @param onDismissRequest 按返回鍵或點選對話框外時呼叫; 該操作不等同取消鍵時另行指定.
 */
@Composable
fun ConfirmDialog(
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    title: String? = null,
    dismissLabel: String? = null,
    dangerDismiss: Boolean = false,
    onDismissRequest: () -> Unit = onDismiss,
) {
    JiudgeDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        confirmButton = { DialogFilledButton(confirmLabel, onConfirm) },
        dismissButtons = dismissLabel?.let { { DialogTextButton(it, onDismiss, danger = dangerDismiss) } },
    ) { DialogMessage(message) }
}

/** 不可復原操作的確認. */
@Composable
fun DangerConfirmDialog(
    message: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    title: String? = null,
) {
    JiudgeDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmButton = { DialogDangerButton(confirmLabel, onConfirm) },
        dismissButtons = { DialogTextButton(dismissLabel, onDismiss) },
    ) { DialogMessage(message) }
}

/** 資料未能寫入或讀取, 或工作失敗 (UX §4.6). */
@Composable
fun FailureDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    confirmLabel: String = Messages.Common.OK,
) {
    JiudgeDialog(
        onDismissRequest = onDismiss,
        title = title,
        icon = {
            JiudgeIcon(JiudgeIcons.ERROR, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        },
        confirmButton = { DialogTextButton(confirmLabel, onDismiss) },
    ) { DialogMessage(message) }
}

/**
 * 名稱欄的對話框 (UX §4.8). 名稱為空白時確認鍵停用.
 *
 * @param onConfirm 收到 [NameInput.normalize] 後的名稱.
 * @param neutralLabel 第三個按鍵, 例如結束錄製的不儲存.
 * @param confirmEnabled 名稱以外停用確認鍵的條件.
 * @param isError 因名稱重複而重新顯示時傳 true, [initialName] 傳使用者原本的輸入. 說明顯示於名稱欄下方,
 *   因為限時訊息會被對話框與鍵盤遮住. 使用者修改名稱後即消失.
 * @param errorText 名稱重複的說明.
 * @param hint 名稱欄下方的說明, 例如確認鍵停用的原因. 名稱重複的說明優先於它.
 * @param isFocused 名稱欄取得焦點並顯示鍵盤. 橫式時鍵盤會遮住 [content].
 * @param content 名稱欄之下的其他欄位.
 */
@Composable
fun NameDialog(
    title: String,
    fieldLabel: String,
    initialName: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    neutralLabel: String? = null,
    onNeutral: () -> Unit = {},
    confirmEnabled: Boolean = true,
    dismissEnabled: Boolean = true,
    isError: Boolean = false,
    errorText: String = Messages.Common.NAME_TAKEN,
    hint: String? = null,
    isFocused: Boolean = true,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    var value by rememberSaveable(initialName, stateSaver = TextFieldValue.Saver) {
        val text = NameInput.take(initialName, NameInput.MAX_LENGTH)
        mutableStateOf(TextFieldValue(text, TextRange(text.length)))
    }
    // 最後一次組字完成的內容, 作為字數限制的比較基準.
    var committed by rememberSaveable(initialName) { mutableStateOf(value.text) }
    val focusRequester = remember { FocusRequester() }
    val name = NameInput.normalize(value.text)
    val canConfirm = confirmEnabled && name.isNotEmpty()
    val showsError = isError && value.text == initialName
    val supporting = if (showsError) errorText else hint
    JiudgeDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmButton = { DialogFilledButton(confirmLabel, { onConfirm(name) }, enabled = canConfirm) },
        dismissButtons = {
            if (neutralLabel != null) DialogTextButton(neutralLabel, onNeutral)
            DialogTextButton(dismissLabel, onDismiss, enabled = dismissEnabled)
        },
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { new ->
                // 組字中 (例如注音符號) 不限制, 否則接近上限時無法輸入中文.
                value =
                    if (new.composition != null) {
                        new
                    } else {
                        val accepted = NameInput.limit(committed, new.text)
                        committed = accepted
                        if (accepted == new.text) {
                            new
                        } else {
                            TextFieldValue(accepted, TextRange(min(new.selection.end, accepted.length)))
                        }
                    }
            },
            label = { Text(fieldLabel) },
            singleLine = true,
            isError = showsError,
            supportingText = supporting?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (canConfirm) onConfirm(name) }),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        )
        content()
        LaunchedEffect(isFocused) { if (isFocused) focusRequester.requestFocus() }
    }
}

@Composable
private fun DialogMessage(message: String) {
    Text(message, style = Jiudge.textStyles.body)
}

@LightDarkPreview
@Composable
private fun ConfirmDialogPreview() {
    JiudgeTheme {
        ConfirmDialog(
            title = Messages.Permission.BATTERY_TITLE,
            message = Messages.Permission.BATTERY_BODY,
            confirmLabel = Messages.Permission.BATTERY_ALLOW,
            dismissLabel = Messages.Permission.SKIP,
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@LightDarkPreview
@Composable
private fun DangerConfirmDialogPreview() {
    JiudgeTheme {
        DangerConfirmDialog(
            title = "刪除",
            message = "確定要刪除「大屯山」嗎？刪除後無法復原。",
            confirmLabel = "刪除",
            dismissLabel = Messages.Common.CANCEL,
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@LightDarkPreview
@Composable
private fun FailureDialogPreview() {
    JiudgeTheme {
        FailureDialog(title = Messages.Common.SAVE_FAILED_TITLE, message = "儲存空間不足", onDismiss = {})
    }
}

@LightDarkPreview
@Composable
private fun NameDialogPreview() {
    JiudgeTheme {
        NameDialog(
            title = "結束錄製",
            fieldLabel = "名稱",
            initialName = "2026-12-23_083000",
            confirmLabel = "儲存",
            dismissLabel = Messages.Common.CANCEL,
            neutralLabel = "不儲存",
            onConfirm = {},
            onDismiss = {},
        )
    }
}
