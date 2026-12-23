package io.github.nexgus.jiudge.core.map

import io.github.nexgus.jiudge.core.storage.Manifest
import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.StorageRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class InstalledMapTest {
    @get:Rule
    val storage = StorageRule()

    private val basemap = item(MapDataManifest.BASEMAP, "map/b1", "README.txt", "taiwan.map")
    private val theme = item(MapDataManifest.THEME, "map/t1", "res/other.xml", "res/s_peak.svg", "MOI_OSM.xml")
    private val dem = item(MapDataManifest.DEM, "map/hgt", "N24E121.hgt")

    @Test
    fun `files are found by the manifest`() {
        val installed = InstalledMap(Manifest(listOf(basemap, theme, dem)))

        assertTrue(installed.isInstalled)
        assertEquals(File(storage.app, "map/b1/taiwan.map"), installed.basemap)
        assertEquals(File(storage.app, "map/t1/MOI_OSM.xml"), installed.theme)
        assertEquals(File(storage.app, "map/hgt"), installed.dem)
        assertEquals(File(storage.app, "map/t1/res/s_peak.svg"), installed.symbol("s_peak.svg"))
        assertNull(installed.symbol("peak.svg"))
    }

    @Test
    fun `map is not installed until both basemap and theme are listed`() {
        assertFalse(InstalledMap(null).isInstalled)
        assertFalse(InstalledMap(Manifest(listOf(basemap, dem))).isInstalled)
        assertTrue(InstalledMap(Manifest(listOf(basemap, theme))).isInstalled)
    }

    @Test
    fun `only a change of what is drawn requires reopening`() {
        val before = InstalledMap(Manifest(listOf(basemap, theme, dem)))
        val routing = item(MapDataManifest.ROUTING, "routing/r1", "a.rd5")

        assertEquals(before.items, InstalledMap(Manifest(listOf(basemap, theme, dem, routing))).items)
        assertNotEquals(before.items, InstalledMap(Manifest(listOf(basemap.copy(dir = "map/b2"), theme, dem))).items)
        assertNotEquals(before.items, InstalledMap(Manifest(listOf(basemap, theme, dem.copy(dir = "map/hgt2")))).items)
    }

    private fun item(
        id: String,
        dir: String,
        vararg paths: String,
    ) = ManifestItem(id, dir, paths.map { ManifestFile(it, 1) }, emptyList())
}
