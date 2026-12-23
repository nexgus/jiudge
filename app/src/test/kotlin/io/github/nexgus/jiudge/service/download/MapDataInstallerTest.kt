package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.ManifestSource
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.has
import io.github.nexgus.jiudge.core.storage.put
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

class MapDataInstallerTest {
    @get:Rule
    val storage = StorageRule()

    @get:Rule
    val site = TestSite()

    private lateinit var data: MapDataFixture
    private var now = 1_000L
    private val progress = mutableListOf<InstallProgress>()

    @Before
    fun setUp() {
        data = MapDataFixture(site)
        data.publishAll()
    }

    private val installer = MapDataInstaller(Downloader(2_000), RemoteFiles(2_000), now = { now })

    private fun versionDir(id: String): File = runBlocking { installer.versionDir(data.catalog.item(id)) }

    private fun install(
        id: String,
        dir: File = versionDir(id),
    ): ManifestItem = runBlocking { installer.install(data.catalog.item(id), dir) { progress += it } }

    private fun failure(block: () -> Unit): JiudgeException = assertThrows(JiudgeException::class.java) { block() }

    @Test
    fun `the basemap is installed and the archive is removed`() {
        val item = install(MapDataManifest.BASEMAP)
        assertEquals(
            ManifestItem(
                id = "basemap",
                dir = "mapdata/basemap-1000",
                files = listOf(ManifestFile("MOI_OSM_Taiwan_TOPO_Rudy.map", 9_000)),
                sources = listOf(ManifestSource(MapDataFixture.BASEMAP_ZIP, MapDataFixture.T0)),
            ),
            item,
        )
        assertEquals(setOf(".complete.json", "MOI_OSM_Taiwan_TOPO_Rudy.map"), AppPaths.resolve(item.dir).list()!!.toSet())
        assertEquals(listOf(Phase.DOWNLOADING, Phase.INSTALLING), progress.map { it.phase }.distinct())
        assertEquals(InstallProgress(Phase.INSTALLING, 9_000, 9_000), progress.last())
    }

    @Test
    fun `the theme records its map version and skips other files`() {
        val item = install(MapDataManifest.THEME)
        assertEquals("v2025.12.18", item.label)
        assertEquals(listOf("MOI_OSM.xml", "moiosmhs_res/peak.svg"), item.files.map { it.path })
    }

    @Test
    fun `routing data needs every file but lists only the versions of the segments`() {
        val item = install(MapDataManifest.ROUTING)
        val segments = listOf("E120_N20.rd5", "E120_N25.rd5", "E115_N20.rd5", "E115_N25.rd5")
        assertEquals(segments.map { "segments4/$it" } + "profiles2/lookups.dat", item.files.map { it.path })
        assertEquals(segments.map { ManifestSource(it, MapDataFixture.T0) }, item.sources)
        assertEquals(setOf(1_145_000L), progress.map { it.total }.toSet())
        assertEquals(progress.map { it.done }.sorted(), progress.map { it.done })
        assertEquals(1_145_000L, progress.last().done)
        assertEquals(setOf(Phase.DOWNLOADING), progress.map { it.phase }.toSet())
    }

    @Test
    fun `an archive without the required files is corrupt and nothing is kept`() {
        data.publish(MapDataFixture.THEME_ZIP, TestSite.zip("MOI_OSM.xml" to ByteArray(10)))
        val dir = versionDir(MapDataManifest.THEME)
        assertEquals(ErrorCode.FILE_CORRUPT, failure { install(MapDataManifest.THEME, dir) }.code)
        assertFalse(dir.exists())
    }

    @Test
    fun `an implausibly small routing file is corrupt`() {
        site.files["segments/E120_N25.rd5"] = SiteFile(ByteArray(256 * 1024 - 1))
        assertEquals(ErrorCode.FILE_CORRUPT, failure { install(MapDataManifest.ROUTING) }.code)
        site.files["segments/E120_N25.rd5"] = SiteFile(ByteArray(256 * 1024))
        site.files["profiles/lookups.dat"] = SiteFile(ByteArray(4 * 1024 - 1))
        assertEquals(ErrorCode.FILE_CORRUPT, failure { install(MapDataManifest.ROUTING) }.code)
    }

    @Test
    fun `an unfinished folder is continued without downloading finished files again`() {
        data.fail("segments/E120_N25.rd5")
        val first = versionDir(MapDataManifest.ROUTING)
        val error = failure { install(MapDataManifest.ROUTING, first) }
        assertEquals(503, error.httpStatus)

        data.publishAll()
        now = 2_000
        site.requests.clear()
        assertEquals(first, versionDir(MapDataManifest.ROUTING))
        install(MapDataManifest.ROUTING)
        assertEquals(
            listOf("segments/E120_N25.rd5", "segments/E115_N20.rd5", "segments/E115_N25.rd5", "profiles/lookups.dat"),
            site.gets.map { it.path },
        )
    }

