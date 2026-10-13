package io.github.nexgus.jiudge.core.index

import org.mapsforge.core.model.Tag
import org.mapsforge.core.model.Tile
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.reader.MapFile
import java.io.File
import kotlin.math.cos
import kotlin.math.hypot

/**
 * Builds the place index by reading the RudyMap basemap directly (fully offline). Entries are the
 * named POI nodes carrying any tag of a [PlaceKind] (summit names live on `man_made=summit_board`,
 * not `natural=peak`, which are unnamed elevation points). Only POIs are read, not ways. A full sweep
 * at [SCAN_ZOOM] over the basemap's bounding box reaches all of them.
 *
 * The same sweep also collects named `place` nodes (直轄市/鄉鎮/村里 settlements). After scanning,
 * near-coincident same-name, same-kind entries are de-duplicated (RudyMap often records one feature
 * twice, metres apart) and each survivor is tagged with its nearest settlement name, so the search
 * list can tell same-named entries apart without showing coordinates.
 */
object PlaceIndexBuilder {
    // Waterfalls, trailheads, ruins, attractions and viewpoints only resolve at zoom 15 (verified:
    // zoom 14 misses some, while 15/16/17 return identical counts), so this is the coarsest zoom that
    // still returns every kind. The settlement nodes used for localities come back in the same read.
    private const val SCAN_ZOOM: Byte = 15

    // POI reading ignores pixel size; any positive tile size works for addressing.
    private const val TILE_SIZE = 256

    // Same-named, same-kind entries closer than this are treated as one record (a digitising
    // artifact) and collapsed; genuinely distinct same-named entries are far above this apart.
    private const val DEDUPE_RADIUS_M = 50.0

    // Settlement levels used for the locality label: 直轄市 / 鄉鎮(區) / 村里. County is excluded (too
    // coarse - two same-named entries can share a county); hamlet is excluded (too granular/obscure).
    private val SETTLEMENT_TYPES = setOf("city", "town", "village")

    private data class Settlement(
        val name: String,
        val latitude: Double,
        val longitude: Double,
    )

    /**
     * Scans [basemap] and returns every named place, de-duplicated and tagged with a nearby
     * settlement. [onProgress] is invoked once per tile with (tilesDone, tilesTotal) so the UI can
     * show a determinate bar; the total is known up front from the bounding box.
     */
    fun build(
        basemap: File,
        onProgress: (done: Int, total: Int) -> Unit,
    ): List<Place> {
        val store = MapFile(basemap)
        try {
            val bbox = store.boundingBox()
            val minTileX = MercatorProjection.longitudeToTileX(bbox.minLongitude, SCAN_ZOOM)
            val maxTileX = MercatorProjection.longitudeToTileX(bbox.maxLongitude, SCAN_ZOOM)
            // tileY grows southward, so the northern (max) latitude maps to the smaller tile index.
            val minTileY = MercatorProjection.latitudeToTileY(bbox.maxLatitude, SCAN_ZOOM)
            val maxTileY = MercatorProjection.latitudeToTileY(bbox.minLatitude, SCAN_ZOOM)

            val total = ((maxTileX - minTileX + 1) * (maxTileY - minTileY + 1)).coerceAtLeast(1)
            // Identity de-dup across tile borders by name + rounded position (a POI belongs to one
            // tile, but rounding guards against any boundary double-count). Done for both layers.
            val seenPlace = HashSet<String>()
            val seenSettlement = HashSet<String>()
            val rawPlaces = ArrayList<Place>()
            val settlements = ArrayList<Settlement>()
            var done = 0
            for (tileX in minTileX..maxTileX) {
                for (tileY in minTileY..maxTileY) {
                    val result = store.readPoiData(Tile(tileX, tileY, SCAN_ZOOM, TILE_SIZE))
                    result?.pois?.forEach { poi ->
                        val lat = poi.position.latitude
                        val lon = poi.position.longitude
                        val place = toPlace(poi.tags, lat, lon)
                        if (place != null) {
                            if (seenPlace.add(identityKey(place.name, place.kind, lat, lon))) rawPlaces.add(place)
                            return@forEach
                        }
                        val settlement = toSettlement(poi.tags, lat, lon)
                        if (settlement != null &&
                            seenSettlement.add(identityKey(settlement.name, null, lat, lon))
                        ) {
                            settlements.add(settlement)
                        }
                    }
                    done++
                    onProgress(done, total)
                }
            }
            return dedupeAndTag(rawPlaces, settlements)
        } finally {
            store.close()
        }
    }

