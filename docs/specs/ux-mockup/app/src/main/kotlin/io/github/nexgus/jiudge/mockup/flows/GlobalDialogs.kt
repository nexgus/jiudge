package io.github.nexgus.jiudge.mockup.flows

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.components.ConfirmDialog
import io.github.nexgus.jiudge.mockup.components.FailureDialog
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.panel.PanelColors
import io.github.nexgus.jiudge.mockup.state.LocationPermission
import io.github.nexgus.jiudge.mockup.state.MockController
import io.github.nexgus.jiudge.mockup.text.DialogText
import io.github.nexgus.jiudge.mockup.text.Msg
import java.io.Serializable

/** 可要求的權限與手機設定 (PES 表 2-2, 表 11-8). */
enum class PermissionItem {
    FILE_ACCESS,
    PRECISE_LOCATION,
    BACKGROUND_LOCATION,
    NOTIFICATIONS,
    BATTERY,
    LOCATION_SERVICE,
}

/** 權限流程完成後接著進行的事. */
sealed interface After : Serializable {
    data object None : After

    /** 開啟檔案管理畫面. */
    data object OpenFiles : After

    /** 繼續開始錄製的權限檢查; [continueId] 為接續錄製的對象. */
    data class StartRecording(
        val continueId: String?,
    ) : After

    /** 繼續錄製的權限檢查 (PES §9.3). */
    data object ResumeRecording : After
}

/**
 * 由根畫面繪製的全域對話框: 跨畫面共用的流程 (權限, 接續錄製的確認, 地圖更新) 與畫面切換後才出現的失敗.
 * 以 MockController.showDialog 顯示. 各畫面自己的對話框 (例如刪除的確認) 由各畫面自行繪製.
 */
sealed interface GlobalDialog : Serializable {
    /** 所有檔案存取權的說明 (PIS 表 6-3). */
    data class AllFilesExplain(
        val then: After,
    ) : GlobalDialog

    /** 背景定位的說明. */
    data class BackgroundExplain(
        val then: After,
    ) : GlobalDialog

    /** 電池用量限制的建議. */
    data class BatterySuggest(
        val then: After,
    ) : GlobalDialog

    /** 權限被拒且系統不再詢問. */
    data class DeniedForever(
        val kind: Msg.Permission.Kind,
        val then: After,
    ) : GlobalDialog

    /** 空殼模擬的 Android 系統對話框或設定頁 (非產品畫面), 以狀態面板的配色顯示. */
    data class SimulatedSystem(
        val item: PermissionItem,
        val then: After,
    ) : GlobalDialog

    /** 接續錄製的確認 (PES §9.2). */
    data class ContinueConfirm(
        val pathId: String,
    ) : GlobalDialog

    /** "地圖更新" 對話框 (PES §3.3). */
    data object MapUpdate : GlobalDialog

    /** 失敗對話框 (UX §4.6), 例如寫入失敗, 地圖更新失敗, 影片製作失敗. */
    data class Failure(
        val text: DialogText,
    ) : GlobalDialog
}

/** 根畫面呼叫, 繪製目前的全域對話框. */
@Composable
fun GlobalDialogHost(mock: MockController) {
    val d = mock.dialog ?: return
    when (d) {
        is GlobalDialog.AllFilesExplain ->
            ConfirmDialog(
                text = Msg.Permission.allFilesAccess,
                onConfirm = { mock.showDialog(GlobalDialog.SimulatedSystem(PermissionItem.FILE_ACCESS, d.then)) },
                onDismiss = { refuse(mock, d.then, PermissionItem.FILE_ACCESS) },
            )
        is GlobalDialog.BackgroundExplain ->
            ConfirmDialog(
                text = Msg.Permission.backgroundLocation,
                onConfirm = { mock.showDialog(GlobalDialog.SimulatedSystem(PermissionItem.BACKGROUND_LOCATION, d.then)) },
                onDismiss = { refuse(mock, d.then, PermissionItem.BACKGROUND_LOCATION) },
            )
        is GlobalDialog.BatterySuggest ->
            ConfirmDialog(
                text = Msg.Permission.batteryOptimization,
                onConfirm = { mock.showDialog(GlobalDialog.SimulatedSystem(PermissionItem.BATTERY, d.then)) },
                onDismiss = { proceed(mock, d.then) },
            )
        is GlobalDialog.DeniedForever -> {
            val item = if (d.kind == Msg.Permission.Kind.NOTIFICATIONS) PermissionItem.NOTIFICATIONS else PermissionItem.PRECISE_LOCATION
            ConfirmDialog(
                text = Msg.Permission.deniedForever(d.kind.title, d.kind.purpose),
                onConfirm = { mock.showDialog(GlobalDialog.SimulatedSystem(item, d.then)) },
                onDismiss = { refuse(mock, d.then, item) },
            )
        }
        is GlobalDialog.SimulatedSystem -> SimulatedSystemDialog(mock, d)
        is GlobalDialog.ContinueConfirm -> {
            val name = mock.state.path(d.pathId)?.name.orEmpty()
            ConfirmDialog(
                text = Msg.Recording.continueConfirm(name),
                onConfirm = {
                    mock.dismissDialog()
                    mock.startRecording(d.pathId)
                },
                onDismiss = { mock.dismissDialog() },
            )
        }
        GlobalDialog.MapUpdate -> MapUpdateDialog(mock)
        is GlobalDialog.Failure -> FailureDialog(d.text, onDismiss = { mock.dismissDialog() })
    }
}

