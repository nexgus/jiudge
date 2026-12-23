package io.github.nexgus.jiudge.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class LegacyMapDataTest {
    @get:Rule
    val dirs = StorageRule()

    private val app get() = dirs.app

    private fun convertedItem(id: String) = MapDataManifest.current()?.item(id)

    @Test
    fun `everything the previous version installed is listed where it is`() {
        LegacyFixture.installAll(app)
        val before = MapDataManifest.generation.value
        LegacyMapData.convert(app)
        val expected =
            listOf(
                ManifestItem(
                    id = "basemap",
                    dir = "map",
                    files = listOf(ManifestFile("MOI_OSM_Taiwan_TOPO_Rudy.map", 7)),
                    sources = listOf(ManifestSource("MOI_OSM_Taiwan_TOPO_Rudy.map.zip", LegacyFixture.BASEMAP_TIME)),
                ),
                ManifestItem(
                    id = "theme",
                    dir = "map",
                    files =
                        listOf(
                            ManifestFile("MOI_OSM.xml", File(app, "map/MOI_OSM.xml").length()),
                            ManifestFile("moiosmhs_res/patterns/rock.png", 3),
                            ManifestFile("moiosmhs_res/peak.svg", 6),
                        ),
                    sources = listOf(ManifestSource("MOI_OSM_Taiwan_TOPO_Rudy_hs_style.zip", LegacyFixture.THEME_TIME)),
                    label = "v2025.12.18",
                ),
                ManifestItem(
                    id = "dem",
                    dir = "map/hgt",
                    files = listOf(ManifestFile("N23E120.hgt", 5), ManifestFile("N24E121.hgt", 6)),
                    sources = listOf(ManifestSource("hgtmix.zip", LegacyFixture.DEM_TIME)),
                ),
                ManifestItem(
                    id = "routing",
                    dir = "brouter",
                    files =
                        listOf(
                            ManifestFile("segments4/E120_N20.rd5", 10),
                            ManifestFile("segments4/E120_N25.rd5", 11),
                            ManifestFile("profiles2/lookups.dat", 7),
                        ),
                    sources = listOf(ManifestSource("E120_N20.rd5", null), ManifestSource("E120_N25.rd5", null)),
                ),
            )
        assertEquals(expected, MapDataManifest.current()!!.items)
        assertEquals(before + 1, MapDataManifest.generation.value)
        assertFalse(app.has("map/mapdata_versions.tsv"))
        assertEquals(emptyList<String>(), MapDataManifest.missingItems(MapDataHealth))
    }

    @Test
    fun `missing items are left out`() {
        LegacyFixture.installAll(app)
        File(app, "map/MOI_OSM_Taiwan_TOPO_Rudy.map").delete()
        File(app, "map/hgt").deleteRecursively()
        File(app, "brouter/profiles2/lookups.dat").delete()
        LegacyMapData.convert(app)
        assertEquals(listOf("theme"), MapDataManifest.current()!!.items.map { it.id })
        assertEquals(listOf("basemap", "dem", "routing"), MapDataManifest.missingItems(MapDataHealth))
    }

    @Test
    fun `a theme without its symbols is not installed`() {
        LegacyFixture.installBasemap(app)
        LegacyFixture.installTheme(app)
        File(app, "map/moiosmhs_res").deleteRecursively()
        LegacyMapData.convert(app)
        assertEquals(listOf("basemap"), MapDataManifest.current()!!.items.map { it.id })
    }

    @Test
    fun `a theme without a version has no label`() {
        LegacyFixture.installTheme(app)
        app.put("map/MOI_OSM.xml", "<rendertheme/>")
        LegacyMapData.convert(app)
        assertNull(convertedItem("theme")!!.label)
    }

    @Test
    fun `without the version record the update times are unknown`() {
        LegacyFixture.installAll(app)
        File(app, "map/mapdata_versions.tsv").delete()
        LegacyMapData.convert(app)
        assertEquals(4, MapDataManifest.current()!!.items.size)
        assertTrue(MapDataManifest.current()!!.items.all { item -> item.sources.all { it.lastModified == null } })
    }

    @Test
    fun `damaged rows of the version record are ignored`() {
        LegacyFixture.installAll(app)
        app.put(
            "map/mapdata_versions.tsv",
            LegacyFixture.versions("basemap\t1\tyesterday", "theme", "dem\t1\t${LegacyFixture.httpDate(LegacyFixture.DEM_TIME)}"),
        )
        LegacyMapData.convert(app)
        assertNull(convertedItem("basemap")!!.sources.single().lastModified)
        assertNull(convertedItem("theme")!!.sources.single().lastModified)
        assertEquals(LegacyFixture.DEM_TIME, convertedItem("dem")!!.sources.single().lastModified)
        assertFalse(app.has("map/mapdata_versions.tsv"))
    }

    @Test
    fun `a version record with another header is ignored`() {
        LegacyFixture.installAll(app)
        app.put("map/mapdata_versions.tsv", "\u0000\u0000basemap\t1\t${LegacyFixture.httpDate(0)}\n")
        LegacyMapData.convert(app)
        assertNull(convertedItem("basemap")!!.sources.single().lastModified)
    }

    @Test
    fun `no manifest is written when nothing was installed`() {
        LegacyFixture.installVersions(app)
        LegacyMapData.convert(app)
        assertFalse(AppPaths.manifest.exists())
    }

    @Test
    fun `an existing manifest is kept and only the version record is removed`() {
        LegacyFixture.installAll(app)
        LegacyMapData.convert(app)
        val manifest = AppPaths.manifest.readText()
        LegacyFixture.installVersions(app)
        File(app, "map/hgt").deleteRecursively()
        LegacyMapData.convert(app)
        assertEquals(manifest, AppPaths.manifest.readText())
        assertFalse(app.has("map/mapdata_versions.tsv"))
    }

    @Test
    fun `the version record and the data survive when the manifest cannot be written`() {
        LegacyFixture.installAll(app)
        app.put("mapdata", "a file in the way")
        assertThrows(JiudgeException::class.java) { LegacyMapData.convert(app) }
        LegacyMapData.deleteUnusedDirs(app)
        assertTrue(app.has("map/mapdata_versions.tsv"))
        assertTrue(app.has("map/MOI_OSM_Taiwan_TOPO_Rudy.map"))
        assertTrue(app.has("brouter/segments4/E120_N20.rd5"))
    }

    @Test
    fun `files with a new location are deleted from the old one`() {
        LegacyFixture.installAll(app)
        LegacyMapData.deleteLeftovers(app)
        assertFalse(app.has("brouter/profiles2/hiking-mountain.brf"))
        assertFalse(app.has("brouter/profiles2/hiking-mountain-tough.brf"))
        assertTrue(app.has("brouter/profiles2/lookups.dat"))
        assertFalse(app.has("map/places.index"))
        assertFalse(app.has("map/peaks.index"))
        assertFalse(app.has(".staging"))
        assertFalse(app.has("../cache/rudymap"))
    }

    private fun updated(id: String) = ManifestItem(id, "mapdata/$id-200", listOf(ManifestFile("x", 1)), emptyList())

    @Test
    fun `old folders are deleted once no list refers to them`() {
        LegacyFixture.installAll(app)
        LegacyMapData.convert(app)
        MapDataManifest.commitItem(updated("routing"))
        MapDataManifest.commitItem(updated("basemap"))
        MapDataManifest.commitItem(updated("theme"))
        LegacyMapData.deleteUnusedDirs(app)
        assertFalse(app.has("brouter"))
        assertTrue("map/hgt is still in use", app.has("map/hgt/N24E121.hgt"))
        MapDataManifest.commitItem(updated("dem"))
        LegacyMapData.deleteUnusedDirs(app)
        assertFalse(app.has("map"))
    }

    @Test
    fun `old folders are kept while an update waits to be applied`() {
        LegacyFixture.installAll(app)
        LegacyMapData.convert(app)
        MapDataManifest.writePending(MapDataManifest.ITEMS.map(::updated))
        LegacyMapData.deleteUnusedDirs(app)
        assertTrue(app.has("map"))
        assertTrue(app.has("brouter"))
        MapDataManifest.applyPending()
        LegacyMapData.deleteUnusedDirs(app)
        assertFalse(app.has("map"))
        assertFalse(app.has("brouter"))
    }

    @Test
    fun `old folders without usable data are deleted`() {
        app.put("map/places.index")
        app.put("brouter/segments4/E120_N20.rd5")
        LegacyMapData.convert(app)
        LegacyMapData.deleteUnusedDirs(app)
        assertFalse(app.has("map"))
        assertFalse(app.has("brouter"))
    }
}
