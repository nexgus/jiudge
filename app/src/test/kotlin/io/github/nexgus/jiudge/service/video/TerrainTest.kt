package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.BoundingBox
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.math.tan

class TerrainTest {
    /** 一個頂點的高度與法向量. */
    private class Vertex(
        val height: Float,
        val x: Double,
        val z: Double,
    )

    private fun verticesOf(mesh: TerrainMesh): (column: Int, row: Int) -> Vertex {
        val data = ByteBuffer.allocate(mesh.vertexBytes).order(ByteOrder.LITTLE_ENDIAN)
        mesh.writeVertices(data)
        assertFalse(data.hasRemaining())
        return { column, row ->
            val at = (row * mesh.columns + column) * TerrainMesh.VERTEX_BYTES
            Vertex(data.getFloat(at), data.getShort(at + 4) / 32_767.0, data.getShort(at + 6) / 32_767.0)
        }
    }

    @Test
    fun `grid is interpolated through its points`() {
        val grid = terrain(600.0) { x, z -> 500 + x * 0.3 - z * 0.2 }

        assertEquals(500.0 + 30 * 0.3 - 60 * 0.2, grid.height(30.0, 60.0), 1e-3)
        assertEquals(500.0 + 17 * 0.3 + 41 * 0.2, grid.height(17.0, -41.0), 1e-3)
        assertEquals(grid.height(17.0, -41.0), grid.coarseHeight(17.0, -41.0), 1e-3)
    }

    @Test
    fun `hill between the camera and the point hides it`() {
        val grid = terrain(4_000.0) { x, z -> 300 * maxOf(0.0, 1 - hypot(x, z) / 400) }
        val eye = Vec3(1_500.0, 200.0, 0.0)

        assertTrue(grid.hides(eye, Vec3(-1_000.0, 0.0, 0.0), 5.0))
        assertFalse(grid.hides(eye, Vec3(-1_000.0, 0.0, 1_800.0), 5.0))
        assertFalse(grid.hides(eye.copy(y = 3_000.0), Vec3(-1_000.0, 0.0, 0.0), 5.0))
    }

    @Test
    fun `small grid is refined and its heights are enlarged`() {
        val grid = terrain(600.0) { x, _ -> 500 + x / 10 }
        val mesh = TerrainMesh(grid)

        assertEquals(grid.columns * 2 - 1, mesh.columns)
        assertEquals(15.0, mesh.stepX, 1e-9)
        val vertex = verticesOf(mesh)
        assertEquals(grid.meters[10] * 1.5f, vertex(20, 5).height, 1e-2f)
        assertEquals((grid.meters[10] + grid.meters[11]) / 2 * 1.5f, vertex(21, 5).height, 1e-2f)
    }

    @Test
    fun `large grid is not refined`() {
        val grid = TerrainGrid(1_000, 1_000, 0.0, 0.0, 30.0, 30.0, FloatArray(1_000_000))

        assertEquals(1_000, TerrainMesh(grid).columns)
    }

    @Test
    fun `terrain is never below the sea`() {
        val vertex = verticesOf(TerrainMesh(terrain(600.0) { _, _ -> -20.0 }))

        assertEquals(0f, vertex(3, 3).height, 0f)
    }

    @Test
    fun `normal faces away from the slope`() {
        val vertex = verticesOf(TerrainMesh(terrain(900.0) { x, z -> 500 + x * 0.4 + z * 0.1 }))(30, 30)

        // 放大 1.5 倍後的坡度為 0.6 與 0.15.
        val length = sqrt(0.6 * 0.6 + 1 + 0.15 * 0.15)
        assertEquals(-0.6 / length, vertex.x, 1e-3)
        assertEquals(-0.15 / length, vertex.z, 1e-3)
    }

    @Test
    fun `heights are not smoothed`() {
        val vertex = verticesOf(TerrainMesh(terrain(3_000.0) { x, _ -> floor(500 + x / 120) }))

        // 每 120 m 一階, 相當於加密後的 8 格.
        assertEquals(1.5f, vertex(140, 100).height - vertex(132, 100).height, 1e-3f)
        assertEquals(
            3,
            (133..148)
                .map { vertex(it, 100).height }
                .filter { it % 1.5f == 0f }
                .distinct()
                .size,
        )
    }

    @Test
    fun `blocks cover every cell once`() {
        val mesh = TerrainMesh(terrain(30.0 * 299) { _, _ -> 0.0 })
        val covered = IntArray((mesh.columns - 1) * (mesh.rows - 1))
        for (block in mesh.blocks) {
            for (row in block.row until block.row + block.height) {
                for (column in block.column until block.column + block.width) covered[row * (mesh.columns - 1) + column]++
            }
        }

        assertTrue(covered.all { it == 1 })
    }

    @Test
    fun `indices make two triangles for each cell`() {
        assertEquals(
            listOf(0, 10, 1, 1, 10, 11, 1, 11, 2, 2, 11, 12),
            TerrainMesh.indices(columns = 10, width = 2, height = 1).toList(),
        )
        assertEquals(12, TerrainMesh.indexCount(2, 1))
    }

