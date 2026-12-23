package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.PathKind
import org.mapsforge.core.model.LatLong

/**
 * 一個路線檔案的內容 (PIS §2.1, §4.2.11).
 *
 * @property origin `jiudge` 或 `import`.
 * @property recId 錄製識別碼. 規劃路線與未接續錄製的匯入軌跡為 null.
 * @property waypoints 規劃時放下的點, 與 [segments] 只用於規劃路線.
 * @property sections 錄製區段, 與 [photos] 只用於錄製軌跡.
 * @property unknown 未知種類的紀錄的原文, 重新寫入時照原樣寫回.
 */
data class SavedPath(
    val name: String,
    val kind: PathKind,
    val createdAt: Long,
    val origin: String,
    val recId: String? = null,
    val waypoints: List<LatLong> = emptyList(),
    val segments: List<PlanSegment> = emptyList(),
    val sections: List<TrackSection> = emptyList(),
    val photos: List<PhotoMark> = emptyList(),
    val added: List<AddedPlace> = emptyList(),
    val hidden: List<HiddenPlace> = emptyList(),
    val unknown: List<String> = emptyList(),
) {
    companion object {
        const val ORIGIN_JIUDGE = "jiudge"
        const val ORIGIN_IMPORT = "import"
    }
}

/** 兩點之間的一段路線. [gap] 為 true 時, 本段開始一個新的不相連的部分. */
data class PlanSegment(
    val points: List<LatLong>,
    val imported: Boolean = false,
    val gap: Boolean = false,
)

/** 一個錄製區段. [endedAt] 為暫停或結束的時刻, 檔案沒有記錄時為 null. */
data class TrackSection(
    val points: List<TrackPoint>,
    val endedAt: Long? = null,
)

/** 錄製或匯入的一點. [network] 表示它來自網路定位. */
data class TrackPoint(
    val lat: Double,
    val lon: Double,
    val timeMs: Long,
    val network: Boolean = false,
)

/** 錄製軌跡的一張照片. [at] 由拍攝時刻內插, 不存入檔案. [fromSource] 表示它來自接續錄製的原檔 (PIS §5.5). */
data class PhotoMark(
    val file: String,
    val takenAt: Long,
    val at: LatLong,
    val fromSource: Boolean = false,
)

/** 自行加入的地點. [distanceM] 為加入時沿路線的距離. */
data class AddedPlace(
    val id: String,
    val name: String,
    val at: LatLong,
    val distanceM: Double,
)

/** 已移除的自動標示的地點. [kind] 為地點索引的類別代碼. */
data class HiddenPlace(
    val name: String,
    val kind: String,
    val at: LatLong,
)
