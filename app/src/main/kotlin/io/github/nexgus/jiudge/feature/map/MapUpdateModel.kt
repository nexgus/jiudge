package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.feature.preflight.MapVersionStatus
import io.github.nexgus.jiudge.service.download.CheckState
import io.github.nexgus.jiudge.service.download.DownloadSpace
import io.github.nexgus.jiudge.service.download.ItemCheck
import io.github.nexgus.jiudge.service.download.ItemStatus
import io.github.nexgus.jiudge.service.download.JobState
import io.github.nexgus.jiudge.service.download.downloadProgressText
import io.github.nexgus.jiudge.service.download.mapDataItemName
import io.github.nexgus.jiudge.service.download.shownPercent
import io.github.nexgus.jiudge.ui.Messages
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 地圖更新對話框的一列. */
internal data class MapUpdateRow(
    val status: ItemStatus,
    val text: String,
)

/** 更新的按鍵. 按下時下載 [items]. */
internal data class MapUpdateButton(
    val label: String,
    val items: List<String>,
    val isEnabled: Boolean,
)

/**
 * 地圖更新對話框的內容 (PES §3.3).
 *
 * @property message 項目之下的說明; 沒有項目時為唯一的說明.
 * @property button 沒有可更新的項目時為 null.
 * @property percent 更新進行中的百分比, 此時可以取消更新.
 * @property canApply 新版已下載完成, 可以套用.
 */
internal data class MapUpdateModel(
    val version: String,
    val isChecking: Boolean = false,
    val rows: List<MapUpdateRow> = emptyList(),
    val message: String? = null,
    val button: MapUpdateButton? = null,
    val canRetry: Boolean = false,
    val percent: Int? = null,
    val canApply: Boolean = false,
)

/** 依更新與檢查的狀態決定對話框的內容. [label] 為目前的地圖版本, 讀不到時為 null. */
internal fun mapUpdateModel(
    label: String?,
    update: JobState,
    isReady: Boolean,
    check: CheckState,
    availableBytes: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): MapUpdateModel {
    val version = label?.let(Messages.MapUpdate::currentVersion) ?: Messages.MapUpdate.VERSION_UNREADABLE
    val base = MapUpdateModel(version)
    if (update is JobState.Running) return base.copy(message = downloadProgressText(update), percent = update.shownPercent)
    // 是否有待套用的新版於下載完成後才讀取, 讀取前依下載的結果.
    if (isReady || update == JobState.ReadyToApply) return base.copy(message = Messages.MapUpdate.READY, canApply = true)
    return when (check) {
        // 檢查的命令已送出而服務尚未開始時, 狀態仍為 Idle.
        CheckState.Idle, CheckState.Checking -> base.copy(isChecking = true, message = Messages.MapUpdate.CHECKING)
        is CheckState.Failed -> base.copy(message = Messages.MapUpdate.CHECK_FAILED, canRetry = true)
        is CheckState.Checked -> checkedModel(base, check.items, availableBytes, zone)
    }
}

private fun checkedModel(
    base: MapUpdateModel,
    items: List<ItemCheck>,
    availableBytes: Long,
    zone: ZoneId,
): MapUpdateModel {
    if (items.all { it.status == ItemStatus.CHECK_FAILED }) {
        return base.copy(message = Messages.MapUpdate.CHECK_FAILED, canRetry = true)
    }
    val updatable = updatableItems(items)
    val required = DownloadSpace.required(updatable)
    val hasSpace = availableBytes >= required
    val size = DownloadSpace.format(updatable.sumOf { it.downloadBytes })
    val hasNewer = updatable.any { it.status == ItemStatus.NEWER }
    return base.copy(
        rows = items.map { MapUpdateRow(it.status, rowText(it, zone)) },
        message =
            when {
                items.all { it.status == ItemStatus.UP_TO_DATE } -> Messages.MapUpdate.ALL_LATEST
                !hasSpace -> Messages.MapUpdate.noSpace(DownloadSpace.format(required), DownloadSpace.formatAvailable(availableBytes))
                else -> null
            },
        button =
            if (updatable.isEmpty()) {
                null
            } else {
                MapUpdateButton(
                    label = if (hasNewer) Messages.MapUpdate.update(size) else Messages.MapUpdate.redownload(size),
                    items = updatable.map { it.item },
                    isEnabled = hasSpace,
                )
            },
        canRetry = items.any { it.status == ItemStatus.CHECK_FAILED },
    )
}

/** 有新版的項目, 以及無法確認版本的項目 (PES §3.3). */
private fun updatableItems(items: List<ItemCheck>): List<ItemCheck> =
    items.filter { it.status == ItemStatus.NEWER || it.status == ItemStatus.UNKNOWN }

private fun rowText(
    item: ItemCheck,
    zone: ZoneId,
): String {
    val name = mapDataItemName(item.item)
    return when (item.status) {
        ItemStatus.UP_TO_DATE -> Messages.MapUpdate.itemLatest(name)
        ItemStatus.NEWER -> Messages.MapUpdate.itemNewer(name, item.remoteDate?.let { dateText(it, zone) } ?: Messages.Common.NO_DATA)
        ItemStatus.UNKNOWN -> Messages.MapUpdate.itemUnknown(name)
        ItemStatus.CHECK_FAILED -> Messages.MapUpdate.itemCheckFailed(name)
    }
}

private fun dateText(
    epochMs: Long,
    zone: ZoneId,
): String = DateTimeFormatter.ISO_LOCAL_DATE.format(Instant.ofEpochMilli(epochMs).atZone(zone))

/** 狀態檢查畫面顯示的版本狀態. */
internal fun mapVersionStatus(check: CheckState): MapVersionStatus {
    val items = (check as? CheckState.Checked)?.items.orEmpty()
    return when {
        items.any { it.status == ItemStatus.NEWER } -> MapVersionStatus.NEWER
        items.isNotEmpty() && items.all { it.status == ItemStatus.UP_TO_DATE } -> MapVersionStatus.UP_TO_DATE
        else -> MapVersionStatus.UNKNOWN
    }
}
