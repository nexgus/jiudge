package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.core.places.PlaceIndexState
import io.github.nexgus.jiudge.feature.transfer.MapMode
import io.github.nexgus.jiudge.service.download.JobState
import io.github.nexgus.jiudge.service.download.mapDataItemName
import io.github.nexgus.jiudge.service.download.shownPercent
import io.github.nexgus.jiudge.service.recording.RecAlert
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.video.VideoState
import io.github.nexgus.jiudge.ui.BannerLevel
import io.github.nexgus.jiudge.ui.Messages

internal enum class MapBannerKind {
    LOCATION_OFF,
    NO_FIX,
    NOTIFICATIONS,
    LOCATION_ACCESS,
    PLACE_INDEX,
    UPDATE_PROGRESS,
    UPDATE_READY,
    VIDEO_PROGRESS,
    IDENTIFY_HINT,
}

/** 地圖上方的一則持續狀態. [percent] 為 null 時沒有進度. */
internal data class MapBanner(
    val kind: MapBannerKind,
    val level: BannerLevel,
    val text: String,
    val percent: Int? = null,
)

/**
 * 目前應顯示的 banner, 等級高者在前 (PES §11.2, UX 表 4-4).
 *
 * @param recording 錄製的狀態. 錄製的異常只在錄製中顯示, 通知未授予在錄製期間顯示 (PES §9.5).
 */
internal fun mapBanners(
    access: LocationAccess,
    index: PlaceIndexState,
    update: JobState,
    isUpdateReady: Boolean,
    mode: MapMode,
    recording: RecState = RecState.IDLE,
    alerts: Set<RecAlert> = emptySet(),
    hasNotifications: Boolean = true,
    video: VideoState = VideoState.Idle,
): List<MapBanner> =
    buildList {
        if (recording == RecState.RECORDING) {
            if (RecAlert.LocationOff in alerts) {
                add(MapBanner(MapBannerKind.LOCATION_OFF, BannerLevel.ERROR, Messages.Recording.LOCATION_OFF))
            }
            alerts.filterIsInstance<RecAlert.NoFix>().firstOrNull()?.let {
                add(MapBanner(MapBannerKind.NO_FIX, BannerLevel.ERROR, Messages.Recording.noFix(it.minutes)))
            }
        }
        if (recording != RecState.IDLE && !hasNotifications) {
            add(MapBanner(MapBannerKind.NOTIFICATIONS, BannerLevel.WARNING, Messages.Recording.NOTIFICATIONS_OFF))
        }
        when (access) {
            LocationAccess.DENIED ->
                add(MapBanner(MapBannerKind.LOCATION_ACCESS, BannerLevel.WARNING, Messages.Permission.NOT_ALLOWED_BANNER))
            LocationAccess.APPROXIMATE ->
                add(MapBanner(MapBannerKind.LOCATION_ACCESS, BannerLevel.WARNING, Messages.Permission.APPROXIMATE_ONLY_BANNER))
            LocationAccess.PRECISE -> Unit
        }
        when (index) {
            is PlaceIndexState.Building -> {
                val text = Messages.Search.preparingBanner("${index.percent}%")
                add(MapBanner(MapBannerKind.PLACE_INDEX, BannerLevel.INFO, text, index.percent))
            }
            PlaceIndexState.Failed ->
                add(MapBanner(MapBannerKind.PLACE_INDEX, BannerLevel.WARNING, Messages.Search.PREPARE_FAILED_BANNER))
            PlaceIndexState.Idle, PlaceIndexState.Ready -> Unit
        }
        if (update is JobState.Running) {
            val percent = update.shownPercent
            val text = Messages.MapUpdate.progressBanner(mapDataItemName(update.item), "$percent%")
            add(MapBanner(MapBannerKind.UPDATE_PROGRESS, BannerLevel.INFO, text, percent))
        } else if (isUpdateReady) {
            add(MapBanner(MapBannerKind.UPDATE_READY, BannerLevel.INFO, Messages.MapUpdate.DOWNLOADED_BANNER))
        }
        if (video is VideoState.Running) {
            val text = Messages.MakeVideo.progress(video.percent)
            add(MapBanner(MapBannerKind.VIDEO_PROGRESS, BannerLevel.INFO, text, video.percent))
        }
        if (mode == MapMode.SYMBOL) add(MapBanner(MapBannerKind.IDENTIFY_HINT, BannerLevel.INFO, Messages.Identify.HINT))
    }.sortedBy { it.level }
