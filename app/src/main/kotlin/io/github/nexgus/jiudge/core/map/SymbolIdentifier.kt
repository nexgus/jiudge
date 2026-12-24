package io.github.nexgus.jiudge.core.map

import android.content.Context
import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MapDataHealth
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Tag
import org.mapsforge.core.model.Tile
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.datastore.MapReadResult
import org.mapsforge.map.datastore.Way
import org.mapsforge.map.model.DisplayModel
import org.mapsforge.map.reader.MapFile
import org.mapsforge.map.reader.header.MapFileException
import java.io.File
import kotlin.math.cos

/**
 * 點選處的一個底圖地物 (PES §4.6).
 *
 * @property symbol 符號的中文名稱, 沒有對照時為 null.
 * @property name 地物的名稱.
 * @property ref 地物的編號.
 * @property surface 路面種類的中文名稱, 沒有路面資料時為 null.
 * @property icon 地圖樣式中的圖示, 以 [SymbolIcon] 繪製. 線條與色塊沒有圖示, 為 null.
 * @property distanceM 與點選處的距離. 點選處在色塊之內時為 0.
 * @property at 地物上距點選處最近的位置.
 */
data class SymbolCandidate(
    val symbol: String?,
    val name: String?,
    val ref: String?,
    val surface: String?,
    val icon: File?,
    val distanceM: Double,
    val at: LatLong,
)

/** 依點選處查詢底圖的地物 (PIS §4.2.2, §5.6). 建立過 [RudyMapView] 之後才能使用. */
object SymbolIdentifier {
    private const val MIN_ZOOM = 12
    private const val MAX_ZOOM = 17
    private const val MIN_RADIUS_M = 4.0
    private const val BASE_TILE_SIZE = 256
    private const val MAX_RADIUS_M = 25.0

    @Volatile
    private var loadTable: () -> SymbolTable = { error("not initialized") }
    private val table by lazy { loadTable() }

    internal fun init(context: Context) {
        val assets = context.applicationContext.assets
        loadTable = { SymbolTable.parse(assets.open(SymbolTable.ASSET).bufferedReader().use { it.readText() }) }
    }

    /**
     * 距 [at] 在畫面上 [radiusDp] dp 以內的地物, 依候選的順序排列, 沒有時為空清單.
     *
     * 查詢會讀取檔案, 不可在主執行緒呼叫.
     */
    fun query(
        at: LatLong,
        zoom: Int,
        radiusDp: Float,
    ): Result<List<SymbolCandidate>> {
        val installed = InstalledMap(MapDataManifest.current())
        val tileSize = DisplayModel().tileSize
        val radiusM = radiusM(at, zoom, radiusDp, tileSize)
        val found =
            installed.basemap?.let { read(it, at, zoom.coerceIn(MIN_ZOOM, MAX_ZOOM).toByte(), radiusM, tileSize) }
        if (found == null) {
            MapDataHealth.markUnreadable(MapDataManifest.BASEMAP)
            return Result.failure(JiudgeException(ErrorCode.MAP_UNREADABLE))
        }
        return Result.success(rank(found, at, radiusM, table, installed::symbol))
    }

    internal fun radiusM(
        at: LatLong,
        zoom: Int,
        radiusDp: Float,
        tileSize: Int,
    ): Double {
        val projection = MapProjection(MapCamera(at, zoom.toDouble()), 0, 0, tileSize)
        // 圖磚的邊長隨螢幕密度放大, 密度為 1 時為 256 像素.
        val radiusPx = radiusDp * tileSize / BASE_TILE_SIZE
        return (radiusPx * projection.metersPerPixel).coerceIn(MIN_RADIUS_M, MAX_RADIUS_M)
    }

    /** 搜尋範圍所及的圖磚中的全部地物. 底圖無法讀取時為 null. */
    internal fun read(
        basemap: File,
        at: LatLong,
        zoom: Byte,
        radiusM: Double,
        tileSize: Int,
    ): MapReadResult? {
        val latitudes = Math.toDegrees(radiusM / EARTH_RADIUS_M)
        val longitudes = latitudes / cos(Math.toRadians(at.latitude))

        fun tile(
            latitude: Double,
            longitude: Double,
        ) = Tile(
            MercatorProjection.longitudeToTileX(longitude, zoom),
            MercatorProjection.latitudeToTileY(latitude, zoom),
            zoom,
            tileSize,
        )
        return try {
            val map = MapFile(basemap)
            try {
                readOrNull {
                    map.readMapData(
                        tile(at.latitude + latitudes, at.longitude - longitudes),
                        tile(at.latitude - latitudes, at.longitude + longitudes),
                    )
                }
            } finally {
                map.close()
            }
        } catch (_: MapFileException) {
            null
        }
    }

