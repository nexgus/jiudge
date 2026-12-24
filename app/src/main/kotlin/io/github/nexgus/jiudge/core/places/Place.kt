package io.github.nexgus.jiudge.core.places

import org.mapsforge.core.model.LatLong

/**
 * PES 表 4-6 的地點類別, 依表列順序. 一個地物符合數個類別時取順序在前者 (PIS §5.5).
 *
 * @property code 地點索引中的類別代碼 (PIS §2.6).
 * @property labelMinZoom 底圖與地圖樣式顯示此類地點名稱的最小縮放.
 */
enum class PlaceKind(
    val code: String,
    val tagKey: String,
    val tagValue: String,
    val labelMinZoom: Byte,
) {
    SUMMIT("summit", "man_made", "summit_board", 14),
    VOLCANO("volcano", "natural", "volcano", 12),
    VALLEY("valley", "natural", "valley", 13),
    PASS("pass", "mountain_pass", "yes", 12),
    WATERFALL("waterfall", "waterway", "waterfall", 15),
    SPRING("spring", "natural", "spring", 14),
    HOT_SPRING("hot_spring", "natural", "hot_spring", 13),
    TRAILHEAD("trailhead", "highway", "trailhead", 15),
    ATTRACTION("attraction", "tourism", "attraction", 15),
    VIEWPOINT("viewpoint", "tourism", "viewpoint", 15),
    RUINS("ruins", "historic", "ruins", 15),
    ;

    companion object {
        fun fromCode(code: String): PlaceKind? = entries.firstOrNull { it.code == code }
    }
}

/**
 * 地點索引的一筆 (PIS §2.6). [name] 不含 RudyMap 寫在山頭名稱中的高度.
 *
 * @property kind [PlaceKind.code].
 * @property near 距離最近的市鎮或村里的名稱.
 */
data class Place(
    val name: String,
    val kind: String,
    val elevationM: Int?,
    val at: LatLong,
    val near: String?,
)
