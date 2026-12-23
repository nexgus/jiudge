package io.github.nexgus.jiudge.core.storage

import java.io.File
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * 先前版本的地圖資料的轉換 (PIS §2.4, §3.4).
 *
 * 檔案留在原處, 只以現有的位置寫成地圖資料清單. 各函數的 `app` 為專屬空間的根目錄.
 */
internal object LegacyMapData {
    private const val MAP_DIR = "map"
    private const val DEM_DIR = "map/hgt"
    private const val BROUTER_DIR = "brouter"

    private const val VERSIONS_FILE = "map/mapdata_versions.tsv"
    private const val VERSIONS_MAGIC = "#jiudge-mapdata-versions"
    private const val VERSIONS_FORMAT = "1"

    private const val BASEMAP_FILE = "MOI_OSM_Taiwan_TOPO_Rudy.map"
    private const val THEME_FILE = "MOI_OSM.xml"
    private const val THEME_SYMBOLS_DIR = "moiosmhs_res"
    private val SEGMENTS = listOf("E120_N20.rd5", "E120_N25.rd5")

    private val MAP_VERSION = Regex("""v\d{4}\.\d{2}\.\d{2}""")

    /** 兩個資料夾不再被任何清單引用時刪除. */
    private val DIRS = listOf(MAP_DIR, BROUTER_DIR)

    /** 不再使用的檔案. 設定檔改放 `routing-profiles/`, 地點索引於 `places/` 重建, 圖磚快取改放內部的快取資料夾. */
    private val LEFTOVERS =
        listOf(
            "brouter/profiles2/hiking-mountain.brf",
            "brouter/profiles2/hiking-mountain-tough.brf",
            "map/places.index",
            "map/peaks.index",
            ".staging",
            "../cache/rudymap",
        )

    /** 沒有地圖資料清單時, 以先前版本的檔案寫成清單, 之後刪除版本紀錄. 清單寫入失敗時拋出, 版本紀錄保留. */
    fun convert(app: File) {
        if (MapDataManifest.read(AppPaths.manifest) == null) {
            val items = scan(app)
            if (items.isEmpty()) return
            MapDataManifest.replaceCurrent(Manifest(items))
        }
        File(app, VERSIONS_FILE).delete()
    }

    /** 四項地圖資料皆可使用, 且至少一項為先前版本所下載. */
    fun isComplete(): Boolean {
        val items = MapDataManifest.read(AppPaths.manifest)?.items.orEmpty()
        return items.any { it.dir in listOf(MAP_DIR, DEM_DIR, BROUTER_DIR) } &&
            MapDataManifest.missingItems(MapDataHealth).isEmpty()
    }

    fun deleteLeftovers(app: File) = LEFTOVERS.forEach { File(app, it).deleteRecursively() }

    /** 刪除不再被地圖資料清單與待套用的清單引用的 `map/` 與 `brouter/`. */
    fun deleteUnusedDirs(app: File) {
        val current = MapDataManifest.read(AppPaths.manifest)
        // 沒有清單而資料仍可使用, 表示清單未能寫入 (例如空間不足), 保留資料供下次啟動時再轉換.
        if (current == null && scan(app).isNotEmpty()) return
        val pending = MapDataManifest.read(AppPaths.pendingManifest)
        val used = (current?.items.orEmpty() + pending?.items.orEmpty()).map { it.dir }
        for (name in DIRS) {
            if (used.none { it == name || it.startsWith("$name/") }) File(app, name).deleteRecursively()
        }
    }

    /** 先前版本已安裝的項目. 檔案不齊全的項目不列入. */
    fun scan(app: File): List<ManifestItem> {
        val versions = readVersions(File(app, VERSIONS_FILE))
        return listOfNotNull(basemap(app, versions), theme(app, versions), dem(app, versions), routing(app))
    }