    /** Collapses near-coincident same-name, same-kind entries (< [DEDUPE_RADIUS_M]) and tags each with a settlement. */
    private fun dedupeAndTag(
        rawPlaces: List<Place>,
        settlements: List<Settlement>,
    ): List<Place> {
        val kept = ArrayList<Place>()
        rawPlaces.groupBy { it.name to it.kind }.forEach { (_, group) ->
            // Prefer a survivor that carries an elevation, so the kept record is the richer one.
            val ordered = group.sortedByDescending { it.eleMeters != null }
            val keptInGroup = ArrayList<Place>()
            for (place in ordered) {
                val isDuplicate =
                    keptInGroup.any {
                        distanceMeters(it.latitude, it.longitude, place.latitude, place.longitude) <
                            DEDUPE_RADIUS_M
                    }
                if (!isDuplicate) keptInGroup.add(place)
            }
            kept.addAll(keptInGroup)
        }
        return kept.map { it.copy(locality = nearestSettlementName(it.latitude, it.longitude, settlements)) }
    }

    private fun nearestSettlementName(
        latitude: Double,
        longitude: Double,
        settlements: List<Settlement>,
    ): String? {
        var best: String? = null
        var bestDistance = Double.MAX_VALUE
        for (settlement in settlements) {
            val d = distanceMeters(latitude, longitude, settlement.latitude, settlement.longitude)
            if (d < bestDistance) {
                bestDistance = d
                best = settlement.name
            }
        }
        return best
    }

    private fun toPlace(
        tags: List<Tag>,
        latitude: Double,
        longitude: Double,
    ): Place? {
        var name: String? = null
        var eleTag: String? = null
        val matched = HashSet<PlaceKind>()
        for (tag in tags) {
            when (tag.key) {
                "name" -> name = tag.value
                "ele" -> eleTag = tag.value
            }
            PlaceKind.entries
                .firstOrNull { it.tagKey == tag.key && it.tagValue == tag.value }
                ?.let { matched.add(it) }
        }
        if (name.isNullOrBlank()) return null
        // Declaration order of PlaceKind decides which kind wins when a POI matches several.
        val kind = PlaceKind.entries.firstOrNull { it in matched } ?: return null
        // Only summit labels carry the height as a ", 3952m" suffix, so only they get the fallback.
        val fallback = if (kind == PlaceKind.SUMMIT) parseEleFromName(name) else null
        return Place(
            name = name,
            kind = kind,
            eleMeters = parseEle(eleTag) ?: fallback,
            latitude = latitude,
            longitude = longitude,
        )
    }

    private fun toSettlement(
        tags: List<Tag>,
        latitude: Double,
        longitude: Double,
    ): Settlement? {
        var isSettlement = false
        var name: String? = null
        for (tag in tags) {
            when (tag.key) {
                "place" -> if (tag.value in SETTLEMENT_TYPES) isSettlement = true
                "name" -> name = tag.value
            }
        }
        if (!isSettlement || name.isNullOrBlank()) return null
        return Settlement(name, latitude, longitude)
    }

    /** Parses an `ele` value such as "3952" or "3952 m"; first integer run wins, null if none. */
    private fun parseEle(raw: String?): Int? {
        if (raw == null) return null
        return Regex("""\d+""").find(raw)?.value?.toIntOrNull()
    }

    /** Falls back to the height RudyMap bakes into the label, e.g. "玉山, 3952m" -> 3952. */
    private fun parseEleFromName(name: String): Int? =
        Regex(""",\s*(\d+)\s*m""")
            .find(name)
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()

    private fun identityKey(
        name: String,
        kind: PlaceKind?,
        latitude: Double,
        longitude: Double,
    ): String = "$name|${kind?.id.orEmpty()}@${"%.5f".format(latitude)},${"%.5f".format(longitude)}"

    /** Straight-line distance in metres via a local equirectangular metric (fine at these scales). */
    private fun distanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val dy = (lat1 - lat2) * 111_320.0
        val dx = (lon1 - lon2) * 111_320.0 * cos(Math.toRadians((lat1 + lat2) / 2.0))
        return hypot(dx, dy)
    }
}
