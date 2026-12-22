package io.github.nexgus.jiudge.mockup.screens.map

import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.SamplePhoto
import kotlin.math.abs
import kotlin.math.max

/** 照片標記為 44 dp 見方; 兩個標記的中心在畫面的水平與垂直方向皆小於此值時會重疊, 合為一個. */
private const val GROUP_DP = 46.0

/** 點選照片標記的範圍: 中心至邊緣的距離. */
internal const val PHOTO_HIT_DP = 24.0

/**
 * 地圖上的一個照片標記, 代表位置相近的一張或數張照片.
 *
 * @param photos 標記代表的照片, 依拍攝時間排列. 點選標記後只檢視這些照片.
 */
internal data class PhotoGroup(
    val photos: List<SamplePhoto>,
) {
    /** 最早的一張, 標記顯示它的縮圖, 並位於它的位置. */
    val first: SamplePhoto get() = photos.first()
    val count: Int get() = photos.size
    val at: MapPoint get() = first.at
}

/** 畫面上 [a] 與 [b] 在水平與垂直方向的距離 (dp), 取較大者. */
internal fun screenGap(
    a: MapPoint,
    b: MapPoint,
    camera: MapCamera,
): Double {
    val projection = MapProjectionLite(camera)
    val (ax, ay) = projection.screenDp(a)
    val (bx, by) = projection.screenDp(b)
    return max(abs(ax - bx), abs(ay - by))
}

/** 依拍攝時間逐張歸入最近的標記; 與既有標記皆不重疊時另立一個, 因此同一條錄製軌跡的標記不互相重疊. */
internal fun groupPhotos(
    photos: List<SamplePhoto>,
    camera: MapCamera,
): List<PhotoGroup> {
    val groups = ArrayList<PhotoGroup>()
    photos.sortedBy { it.time }.forEach { photo ->
        val near = groups.indices.minByOrNull { screenGap(groups[it].at, photo.at, camera) }
        if (near != null && screenGap(groups[near].at, photo.at, camera) < GROUP_DP) {
            groups[near] = PhotoGroup(groups[near].photos + photo)
        } else {
            groups += PhotoGroup(listOf(photo))
        }
    }
    return groups
}
