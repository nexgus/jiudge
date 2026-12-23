package io.github.nexgus.jiudge.feature.map

import org.mapsforge.core.model.Point

private const val NEAR_CENTER_DP = 32

/**
 * 地圖檢視的大小與其上各部分的位置, 單位為像素, 原點為檢視的左上角.
 *
 * @property bannersBottom banner 的下緣, 沒有 banner 時為狀態列的下緣.
 * @property barTop 按鍵列的上緣. 按鍵隱藏時為檢視的下緣.
 * @property card 卡片的範圍, 沒有卡片時為 null.
 * @property isLandscape 卡片在左側 (橫式) 或在下方 (直式).
 */
data class MapLayout(
    val width: Int,
    val height: Int,
    val bannersBottom: Int,
    val barTop: Int,
    val card: CardBounds?,
    val isLandscape: Boolean,
    val density: Float,
) {
    data class CardBounds(
        val top: Int,
        val right: Int,
    )

    /**
     * 定位鍵與選擇地點時的目的位置 (PIS §5.15). 卡片蓋過檢視的中央或接近中央時, 改為未被遮住的部分的中央.
     */
    fun target(): Point {
        val centerX = width / 2.0
        val centerY = height / 2.0
        val near = NEAR_CENTER_DP * density
        return when {
            card == null -> Point(centerX, centerY)
            isLandscape && card.right > centerX - near -> Point((card.right + width) / 2.0, centerY)
            !isLandscape && card.top < centerY + near -> Point(centerX, (bannersBottom + card.top) / 2.0)
            else -> Point(centerX, centerY)
        }
    }

    /** 現在位置是否看得到. 卡片不扣除, 開啟或收起卡片時結果不變 (PIS §5.15). */
    fun shows(point: Point): Boolean = point.x >= 0 && point.x <= width && point.y >= 0 && point.y <= barTop

    /** [point] 被卡片遮住, 或緊鄰卡片而標記看不完整. */
    fun isCovered(point: Point): Boolean {
        val bounds = card ?: return false
        val margin = NEAR_CENTER_DP * density
        return point.y > bounds.top - margin && (!isLandscape || point.x < bounds.right + margin)
    }
}