    @Test
    fun `a finished file is downloaded again when the site has a newer one`() {
        data.fail("profiles/lookups.dat")
        failure { install(MapDataManifest.ROUTING) }
        data.publishAll()
        data.touch("segments/E120_N20.rd5", MapDataFixture.T0 + 60_000)
        site.requests.clear()
        val item = install(MapDataManifest.ROUTING)
        assertEquals(listOf("segments/E120_N20.rd5", "profiles/lookups.dat"), site.gets.map { it.path })
        assertEquals(listOf(MapDataFixture.T0 + 60_000) + List(3) { MapDataFixture.T0 }, item.sources.map { it.lastModified })
    }

    @Test
    fun `an extraction interrupted after the download needs no network`() {
        val dir = versionDir(MapDataManifest.DEM)
        val blocker = dir.put("N24E121.hgt/file", "in the way")
        assertEquals(ErrorCode.IO_ERROR, failure { install(MapDataManifest.DEM, dir) }.code)
        blocker.parentFile!!.deleteRecursively()
        data.fail("m1/hgtmix.zip", "m2/hgtmix.zip")
        assertEquals(dir, versionDir(MapDataManifest.DEM))
        assertEquals(listOf("N23E120.hgt", "N24E121.hgt"), install(MapDataManifest.DEM, dir).files.map { it.path })
    }

    @Test
    fun `a complete folder with the same version is reused without downloading`() {
        val item = install(MapDataManifest.BASEMAP)
        val dir = AppPaths.resolve(item.dir)
        dir.put(MapDataFixture.BASEMAP_ZIP, "left by a killed process")
        now = 2_000
        site.requests.clear()
        assertEquals(item, install(MapDataManifest.BASEMAP))
        assertTrue(site.gets.isEmpty())
        assertFalse(dir.has(MapDataFixture.BASEMAP_ZIP))
    }

    @Test
    fun `a complete folder with another version is not reused or changed`() {
        val old = AppPaths.resolve(install(MapDataManifest.BASEMAP).dir)
        val marker = File(old, ".complete.json").readText()
        now = 2_000
        data.touch("m1/${MapDataFixture.BASEMAP_ZIP}", MapDataFixture.T0 + 1_000)
        val item = install(MapDataManifest.BASEMAP)
        assertEquals("mapdata/basemap-2000", item.dir)
        assertEquals(MapDataFixture.T0 + 1_000, item.sources.single().lastModified)
        assertEquals(marker, File(old, ".complete.json").readText())
    }

    @Test
    fun `a complete folder with the same version but another size is not reused`() {
        install(MapDataManifest.BASEMAP)
        now = 2_000
        data.publish(MapDataFixture.BASEMAP_ZIP, TestSite.zip("MOI_OSM_Taiwan_TOPO_Rudy.map" to ByteArray(20)))
        assertEquals("basemap-2000", versionDir(MapDataManifest.BASEMAP).name)
    }

    @Test
    fun `a complete folder is not reused when the version cannot be confirmed`() {
        install(MapDataManifest.BASEMAP)
        data.fail("m1/${MapDataFixture.BASEMAP_ZIP}", "m2/${MapDataFixture.BASEMAP_ZIP}")
        assertEquals(ErrorCode.HTTP_ERROR, failure { versionDir(MapDataManifest.BASEMAP) }.code)
    }

    @Test
    fun `a marker that does not match the files is ignored`() {
        val dir = AppPaths.resolve(install(MapDataManifest.DEM).dir)
        dir.put("N23E120.hgt", "damaged")
        now = 2_000
        assertEquals(dir, versionDir(MapDataManifest.DEM))
        assertEquals(4_000L, install(MapDataManifest.DEM).files.first().size)
        File(dir, ".complete.json").writeText("{")
        assertNull(VersionRecords(dir).marker())
    }

    @Test
    fun `folders in use or older are never written`() {
        MapDataManifest.commitItem(install(MapDataManifest.BASEMAP))
        AppPaths.mapData.put("basemap-500/partial")
        now = 2_000
        val second = versionDir(MapDataManifest.BASEMAP)
        assertEquals("basemap-2000", second.name)

        MapDataManifest.writePending(listOf(install(MapDataManifest.BASEMAP, second)))
        now = 3_000
        assertEquals("basemap-3000", versionDir(MapDataManifest.BASEMAP).name)
        // 時刻被調回過去時仍大於使用中的版本.
        now = 10
        assertEquals("basemap-2001", versionDir(MapDataManifest.BASEMAP).name)
        second.deleteRecursively()
        assertEquals("basemap-2001", versionDir(MapDataManifest.BASEMAP).name)
    }

    @Test
    fun `the newest unfinished folder is continued and other names are ignored`() {
        for (name in listOf("basemap-5", "basemap-9", "basemap-x", "dem-99", "10")) AppPaths.mapData.put("$name/file")
        storage.app.put("map/MOI_OSM_Taiwan_TOPO_Rudy.map")
        assertEquals("basemap-9", versionDir(MapDataManifest.BASEMAP).name)
    }
}
