package io.github.nexgus.jiudge.core.map

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.Manifest
import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.MapDataHealth
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.StorageRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Tag
import org.mapsforge.map.datastore.MapReadResult
import org.mapsforge.map.datastore.PointOfInterest
import org.mapsforge.map.datastore.Way
import java.io.File

class SymbolIdentifierTest {
    @get:Rule
    val storage = StorageRule()

    private val at = LatLong(24.5, 121.5)
    private val table = SymbolTable.parse(File("src/main/assets/${SymbolTable.ASSET}").readText())
    private val found = MapReadResult()

    @Test
    fun `candidates with a symbol name come first, then named ones, then the nearer`() {
        point(1.0, "note=x")
        point(2.0, "note=y", "name=未收錄")
        point(9.0, "natural=peak")
        point(8.0, "amenity=telephone")
        point(12.0, "man_made=summit_board", "name=玉山")
        point(3.0, "note=z", "ref=7")

        assertEquals(
            listOf("山峰/玉山", "公共電話/", "山峰/", "/未收錄", "/7", "/"),
            rank().map { "${it.symbol.orEmpty()}/${it.name ?: it.ref.orEmpty()}" },
        )
    }

    @Test
    fun `features beyond the radius are left out`() {
        point(24.0, "natural=peak")
        point(26.0, "natural=peak")
        way(listOf(offset(-50.0, 30.0), offset(50.0, 30.0)), "highway=path")

        assertEquals(listOf(24.0), rank().map { Math.round(it.distanceM).toDouble() })
    }

    @Test
    fun `line is found by its nearest point, not by its vertices`() {
        way(listOf(offset(-500.0, 10.0), offset(500.0, 10.0)), "highway=path", "surface=raw", "ref=台北大縱走#3")

        val candidate = rank().single()

        assertEquals("登山步道", candidate.symbol)
        assertEquals("台北大縱走#3", candidate.ref)
        assertEquals("原始地面", candidate.surface)
        assertEquals(10.0, candidate.distanceM, 0.1)
        assertEquals(at.longitude, candidate.at.longitude, 1e-6)
    }

    @Test
    fun `area is found from inside but not from within its hole`() {
        val outline = square(300.0)
        way(outline, "natural=wood")
        found.ways += Way(0, tags("landuse=residential"), arrayOf(outline.toTypedArray(), square(100.0).toTypedArray()), null)

        val candidate = rank().single()

        assertEquals("樹林", candidate.symbol)
        assertEquals(0.0, candidate.distanceM, 0.0)
        assertEquals(at, candidate.at)
    }

    @Test
    fun `closed trail around the point is not an area`() {
        way(square(300.0), "highway=path")

        assertEquals(emptyList<SymbolCandidate>(), rank())
    }

    @Test
    fun `sections of one trail are listed once and separate points each`() {
        way(listOf(offset(-50.0, 5.0), offset(0.0, 5.0)), "highway=path", "name=步道")
        way(listOf(offset(0.0, 3.0), offset(50.0, 3.0)), "highway=path", "name=步道")
        point(6.0, "amenity=telephone")
        point(7.0, "amenity=telephone")

        assertEquals(listOf(3L, 6L, 7L), rank().map { Math.round(it.distanceM) }.sorted())
    }

    @Test
    fun `contour lines are not features`() {
        way(listOf(offset(-50.0, 1.0), offset(50.0, 1.0)), "contour_ext=elevation_minor")
        way(listOf(offset(-50.0, 1.0), offset(50.0, 1.0)), "contour_160m=elevation_medium", "ele=500")
        way(listOf(offset(-50.0, 1.0), offset(50.0, 1.0)), "ele=500")

        assertEquals(emptyList<SymbolCandidate>(), rank())
    }

    @Test
    fun `sea is a feature only where no land covers it`() {
        way(square(3000.0), "natural=sea", "area=yes")
        assertEquals(listOf("海域"), rank().map { it.symbol })

        way(square(1000.0), "natural=nosea")
        assertEquals(emptyList<SymbolCandidate>(), rank())
    }

    @Test
    fun `icon is looked up in the installed theme`() {
        point(1.0, "natural=peak")
        val files = listOf("MOI_OSM.xml", "res/s_peak.svg").map { ManifestFile(it, 1) }
        val installed = InstalledMap(Manifest(listOf(ManifestItem(MapDataManifest.THEME, "map/v1", files, emptyList()))))

        val candidates = SymbolIdentifier.rank(found, at, 25.0, table, installed::symbol)

        assertEquals(File(storage.app, "map/v1/res/s_peak.svg"), candidates.single().icon)
        assertNull(rank().single().icon)
    }

    @Test
    fun `radius is the ground distance of the pixels limited to 4 to 25 m`() {
        val perPixel = MapProjection(MapCamera(at, 17.0), 0, 0, 512).metersPerPixel

        // 圖磚的邊長 512 即螢幕密度為 2.
        assertEquals(16 * 2 * perPixel, SymbolIdentifier.radiusM(at, 17, 16f, 512), 1e-9)
        assertEquals(4.0, SymbolIdentifier.radiusM(at, 21, 32f, 512), 0.0)
        assertEquals(25.0, SymbolIdentifier.radiusM(at, 12, 32f, 512), 0.0)
    }

    @Test
    fun `broken basemap is reported and recorded`() {
        File(storage.app, "map").mkdirs()
        File(storage.app, "map/a.map").writeText("not a map")
        MapDataManifest.commitItem(ManifestItem(MapDataManifest.BASEMAP, "map", listOf(ManifestFile("a.map", 9)), emptyList()))

        val error = SymbolIdentifier.query(at, 15, 32f).exceptionOrNull()

        assertEquals(ErrorCode.MAP_UNREADABLE, (error as JiudgeException).code)
        assertEquals(setOf(MapDataManifest.BASEMAP), MapDataHealth.unreadableItems())
    }

    private fun rank() = SymbolIdentifier.rank(found, at, 25.0, table) { null }

    private fun point(
        north: Double,
        vararg tags: String,
    ) {
        found.pois += PointOfInterest(0, tags(*tags), offset(0.0, north))
    }

    private fun way(
        line: List<LatLong>,
        vararg tags: String,
    ) {
        found.ways += Way(0, tags(*tags), arrayOf(line.toTypedArray()), null)
    }

    private fun tags(vararg tags: String) = tags.map { Tag(it.substringBefore('='), it.substringAfter('=')) }

    private fun square(half: Double) = listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1, -1 to -1).map { (x, y) -> offset(x * half, y * half) }

    private fun offset(
        east: Double,
        north: Double,
    ) = LatLong(at.latitude + north / 110_770, at.longitude + east / 101_400)
}
