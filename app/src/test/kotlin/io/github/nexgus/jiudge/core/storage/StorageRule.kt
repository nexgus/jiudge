package io.github.nexgus.jiudge.core.storage

import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** 以暫存資料夾作為專屬空間與 Jiudge 資料夾. */
class StorageRule : TemporaryFolder() {
    lateinit var app: File
        private set
    lateinit var jiudge: File
        private set

    override fun before() {
        super.before()
        reset()
    }

    override fun after() {
        JiudgeDirs.setRoot(null)
        super.after()
    }

    /** 改用兩個新的空資料夾. */
    fun reset() {
        val base = newFolder()
        app = File(base, "app").apply { mkdirs() }
        jiudge = File(base, "Jiudge").apply { mkdirs() }
        AppPaths.setRoot(app)
        JiudgeDirs.setRoot(jiudge)
    }

    /** 專屬空間與 Jiudge 資料夾中全部的檔案與資料夾. 資料夾的內容為 null, 隨機的錄製識別碼以固定的文字取代. */
    fun snapshot(): Map<String, String?> =
        listOf(app, jiudge)
            .flatMap { root -> root.walk().map { "${root.name}/${it.relativeTo(root).path}" to it } }
            .associate { (path, file) ->
                path to if (file.isFile) file.readText().replace(RECORDING_ID, "RECID") else null
            }

    private companion object {
        val RECORDING_ID = Regex("""\d{8}-\d{6}-[0-9a-f]{4}""")
    }
}

fun File.put(
    path: String,
    text: String = path,
): File =
    File(this, path).apply {
        parentFile!!.mkdirs()
        writeText(text)
    }

fun File.has(path: String): Boolean = File(this, path).exists()

/** 先前版本 (0.11.0) 實際寫出的檔案. */
object LegacyFixture {
    const val BASEMAP_TIME = 1_766_013_000_000L
    const val THEME_TIME = 1_766_013_100_000L
    const val DEM_TIME = 1_700_000_000_000L

    fun httpDate(time: Long): String = DateTimeFormatter.RFC_1123_DATE_TIME.format(Instant.ofEpochMilli(time).atOffset(ZoneOffset.UTC))

    fun versions(vararg rows: String): String = (listOf("#jiudge-mapdata-versions\t1") + rows).joinToString("") { "$it\n" }

    fun installBasemap(app: File) = app.put("map/MOI_OSM_Taiwan_TOPO_Rudy.map", "basemap")

    fun installTheme(app: File) {
        val name = """<name lang="en" value="Hiking v2025.12.18"/>"""
        app.put("map/MOI_OSM.xml", "<?xml version=\"1.0\"?>\n<rendertheme>\n$name\n<!-- v2024.01.01 -->\n</rendertheme>\n")
        app.put("map/moiosmhs_res/peak.svg", "<svg/>")
        app.put("map/moiosmhs_res/patterns/rock.png", "png")
        app.put("map/README.txt", "docs")
    }

    fun installDem(app: File) {
        app.put("map/hgt/N24E121.hgt", "dem-24")
        app.put("map/hgt/N23E120.hgt", "dem-2")
    }

    fun installRouting(app: File) {
        app.put("brouter/segments4/E120_N20.rd5", "segment-20")
        app.put("brouter/segments4/E120_N25.rd5", "segment-25!")
        app.put("brouter/profiles2/lookups.dat", "lookups")
        app.put("brouter/profiles2/hiking-mountain.brf", "old profile")
        app.put("brouter/profiles2/hiking-mountain-tough.brf", "old profile")
    }

    fun installVersions(app: File) =
        app.put(
            "map/mapdata_versions.tsv",
            versions(
                "basemap\t354528540\t${httpDate(BASEMAP_TIME)}",
                "dem\t45727094\t${httpDate(DEM_TIME)}",
                "theme\t1700270\t${httpDate(THEME_TIME)}",
            ),
        )

    fun installAll(app: File) {
        installBasemap(app)
        installTheme(app)
        installDem(app)
        installRouting(app)
        installVersions(app)
        app.put("map/places.index")
        app.put("map/peaks.index")
        app.put(".staging/basemap.zip.part")
        app.put(".staging/dem.tmp/N24E121.hgt")
        app.put("../cache/rudymap/14/tile")
    }

    fun header(
        createdAt: Long,
        name: String = "2025-12-19 上午",
    ): String = """{"v":2,"name":"$name","createdAt":$createdAt,"app":"jiudge"}"""

    fun point(
        time: Long,
        source: String? = null,
    ): String = """{"k":"pt","lat":24.1234567,"lon":121.7654321,"t":$time${if (source != null) ""","src":"$source"""" else ""}}"""

    /** 錄製暫存檔 `.recording-{createdAt}.jsonl`. [age] 較大者修改時刻較早. */
    fun installRecording(
        jiudge: File,
        createdAt: Long,
        text: String,
        age: Int = 0,
    ): File =
        jiudge.put("paths/.recording-$createdAt.jsonl", text).apply {
            setLastModified(1_766_100_000_000L - age * 60_000L)
        }
}
