package io.github.nexgus.jiudge.mockup.state

import io.github.nexgus.jiudge.mockup.text.BannerText
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg

/** banner 的等級 (UX 表 4-3). */
enum class BannerLevel {
    ERROR,
    WARNING,
    INFO,
}

/** UX 表 4-4 的各則 banner. 符號說明模式的提示由地圖畫面依其局部狀態顯示, 不由全域狀態產生. */
enum class BannerKind(
    val level: BannerLevel,
    /** 整條可點選 (末端有 chevron). */
    val clickable: Boolean,
) {
    RECORDING_LOCATION_OFF(BannerLevel.ERROR, true),
    RECORDING_SIGNAL_LOST(BannerLevel.ERROR, false),
    RECORDING_NOTIFICATIONS_OFF(BannerLevel.WARNING, true),
    APPROXIMATE_LOCATION(BannerLevel.WARNING, true),
    LOCATION_NOT_ALLOWED(BannerLevel.WARNING, true),
    PLACE_INDEX_FAILED(BannerLevel.WARNING, false),
    PLACE_INDEX_BUILDING(BannerLevel.INFO, false),
    MAP_UPDATE_PROGRESS(BannerLevel.INFO, false),
    MAP_UPDATE_READY(BannerLevel.INFO, true),
    VIDEO_PROGRESS(BannerLevel.INFO, false),
    IDENTIFY_HINT(BannerLevel.INFO, false),
}

/** 一則要顯示的 banner. [progress] 為 0 至 1 的進度, 有值時附線性進度指示器. */
data class BannerSpec(
    val kind: BannerKind,
    val text: BannerText,
    val progress: Float? = null,
) {
    val level: BannerLevel get() = kind.level
    val clickable: Boolean get() = kind.clickable
}

/**
 * 依全域狀態產生地圖上方應顯示的 banner, 依等級排列 (錯誤, 警示, 資訊), 同等級依 UX 表 4-4 的順序.
 * 點選與按鍵的處理見 [MockController.onBannerClick] 與 [MockController.onBannerAction].
 */
fun MockState.globalBanners(): List<BannerSpec> {
    val out = ArrayList<BannerSpec>()
    if (recording.isRecording && !locationService) out += BannerSpec(BannerKind.RECORDING_LOCATION_OFF, Msg.Recording.locationOff)
    if (recording.isRecording && locationService && signalLost) {
        out += BannerSpec(BannerKind.RECORDING_SIGNAL_LOST, Msg.Recording.signalLost(signalLostMinutes))
    }
    if (recording.isRecordingPeriod && !notifications) out += BannerSpec(BannerKind.RECORDING_NOTIFICATIONS_OFF, Msg.Recording.notificationsOff)
    when (locationPermission) {
        LocationPermission.APPROXIMATE -> out += BannerSpec(BannerKind.APPROXIMATE_LOCATION, Msg.Permission.approximateOnly)
        LocationPermission.DENIED -> out += BannerSpec(BannerKind.LOCATION_NOT_ALLOWED, Msg.Permission.locationNotAllowed)
        LocationPermission.GRANTED -> Unit
    }
    when (placeIndex) {
        PlaceIndexState.FAILED -> out += BannerSpec(BannerKind.PLACE_INDEX_FAILED, Msg.Search.prepareFailed)
        PlaceIndexState.BUILDING ->
            out += BannerSpec(BannerKind.PLACE_INDEX_BUILDING, Msg.Search.preparing("$placeIndexPercent%"), placeIndexPercent / 100f)
        PlaceIndexState.READY -> Unit
    }
    when (mapUpdateProgress) {
        MapUpdateProgress.DOWNLOADING ->
            out +=
                BannerSpec(
                    BannerKind.MAP_UPDATE_PROGRESS,
                    Msg.MapUpdate.progress(Labels.MapData.ALL[mapUpdateItem.coerceIn(0, 3)], "$mapUpdatePercent%"),
                    mapUpdatePercent / 100f,
                )
        MapUpdateProgress.READY_TO_APPLY -> out += BannerSpec(BannerKind.MAP_UPDATE_READY, Msg.MapUpdate.downloaded)
        MapUpdateProgress.NONE -> Unit
    }
    if (videoMaking) out += BannerSpec(BannerKind.VIDEO_PROGRESS, Msg.Video.making("$videoPercent%"), videoPercent / 100f)
    return out.sortedBy { it.level.ordinal }
}

/** 符號說明模式的提示 banner (地圖畫面在符號說明模式中自行加入). */
val IdentifyHintBanner = BannerSpec(BannerKind.IDENTIFY_HINT, Msg.Identify.hint)
