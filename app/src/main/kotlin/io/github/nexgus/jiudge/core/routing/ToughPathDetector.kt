package io.github.nexgus.jiudge.core.routing

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.MapDataHealth
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Tile
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.datastore.Way
import org.mapsforge.map.reader.MapFile
import java.io.File
import kotlin.math.cos

private const val TOLERANCE_M = 30.0
private const val CORRIDOR_M = 12.0
private const val QUERY_ZOOM: Byte = 16
private const val TILE_SIZE = 256
private const val METERS_PER_DEGREE = 111_320.0

private val TOUGH_TRAIL_VISIBILITY = setOf("bad", "horrible", "no")
private val TOUGH_SAC_SCALE = setOf("demanding_alpine_hiking", "difficult_alpine_hiking")

/**
 * 依底圖的標籤判定一點是否落在艱難路線上 (PIS §5.3).
 *
 * 判定的標籤須與 hiking-mountain.brf 的 `is_tough` 及地圖樣式的艱難路線一致.
 */
object ToughPathDetector {
    /** 會讀取檔案, 不可在主執行緒呼叫. 底圖無法讀取時記錄並回傳 false. */
    fun isOnToughPath(point: LatLong): Boolean {
        val item = MapDataManifest.current()?.item(MapDataManifest.BASEMAP) ?: return false
        val basemap = item.files.firstOrNull() ?: return false
        val ways = read(File(AppPaths.resolve(item.dir), basemap.path), point)
        if (ways == null) {
            MapDataHealth.markUnreadable(MapDataManifest.BASEMAP)
            return false
        }
        return judge(point, ways)
    }

    /** [point] 周圍判定距離所及圖磚中的路. 底圖無法讀取時為 null. */
    internal fun read(
        basemap: File,
        point: LatLong,
    ): List<Way>? {
        val latitudes = TOLERANCE_M / METERS_PER_DEGREE
        val longitudes = latitudes / cos(Math.toRadians(point.latitude))

        fun tile(
            latitude: Double,
            longitude: Double,
        ) = Tile(
            MercatorProjection.longitudeToTileX(longitude, QUERY_ZOOM),
            MercatorProjection.latitudeToTileY(latitude, QUERY_ZOOM),
            QUERY_ZOOM,
            TILE_SIZE,
        )
        // mapsforge 對損毀的檔案拋出多種 RuntimeException.
        return try {
            val map = MapFile(basemap)
            try {
                map
                    .readMapData(
                        tile(point.latitude + latitudes, point.longitude - longitudes),
                        tile(point.latitude - latitudes, point.longitude + longitudes),
                    ).ways
            } finally {
                map.close()
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 艱難路線與 [point] 相距 30 m 以內, 且不比最近的任一路段遠 12 m 以上. 後一個條件使旁邊另有
     * 一般步道時不誤判. 只計 `highway` 的線條.
     */
    internal fun judge(
        point: LatLong,
        ways: List<Way>,
    ): Boolean {
        var nearest = Double.POSITIVE_INFINITY
        var nearestTough = Double.POSITIVE_INFINITY
        for (way in ways) {
            val tags = way.tags.associate { it.key to it.value }
            if ("highway" !in tags) continue
            val distance =
                way.latLongs
                    .mapNotNull { GeoMath.nearestOnLine(it.asList(), point)?.distanceM }
                    .minOrNull() ?: continue
            nearest = minOf(nearest, distance)
            if (isTough(tags)) nearestTough = minOf(nearestTough, distance)
        }
        return nearestTough <= TOLERANCE_M && nearestTough <= nearest + CORRIDOR_M
    }

    internal fun isTough(tags: Map<String, String>): Boolean =
        tags["trail_visibility"] in TOUGH_TRAIL_VISIBILITY ||
            tags["sac_scale"] in TOUGH_SAC_SCALE
}
