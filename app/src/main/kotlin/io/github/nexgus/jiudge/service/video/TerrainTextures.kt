package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.map.PixelArea
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.util.MercatorProjection
import kotlin.math.PI
import kotlin.math.log2

/** 一張地形圖貼圖的範圍, 縮放與圖磚的邊長 (PIS §5.12.3). */
internal data class TextureSpec(
    val bounds: BoundingBox,
    val zoom: Int,
    val tilePx: Int,
) {
    private val area: PixelArea get() = PixelArea.of(bounds, zoom, tilePx)
    val width: Int get() = area.width
    val height: Int get() = area.height

    /** 縮放減 1 的同一範圍. 記憶體不足時採用. */
    fun coarser() = copy(zoom = zoom - 1)

    /**
     * 貼圖座標的換算. [center] 為 3D 地形的原點. 輸入為以原點為準的麥卡托座標, 向東與向南為正, 單位為弧度.
     */
    fun mapping(plane: LocalPlane): TextureMapping {
        val mapSize = MercatorProjection.getMapSize(zoom.toByte(), tilePx)
        val radian = mapSize / (2 * PI)
        val x = MercatorProjection.longitudeToPixelX(plane.center.longitude, mapSize)
        val y = MercatorProjection.latitudeToPixelY(plane.center.latitude, mapSize)
        return area.run {
            TextureMapping(
                scaleX = radian / width,
                scaleY = radian / height,
                offsetX = (x - left) / width,
                offsetY = (y - top) / height,
            )
        }
    }

    companion object {
        const val MAX_PIXELS = 16_777_216L
        const val MAX_SIDE = 8_192
        private const val STEP_PX = 16
        private const val MIN_TILE_PX = 64

        // 等高線不過密的最小邊長. 不大於此值時改用小一級的縮放.
        private const val DENSE_TILE_PX = 192
        private const val NEAR_TILE_PX = 512
        private const val WIDE_TILE_PX = 256
        private const val REFERENCE_ZOOM = 17
        private const val REFERENCE_DISTANCE_M = 1_093.0
        private val ZOOMS = 13..17

        /**
         * 近景, 中景與遠景的貼圖.
         *
         * @param terrain 3D 網面的範圍, 即遠景的範圍.
         * @param maxTextureSide 手機的 `GL_MAX_TEXTURE_SIZE`.
         */
        fun all(
            route: BoundingBox,
            terrain: BoundingBox,
            distanceM: Double,
            maxTextureSide: Int,
        ): List<TextureSpec> {
            val zoom = (REFERENCE_ZOOM - roundUp(log2(distanceM / REFERENCE_DISTANCE_M)).toInt()).coerceIn(ZOOMS)
            val side = minOf(MAX_SIDE, maxTextureSide)
            return listOf(
                fit(route.extendedBy(0.6 * distanceM), zoom, NEAR_TILE_PX, side),
                fit(route.extendedBy(2.2 * distanceM), zoom, WIDE_TILE_PX, side),
                fit(terrain, zoom - 2, WIDE_TILE_PX, side),
            )
        }

        private fun fit(
            bounds: BoundingBox,
            zoom: Int,
            topTilePx: Int,
            maxSide: Int,
        ): TextureSpec {
            val specs = (topTilePx downTo MIN_TILE_PX step STEP_PX).map { TextureSpec(bounds, zoom, it) }
            val spec = specs.firstOrNull { it.isWithin(maxSide) } ?: specs.last()
            val chosen = if (spec.tilePx <= DENSE_TILE_PX) TextureSpec(bounds, zoom - 1, spec.tilePx * 2) else spec
            // 最小的圖磚仍過大時, 繼續降低縮放.
            return generateSequence(chosen) { it.coarser() }.first { it.isWithin(maxSide) || it.zoom == 0 }
        }

        private fun TextureSpec.isWithin(maxSide: Int): Boolean = width.toLong() * height <= MAX_PIXELS && maxOf(width, height) <= maxSide
    }
}

internal data class TextureMapping(
    val scaleX: Double,
    val scaleY: Double,
    val offsetX: Double,
    val offsetY: Double,
)

/** 向四方延伸 [meters] 後的範圍. */
internal fun BoundingBox.extendedBy(meters: Double): BoundingBox {
    val plane = LocalPlane(centerPoint)
    val latitude = meters / plane.metersPerLatitude
    val longitude = meters / plane.metersPerLongitude
    return BoundingBox(minLatitude - latitude, minLongitude - longitude, maxLatitude + latitude, maxLongitude + longitude)
}
