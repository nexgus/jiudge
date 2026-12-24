package io.github.nexgus.jiudge.core.storage

/**
 * 各介面回報的錯誤代碼 (PIS §4.6).
 *
 * [reasonText] 為訊息中 {原因} 的文字. 不以 {原因} 呈現的代碼沒有原因文字, 使用時以 [reason] 取得預設的文字.
 */
enum class ErrorCode(
    val reasonText: String? = null,
) {
    NO_ACCESS("沒有檔案存取權"),
    NO_SPACE("儲存空間不足"),
    DIR_CREATE_FAILED("無法建立資料夾"),
    IO_ERROR("無法讀寫檔案"),
    NOT_FOUND("檔案已不存在"),
    UNREADABLE("檔案內容無法讀取"),
    LOCKED("無法讀寫檔案"),
    DUPLICATE_NAME,
    SOURCE_UNREADABLE("無法讀取照片"),
    FILE_TOO_LARGE,
    GPX_INVALID,
    GPX_TOO_FEW_POINTS,
    NO_ROAD_NEARBY,
    ROUTE_NOT_FOUND,
    ROUTE_TOUGH_ONLY,
    ROUTE_TIMEOUT,
    ROUTING_UNREADABLE,
    MAP_UNREADABLE("無法讀取地圖"),
    DEM_UNREADABLE,
    TOO_LARGE("記憶體不足"),
    OUT_OF_MEMORY("記憶體不足"),
    ENCODER_FAILED("手機無法製作影片"),
    INTERRUPTED("製作途中 Jiudge 被關閉"),
    NET_UNREACHABLE,
    HTTP_ERROR,
    NET_INTERRUPTED,
    FILE_CORRUPT,
    STATS_FAILED("路線的內容無法計算"),
    ;

    /** 訊息中 {原因} 的文字. */
    val reason: String get() = reasonText ?: DEFAULT_REASON

    companion object {
        const val DEFAULT_REASON = "無法讀寫檔案"

        /** 名稱不是已知的代碼時為 null. */
        fun fromName(name: String?): ErrorCode? = entries.firstOrNull { it.name == name }
    }
}
