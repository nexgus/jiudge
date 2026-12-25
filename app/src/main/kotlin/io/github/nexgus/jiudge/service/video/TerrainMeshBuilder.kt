package io.github.nexgus.jiudge.service.video

import android.graphics.Bitmap
import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.elevation.ElevationGrid
import io.github.nexgus.jiudge.core.map.MapImageRenderer
import io.github.nexgus.jiudge.core.map.MapLayerKind
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import org.mapsforge.core.model.BoundingBox
import kotlin.math.hypot

/**
 * 一部影片的 3D 地形的範圍, 高程與貼圖 (PIS §5.12.3).
 *
 * @param route 錄製軌跡的外接矩形.
 * @param distanceM 推進段的鏡頭距離.
 */
internal class TerrainMeshBuilder(
    private val route: BoundingBox,
    val distanceM: Double,
) {
    val plane = LocalPlane(route.centerPoint)

    /** 網面的範圍. */
    val bounds: BoundingBox = route.extendedBy(maxOf(MIN_MARGIN_M, MARGIN_DISTANCES * distanceM))

    /** 外接矩形的對角線的一半. */
    val radiusM: Double = hypot(plane.x(route.maxLongitude), plane.z(route.minLatitude))

    /** @property isReadable 高程資料無法讀取時為 false, 這時 [grid] 為平面. */
    class Terrain(
        val grid: TerrainGrid,
        val isReadable: Boolean,
    )

    fun terrain(dem: DemElevation): Terrain {
        val spacing = spacing()
        val meters = ElevationGrid.build(bounds, spacing, dem).getOrNull()
        return if (meters != null) Terrain(gridOf(spacing, meters), true) else Terrain(gridOf(FLAT_SPACING_M, null), false)
    }

    /** 網格的間距. 點數過多時加倍, 使很長的軌跡不因記憶體不足而失敗. */
    fun spacing(): Double =
        generateSequence(SPACING_M) { it * 2 }.first {
            val size = ElevationGrid.size(bounds, it)
            size.columns.toLong() * size.rows <= MAX_POINTS
        }

    private fun gridOf(
        spacing: Double,
        meters: FloatArray?,
    ): TerrainGrid {
        val size = ElevationGrid.size(bounds, spacing)
        val west = plane.x(bounds.minLongitude)
        val north = plane.z(bounds.maxLatitude)
        return TerrainGrid(
            columns = size.columns,
            rows = size.rows,
            originX = west,
            originZ = north,
            stepX = (plane.x(bounds.maxLongitude) - west) / (size.columns - 1),
            stepZ = (plane.z(bounds.minLatitude) - north) / (size.rows - 1),
            meters = meters ?: FloatArray(size.columns * size.rows),
        )
    }

    /** 近景, 中景與遠景. */
    fun textures(maxTextureSide: Int): List<TextureSpec> = TextureSpec.all(route, bounds, distanceM, maxTextureSide)

    /** 一張繪成的貼圖. [spec] 為實際採用的範圍與縮放. */
    class Texture(
        val spec: TextureSpec,
        val bitmap: Bitmap,
    )

    /** 繪製一張貼圖. 記憶體不足時降低縮放再試 (PIS §4.2.2). 失敗時拋出 [JiudgeException]. */
    fun draw(spec: TextureSpec): Texture =
        drawWithRetry(spec) {
            MapImageRenderer.render(it.bounds, it.zoom, it.tilePx, TextureSpec.MAX_PIXELS, MapLayerKind.TEXTURE)
        }.let { (used, bitmap) -> Texture(used, bitmap) }

    companion object {
        const val SPACING_M = 30.0
        private const val FLAT_SPACING_M = 500.0
        private const val MIN_MARGIN_M = 9_000.0
        private const val MARGIN_DISTANCES = 6
        private const val MAX_POINTS = 16_000_000L
        private const val MAX_RETRIES = 3

        internal fun <T> drawWithRetry(
            spec: TextureSpec,
            render: (TextureSpec) -> Result<T>,
        ): Pair<TextureSpec, T> {
            var current = spec
            var retries = 0
            while (true) {
                val result = render(current)
                result.onSuccess { return current to it }
                val error = result.exceptionOrNull()!!
                val code = (error as? JiudgeException)?.code
                if (code != ErrorCode.TOO_LARGE && code != ErrorCode.OUT_OF_MEMORY) throw error
                if (retries == MAX_RETRIES) throw JiudgeException(ErrorCode.OUT_OF_MEMORY, error)
                retries++
                current = current.coarser()
            }
        }
    }
}
