package io.github.nexgus.jiudge.core.places

import io.github.nexgus.jiudge.core.geo.GeoMath
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Tag
import org.mapsforge.core.model.Tile
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.reader.MapFile
import java.io.File
import kotlin.math.roundToInt

/** 掃描底圖的點狀地物建立地點索引的內容 (PIS §5.6). */
object PlaceIndexBuilder {
    // 瀑布, 登山口, 景點, 觀景點與遺址在縮放 15 才完整.
    private const val SCAN_ZOOM: Byte = 15

    // 讀取點狀地物時圖磚的像素尺寸沒有作用.
    private const val TILE_SIZE = 256

    /**
     * [basemap] 中的全部地點. [onProgress] 在已讀取圖磚的百分比改變時呼叫. 協程取消時在下一個圖磚之前中止.
     *
     * 底圖無法開啟或讀取時拋出例外.
     */
    suspend fun build(
        basemap: File,
        onProgress: (percent: Int) -> Unit,
    ): List<Place> {
        val map = MapFile(basemap)
        try {
            val context = currentCoroutineContext()
            val box = map.boundingBox()
            val columns =
                MercatorProjection.longitudeToTileX(
                    box.minLongitude,
                    SCAN_ZOOM,
                )..MercatorProjection.longitudeToTileX(box.maxLongitude, SCAN_ZOOM)
            // 圖磚的 y 往南遞增.
            val rows =
                MercatorProjection.latitudeToTileY(
                    box.maxLatitude,
                    SCAN_ZOOM,
                )..MercatorProjection.latitudeToTileY(box.minLatitude, SCAN_ZOOM)
            val total = (columns.last - columns.first + 1L) * (rows.last - rows.first + 1L)
            val collector = PlaceCollector()
            var done = 0L
            var percent = 0
            for (x in columns) {
                for (y in rows) {
                    context.ensureActive()
                    val pois = map.readPoiData(Tile(x, y, SCAN_ZOOM, TILE_SIZE))?.pois.orEmpty()
                    for (poi in pois) collector.add(poi.tags, poi.position)
                    done++
                    val now = (done * 100 / total).toInt()
                    if (now != percent) {
                        percent = now
                        onProgress(now)
                    }
                }
            }
            return collector.places()
        } finally {
            map.close()
        }
    }
}

private val SETTLEMENT_TYPES = setOf("city", "town", "village")

/** 地物為聚落時的名稱, 用於鄰近地名. */
internal fun settlementName(tags: List<Tag>): String? =
    if (tags.any { it.key == "place" && it.value in SETTLEMENT_TYPES }) {
        tags.firstOrNull { it.key == "name" }?.value?.takeIf { it.isNotBlank() }
    } else {
        null
    }

/** 由逐一讀入的點狀地物整理出地點. */
internal class PlaceCollector {
    private class Candidate(
        val name: String,
        val kind: PlaceKind,
        val elevationM: Int?,
        val at: LatLong,
    )

    private class Settlement(
        val name: String,
        val at: LatLong,
    )

    private val candidates = ArrayList<Candidate>()
    private val settlements = ArrayList<Settlement>()

    fun add(
        tags: List<Tag>,
        at: LatLong,
    ) {
        var name: String? = null
        var elevation: String? = null
        var kind: PlaceKind? = null
        for (tag in tags) {
            when (tag.key) {
                "name" -> name = tag.value
                "ele" -> elevation = tag.value
            }
            val matched = PlaceKind.entries.firstOrNull { it.tagKey == tag.key && it.tagValue == tag.value } ?: continue
            if (kind == null || matched < kind) kind = matched
        }
        val label = name?.takeIf { it.isNotBlank() } ?: return
        if (settlementName(tags) != null) settlements += Settlement(label, at)
        if (kind == null) return
        // RudyMap 把高度寫入山頭的名稱, 例如 "玉山, 3952m". 畫面與影片另以海拔欄呈現高度.
        val suffix = if (kind == PlaceKind.SUMMIT) SUMMIT_HEIGHT.find(label) else null
        candidates +=
            Candidate(
                name = if (suffix == null) label else label.substring(0, suffix.range.first),
                kind = kind,
                elevationM = meters(elevation) ?: meters(suffix?.groupValues?.get(1)),
                at = at,
            )
    }

    /** 名稱與類別相同且相距 5 m 以內者只留一筆, 有海拔者優先, 再填入鄰近地名. */
    fun places(): List<Place> =
        candidates
            .groupBy { it.name to it.kind }
            .values
            .flatMap { group ->
                val kept = ArrayList<Candidate>()
                for (candidate in group.sortedBy { it.elevationM == null }) {
                    if (kept.none { GeoMath.distance(it.at, candidate.at) <= SAME_PLACE_M }) kept += candidate
                }
                kept
            }.map { Place(it.name, it.kind.code, it.elevationM, it.at, nearest(it.at)) }

    // 只比較遠近, 以局部平面座標計算即可; 逐對計算橢球距離太慢.
    private fun nearest(at: LatLong): String? {
        val frame = GeoMath.LocalFrame(at)
        var best: String? = null
        var bestSquared = Double.POSITIVE_INFINITY
        for (settlement in settlements) {
            val x = frame.x(settlement.at)
            val y = frame.y(settlement.at)
            val squared = x * x + y * y
            if (squared < bestSquared) {
                bestSquared = squared
                best = settlement.name
            }
        }
        return best
    }

    private fun meters(text: String?): Int? =
        text
            ?.let { LEADING_NUMBER.find(it) }
            ?.value
            ?.toDoubleOrNull()
            ?.roundToInt()

    private companion object {
        const val SAME_PLACE_M = 5.0
        val SUMMIT_HEIGHT = Regex("""\s*[,，]\s*(-?[0-9]+(?:\.[0-9]+)?)\s*m\s*$""")
        val LEADING_NUMBER = Regex("""^\s*-?[0-9]+(?:\.[0-9]+)?""")
    }
}
