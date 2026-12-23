package io.github.nexgus.jiudge.feature.preflight

import android.os.Build
import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.app.PermissionStatus
import io.github.nexgus.jiudge.service.download.JobState
import io.github.nexgus.jiudge.service.download.downloadProgressText
import io.github.nexgus.jiudge.service.download.shownPercent
import io.github.nexgus.jiudge.ui.Messages

/** 地圖版本是否有新版. 尚未檢查, 檢查失敗與無法確認版本皆為 [UNKNOWN]. */
enum class MapVersionStatus { UNKNOWN, UP_TO_DATE, NEWER }

/** 狀態檢查的項目, 依 PES 表 11-8 的順序. */
enum class PreflightItemId {
    FILES,
    PRECISE_LOCATION,
    BACKGROUND_LOCATION,
    LOCATION_SERVICE,
    NOTIFICATIONS,
    BATTERY,
    MAP_VERSION,
}

/** 項目的標記 (UX 表 2-1). */
enum class PreflightMark { DONE, ERROR, WARNING, NEW_VERSION, NONE }

/** 地圖版本一列目前的操作. */
enum class MapVersionAction { CHECK, CANCEL, APPLY }

/** 清單的一列. [button] 為 null 時不顯示按鍵, [percent] 為 null 時不顯示進度. */
data class PreflightItem(
    val id: PreflightItemId,
    val name: String,
    val status: String,
    val mark: PreflightMark,
    val button: String? = null,
    val buttonEnabled: Boolean = true,
    val percent: Int? = null,
)

data class PreflightModel(
    val required: List<PreflightItem>,
    val recommended: List<PreflightItem>,
    val map: List<PreflightItem>,
    val mapAction: MapVersionAction,
    /** 錄製的必要項目是否皆已完成. */
    val requiredDone: Boolean,
)

/**
 * 狀態檢查畫面的內容 (PES §11.8).
 *
 * @param mapLabel 地圖版本, 讀不到時為 null.
 * @param isUpdateReady 新版地圖已下載完成而尚未套用.
 */
fun preflightModel(
    permissions: PermissionStatus,
    serviceEnabled: Boolean,
    mapLabel: String?,
    mapVersion: MapVersionStatus,
    update: JobState,
    isUpdateReady: Boolean,
    sdkInt: Int,
): PreflightModel {
    val precise = permissions.location == LocationAccess.PRECISE
    val preciseStatus =
        when (permissions.location) {
            LocationAccess.PRECISE -> Messages.Preflight.ALLOWED
            LocationAccess.APPROXIMATE -> Messages.Preflight.APPROXIMATE_ONLY
            LocationAccess.DENIED -> Messages.Preflight.NOT_ALLOWED
        }
    val required =
        listOf(
            item(PreflightItemId.FILES, Messages.Preflight.FILE_ACCESS, permissions.files),
            item(PreflightItemId.PRECISE_LOCATION, Messages.Preflight.PRECISE_LOCATION, precise)
                .copy(status = preciseStatus),
            // Android 9 以下的背景定位隨精確定位一併允許.
            if (sdkInt < Build.VERSION_CODES.Q) {
                item(PreflightItemId.BACKGROUND_LOCATION, Messages.Preflight.BACKGROUND_LOCATION, precise)
                    .copy(status = preciseStatus, button = null)
            } else {
                item(PreflightItemId.BACKGROUND_LOCATION, Messages.Preflight.BACKGROUND_LOCATION, permissions.background)
                    .copy(buttonEnabled = precise)
            },
            item(
                PreflightItemId.LOCATION_SERVICE,
                Messages.Preflight.LOCATION_SERVICE,
                serviceEnabled,
                done = Messages.Preflight.ON,
                missing = Messages.Preflight.OFF,
                button = Messages.Preflight.TURN_ON,
            ),
        )
    val recommended =
        listOf(
            item(
                PreflightItemId.NOTIFICATIONS,
                Messages.Preflight.NOTIFICATIONS,
                permissions.notifications,
                missingMark = PreflightMark.WARNING,
            ),
            item(
                PreflightItemId.BATTERY,
                Messages.Preflight.BATTERY,
                permissions.batteryUnrestricted,
                done = Messages.Preflight.UNRESTRICTED,
                missing = Messages.Preflight.RESTRICTED,
                button = Messages.Preflight.UNRESTRICT,
                missingMark = PreflightMark.WARNING,
            ),
        )
    val mapAction =
        when {
            update is JobState.Running -> MapVersionAction.CANCEL
            // 是否有待套用的新版於下載完成後才讀取, 讀取前依下載的結果.
            isUpdateReady || update == JobState.ReadyToApply -> MapVersionAction.APPLY
            else -> MapVersionAction.CHECK
        }
    return PreflightModel(
        required = required,
        recommended = recommended,
        map = listOf(mapVersionItem(mapAction, mapLabel, mapVersion, update)),
        mapAction = mapAction,
        requiredDone = required.all { it.mark == PreflightMark.DONE },
    )
}

private fun mapVersionItem(
    action: MapVersionAction,
    label: String?,
    version: MapVersionStatus,
    update: JobState,
): PreflightItem {
    val item = PreflightItem(PreflightItemId.MAP_VERSION, Messages.Preflight.MAP_VERSION, status = "", mark = PreflightMark.NONE)
    return when (action) {
        MapVersionAction.CANCEL -> {
            val job = update as JobState.Running
            item.copy(status = downloadProgressText(job), button = Messages.MapUpdate.CANCEL, percent = job.shownPercent)
        }

        MapVersionAction.APPLY ->
            item.copy(status = Messages.MapUpdate.READY, mark = PreflightMark.NEW_VERSION, button = Messages.MapUpdate.APPLY)

        MapVersionAction.CHECK ->
            item.copy(
                status = label?.let(Messages.MapUpdate::currentVersion) ?: Messages.MapUpdate.VERSION_UNREADABLE,
                mark =
                    when {
                        label == null -> PreflightMark.NONE
                        version == MapVersionStatus.UP_TO_DATE -> PreflightMark.DONE
                        version == MapVersionStatus.NEWER -> PreflightMark.NEW_VERSION
                        else -> PreflightMark.NONE
                    },
                button = Messages.Preflight.CHECK_UPDATE,
            )
    }
}

private fun item(
    id: PreflightItemId,
    name: String,
    ok: Boolean,
    done: String = Messages.Preflight.ALLOWED,
    missing: String = Messages.Preflight.NOT_ALLOWED,
    button: String = Messages.Preflight.ALLOW,
    missingMark: PreflightMark = PreflightMark.ERROR,
) = PreflightItem(
    id = id,
    name = name,
    status = if (ok) done else missing,
    mark = if (ok) PreflightMark.DONE else missingMark,
    button = button.takeUnless { ok },
)
