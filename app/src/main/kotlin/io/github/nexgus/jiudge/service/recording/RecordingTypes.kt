package io.github.nexgus.jiudge.service.recording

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
    /**
     * [source] 為接續錄製的原檔的檔名, 已由 [file] 取代. 新錄製時為 null.
     * [guidanceEnded] 為導引隨錄製結束, 須另外告知.
     */
    data class Saved(
        val file: String,
        val name: String,
        val source: String?,
        val guidanceEnded: Boolean = false,
    ) : RecOutcome

    /** [name] 為使用者輸入的名稱, 供重新顯示對話框. */
    data class SaveFailed(
        val error: ErrorCode,
        val name: String,
    ) : RecOutcome

    /** [source] 為接續錄製的原檔的檔名, 供放回地圖. 新錄製時為 null. [guidanceEnded] 同 [Saved]. */
    data class Discarded(
        val source: String?,
        val guidanceEnded: Boolean = false,
    ) : RecOutcome

    data class StartFailed(
        val error: ErrorCode,
    ) : RecOutcome

    /** 沒有所需的位置權限, 或系統不允許錄製服務成為前景服務, 因此沒有開始或繼續錄製. */
    data object ResumeDenied : RecOutcome

    data class WriteFailed(
        val error: ErrorCode,
    ) : RecOutcome

    /** 導引因路線被關閉, 刪除或進入編輯而結束. 隨錄製結束者見 [Saved] 與 [Discarded]. */
    data object GuidanceEnded : RecOutcome
}

/** 導引的對象 (PES §9.8). */
sealed interface GuidanceTarget {
    /** [parts] 為路線原本的方向, 不隨 [reversed] 改變. */
    data class Path(
        val file: String,
        val name: String,
        val parts: List<List<LatLong>>,
        val reversed: Boolean,
    ) : GuidanceTarget

    /** 原路返回起點. */
    data object Backtrack : GuidanceTarget
}

/** [USER] 為使用者選擇 "結束導引", [OTHER] 為導引的路線被關閉, 刪除或進入編輯. */
enum class GuidanceEndReason { USER, OTHER }

/** @property route 依導引方向排列的路線. */
data class GuidanceState(
    val target: GuidanceTarget,
    val route: List<List<LatLong>>,
    val remainingM: Double,
    val arrived: Boolean,
)
