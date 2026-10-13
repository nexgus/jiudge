package io.github.nexgus.jiudge.core.index

import org.mapsforge.core.model.LatLong

/**
 * Category of an indexed place. Each kind is defined by one OSM tag ([tagKey]=[tagValue]) and carries
 * the Chinese [label] shown in the search list. [id] is the stable string written to the index file
 * (never the enum ordinal), so reordering or inserting kinds cannot corrupt a persisted index.
 *
 * Declaration order is the precedence used when one POI matches several kinds: the first match wins.
 *
 * [labelMinZoom] is the lowest zoom at which the basemap + RudyMap theme actually show this kind's
 * name: the larger of the zoom the POI first appears in the `.map` (measured by scanning) and the
 * theme's caption zoom-min. Centring on a search hit pulls in to this zoom only when the map is
 * further out, so a name that would already be visible never forces a zoom change.
 */
enum class PlaceKind(
    val id: String,
    val tagKey: String,
    val tagValue: String,
    val label: String,
    val labelMinZoom: Byte,
) {
    SUMMIT("summit", "man_made", "summit_board", "山頭", 14),
    MUD_VOLCANO("volcano", "natural", "volcano", "泥火山", 12),
    VALLEY("valley", "natural", "valley", "谷", 13),
    MOUNTAIN_PASS("pass", "mountain_pass", "yes", "鞍部", 12),
    WATERFALL("waterfall", "waterway", "waterfall", "瀑布", 15),
    SPRING("spring", "natural", "spring", "湧泉", 14),
    HOT_SPRING("hot_spring", "natural", "hot_spring", "溫泉", 13),
    TRAILHEAD("trailhead", "highway", "trailhead", "登山口", 15),
    ATTRACTION("attraction", "tourism", "attraction", "景點", 15),
    VIEWPOINT("viewpoint", "tourism", "viewpoint", "觀景點", 15),
    RUINS("ruins", "historic", "ruins", "遺址", 15),
    ;

    companion object {
        fun fromId(id: String): PlaceKind? = entries.firstOrNull { it.id == id }
    }
}

/**
 * One entry in the place index: its raw RudyMap label, category, optional elevation, position, and a
 * nearby place name. The name is stored exactly as the basemap carries it (RudyMap bakes the height
 * into summit board labels, e.g. "玉山, 3952m"), so substring search over [name] still matches a bare
 * "玉山" query.
 *
 * [eleMeters] is a best-effort height, kept for search ranking (not shown). [locality] is the nearest
 * named settlement (a 直轄市/鄉鎮/村里 place) used to tell same-named entries apart in the list; it is
 * an approximate proximity hint (nearest point, not an authoritative administrative lookup), null
 * when no settlement was near.
 */
data class Place(
    val name: String,
    val kind: PlaceKind,
    val eleMeters: Int?,
    val latitude: Double,
    val longitude: Double,
    val locality: String? = null,
) {
    val position: LatLong get() = LatLong(latitude, longitude)
}
