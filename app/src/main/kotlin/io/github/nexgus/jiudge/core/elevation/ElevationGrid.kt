package io.github.nexgus.jiudge.core.elevation

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong
import kotlin.math.ceil

/** 規則網格的高程, 供影片的 3D 地形使用 (PIS §4.2.5). */
object ElevationGrid {
    data class Size(
        val columns: Int,
        val rows: Int,
    )

    /** [build] 對相同的 [bounds] 與 [spacingM] 所得網格的大小. 相鄰兩點的間距不大於 [spacingM]. */
    fun size(
        bounds: BoundingBox,
        spacingM: Double,
    ): Size {
        val frame = GeoMath.LocalFrame(bounds.centerPoint)
        val southWest = LatLong(bounds.minLatitude, bounds.minLongitude)
        val northEast = LatLong(bounds.maxLatitude, bounds.maxLongitude)
        return Size(
            columns = pointsAlong(frame.x(northEast) - frame.x(southWest), spacingM),
            rows = pointsAlong(frame.y(northEast) - frame.y(southWest), spacingM),
        )
    }

    /**
     * 涵蓋 [bounds] 的高程, 單位為公尺. 由北往南逐列, 每列由西往東, 四個角落即為 [bounds] 的角落. 涵蓋範圍外為 0.
     *
     * 高程資料無法讀取時為 `DEM_UNREADABLE`. 讀取檔案, 不可在主執行緒呼叫.
     */
    fun build(
        bounds: BoundingBox,
        spacingM: Double,
        dem: DemElevation,
    ): Result<FloatArray> {
        val size = size(bounds, spacingM)
        val latitudes = steps(bounds.maxLatitude, bounds.minLatitude, size.rows)
        val longitudes = steps(bounds.minLongitude, bounds.maxLongitude, size.columns)
        val meters = FloatArray(size.rows * size.columns)
        return if (dem.readGrid(latitudes, longitudes, meters)) {
            Result.success(meters)
        } else {
            Result.failure(JiudgeException(ErrorCode.DEM_UNREADABLE))
        }
    }

    private fun pointsAlong(
        lengthM: Double,
        spacingM: Double,
    ): Int = ceil(lengthM / spacingM - TOLERANCE).toInt().coerceAtLeast(1) + 1

    private fun steps(
        from: Double,
        to: Double,
        count: Int,
    ) = DoubleArray(count) { from + (to - from) * it / (count - 1) }

    /** 長度恰為間距的整數倍時, 不因捨入誤差而多出一點. */
    private const val TOLERANCE = 1e-6
}
