package io.github.nexgus.jiudge.core.overlay

import android.graphics.Bitmap
import io.github.nexgus.jiudge.core.paths.PhotoMark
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

    /** 原路返回起點的路線. 導引的對象為已開啟的路線時, 維持原本的種類並設定 [PaintedPath.isGuided]. */
    GUIDANCE,
}

/**
 * 地圖上的一條路線 (PIS §4.2.3). 傳入後不得再改變各清單的內容.
 *
 * @property parts 各不相連的部分.
 * @property points 使用者放下的各點, 含第一點與最後一點. 只用於規劃路線與量測的路線.
 * @property photos 照片標記. 由 [groupPhotos] 合一後提供.
 * @property isSelected 選擇中的路線. 至多一條為 true.
 * @property isGuided 導引的對象, 下方另畫導引光帶. [PathStyleKind.GUIDANCE] 一律有光帶, 不須設定.
 * @property topPass 最上層為第幾次經過, 自 1 起算. 0 為最後一次.
 * @property pendingM 移動一點時, 與該點相連而尚未確定的路段, 以沿整條路線的距離 (m) 表示, 不計各部分之間的空隙.
 */
data class PaintedPath(
    val kind: PathStyleKind,
    val parts: List<List<LatLong>>,
    val points: List<PathPoint> = emptyList(),
    val photos: List<PhotoGroup> = emptyList(),
    val isSelected: Boolean = false,
    val isGuided: Boolean = false,
    val topPass: Int = 0,
    val pendingM: ClosedFloatingPointRange<Double>? = null,
)

/**
 * 使用者放下的一點.
 *
 * @property isImported 匯入的路段兩端的點. 只在編輯中以方形區分.
 * @property isAtCrosshair 準心落在該點上.
 * @property isMoving 正在移動. 該點隨準心移動, 因此畫在檢視的中央, 不使用 [at].
 */
data class PathPoint(
    val at: LatLong,
    val isImported: Boolean = false,
    val isAtCrosshair: Boolean = false,
    val isMoving: Boolean = false,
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
 */
data class PaintOptions(
    val slope: Boolean = false,
    val distanceMarkers: Boolean = true,
    val photoMarkers: Boolean = false,
    val provisional: ProvisionalLink? = null,
)
