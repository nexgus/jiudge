package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.storage.ErrorCode
import org.mapsforge.core.model.LatLong

/** 錄製的狀態 (PES 表 9-1). 未儲存的錄製於恢復後為 [PAUSED]. */
enum class RecState { IDLE, RECORDING, PAUSED }

/**
 * 錄製的資訊 (PES §9.6).
 *
 * @property finishedMs 已結束的錄製區段的時間總和.
 * @property runningSince 錄製中, 目前區段第一點的時刻. 已暫停或該區段尚未寫入點時為 null.
 * @property ascentM 高程資料無法讀取時為 null.
 */
data class RecInfo(
    val distanceM: Double = 0.0,
    val finishedMs: Long = 0,
    val runningSince: Long? = null,
    val ascentM: Double? = 0.0,
) {
    /** 於 [now] 的經過時間. 錄製中每秒重新取得. */
    fun elapsedMs(now: Long): Long = finishedMs + (runningSince?.let { (now - it).coerceAtLeast(0) } ?: 0)
}

/** 本次錄製的一張照片. [at] 為它在路線上的位置, 尚未寫入任何點時為 null. */
data class RecordedPhoto(
    val photo: PathPhoto,
    val at: LatLong?,
)

/** 編輯 [photo] 的描述或移除它的結果. [error] 在成功時為 null. */
data class PhotoEdit(
    val photo: PhotoKey,
    val isRemoval: Boolean,
    val error: ErrorCode?,
)

/** 恢復為已暫停的錄製的開始時刻與距離. */
data class RecoveryInfo(
    val startedAt: Long,
    val distanceM: Double,
)

/** 錄製中的異常 (PES 表 9-4). */
sealed interface RecAlert {
    data object LocationOff : RecAlert

    data class NoFix(
        val minutes: Int,
    ) : RecAlert

    data object WriteFailed : RecAlert
}

/** 命令的一次性結果, 與錄製中發生的寫入失敗. */
sealed interface RecOutcome {
    /** [source] 為接續錄製的原檔的指稱, 已由 [file] 取代. 新錄製時為 null. */
    data class Saved(
        val file: String,
        val name: String,
        val source: String?,
    ) : RecOutcome

    /** [name] 為使用者輸入的名稱, 供重新顯示對話框. */
    data class SaveFailed(
        val error: ErrorCode,
        val name: String,
    ) : RecOutcome

    /** [source] 為接續錄製的原檔的指稱, 供放回地圖. 新錄製時為 null. */
    data class Discarded(
        val source: String?,
    ) : RecOutcome

    data class StartFailed(
        val error: ErrorCode,
    ) : RecOutcome

    /** 沒有所需的位置權限, 或系統不允許錄製服務成為前景服務, 因此沒有開始或繼續錄製. */
    data object ResumeDenied : RecOutcome

    data class WriteFailed(
        val error: ErrorCode,
    ) : RecOutcome
}
