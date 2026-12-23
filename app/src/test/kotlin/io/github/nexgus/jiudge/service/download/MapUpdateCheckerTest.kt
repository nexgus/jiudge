package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.ManifestSource
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.put
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

class MapUpdateCheckerTest {
    @get:Rule
    val storage = StorageRule()

    @get:Rule
    val site = TestSite()

    private lateinit var data: MapDataFixture
    private val time = MapDataFixture.T0
    private val islands = arrayOf<Pair<String, Long?>>("E115_N20.rd5" to time, "E115_N25.rd5" to time)

    @Before
    fun setUp() {
        data = MapDataFixture(site)
        data.publishAll()
    }

    private fun check(vararg items: String): List<ItemCheck> =
        runBlocking { MapUpdateChecker(data.catalog, RemoteFiles(2_000)).check(items.toList()) }

    private fun installed(
        id: String,
        vararg sources: Pair<String, Long?>,
    ) {
        storage.app.put("old/$id/file")
        val files = listOf(ManifestFile("file", 4))
        MapDataManifest.commitItem(ManifestItem(id, "old/$id", files, sources.map { ManifestSource(it.first, it.second) }))
    }

    private fun basemapStatus(installedAt: Long?): ItemStatus {
        installed("basemap", MapDataFixture.BASEMAP_ZIP to installedAt)
        return check("basemap").single().status
    }

    @Test
    fun `the installed version is compared with the site`() {
        assertEquals(ItemStatus.UP_TO_DATE, basemapStatus(time))
        assertEquals(ItemStatus.NEWER, basemapStatus(time - 1_000))
        assertEquals(ItemStatus.UP_TO_DATE, basemapStatus(time + 1_000))
        assertEquals(ItemStatus.UNKNOWN, basemapStatus(null))
        data.publish(MapDataFixture.BASEMAP_ZIP, ByteArray(10), lastModified = null)
        assertEquals(ItemStatus.UNKNOWN, basemapStatus(time))
    }

    @Test
    fun `an item without a record cannot be confirmed`() {
        assertEquals(ItemStatus.UNKNOWN, check("dem").single().status)
        installed("dem")
        assertEquals(ItemStatus.UNKNOWN, check("dem").single().status)
    }

    @Test
    fun `routing data is newer when either file is newer`() {
        installed("routing", "E120_N20.rd5" to time, "E120_N25.rd5" to time, *islands)
        assertEquals(ItemStatus.UP_TO_DATE, check("routing").single().status)
        installed("routing", "E120_N20.rd5" to null, "E120_N25.rd5" to time, *islands)
        assertEquals(ItemStatus.UNKNOWN, check("routing").single().status)
        data.touch("segments/E120_N25.rd5", time + 5_000)
        val result = check("routing").single()
        assertEquals(ItemStatus.NEWER, result.status)
        assertEquals(time + 5_000, result.remoteDate)
    }

    @Test
    fun `routing data without the later added files is newer`() {
        installed("routing", "E120_N20.rd5" to time, "E120_N25.rd5" to time)
        assertEquals(ItemStatus.NEWER, check("routing").single().status)
        installed("routing", "E120_N20.rd5" to null, "E120_N25.rd5" to null)
        assertEquals(ItemStatus.NEWER, check("routing").single().status)
    }

    @Test
    fun `one failed item does not affect the others`() {
        installed("basemap", MapDataFixture.BASEMAP_ZIP to time)
        data.fail(
            "m1/${MapDataFixture.BASEMAP_ZIP}",
            "m1/${MapDataFixture.THEME_ZIP}",
            "m2/${MapDataFixture.THEME_ZIP}",
            "profiles/lookups.dat",
        )
        val results = check("theme", "basemap", "routing")
        assertEquals(listOf("theme", "basemap", "routing"), results.map { it.item })
        assertEquals(listOf(ItemStatus.CHECK_FAILED, ItemStatus.UP_TO_DATE, ItemStatus.CHECK_FAILED), results.map { it.status })
        assertEquals(ItemCheck("theme", ItemStatus.CHECK_FAILED, null, 0, 0), results.first())
    }

