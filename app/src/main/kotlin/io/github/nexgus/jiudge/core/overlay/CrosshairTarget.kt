package io.github.nexgus.jiudge.core.overlay

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.geo.LineProjection
import org.mapsforge.core.model.LatLong

private const val TOLERANCE_MM = 2.0
private const val MM_PER_INCH = 25.4

/** 準心落在編輯中或量測中的路線上的何處 (PES 表 5-1). 不在點或路線上時為 null. */
sealed interface CrosshairTarget {
    /** 第 [index] 點. */
    data class OnPoint(
        val index: Int,
    ) : CrosshairTarget

    /** 第 [index] 段路線. [at] 為該段上最接近準心之處. */
    data class OnSegment(
        val index: Int,
        val at: LineProjection,
    ) : CrosshairTarget
}

/** 準心的容差在地面上的距離 (PIS §5.9). [metersPerPixel] 為畫面中央每像素的地面距離, [xdpi] 為螢幕實際的像素密度. */
fun crosshairToleranceM(
    metersPerPixel: Double,
    xdpi: Float,
): Double = TOLERANCE_MM / MM_PER_INCH * xdpi * metersPerPixel

/**
 * 判定準心落在哪一點或哪一段上 (PIS §5.3). 點優先於路線. 路線重疊時取後面經過者, 因為它在最上層.
 *
 * @param crosshair 準心的位置, 即地圖檢視的中央.
 * @param segments 點之間的各段路線的原始折線.
 */
fun crosshairTarget(
    crosshair: LatLong,
    toleranceM: Double,
    points: List<LatLong>,
    segments: List<List<LatLong>>,
): CrosshairTarget? {
    val distances = points.map { GeoMath.distance(it, crosshair) }
    // 位置相同的點取後放下者.
    val nearest = distances.indices.reversed().minByOrNull { distances[it] }
    if (nearest != null && distances[nearest] <= toleranceM) return CrosshairTarget.OnPoint(nearest)
    for (i in segments.indices.reversed()) {
        val cumulative = GeoMath.cumulativeDistances(segments[i])
        val last = GeoMath.rangesWithin(segments[i], crosshair, toleranceM, cumulative).lastOrNull() ?: continue
        val at = GeoMath.nearestOnLine(segments[i], crosshair, cumulative, last.start, last.endInclusive) ?: continue
        return CrosshairTarget.OnSegment(i, at)
    }
    return null
}
