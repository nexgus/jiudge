package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.core.places.PlaceIndexState
import io.github.nexgus.jiudge.service.download.JobState
import io.github.nexgus.jiudge.service.download.Phase
import io.github.nexgus.jiudge.service.download.mapDataItemName
import io.github.nexgus.jiudge.ui.BannerLevel
import io.github.nexgus.jiudge.ui.Messages

internal enum class MapBannerKind { LOCATION_ACCESS, PLACE_INDEX, UPDATE_PROGRESS, UPDATE_READY, IDENTIFY_HINT }

/** 地圖上方的一則持續狀態. [percent] 為 null 時沒有進度. */
internal data class MapBanner(
    val kind: MapBannerKind,
    val level: BannerLevel,
    val text: String,
    val percent: Int? = null,
)

/** 目前應顯示的 banner, 等級高者在前 (PES §11.2, UX 表 4-4). */
internal fun mapBanners(
    access: LocationAccess,
    index: PlaceIndexState,
    update: JobState,
    isUpdateReady: Boolean,
    mode: MapMode,
): List<MapBanner> =
    buildList {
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
            // 安裝中沒有另外的文字, 與通知相同, 維持 100%.
            val percent = if (update.phase == Phase.INSTALLING) 100 else update.percent
            val text = Messages.MapUpdate.progressBanner(mapDataItemName(update.item), "$percent%")
            add(MapBanner(MapBannerKind.UPDATE_PROGRESS, BannerLevel.INFO, text, percent))
        } else if (isUpdateReady) {
            add(MapBanner(MapBannerKind.UPDATE_READY, BannerLevel.INFO, Messages.MapUpdate.DOWNLOADED_BANNER))
        }
        if (mode == MapMode.IDENTIFY) add(MapBanner(MapBannerKind.IDENTIFY_HINT, BannerLevel.INFO, Messages.Identify.HINT))
    }.sortedBy { it.level }
