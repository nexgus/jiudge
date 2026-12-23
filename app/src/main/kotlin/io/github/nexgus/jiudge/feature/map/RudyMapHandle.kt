package io.github.nexgus.jiudge.feature.map

import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.map.PinnedPlace
import io.github.nexgus.jiudge.core.map.RudyMapView
import io.github.nexgus.jiudge.core.overlay.PaintOptions
import io.github.nexgus.jiudge.core.overlay.PaintedPath
import io.github.nexgus.jiudge.core.overlay.PathOverlayLayer
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle

/** 總距離的字級, 與 `PathOverlayLayer` 相同. */
private const val TOTAL_SIZE_SP = 12f
private const val LONGEST_TOTAL = "00.0 km"

/** 終點至總距離外框的右緣為文字寬加 18.5 dp. 框住路線時已在按鍵左側留出 20 dp, 另與按鍵相隔 4 dp. */
private const val TOTAL_EXTRA_DP = 2.5f

/** 以 [view] 實現 [MapHandle], 並把標記畫在路線與底圖的地名之上 (UX §5.7). */
internal class RudyMapHandle(
    private val view: RudyMapView,
) : MapHandle {
    private val paths = PathOverlayLayer(view)
    private val marks = MarksOverlay(view.resources.displayMetrics.density)
    private val label = Paint().apply { typeface = Typeface.DEFAULT_BOLD }

    init {
        // 底圖的地名由 PathOverlayLayer 繪製.
        view.overlays = listOf(paths, marks)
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
        isPath: Boolean,
    ) = view.fitTo(points, area, if (isPath) totalRoom() else 0.0)

    /** 總距離由終點向右伸出的寬度, 扣除已在按鍵左側留出的部分 (PIS §5.15). */
    private fun totalRoom(): Double {
        val metrics = view.resources.displayMetrics
        label.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, TOTAL_SIZE_SP, metrics)
        return (label.measureText(LONGEST_TOTAL) + TOTAL_EXTRA_DP * metrics.density).toDouble()
    }

    override fun rotateTo(
        rotation: Float,
        pivot: LatLong?,
    ) = view.rotateTo(rotation, pivot)

    override fun show(marks: MapMarks) {
        val overlay = this.marks
        overlay.marks = marks
        overlay.nameSizePx =
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, MarksOverlay.NAME_SIZE_SP, view.resources.displayMetrics)
        view.labels.pinned = marks.pin?.let { at -> overlay.nameBounds()?.let { PinnedPlace(at, it) } }
        view.invalidate()
    }

    override fun showPaths(
        paths: List<PaintedPath>,
        options: PaintOptions,
    ) {
        this.paths.options = options
        this.paths.setPaths(paths)
    }

    override fun pathsAt(
        x: Float,
        y: Float,
        toleranceDp: Double,
    ): List<PaintedPath> = paths.pathsAt(x, y, toleranceDp)
}
