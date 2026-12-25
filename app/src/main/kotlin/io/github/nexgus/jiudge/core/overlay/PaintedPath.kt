package io.github.nexgus.jiudge.core.overlay

import android.graphics.Bitmap
import io.github.nexgus.jiudge.core.photos.PhotoMark
import org.mapsforge.core.model.LatLong

/** 地圖上路線的種類 (UX 表 5-1). */
enum class PathStyleKind {
    /** 錄製中與已暫停的錄製軌跡. */
    RECORDING,

    /** 已開啟的錄製軌跡. */
    TRACK,

    /** 已開啟的規劃路線. */
    PLAN,

    /** 編輯中的規劃路線. */
    EDITING,

    /** 量測的路線. */
    MEASURE,
}

/**
 * 地圖上的一條路線 (PIS §4.2.3). 傳入後不得再改變各清單的內容.
 *
 * @property parts 各不相連的部分.
 * @property points 使用者放下的各點, 含第一點與最後一點. 只用於規劃路線與量測的路線.
 * @property photos 照片標記. 由 [groupPhotos] 合一後提供.
 * @property isSelected 選擇中的路線. 至多一條為 true.
 * @property topPass 最上層為第幾次經過, 自 1 起算. 0 為最後一次.
 */
data class PaintedPath(
    val kind: PathStyleKind,
    val parts: List<List<LatLong>>,
    val points: List<PathPoint> = emptyList(),
    val photos: List<PhotoGroup> = emptyList(),
    val isSelected: Boolean = false,
    val topPass: Int = 0,
)

/**
 * 使用者放下的一點.
 *
 * @property isImported 匯入的路段兩端的點. 只在編輯中以方形區分.
 */
data class PathPoint(
    val at: LatLong,
    val isImported: Boolean = false,
)

/**
 * 一個照片標記.
 *
 * @property photos 標記代表的照片, 依拍攝時刻排列, 至少一張. 標記位於第一張的位置.
 * @property thumbnail 第一張的縮圖. 尚未讀取或無法讀取時為 null, 只畫邊框與外圈.
 */
data class PhotoGroup(
    val photos: List<PhotoMark>,
    val thumbnail: Bitmap?,
)

/** 錄製中由最後寫入的點 (寫入第一點之前為暫定的起點) 到現在位置的連線 (UX §5.4). */
data class ProvisionalLink(
    val from: LatLong,
    val to: LatLong,
)

/**
 * 套用於全部路線的顯示方式.
 *
 * @property slope 坡度開關開啟且高程資料可以讀取.
 * @property trailsOnTop 步道, 階梯與道路疊在路線之上, 與 [slope] 無關.
 */
data class PaintOptions(
    val slope: Boolean = false,
    val trailsOnTop: Boolean = false,
    val distanceMarkers: Boolean = true,
    val photoMarkers: Boolean = false,
    val provisional: ProvisionalLink? = null,
) {
    /** 是否準備並畫出標示層. 坡度開關不影響標示層 (UX §5.1). */
    fun drawsMarkings(hasPaths: Boolean): Boolean = hasPaths && trailsOnTop
}
