package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.PathKind
import org.mapsforge.core.model.LatLong

/**
 * 一個路線檔案的內容 (PIS §2.1, §4.2.11). 兩種路線的內容相同.
 *
 * @property kind 由檔案所在的子資料夾決定, 不記於檔案內.
 * @property origin `jiudge` 或 `import`.
 * @property recId 錄製識別碼. 未曾錄製者為 null.
 * @property sections 各不相連的部分.
 * @property unknown 未知種類的紀錄的原文, 重新寫入時照原樣寫回.
 */
data class SavedPath(
    val name: String,
    val kind: PathKind,
    val createdAt: Long,
    val origin: String,
    val recId: String? = null,
    val sections: List<TrackSection> = emptyList(),
    val photos: List<PhotoMark> = emptyList(),
    val hidden: List<HiddenPlace> = emptyList(),
    val unknown: List<String> = emptyList(),
) {
    companion object {
        const val ORIGIN_JIUDGE = "jiudge"
        const val ORIGIN_IMPORT = "import"
    }
}

/**
 * 一個不相連的部分, 錄製軌跡為一個錄製區段. [endedAt] 為暫停或結束的時刻, 檔案沒有記錄時為 null.
 *
 * 它由數個路段組成, 路段的分界為第一點, 帶 [TrackPoint.mark] 的點與最後一點.
 */
data class TrackSection(
    val points: List<TrackPoint>,
    val endedAt: Long? = null,
)

/** 路段的終點的標記. 第一點的標記表示它本身能否移除. */
enum class WaypointMark {
    /** 規劃時放下的點, 可以與通往它的路段一併移除. */
    PLAN,

    /** 不能移除的路段的終點. 最後一點沒有標記時相同. */
    FIXED,
}

/** 路線上的一點. [timeMs] 在沒有時刻時為 null, [network] 表示它來自網路定位. */
data class TrackPoint(
    val lat: Double,
    val lon: Double,
    val timeMs: Long?,
    val network: Boolean = false,
    val mark: WaypointMark? = null,
) {
    val at: LatLong get() = LatLong(lat, lon)
}

/** 路線的一張照片. [at] 由拍攝時刻內插, 不存入檔案. [fromSource] 表示它來自接續錄製的原檔 (PIS §5.4). */
data class PhotoMark(
    val file: String,
    val takenAt: Long,
    val at: LatLong,
    val fromSource: Boolean = false,
)

/** 使用者由剖面圖移除的地點. [kind] 為地點索引的類別代碼. */
data class HiddenPlace(
    val name: String,
    val kind: String,
    val at: LatLong,
)
