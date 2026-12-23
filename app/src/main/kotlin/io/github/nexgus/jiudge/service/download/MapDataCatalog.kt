package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MapDataManifest

/** 一項地圖資料的來源與安裝方式. */
internal class MapDataItem(
    val id: String,
    val sources: List<SourceFile>,
    /** 不需解壓縮時為 null. */
    val archive: ArchiveContent? = null,
)

/** 自網站下載的一個檔案. */
internal class SourceFile(
    val name: String,
    /** 各鏡像站的網址, 依嘗試的順序. */
    val urls: List<String>,
    /** 在版本資料夾中的位置. */
    val path: String = name,
    /** 是否有版本可以比對. 沒有者不列入地圖資料清單的 `sources`. */
    val versioned: Boolean = true,
    val verifier: Verifier = Verifier {},
)

/** 壓縮檔中須取出的檔案. [parts] 的每一個條件皆須至少有一個檔案符合. */
internal class ArchiveContent(
    private val parts: List<(String) -> Boolean>,
    /** 無法查詢解壓縮後的大小時, 以下載量的倍數估計. */
    val unpackRatio: Double,
) {
    fun keep(name: String): Boolean = parts.any { it(name) }

    fun isComplete(names: List<String>): Boolean = parts.all { part -> names.any(part) }
}

/** 四項地圖資料的來源 (PIS §8.1). 建構時的網址供測試指定. */
internal class MapDataCatalog(
    private val rudyMapMirrors: List<String> =
        listOf(
            "https://moi.kcwu.csie.org/",
            "https://map.happyman.idv.tw/rudy/",
            "https://rudymap.tw/v1/",
        ),
    private val segmentsUrl: String = "https://brouter.de/brouter/segments4/",
    private val profilesUrl: String = "https://raw.githubusercontent.com/abrensch/brouter/$BROUTER_VERSION/misc/profiles2/",
) {
    /** 依 [MapDataManifest.ITEMS] 的順序. */
    val items: List<MapDataItem> =
        listOf(
            rudyMap(
                MapDataManifest.BASEMAP,
                "MOI_OSM_Taiwan_TOPO_Rudy.map.zip",
                ArchiveContent(listOf { it == "MOI_OSM_Taiwan_TOPO_Rudy.map" }, unpackRatio = 1.3),
            ),
            rudyMap(
                MapDataManifest.THEME,
                "MOI_OSM_Taiwan_TOPO_Rudy_hs_style.zip",
                ArchiveContent(listOf({ it == THEME_FILE }, { it.startsWith("moiosmhs_res/") }), unpackRatio = 3.0),
            ),
            rudyMap(
                MapDataManifest.DEM,
                "hgtmix.zip",
                ArchiveContent(listOf { it.endsWith(".hgt") }, unpackRatio = 10.0),
            ),
            // 位置與先前版本相同, 使讀取者不必區分新舊的資料夾.
            MapDataItem(
                MapDataManifest.ROUTING,
                // 東經 115 至 120 度的兩個檔案涵蓋澎湖, 金門與馬祖.
                listOf(
                    segment("E120_N20.rd5"),
                    segment("E120_N25.rd5"),
                    segment("E115_N20.rd5"),
                    segment("E115_N25.rd5"),
                    lookups(),
                ),
            ),
        )

    fun item(id: String): MapDataItem = items.first { it.id == id }

    private fun rudyMap(
        id: String,
        name: String,
        archive: ArchiveContent,
    ) = MapDataItem(id, listOf(SourceFile(name, rudyMapMirrors.map { it + name })), archive)

    private fun segment(name: String) =
        SourceFile(name, listOf(segmentsUrl + name), path = "segments4/$name", verifier = atLeast(256 * 1024))

    private fun lookups() =
        SourceFile(
            LOOKUPS_FILE,
            listOf(profilesUrl + LOOKUPS_FILE),
            path = "profiles2/$LOOKUPS_FILE",
            versioned = false,
            verifier = atLeast(4 * 1024),
        )

    /** 這些檔案沒有檢查碼, 只能以不合理的大小判定損毀. */
    private fun atLeast(bytes: Long) =
        Verifier { file ->
            if (file.length() < bytes) throw JiudgeException(ErrorCode.FILE_CORRUPT)
        }

    companion object {
        const val THEME_FILE = "MOI_OSM.xml"
        private const val LOOKUPS_FILE = "lookups.dat"

        /** 須與 BRouter 程式庫的版本相同, 否則無法解讀路網資料. */
        const val BROUTER_VERSION = "v1.7.9"
    }
}