    @Test
    fun `sizes come from the site and the archive directory`() {
        val (basemap, dem, routing) = check("basemap", "dem", "routing")
        assertEquals(data.size("m1/${MapDataFixture.BASEMAP_ZIP}"), basemap.downloadBytes)
        assertEquals(9_000L, basemap.unpackedBytes)
        assertEquals(10_000L, dem.unpackedBytes)
        assertEquals(1_145_000L, routing.downloadBytes)
        assertEquals(0L, routing.unpackedBytes)
        assertTrue(site.gets.all { it.range != null })
    }

    @Test
    fun `the unpacked size is estimated when the site does not support ranges`() {
        val body = TestSite.zip("a.hgt" to ByteArray(4_000))
        for (mirror in listOf("m1", "m2")) site.files["$mirror/hgtmix.zip"] = SiteFile(body, time, supportsRange = false)
        assertEquals(body.size * 10L, check("dem").single().unpackedBytes)
    }

    @Test
    fun `a directory longer than the tail is read separately`() {
        val names = (0 until 2_000).map { "$it-${"x".repeat(60)}.hgt" to ByteArray(3) }
        data.publish("hgtmix.zip", TestSite.zip(*names.toTypedArray()))
        assertEquals(6_000L, check("dem").single().unpackedBytes)
        assertEquals(2, site.gets.size)
    }

    @Test
    fun `resumable and finished files are not counted`() {
        val dir = File(storage.app, "mapdata/routing-5")
        val first = site.files.getValue("segments/E120_N20.rd5")
        dir.put("segments4/E120_N20.rd5", "x".repeat(300_000))
        VersionRecords(dir).writeDownloaded(listOf(SourceRecord("E120_N20.rd5", first.lastModified, 300_000)))
        val url = site.url("segments/E120_N25.rd5")
        dir.put("segments4/E120_N25.rd5.part", "x".repeat(80_000))
        dir.put("segments4/E120_N25.rd5.part.meta", "$url\n${site.files.getValue("segments/E120_N25.rd5").etag}\n")
        assertEquals(765_000L, check("routing").single().downloadBytes)

        data.touch("segments/E120_N20.rd5", time + 1)
        // Last-Modified 只精確到秒.
        assertEquals(765_000L, check("routing").single().downloadBytes)
        data.touch("segments/E120_N20.rd5", time + 1_000)
        assertEquals(1_065_000L, check("routing").single().downloadBytes)
    }

    @Test
    fun `a complete folder with the same version needs no space`() {
        val installer = MapDataInstaller(Downloader(2_000), RemoteFiles(2_000), now = { 5 })
        runBlocking {
            val item = data.catalog.item("basemap")
            installer.install(item, installer.versionDir(item)) {}
        }
        val same = check("basemap").single()
        assertEquals(0L to 0L, same.downloadBytes to same.unpackedBytes)
        data.touch("m1/${MapDataFixture.BASEMAP_ZIP}", time + 1_000)
        val newer = check("basemap").single()
        assertEquals(data.size("m1/${MapDataFixture.BASEMAP_ZIP}") to 9_000L, newer.downloadBytes to newer.unpackedBytes)
    }

    @Test
    fun `the required space is ten percent more than both sizes`() {
        fun item(
            download: Long,
            unpacked: Long,
        ) = ItemCheck("basemap", ItemStatus.UNKNOWN, null, download, unpacked)
        assertEquals(1_100L, DownloadSpace.required(listOf(item(300, 500), item(200, 0))))
        assertEquals(2L, DownloadSpace.required(listOf(item(1, 0))))
        assertEquals(0L, DownloadSpace.required(emptyList()))
    }

    @Test
    fun `sizes are rounded so that a shortage is never hidden`() {
        assertEquals("298 MB", DownloadSpace.format(297_000_001))
        assertEquals("297 MB", DownloadSpace.formatAvailable(297_999_999))
        assertEquals("1 MB", DownloadSpace.format(1))
        assertEquals("1.0 GB", DownloadSpace.format(999_000_001))
        assertEquals("999 MB", DownloadSpace.formatAvailable(999_999_999))
        assertEquals("1.2 GB", DownloadSpace.format(1_100_000_001))
        assertEquals("1.1 GB", DownloadSpace.formatAvailable(1_199_999_999))
    }
}
