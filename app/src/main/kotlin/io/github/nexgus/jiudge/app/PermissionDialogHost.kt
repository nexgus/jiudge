package io.github.nexgus.jiudge.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.nexgus.jiudge.ui.ConfirmDialog
import io.github.nexgus.jiudge.ui.Messages

/** 顯示 [coordinator] 目前的說明對話框. 放在各畫面之上, 使任何畫面皆可要求權限. */
@Composable
fun PermissionDialogHost(coordinator: PermissionCoordinator) {
    val dialog by coordinator.dialog.collectAsState()
    val text = dialogText(dialog ?: return)
    ConfirmDialog(
        title = text.title,
        message = text.message,
        confirmLabel = text.confirm,
        dismissLabel = text.dismiss,
        onConfirm = { coordinator.answer(true) },
        onDismiss = { coordinator.answer(false) },
    )
}

private class DialogText(
    val title: String,
    val message: String,
    val confirm: String,
    val dismiss: String,
)

private fun dialogText(dialog: PermissionDialog): DialogText =
    when (dialog) {
        PermissionDialog.AllFiles ->
            DialogText(
                Messages.Permission.ALL_FILES_TITLE,
                Messages.Permission.ALL_FILES_BODY,
                Messages.Permission.GO_TO_SETTINGS,
                Messages.Permission.LATER,
            )
        PermissionDialog.BackgroundLocation ->
            DialogText(
                Messages.Permission.BACKGROUND_TITLE,
                Messages.Permission.BACKGROUND_BODY,
                Messages.Permission.CONTINUE,
                Messages.Common.CANCEL,
            )
        PermissionDialog.Battery ->
            DialogText(
                Messages.Permission.BATTERY_TITLE,
                Messages.Permission.BATTERY_BODY,
                Messages.Permission.BATTERY_ALLOW,
                Messages.Permission.SKIP,
            )
        is PermissionDialog.Blocked -> {
            val (name, purpose) =
                when (dialog.permission) {
                    RuntimePermission.STORAGE -> Messages.Permission.STORAGE_NAME to Messages.Permission.STORAGE_PURPOSE
                    RuntimePermission.PRECISE_LOCATION ->
                        Messages.Permission.PRECISE_NAME to Messages.Permission.PRECISE_PURPOSE
                    RuntimePermission.BACKGROUND_LOCATION ->
                        Messages.Permission.BACKGROUND_NAME to Messages.Permission.BACKGROUND_PURPOSE
                    RuntimePermission.NOTIFICATIONS ->
                        Messages.Permission.NOTIFICATIONS_NAME to Messages.Permission.NOTIFICATIONS_PURPOSE
                }
            DialogText(
                Messages.Permission.deniedTitle(name),
                Messages.Permission.deniedBody(purpose),
                Messages.Permission.GO_TO_SETTINGS,
                Messages.Common.CANCEL,
            )
        }
    }
