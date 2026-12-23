package io.github.nexgus.jiudge.core.elevation

import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.Manifest
import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.StorageRule
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

class DemElevationTest {
    @get:Rule
    val storage = StorageRule()

    private val dem = DemElevation()

    @Before
    fun clear() = MapDataManifest.replaceCurrent(Manifest(emptyList()))

    @Test
    fun `grid rows run from north to south and columns from west to east`() {
        install("a", "N24E121.hgt" to grid(1201) { row, column -> (row * 2 + column).toShort() })

        assertMeters(0f, 24.9999999, 121.0)
        assertMeters(1200f, 24.9999999, 121.9999999)
        assertMeters(2400f, 24.0, 121.0)
        assertMeters(1800f, 24.5, 121.5)
    }

    @Test
    fun `side is decided by the file size`() {
        install("a", "N24E121.hgt" to grid(3601) { row, _ -> (row / 2).toShort() })

        assertMeters(900f, 24.5, 121.25)
    }

    @Test
    fun `point between grid points is interpolated bilinearly`() {
        install(
            "a",
            "N24E121.hgt" to
                grid(1201) { row, column ->
                    when (row to column) {
                        600 to 600 -> 100
                        600 to 601 -> 200
                        601 to 600 -> 300
                        601 to 601 -> 800
                        else -> 0
                    }
                },
        )

        // 往東 1/4 格, 往南 1/2 格: 上緣 125, 下緣 425.
        assertMeters(275f, 24.5 - 0.5 / 1200, 121.5 + 0.25 / 1200)
    }

    @Test
    fun `void grid point takes the value of the valid one nearest to the point`() {
        install(
            "a",
            "N24E121.hgt" to
                grid(1201) { row, column ->
                    when (row to column) {
                        600 to 600 -> VOID
                        600 to 601 -> 200
                        601 to 600 -> 300
                        601 to 601 -> 800
                        else -> VOID
                    }
                },
        )

        // 查詢點在西北角附近, 距東北角較西南角近, 西北角以 200 代替: 上緣 200, 下緣 300 + 0.4 x 500.
        assertMeters(200f * 0.8f + 500f * 0.2f, 24.5 - 0.2 / 1200, 121.5 + 0.4 / 1200)
    }

    @Test
    fun `point is out of coverage when all grid points around it are void`() {
        install("a", "N24E121.hgt" to grid(1201) { _, _ -> VOID })

        assertEquals(Elevation.OutOfCoverage, dem.elevationAt(24.5, 121.5))
    }

    @Test
    fun `cell without a file is out of coverage`() {
        install("a", "N24E121.hgt" to grid(1201) { _, _ -> 1 })

        assertEquals(Elevation.OutOfCoverage, dem.elevationAt(24.5, 122.5))
        assertEquals(Elevation.OutOfCoverage, dem.elevationAt(-0.5, -0.5))
    }

    @Test
    fun `file of an unexpected size is unreadable`() {
        install("a", "N24E121.hgt" to ByteArray(100))

        assertEquals(Elevation.Unreadable, dem.elevationAt(24.5, 121.5))
    }

    @Test
    fun `listed file that no longer exists is unreadable`() {
        install("a", "N24E121.hgt" to grid(1201) { _, _ -> 1 })
        val item = MapDataManifest.current()!!.item(MapDataManifest.DEM)!!
        File(AppPaths.resolve(item.dir), item.files.single().path).delete()

        assertEquals(Elevation.Unreadable, dem.elevationAt(24.5, 121.5))
    }

    @Test
    fun `files of the new manifest are used after it is replaced`() {
        install("a", "N24E121.hgt" to grid(1201) { _, _ -> 1 })
        assertMeters(1f, 24.5, 121.5)

        install("b", "N24E121.hgt" to grid(1201) { _, _ -> 2 })

        assertMeters(2f, 24.5, 121.5)
    }

    @Test
    fun `at most eight cells stay open and the least recently used one is closed first`() {
        val cells = (0..8).map { "N24E12$it.hgt" }
        install("a", *cells.map { it to grid(1201) { _, _ -> 1 } }.toTypedArray())
        for (i in 0..7) assertMeters(1f, 24.5, 120.5 + i)
        assertMeters(1f, 24.5, 120.5)
        // 開啟第 9 個時關閉第 2 個. 已開啟的檔案刪除後仍可讀取, 據以判斷何者仍開啟.
        assertMeters(1f, 24.5, 128.5)
        File(storage.app, "a").deleteRecursively()

        assertEquals(Elevation.Unreadable, dem.elevationAt(24.5, 121.5))
        assertMeters(1f, 24.5, 120.5)
        assertMeters(1f, 24.5, 128.5)
    }

    private fun assertMeters(
        expected: Float,
        lat: Double,
        lon: Double,
    ) = assertEquals(expected, (dem.elevationAt(lat, lon) as Elevation.Value).meters, 0.01f)

    private fun install(
        dir: String,
        vararg files: Pair<String, ByteArray>,
    ) {
        for ((name, content) in files) {
            File(storage.app, "$dir/$name").apply { parentFile!!.mkdirs() }.writeBytes(content)
        }
        val entries = files.map { (name, content) -> ManifestFile(name, content.size.toLong()) }
        MapDataManifest.commitItem(ManifestItem(MapDataManifest.DEM, dir, entries, emptyList()))
    }

    private fun grid(
        side: Int,
        value: (row: Int, column: Int) -> Short,
    ): ByteArray {
        val buffer = ByteBuffer.allocate(side * side * Short.SIZE_BYTES)
        for (row in 0 until side) for (column in 0 until side) buffer.putShort(value(row, column))
        return buffer.array()
    }

    private companion object {
        const val VOID: Short = -32768
    }
}
