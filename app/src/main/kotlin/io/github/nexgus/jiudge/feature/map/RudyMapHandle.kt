package io.github.nexgus.jiudge.feature.map

import android.util.TypedValue
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.map.PinnedPlace
import io.github.nexgus.jiudge.core.map.RudyMapView
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle

/** 以 [view] 實現 [MapHandle], 並把標記畫在底圖的地名之上 (UX §5.7). */
internal class RudyMapHandle(
    private val view: RudyMapView,
) : MapHandle {
    private val overlay = MarksOverlay(view.resources.displayMetrics.density)

    init {
        view.overlays = listOf(view.labels, overlay)
    }

    override val projection: MapProjection get() = view.projection
    override val isMoving: Boolean get() = view.isMoving
    override var gesturesEnabled: Boolean by view::gesturesEnabled

    override fun jumpTo(camera: MapCamera) = view.jumpTo(camera)

    override fun moveTo(
        at: LatLong,
        to: Point,
        zoom: Double?,
    ) = if (zoom == null) view.moveTo(at, to.x, to.y) else view.moveTo(at, to.x, to.y, zoom)

    override fun fitTo(
        points: List<LatLong>,
        area: Rectangle,
    ) = view.fitTo(points, area)

    override fun rotateTo(
        rotation: Float,
        pivot: LatLong?,
    ) = view.rotateTo(rotation, pivot)

    override fun show(marks: MapMarks) {
        overlay.marks = marks
        overlay.nameSizePx =
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, MarksOverlay.NAME_SIZE_SP, view.resources.displayMetrics)
        view.labels.pinned = marks.pin?.let { at -> overlay.nameBounds()?.let { PinnedPlace(at, it) } }
        view.invalidate()
    }
}