    private fun basemap(
        app: File,
        versions: Map<String, Long>,
    ): ManifestItem? {
        val files = listFiles(File(app, MAP_DIR), listOf(BASEMAP_FILE)) ?: return null
        return ManifestItem(
            id = MapDataManifest.BASEMAP,
            dir = MAP_DIR,
            files = files,
            sources = listOf(ManifestSource("$BASEMAP_FILE.zip", versions[MapDataManifest.BASEMAP])),
        )
    }

    private fun theme(
        app: File,
        versions: Map<String, Long>,
    ): ManifestItem? {
        val dir = File(app, MAP_DIR)
        // 先前版本更新時先刪除圖示資料夾再移入新的, 途中被結束時只留下樣式檔, 這時不算已安裝.
        val symbols =
            File(dir, THEME_SYMBOLS_DIR)
                .walk()
                .filter { it.isFile }
                .map { it.relativeTo(dir).invariantSeparatorsPath }
                .sorted()
                .toList()
        if (symbols.isEmpty()) return null
        val files = listFiles(dir, listOf(THEME_FILE) + symbols) ?: return null
        return ManifestItem(
            id = MapDataManifest.THEME,
            dir = MAP_DIR,
            files = files,
            sources = listOf(ManifestSource("MOI_OSM_Taiwan_TOPO_Rudy_hs_style.zip", versions[MapDataManifest.THEME])),
            label = readMapVersion(File(dir, THEME_FILE)),
        )
    }

    private fun dem(
        app: File,
        versions: Map<String, Long>,
    ): ManifestItem? {
        val dir = File(app, DEM_DIR)
        val names = dir.list { _, name -> name.endsWith(".hgt") }.orEmpty().sorted()
        if (names.isEmpty()) return null
        val files = listFiles(dir, names) ?: return null
        return ManifestItem(
            id = MapDataManifest.DEM,
            dir = DEM_DIR,
            files = files,
            sources = listOf(ManifestSource("hgtmix.zip", versions[MapDataManifest.DEM])),
        )
    }

    private fun routing(app: File): ManifestItem? {
        val files =
            listFiles(File(app, BROUTER_DIR), SEGMENTS.map { "segments4/$it" } + "profiles2/lookups.dat") ?: return null
        return ManifestItem(
            id = MapDataManifest.ROUTING,
            dir = BROUTER_DIR,
            files = files,
            sources = SEGMENTS.map { ManifestSource(it, null) },
        )
    }

    /** 任一檔案不存在時為 null. */
    private fun listFiles(
        dir: File,
        paths: List<String>,
    ): List<ManifestFile>? {
        val files = paths.map { path -> File(dir, path).takeIf { it.isFile }?.let { ManifestFile(path, it.length()) } }
        return if (null in files) null else files.filterNotNull()
    }

    private fun readMapVersion(theme: File): String? =
        try {
            theme.useLines { lines -> lines.firstNotNullOfOrNull { MAP_VERSION.find(it)?.value } }
        } catch (_: IOException) {
            null
        }

    /**
     * 各項下載時網站回應的 `Last-Modified`. 檔案不存在, 檔頭不符或無法讀取時為空的對照表.
     *
     * 第一行為標記與版本, 之後每行為項目, 大小與 RFC-1123 的時刻, 以 Tab 分隔.
     */
    private fun readVersions(file: File): Map<String, Long> {
        if (!file.isFile) return emptyMap()
        val lines =
            try {
                file.readLines()
            } catch (_: IOException) {
                return emptyMap()
            }
        val header = lines.firstOrNull()?.split('\t').orEmpty()
        if (header.getOrNull(0) != VERSIONS_MAGIC || header.getOrNull(1) != VERSIONS_FORMAT) return emptyMap()
        return buildMap {
            for (line in lines.drop(1)) {
                val fields = line.split('\t', limit = 3)
                if (fields.size == 3) parseHttpDate(fields[2])?.let { put(fields[0], it) }
            }
        }
    }

    private fun parseHttpDate(text: String): Long? =
        try {
            ZonedDateTime.parse(text.trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        }
}
