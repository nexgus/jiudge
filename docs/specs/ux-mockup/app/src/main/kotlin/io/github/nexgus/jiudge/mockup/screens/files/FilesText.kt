package io.github.nexgus.jiudge.mockup.screens.files

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import io.github.nexgus.jiudge.mockup.theme.Jiudge

/**
 * 檔案管理畫面與統計畫面用到, 而 Msg 與 Labels 沒有收錄的文字. 皆為空殼模擬 Android 系統畫面所需,
 * 不屬於產品畫面, 因此標明 "非產品畫面".
 */
internal object FilesText {
    const val PICKER_TITLE = "選擇 GPX 檔（非產品畫面）"
    const val SHARE_TITLE = "分享（非產品畫面）"
    const val SHARE_BODY = "這裡會開啟 Android 的分享選單，使用者選擇通訊軟體或其他 App 即完成分享。"
    const val CANCEL = "取消"
    const val CLOSE = "關閉"
}

/** 模擬 Android 的分享選單 (PES §10.2). 關閉時不分享任何東西. */
@Composable
fun ShareSheetSimDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(FilesText.SHARE_TITLE, style = Jiudge.type.dialogTitle) },
        text = { Text(FilesText.SHARE_BODY, style = Jiudge.type.body) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(FilesText.CLOSE, style = Jiudge.type.button) } },
    )
}
