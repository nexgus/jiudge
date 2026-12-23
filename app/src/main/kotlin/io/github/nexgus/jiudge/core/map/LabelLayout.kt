package io.github.nexgus.jiudge.core.map

import org.mapsforge.core.mapelements.MapElementContainer
import org.mapsforge.core.mapelements.PointTextContainer
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle
import org.mapsforge.core.model.Rotation
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.util.LayerUtil
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * 使用者選擇的地點. 它的名稱由使用者的標記繪製, 底圖的地名不得蓋住.
 *
 * @property reserved 圖釘與名稱佔用的範圍, 以畫面像素表示, 原點為 [at], 不隨地圖旋轉.
 */
data class PinnedPlace(
    val at: LatLong,
    val reserved: Rectangle,
)

/** 互不重疊的地名與圖示. 位置以縮放 [zoom] 的像素表示. */
internal class LabelLayout(
    val items: List<MapElementContainer>,
    val zoom: Byte,
) {
    companion object {
        // 地物的名稱與圖示位於同一點, 只有換算的誤差.
        private const val PIN_TOLERANCE_PX = 1.5

        /** 由 [raw] 依優先順序留下互不重疊者. 位於 [pinned] 的圖示先於其他全部, 該處的名稱不留下. */
        fun of(
            raw: List<MapElementContainer>,
            zoom: Byte,
            rotation: Rotation,
            pinned: PinnedPlace?,
            tileSize: Int,
        ): LabelLayout {
            if (pinned == null) return LabelLayout(withoutOverlap(raw, rotation), zoom)
            val at = MercatorProjection.getPixel(pinned.at, MercatorProjection.getMapSize(zoom, tileSize))
            val (atPin, others) =
                raw.partition { abs(it.point.x - at.x) <= PIN_TOLERANCE_PX && abs(it.point.y - at.y) <= PIN_TOLERANCE_PX }
            val kept = withoutOverlap(atPin.filterNot { it is PointTextContainer }, rotation)
            val clear =
                others.filter { other ->
                    kept.none { other.clashesWith(it, rotation) } && !screenBounds(other, at, rotation).intersects(pinned.reserved)
                }
            return LabelLayout(kept + withoutOverlap(clear, rotation), zoom)
        }

        /** [item] 在畫面上的範圍, 原點為 [origin]. 文字保持正立, 圖示與沿線的名稱取旋轉後的外接矩形. */
        private fun screenBounds(
            item: MapElementContainer,
            origin: Point,
            rotation: Rotation,
        ): Rectangle {
            val bounds = item.getClashRect(Rotation.NULL_ROTATION)
            val radians = Math.toRadians(rotation.degrees.toDouble())
            val sin = sin(radians)
            val cos = cos(radians)
            val anchor = if (item is PointTextContainer) item.point else bounds.center
            val x = (anchor.x - origin.x) * cos - (anchor.y - origin.y) * sin
            val y = (anchor.x - origin.x) * sin + (anchor.y - origin.y) * cos
            if (item is PointTextContainer) return bounds.shift(Point(x - anchor.x, y - anchor.y))
            val halfWidth = (bounds.width * abs(cos) + bounds.height * abs(sin)) / 2
            val halfHeight = (bounds.width * abs(sin) + bounds.height * abs(cos)) / 2
            return Rectangle(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight)
        }

        // collisionFreeOrdered 會改變傳入的清單的順序.
        private fun withoutOverlap(
            items: List<MapElementContainer>,
            rotation: Rotation,
        ): List<MapElementContainer> = LayerUtil.collisionFreeOrdered(ArrayList(items), rotation, false)
    }
}