    @Test
    fun `block is skipped only when it is outside the picture`() {
        val mesh = TerrainMesh(terrain(30.0 * 512) { _, _ -> 200.0 })
        verticesOf(mesh)
        val camera = Camera(Vec3(1_000.0, 1_500.0, 2_000.0), Vec3(500.0, 300.0, 500.0))
        val matrix = camera.matrix(10.0, 120_000.0)
        val visible = mesh.blocks.filter { it.isVisible(matrix) }

        assertTrue(visible.isNotEmpty() && visible.size < mesh.blocks.size)
        for (block in mesh.blocks - visible.toSet()) {
            for (row in block.row..block.row + block.height step 8) {
                for (column in block.column..block.column + block.width step 8) {
                    val at = camera.project(Vec3(mesh.originX + column * mesh.stepX, 300.0, mesh.originZ + row * mesh.stepZ))
                    assertFalse(at.depth > 0 && at.x in 0.0..1_080.0 && at.y in 0.0..1_920.0)
                }
            }
        }
    }

    @Test
    fun `matrix agrees with the projection`() {
        val camera = Camera(Vec3(300.0, 900.0, 700.0), Vec3(0.0, 100.0, -50.0))
        val m = camera.matrix(10.0, 10_000.0)
        val p = Vec3(120.0, 80.0, -30.0)

        fun row(i: Int) = m[i] * p.x + m[4 + i] * p.y + m[8 + i] * p.z + m[12 + i]
        val expected = camera.project(p)
        assertEquals(expected.depth, row(3), 1e-2)
        assertEquals(expected.x, (row(0) / row(3) * 0.5 + 0.5) * 1_080, 1e-2)
        assertEquals(expected.y, (0.5 - row(1) / row(3) * 0.5) * 1_920, 1e-2)
    }

    @Test
    fun `textures stay within the size limits`() {
        for (extent in listOf(0.0, 50.0, 3_000.0, 12_000.0, 40_000.0, 80_000.0)) {
            val route = BoundingBox(24.0, 121.0, 24.0, 121.0).extendedBy(extent / 2)
            for (distance in listOf(700.0, 1_093.0, 3_000.0, 40_000.0)) {
                for (side in listOf(4_096, 8_192)) {
                    for (spec in TextureSpec.all(route, route.extendedBy(maxOf(9_000.0, 6 * distance)), distance, side)) {
                        val message = "$extent $distance $side ${spec.width}x${spec.height} $spec"
                        assertTrue(message, spec.width.toLong() * spec.height <= TextureSpec.MAX_PIXELS)
                        assertTrue(message, maxOf(spec.width, spec.height) <= side)
                    }
                }
            }
        }
    }

    @Test
    fun `texture coordinates point at the same place on the map`() {
        val plane = LocalPlane(ORIGIN)
        val bounds = BoundingBox(24.0, 121.0, 24.0, 121.0).extendedBy(3_000.0)
        val mapping = TextureSpec(bounds, 15, 256).mapping(plane)

        fun u(longitude: Double) = (longitude - 121.0) * PI / 180 * mapping.scaleX + mapping.offsetX

        fun mercator(latitude: Double) = ln(tan(PI / 4 + latitude * PI / 360))

        fun v(latitude: Double) = (mercator(24.0) - mercator(latitude)) * mapping.scaleY + mapping.offsetY
        // 範圍的邊緣為整數像素, 誤差不超過數個像素.
        assertEquals(0.0, u(bounds.minLongitude), 2e-3)
        assertEquals(1.0, u(bounds.maxLongitude), 2e-3)
        assertEquals(0.0, v(bounds.maxLatitude), 2e-3)
        assertEquals(1.0, v(bounds.minLatitude), 2e-3)
    }

    @Test
    fun `texture that does not fit is drawn at a smaller zoom`() {
        val tried = mutableListOf<Int>()

        val (used, result) =
            TerrainMeshBuilder.drawWithRetry(SPEC) {
                tried += it.zoom
                if (it.zoom > 13) Result.failure(JiudgeException(ErrorCode.OUT_OF_MEMORY)) else Result.success("ok")
            }

        assertEquals(listOf(15, 14, 13), tried)
        assertEquals(13, used.zoom)
        assertEquals("ok", result)
    }

    @Test
    fun `drawing gives up after three smaller zooms and at once for other errors`() {
        fun failWith(code: ErrorCode): Pair<Int, ErrorCode> {
            var count = 0
            val error =
                assertThrows(JiudgeException::class.java) {
                    TerrainMeshBuilder.drawWithRetry<Unit>(SPEC) {
                        count++
                        Result.failure(JiudgeException(code))
                    }
                }
            return count to error.code
        }
        assertEquals(4 to ErrorCode.OUT_OF_MEMORY, failWith(ErrorCode.TOO_LARGE))
        assertEquals(1 to ErrorCode.NOT_FOUND, failWith(ErrorCode.NOT_FOUND))
    }

    @Test
    fun `spacing grows for a very long route`() {
        fun spacing(extent: Double) = TerrainMeshBuilder(BoundingBox(23.5, 121.0, 23.5, 121.0).extendedBy(extent / 2), 1_000.0).spacing()
        assertEquals(30.0, spacing(5_000.0), 0.0)
        assertEquals(60.0, spacing(150_000.0), 0.0)
    }

    private companion object {
        val SPEC = TextureSpec(BoundingBox(24.0, 121.0, 24.1, 121.1), 15, 256)
    }
}
