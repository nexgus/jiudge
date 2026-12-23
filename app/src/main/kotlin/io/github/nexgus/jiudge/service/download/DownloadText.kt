package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.ui.Messages

/** 項目 [id] 顯示的名稱 (PES 表 3-1). */
fun mapDataItemName(id: String): String =
    when (id) {
        MapDataManifest.BASEMAP -> Messages.MapDataItem.BASEMAP
        MapDataManifest.THEME -> Messages.MapDataItem.STYLE
        MapDataManifest.DEM -> Messages.MapDataItem.DEM
        MapDataManifest.ROUTING -> Messages.MapDataItem.ROUTING
        else -> error("unknown map data item $id")
    }

/** 只顯示 "正在下載" 之處的百分比. 安裝中沒有另外的文字, 維持 100%. */
val JobState.Running.shownPercent: Int get() = if (phase == Phase.INSTALLING) 100 else percent

/** 通知, 狀態檢查畫面與地圖更新對話框顯示的進度. */
fun downloadProgressText(job: JobState.Running): String = Messages.Download.downloading(mapDataItemName(job.item), "${job.shownPercent}%")

/** 下載失敗的訊息中 {原因} 的文字 (PIS 表 6-3). */
fun downloadFailureReason(
    error: ErrorCode,
    item: String? = null,
    httpCode: Int? = null,
): String =
    when {
        error == ErrorCode.NET_UNREACHABLE -> Messages.Download.REASON_CANNOT_CONNECT
        error == ErrorCode.NET_INTERRUPTED -> Messages.Download.REASON_INTERRUPTED
        error == ErrorCode.NO_SPACE -> Messages.Download.REASON_NO_SPACE
        error == ErrorCode.HTTP_ERROR && httpCode != null -> Messages.Download.reasonServerError(httpCode)
        error == ErrorCode.FILE_CORRUPT && item != null -> Messages.Download.reasonCorrupted(mapDataItemName(item))
        else -> error.reason
    }

fun downloadFailureReason(failed: JobState.Failed): String = downloadFailureReason(failed.error, failed.item, failed.httpCode)
