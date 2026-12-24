package io.github.nexgus.jiudge.feature.map

import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle

private const val NEAR_CENTER_DP = 32

/** 距可見範圍的邊緣不足其寬度或高度的此比例時, 為邊緣附近 (PIS §5.14). */
private const val EDGE_FRACTION = 0.15

/** 兩側的按鍵與其邊距超出 48 dp 邊距的寬度. */
private const val SIDE_KEYS_DP = 24

/** 角落按鍵一欄與其邊距的寬度. */
internal const val KEY_COLUMN_DP = 52

/**
 * 地圖檢視的大小與其上各部分的位置, 單位為像素, 原點為檢視的左上角.
 *
 * @property bannersBottom banner 與資訊列的下緣, 皆沒有時為狀態列的下緣.
 * @property barTop 按鍵列的上緣. 按鍵隱藏時為檢視的下緣.
 * @property card 卡片的範圍, 沒有卡片時為 null.
 * @property rightKeysWidth 右下角的按鍵與其邊距的寬度, 按鍵分為數欄時隨之增加. 沒有按鍵時為 0.
 * @property isLandscape 卡片在左側 (橫式) 或在下方 (直式).
 */
data class MapLayout(
    val width: Int,
    val height: Int,
    val bannersBottom: Int,
    val barTop: Int,
    val card: CardBounds?,
    val rightKeysWidth: Int,
    val isLandscape: Boolean,
    val density: Float,
) {
    data class CardBounds(
        val top: Int,
        val right: Int,
    )

    /**
     * 定位鍵與選擇地點時的目的位置 (PIS §5.14). 卡片蓋過檢視的中央或接近中央時, 改為未被遮住的部分的中央.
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

    /**
     * 框住路線時可用的範圍, 扣除卡片, 按鍵列與 banner, 以及兩側的按鍵超出邊距的部分 (PIS §5.14).
     * 橫式時右下角的按鍵由下到上佔滿畫面的高度, 因此分為數欄時一併扣除增加的欄.
     */
    fun visibleArea(): Rectangle {
        val side = SIDE_KEYS_DP * density.toDouble()
        val left = (if (isLandscape) card?.right ?: 0 else 0) + side
        val moreColumns = if (isLandscape) (rightKeysWidth - KEY_COLUMN_DP * density).coerceAtLeast(0f) else 0f
        val right = width - side - moreColumns
        val bottom = if (isLandscape) barTop else minOf(barTop, card?.top ?: barTop)
        return Rectangle(
            minOf(left, right),
            minOf(bannersBottom, bottom).toDouble(),
            right,
            bottom.toDouble(),
        )
    }

    /** 現在位置是否看得到. 卡片不扣除, 開啟或收起卡片時結果不變 (PIS §5.14). */
    fun shows(point: Point): Boolean = point.x >= 0 && point.x <= width && point.y >= 0 && point.y <= barTop

    /** 現在位置是否在可見範圍的邊緣附近, 或在範圍之外. */
    fun isNearEdge(point: Point): Boolean {
        val marginX = width * EDGE_FRACTION
        val marginY = barTop * EDGE_FRACTION
        return point.x < marginX || point.x > width - marginX || point.y < marginY || point.y > barTop - marginY
    }

    /** [point] 被卡片遮住, 或緊鄰卡片而標記看不完整. */
    fun isCovered(point: Point): Boolean {
        val bounds = card ?: return false
        val margin = NEAR_CENTER_DP * density
        return point.y > bounds.top - margin && (!isLandscape || point.x < bounds.right + margin)
    }
}
