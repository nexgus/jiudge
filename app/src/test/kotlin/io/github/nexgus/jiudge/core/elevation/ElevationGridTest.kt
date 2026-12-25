package io.github.nexgus.jiudge.core.elevation

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.Manifest
import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.StorageRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mapsforge.core.model.BoundingBox
import java.io.File
import java.nio.ByteBuffer

class ElevationGridTest {
    @get:Rule
    val storage = StorageRule()

    private val dem = DemElevation()

    @Before
    fun clear() = MapDataManifest.replaceCurrent(Manifest(emptyList()))

    @Test
    fun `spacing is not larger than requested`() {
        val size = ElevationGrid.size(BoundingBox(24.0, 121.0, 24.01, 121.01), 30.0)

        // 緯度 0.01 度約 1,108 m, 經度約 1,016 m.
        assertEquals(ElevationGrid.Size(columns = 35, rows = 38), size)
    }

    @Test
    fun `grid equals the elevation of each point`() {
        // 橫跨兩個檔案, 東側的檔案含有沒有資料的格點, 北側沒有檔案.
        install(
            "N24E121.hgt" to grid { row, column -> (row * 7 % 1000 + column % 500).toShort() },
            "N24E122.hgt" to grid { row, column -> if ((row + column) % 3 == 0) VOID else (row % 300 + column).toShort() },
        )
        val bounds = BoundingBox(24.98, 121.99, 25.01, 122.02)
        val size = ElevationGrid.size(bounds, 40.0)

        val meters = ElevationGrid.build(bounds, 40.0, dem).getOrThrow()

        assertEquals(size.columns * size.rows, meters.size)
        for (row in 0 until size.rows) {
            for (column in 0 until size.columns) {
                val latitude = bounds.maxLatitude + (bounds.minLatitude - bounds.maxLatitude) * row / (size.rows - 1)
                val longitude = bounds.minLongitude + (bounds.maxLongitude - bounds.minLongitude) * column / (size.columns - 1)
                val expected = (dem.elevationAt(latitude, longitude) as? Elevation.Value)?.meters ?: 0f
                assertEquals("$row, $column", expected, meters[row * size.columns + column], 1e-3f)
            }
        }
        assertTrue(meters.any { it > 0 })
    }

    @Test
    fun `area out of coverage is at sea level`() {
        install("N24E121.hgt" to grid { _, _ -> 9 })

        val meters = ElevationGrid.build(BoundingBox(20.0, 118.0, 20.01, 118.01), 100.0, dem).getOrThrow()

        assertTrue(meters.all { it == 0f })
    }

    @Test
    fun `broken file makes the whole grid unreadable`() {
        install("N24E121.hgt" to grid { _, _ -> 9 }, "N24E122.hgt" to ByteArray(10))

        val result = ElevationGrid.build(BoundingBox(24.5, 121.99, 24.51, 122.01), 100.0, dem)

        assertEquals(ErrorCode.DEM_UNREADABLE, (result.exceptionOrNull() as JiudgeException).code)
    }

    private fun install(vararg files: Pair<String, ByteArray>) {
        for ((name, content) in files) {
            File(storage.app, "dem/$name").apply { parentFile!!.mkdirs() }.writeBytes(content)
        }
        val entries = files.map { (name, content) -> ManifestFile(name, content.size.toLong()) }
        MapDataManifest.commitItem(ManifestItem(MapDataManifest.DEM, "dem", entries, emptyList()))
    }

    private fun grid(value: (row: Int, column: Int) -> Short): ByteArray {
        val buffer = ByteBuffer.allocate(SIDE * SIDE * Short.SIZE_BYTES)
        for (row in 0 until SIDE) for (column in 0 until SIDE) buffer.putShort(value(row, column))
        return buffer.array()
    }

    private companion object {
        const val SIDE = 1201
        const val VOID: Short = -32768
    }
}
