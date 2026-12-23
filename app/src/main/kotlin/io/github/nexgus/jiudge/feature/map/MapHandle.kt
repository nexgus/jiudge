package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.overlay.PaintOptions
import io.github.nexgus.jiudge.core.overlay.PaintedPath
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle

/** [MapScreenState] 對地圖檢視的操作. 移動皆以動畫進行, [jumpTo] 除外. */
internal interface MapHandle {
    val projection: MapProjection

    /** 手勢或動畫正在移動地圖. */
    val isMoving: Boolean
    var gesturesEnabled: Boolean

    fun jumpTo(camera: MapCamera)

    /** 使 [at] 位於畫面座標 [to]. [zoom] 為 null 時縮放不變. */
    fun moveTo(
        at: LatLong,
        to: Point,
        zoom: Double? = null,
    )

    /** [isPath] 為 true 時, 使終點右側的總距離不被右側的按鍵蓋住. */
    fun fitTo(
        points: List<LatLong>,
        area: Rectangle,
        isPath: Boolean = false,
    )

    /** [pivot] 在畫面上的位置不變, 為 null 時以檢視的中央為軸心. */
    fun rotateTo(
        rotation: Float,
        pivot: LatLong?,
    )

    fun show(marks: MapMarks)

    /** 以 [paths] 取代地圖上的全部路線, 由下而上排列. */
    fun showPaths(
        paths: List<PaintedPath>,
        options: PaintOptions,
    )

    /** 畫出的線距畫面座標 ([x], [y]) 在 [toleranceDp] 以內的路線, 由上而下排列. */
    fun pathsAt(
        x: Float,
        y: Float,
        toleranceDp: Double,
    ): List<PaintedPath>
}

/** 畫面中央的準心. [ON_PATH] 為落在編輯中或量測中的點或路線上. */
internal enum class CrosshairMark { NONE, PLAIN, ON_PATH }

/** 現在位置標記的狀態 (PES 表 4-1). */
internal enum class LocationSource { SATELLITE, NETWORK, STALE }

/**
 * 現在位置標記.
 *
 * @property accuracyM 水平精度. 沒有精度或位置過舊時為 null.
 * @property headingDeg 標記的方向, 度. 不顯示方向時為 null.
 * @property spreadDeg 方向扇形的張角, 度.
 */
internal data class LocationMarker(
    val at: LatLong,
    val source: LocationSource,
    val accuracyM: Float?,
    val headingDeg: Int?,
    val spreadDeg: Int,
)

/** 疊在地圖上的標記. */
internal data class MapMarks(
    val location: LocationMarker? = null,
    val pin: LatLong? = null,
    /** 固定顯示在圖釘旁的名稱. */
    val pinName: String? = null,
    val identified: LatLong? = null,
    val candidates: List<LatLong> = emptyList(),
    val crosshair: CrosshairMark = CrosshairMark.NONE,
)
