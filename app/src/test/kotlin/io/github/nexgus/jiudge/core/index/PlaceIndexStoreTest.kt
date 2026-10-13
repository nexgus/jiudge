package io.github.nexgus.jiudge.core.index

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PlaceIndexStoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val stamp = PlaceIndexStore.Stamp(mapSizeBytes = 123_456L, mapModifiedMs = 1_700_000_000_000L)

    private val places =
        listOf(
            Place(
                name = "玉山, 3952m",
                kind = PlaceKind.SUMMIT,
                eleMeters = 3952,
                latitude = 23.47000,
                longitude = 120.95700,
                locality = "信義鄉",
            ),
            Place(
                name = "清水瀑布",
                kind = PlaceKind.WATERFALL,
                eleMeters = 820,
                latitude = 24.38400,
                longitude = 121.23000,
                locality = "和平區",
            ),
            // No readable elevation and no nearby settlement: both optional columns round-trip blank.
            Place(
                name = "無名登山口",
                kind = PlaceKind.TRAILHEAD,
                eleMeters = null,
                latitude = 23.00000,
                longitude = 121.00000,
                locality = null,
            ),
        )

    @Test
    fun `write then readAll round-trips every place`() {
        val dir = tmp.newFolder("map")
        PlaceIndexStore.write(dir, stamp, places)
        assertEquals(places, PlaceIndexStore.readAll(dir))
    }

    @Test
    fun `readStamp returns the stamp written in the header`() {
        val dir = tmp.newFolder("map")
        PlaceIndexStore.write(dir, stamp, places)
        assertEquals(stamp, PlaceIndexStore.readStamp(dir))
    }

    @Test
    fun `readStamp is null when no index exists`() {
        assertNull(PlaceIndexStore.readStamp(tmp.newFolder("empty")))
    }

    @Test
    fun `readAll is null for a file missing the magic header`() {
        val dir = tmp.newFolder("map")
        PlaceIndexStore.indexFile(dir).writeText("not-a-place-index\nfoo\tbar\t1\t2\n")
        assertNull(PlaceIndexStore.readAll(dir))
        assertNull(PlaceIndexStore.readStamp(dir))
    }

    @Test
    fun `write is atomic - no leftover temp file remains`() {
        val dir = tmp.newFolder("map")
        PlaceIndexStore.write(dir, stamp, places)
        val leftovers = dir.listFiles()?.map { it.name }?.filter { it.endsWith(".tmp") } ?: emptyList()
        assertEquals(emptyList<String>(), leftovers)
    }

    @Test
    fun `names containing tabs are sanitized so columns stay aligned`() {
        val dir = tmp.newFolder("map")
        val messy = listOf(Place(name = "a\tb\tc", kind = PlaceKind.SPRING, eleMeters = 100, latitude = 23.0, longitude = 121.0))
        PlaceIndexStore.write(dir, stamp, messy)
        val loaded = PlaceIndexStore.readAll(dir)!!
        assertEquals(1, loaded.size)
        assertEquals("a b c", loaded[0].name)
        assertEquals(100, loaded[0].eleMeters)
    }

    @Test
    fun `every kind survives a round-trip through its stable id`() {
        val dir = tmp.newFolder("map")
        val all =
            PlaceKind.entries.mapIndexed { i, kind ->
                Place(name = "p$i", kind = kind, eleMeters = null, latitude = 23.0 + i, longitude = 121.0)
            }
        PlaceIndexStore.write(dir, stamp, all)
        assertEquals(all.map { it.kind }, PlaceIndexStore.readAll(dir)!!.map { it.kind })
    }

    @Test
    fun `kind ids are unique`() {
        assertEquals(
            PlaceKind.entries.size,
            PlaceKind.entries
                .map { it.id }
                .toSet()
                .size,
        )
    }

    @Test
    fun `writing the new index removes a legacy peaks index`() {
        val dir = tmp.newFolder("map")
        val legacy = java.io.File(dir, "peaks.index").apply { writeText("old") }
        PlaceIndexStore.write(dir, stamp, places)
        assertEquals(false, legacy.exists())
    }
}
