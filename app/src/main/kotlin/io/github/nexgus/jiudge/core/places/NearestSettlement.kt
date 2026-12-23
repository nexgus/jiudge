package io.github.nexgus.jiudge.core.places

import io.github.nexgus.jiudge.core.geo.GeoMath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Tile
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.reader.MapFile
import java.io.File
import kotlin.math.PI
import kotlin.math.cos

/**
 * 座標的鄰近地名 (PIS §5.6). 直接讀取底圖而不經地點索引, 因為地點索引建立期間仍可輸入座標.
 */
object NearestSettlement {
    /** 超過此距離時沒有鄰近地名, 例如海上. */
    internal const val MAX_DISTANCE_M = 30_000.0

    private const val ZOOM: Byte = 14
    private const val TILE_SIZE = 256
    private const val EQUATOR_M = 40_075_016.686

    /** 底圖無法讀取或附近沒有聚落時為 null. */
    suspend fun find(at: LatLong): String? =
        withContext(Dispatchers.IO) {
            val basemap = PlaceIndex.installedBasemap() ?: return@withContext null
            try {
                find(basemap, at)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

    internal suspend fun find(
        basemap: File,
        at: LatLong,
    ): String? {
        val map = MapFile(basemap)
        try {
            val context = currentCoroutineContext()
            return search(at) { tile ->
                context.ensureActive()
                map
                    .readPoiData(tile)
                    ?.pois
                    .orEmpty()
                    .mapNotNull { poi -> settlementName(poi.tags)?.let { it to poi.position } }
            }
        } finally {
            map.close()
        }
    }

    /** 由所在的圖磚逐圈向外讀取, 直到未讀取之處不可能有更近的聚落. */
    internal fun search(
        at: LatLong,
        read: (Tile) -> List<Pair<String, LatLong>>,
    ): String? {
        val x = MercatorProjection.longitudeToTileX(at.longitude, ZOOM)
        val y = MercatorProjection.latitudeToTileY(at.latitude, ZOOM)
        val last = Tile.getMaxTileNumber(ZOOM)
        val tileM = cos(at.latitude * PI / 180) * EQUATOR_M / (last + 1)
        var best: String? = null
        var bestM = MAX_DISTANCE_M
        var ring = 0
        // 點可能緊鄰圖磚的邊緣, 因此讀完第 n 圈只保證涵蓋 n 個圖磚的距離.
        while (ring == 0 || (ring - 1) * tileM < bestM) {
            for (tx in x - ring..x + ring) {
                for (ty in y - ring..y + ring) {
                    val onRing = tx == x - ring || tx == x + ring || ty == y - ring || ty == y + ring
                    if (!onRing || tx !in 0..last || ty !in 0..last) continue
                    for ((name, position) in read(Tile(tx, ty, ZOOM, TILE_SIZE))) {
                        val distance = GeoMath.distance(at, position)
                        if (distance < bestM) {
                            bestM = distance
                            best = name
                        }
                    }
                }
            }
            ring++
        }
        return best
    }
}
