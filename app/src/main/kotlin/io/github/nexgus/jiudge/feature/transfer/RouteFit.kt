package io.github.nexgus.jiudge.feature.transfer

import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.overlay.unitPoint
import org.mapsforge.core.model.LatLong
import kotlin.math.ceil

/**
 * 地圖上須完整顯示的一處. [x] 與 [y] 為平面座標, 全世界為 0 至 1. 其餘為內容向四方伸出的距離, 像素.
 */
internal class Extent(
    val x: Double,
    val y: Double,
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double,
)

/** 圖片的地圖框住路線的方式 (PIS §5.11). */
internal object RouteFit {
    /**
     * 圖磚邊長的範圍與間隔, 像素. 地圖以整數的縮放繪製, 邊長補足縮放的小數部分, 使地圖不必放大或縮小.
     * 間隔使符號圖檔只有少數幾種大小, 因為 mapsforge 把每種大小各存成一個檔案.
     */
    private const val TILE_STEP = 64
    const val MIN_TILE = 640
    const val MAX_TILE = 2 * MIN_TILE - TILE_STEP

    /** 使 [extents] 的寬度不超過 [size] 的最大比例, 以全世界的像素數表示, 不大於 [max]. */
    private fun scaleFor(
        size: Double,
        extents: List<Extent>,
        max: Double,
        at: (Extent) -> Double,
        before: (Extent) -> Double,
        after: (Extent) -> Double,
    ): Double {
        var scale = max
        for (high in extents) {
            for (low in extents) {
                val span = at(high) - at(low)
                if (span > 0) scale = minOf(scale, (size - after(high) - before(low)).coerceAtLeast(1.0) / span)
            }
        }
        return scale
    }

    private fun widthScale(
        width: Int,
        extents: List<Extent>,
        max: Double,
    ) = scaleFor(width.toDouble(), extents, max, { it.x }, { it.left }, { it.right })

    /** 寬 [width] 像素的地圖放滿 [extents] 所需的高度. [maxWorld] 為全世界的像素數的上限. */
    fun heightFor(
        width: Int,
        extents: List<Extent>,
        maxWorld: Double,
    ): Int {
        val world = widthScale(width, extents, maxWorld)
        return ceil(extents.maxOf { it.y * world + it.bottom } - extents.minOf { it.y * world - it.top }).toInt()
    }

    /** 把 [extents] 放進 [width] x [height] 像素並置中的地圖. 縮放為整數. */
    fun fit(
        width: Int,
        height: Int,
        extents: List<Extent>,
        maxWorld: Double,
    ): MapProjection {
        val across = widthScale(width, extents, maxWorld)
        val wanted = scaleFor(height.toDouble(), extents, across, { it.y }, { it.top }, { it.bottom })
        var zoom = 0
        while (wanted / (1 shl zoom) >= 2 * MIN_TILE) zoom++
        val tile = (wanted / (1 shl zoom) / TILE_STEP).toInt() * TILE_STEP
        val tileSize = tile.coerceIn(MIN_TILE, MAX_TILE)
        val world = tileSize.toDouble() * (1 shl zoom)
        val x = (extents.maxOf { it.x * world + it.right } + extents.minOf { it.x * world - it.left }) / 2
        val y = (extents.maxOf { it.y * world + it.bottom } + extents.minOf { it.y * world - it.top }) / 2
        val origin = LatLong(0.0, 0.0)
        val whole = MapProjection(MapCamera(origin, zoom.toDouble()), width, height, tileSize)
        val from = unitPoint(origin)
        val center = whole.toLatLong(width / 2.0 + x - from.x * world, height / 2.0 + y - from.y * world)
        return MapProjection(MapCamera(center, zoom.toDouble()), width, height, tileSize)
    }
}
