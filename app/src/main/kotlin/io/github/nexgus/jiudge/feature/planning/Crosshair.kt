package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.overlay.crosshairToleranceM
import org.mapsforge.core.model.LatLong

/** 地圖上標記的點選範圍 (UX §4.10). */
private const val SNAP_DP = 48

/**
 * 準心目前所在之處.
 *
 * @property toleranceM 準心落在點或路線上的容差, 地面距離.
 * @property snapM 48 dp 的地面距離. 新的點移入路網超過此距離時, 視為附近沒有路 (PIS §5.3).
 */
internal data class Crosshair(
    val at: LatLong,
    val toleranceM: Double,
    val snapM: Double,
) {
    companion object {
        /** @param xdpi `DisplayMetrics.xdpi`. */
        fun of(
            projection: MapProjection,
            xdpi: Float,
            density: Float,
        ): Crosshair {
            val metersPerPixel = projection.metersPerPixel
            return Crosshair(
                at = projection.camera.center,
                toleranceM = crosshairToleranceM(metersPerPixel, xdpi),
                snapM = SNAP_DP * density * metersPerPixel,
            )
        }
    }
}
