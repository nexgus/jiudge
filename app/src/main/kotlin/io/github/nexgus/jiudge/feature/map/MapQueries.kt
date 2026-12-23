package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.elevation.Elevation
import io.github.nexgus.jiudge.core.map.InstalledMap
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.map.SymbolIdentifier
import io.github.nexgus.jiudge.core.places.NearestSettlement
import io.github.nexgus.jiudge.core.places.PlaceSearch
import io.github.nexgus.jiudge.core.places.SearchResult
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong
import org.mapsforge.map.reader.MapFile
import org.mapsforge.map.reader.header.MapFileException
import java.io.File

/** 地圖畫面對地圖資料的查詢. 皆在背景執行緒讀取檔案. */
internal interface MapQueries {
    /** 高程資料中 [at] 的海拔. 涵蓋範圍外或無法讀取時為 null. */
    suspend fun elevation(at: LatLong): Float?

    /** [at] 鄰近的行政區名稱. */
    suspend fun settlement(at: LatLong): String?

    suspend fun search(query: String): SearchResult

    /** 縮放 [zoom] 時 [at] 附近的符號. 底圖無法讀取時為失敗. */
    suspend fun identify(
        at: LatLong,
        zoom: Int,
    ): Result<List<SymbolCandidate>>
}

internal class InstalledMapQueries : MapQueries {
    private val dem = DemElevation()

    // DemElevation 不可由多個執行緒同時使用.
    private val demLock = Mutex()

    @Volatile
    private var coverage: Pair<File, BoundingBox>? = null

    override suspend fun elevation(at: LatLong): Float? =
        withContext(Dispatchers.IO) {
            demLock.withLock { (dem.elevationAt(at.latitude, at.longitude) as? Elevation.Value)?.meters }
        }

    override suspend fun settlement(at: LatLong): String? = NearestSettlement.find(at)

    override suspend fun search(query: String): SearchResult = withContext(Dispatchers.IO) { PlaceSearch.search(query, coverage()) }

    override suspend fun identify(
        at: LatLong,
        zoom: Int,
    ): Result<List<SymbolCandidate>> = withContext(Dispatchers.IO) { SymbolIdentifier.query(at, zoom, IDENTIFY_RADIUS_PX) }

    /** 底圖的範圍. 無法讀取時為台灣一帶, 使座標的輸入照常可用. */
    private fun coverage(): BoundingBox {
        val basemap = InstalledMap(MapDataManifest.current()).basemap ?: return TAIWAN
        coverage?.takeIf { it.first == basemap }?.let { return it.second }
        return try {
            val file = MapFile(basemap)
            try {
                file.boundingBox().also { coverage = basemap to it }
            } finally {
                file.close()
            }
        } catch (_: MapFileException) {
            TAIWAN
        }
    }

    private companion object {
        /** 搜尋範圍 (PIS §5.7). */
        const val IDENTIFY_RADIUS_PX = 32f

        val TAIWAN = BoundingBox(21.5, 118.0, 26.6, 122.3)
    }
}