/** 權限取得後繼續. */
private fun proceed(
    mock: MockController,
    then: After,
) {
    mock.dismissDialog()
    when (then) {
        After.None -> Unit
        After.OpenFiles -> mock.navigate(Screen.Files)
        is After.StartRecording -> mock.startRecording(then.continueId)
        After.ResumeRecording -> mock.resumeRecording()
    }
}

/** 使用者拒絕或取消. 依 PES §9.2, 通知與電池用量限制被拒時錄製照常開始, 其餘不開始並顯示訊息. */
private fun refuse(
    mock: MockController,
    then: After,
    item: PermissionItem,
) {
    when (item) {
        PermissionItem.NOTIFICATIONS, PermissionItem.BATTERY -> {
            if (then is After.StartRecording) {
                proceed(mock, then)
            } else {
                mock.dismissDialog()
            }
            return
        }
        else -> Unit
    }
    mock.dismissDialog()
    mock.resetRecordingAsks()
    val forRecording = then is After.StartRecording || then == After.ResumeRecording
    val snack =
        when (item) {
            PermissionItem.FILE_ACCESS -> Msg.Permission.noFileAccess
            PermissionItem.PRECISE_LOCATION -> if (forRecording) Msg.Permission.noPreciseLocationForRecording else null
            PermissionItem.BACKGROUND_LOCATION -> if (forRecording) Msg.Permission.noBackgroundLocation else null
            else -> null
        }
    if (snack != null) mock.showMessage(snack)
}

/** 模擬的系統對話框: 外觀刻意與產品不同, 並標明為模擬. */
@Composable
private fun SimulatedSystemDialog(
    mock: MockController,
    d: GlobalDialog.SimulatedSystem,
) {
    data class Choice(
        val label: String,
        val apply: () -> Unit,
    )
    val legacy = mock.state.legacyAndroid
    val (question, choices) =
        when (d.item) {
            PermissionItem.FILE_ACCESS ->
                "系統設定頁: 允許 Jiudge 存取所有檔案?" to
                    listOf(
                        Choice("允許") {
                            mock.update { it.copy(fileAccess = true) }
                            proceed(mock, d.then)
                        },
                        Choice("不允許") { refuse(mock, d.then, d.item) },
                    )
            PermissionItem.PRECISE_LOCATION ->
                "系統對話框: 要允許 Jiudge 存取這部裝置的位置資訊嗎?" to
                    listOf(
                        Choice("使用精確位置") {
                            mock.update {
                                it.copy(
                                    locationPermission = LocationPermission.GRANTED,
                                    backgroundLocation = it.backgroundLocation || legacy,
                                )
                            }
                            proceed(mock, d.then)
                        },
                        Choice("使用概略位置") {
                            mock.update { it.copy(locationPermission = LocationPermission.APPROXIMATE) }
                            refuse(mock, d.then, d.item)
                        },
                        Choice("不允許") { refuse(mock, d.then, d.item) },
                    )
            PermissionItem.BACKGROUND_LOCATION ->
                "系統設定頁: Jiudge 的位置權限" to
                    listOf(
                        Choice("一律允許") {
                            mock.update { it.copy(backgroundLocation = true) }
                            proceed(mock, d.then)
                        },
                        Choice("僅在使用期間允許") { refuse(mock, d.then, d.item) },
                    )
            PermissionItem.NOTIFICATIONS ->
                "系統對話框: 要允許 Jiudge 傳送通知嗎?" to
                    listOf(
                        Choice("允許") {
                            mock.update { it.copy(notifications = true) }
                            proceed(mock, d.then)
                        },
                        Choice("不允許") { refuse(mock, d.then, d.item) },
                    )
            PermissionItem.BATTERY ->
                "系統對話框: 要讓 Jiudge 一律在背景執行嗎?" to
                    listOf(
                        Choice("允許") {
                            mock.update { it.copy(batteryUnrestricted = true) }
                            proceed(mock, d.then)
                        },
                        Choice("拒絕") { refuse(mock, d.then, d.item) },
                    )
            PermissionItem.LOCATION_SERVICE ->
                "系統設定頁: 定位功能" to
                    listOf(
                        Choice("開啟定位功能") {
                            mock.update { it.copy(locationService = true) }
                            proceed(mock, d.then)
                        },
                        Choice("返回") { mock.dismissDialog() },
                    )
        }
    AlertDialog(
        onDismissRequest = { refuse(mock, d.then, d.item) },
        containerColor = PanelColors.background,
        titleContentColor = PanelColors.text,
        textContentColor = PanelColors.text,
        title = { Text("模擬的 Android 系統畫面 (非產品畫面)", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(question)
                choices.forEach { c ->
                    TextButton(
                        onClick = c.apply,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, PanelColors.chipBorder),
                    ) { Text(c.label, color = PanelColors.text) }
                }
            }
        },
        confirmButton = {},
    )
}
