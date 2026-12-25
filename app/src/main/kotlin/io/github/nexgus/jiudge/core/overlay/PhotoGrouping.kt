package io.github.nexgus.jiudge.core.overlay

import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.photos.PhotoMark
import org.mapsforge.core.model.Point
import kotlin.math.abs

/** 相鄰的照片標記之間的間隔, dp. */
private const val GAP_DP = 2.0

/**
 * 依畫面上的距離把一條路線的照片合為標記 (PIS §5.4.4). [photos] 依拍攝時刻排列, [density] 為每 dp 的像素數.
 *
 * 結果的每一項為一個標記代表的照片, 標記位於第一張的位置. 平移地圖不改變結果, 縮放或旋轉改變後須重新計算.
 */
fun groupPhotos(
    photos: List<PhotoMark>,
    projection: MapProjection,
    density: Float,
): List<List<PhotoMark>> {
    val limit = (2 * MarkerSize.PHOTO_EDGE + GAP_DP) * density
    val groups = mutableListOf<Pair<Point, MutableList<PhotoMark>>>()
    for (photo in photos) {
        val at = projection.toScreen(photo.at)

        // 水平與垂直方向皆須不足 limit, 因此以兩者的較大者決定最近的標記.
        fun distance(marker: Point) = maxOf(abs(marker.x - at.x), abs(marker.y - at.y))
        val nearest = groups.minByOrNull { distance(it.first) }
        if (nearest != null && distance(nearest.first) < limit) nearest.second += photo else groups += at to mutableListOf(photo)
    }
    return groups.map { it.second }
}