    /** [found] 中距 [at] 在 [radiusM] 以內的地物, 依候選的順序排列. */
    internal fun rank(
        found: MapReadResult,
        at: LatLong,
        radiusM: Double,
        table: SymbolTable,
        icon: (String) -> File?,
    ): List<SymbolCandidate> {
        fun candidate(
            tags: List<Tag>,
            nearest: Nearest,
        ): SymbolCandidate {
            val values = tags.associate { it.key to it.value }
            val symbol = table.lookup(values)
            return SymbolCandidate(
                symbol = symbol?.name,
                name = values["name"],
                ref = values["ref"],
                surface = table.surface(values),
                icon = symbol?.svg?.let(icon),
                distanceM = nearest.distanceM,
                at = nearest.at,
            )
        }

        val points =
            found.pois
                .map { candidate(it.tags, Nearest(it.position, GeoMath.distance(at, it.position))) }
        val isLand = found.ways.any { it.tags.has("natural", "nosea") && contains(it.latLongs, at) }
        val ways =
            found.ways
                .filterNot { isContour(it.tags) || it.tags.has("natural", "nosea") }
                // 底圖的海域涵蓋陸地, 陸地另以 nosea 蓋住.
                .filterNot { it.tags.has("natural", "sea") && (isLand || !contains(it.latLongs, at)) }
                .mapNotNull { way -> nearest(way, at)?.let { candidate(way.tags, it) } }
                // 同一條步道在底圖中分成數段, 只留最近的一段.
                .sortedBy { it.distanceM }
                .distinctBy { it.copy(distanceM = 0.0, at = at) }
        return (points + ways)
            .filter { it.distanceM <= radiusM }
            .sortedWith(
                compareBy<SymbolCandidate> { it.symbol == null }
                    .thenBy { it.name == null && it.ref == null }
                    .thenBy { it.distanceM },
            )
    }

    private class Nearest(
        val at: LatLong,
        val distanceM: Double,
    )

    private fun nearest(
        way: Way,
        at: LatLong,
    ): Nearest? {
        if (isArea(way) && contains(way.latLongs, at)) return Nearest(at, 0.0)
        return way.latLongs
            .mapNotNull { GeoMath.nearestOnLine(it.asList(), at) }
            .minByOrNull { it.distanceM }
            ?.let { Nearest(it.point, it.distanceM) }
    }

    /** 等高線不是地物. 底圖以 contour 開頭的標籤, 或只以海拔標示等高線. */
    private fun isContour(tags: List<Tag>): Boolean = tags.any { it.key.startsWith("contour") } || tags.all { it.key == "ele" }

    /** 首尾相連的步道, 圍牆與界線等仍為線條, 不是色塊. */
    private fun isArea(way: Way): Boolean {
        val outline = way.latLongs.first()
        return outline.size > 2 &&
            outline.first() == outline.last() &&
            (way.tags.any { it.key in AREA_KEYS } || way.tags.none { it.key in LINE_KEYS })
    }

    /** [at] 是否在 [rings] 圍出的範圍內. 第二個以後的環為其中的空洞. */
    private fun contains(
        rings: Array<Array<LatLong>>,
        at: LatLong,
    ): Boolean {
        var inside = false
        for (ring in rings) {
            var previous = ring.lastOrNull() ?: continue
            for (point in ring) {
                if ((point.latitude > at.latitude) != (previous.latitude > at.latitude)) {
                    val fraction = (at.latitude - point.latitude) / (previous.latitude - point.latitude)
                    if (at.longitude < point.longitude + fraction * (previous.longitude - point.longitude)) inside = !inside
                }
                previous = point
            }
        }
        return inside
    }

    private fun List<Tag>.has(
        key: String,
        value: String,
    ): Boolean = any { it.key == key && it.value == value }

    private const val EARTH_RADIUS_M = 6_371_000.0
    private val LINE_KEYS = setOf("highway", "railway", "aerialway", "barrier", "boundary", "route", "piste:type")

    // 以圍牆或圍籬圈起的土地同時有兩類標籤, 仍為色塊.
    private val AREA_KEYS = setOf("natural", "landuse", "building", "amenity", "leisure", "tourism")
}
