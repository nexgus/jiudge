package io.github.nexgus.jiudge.core.overlay

import android.graphics.Canvas
import android.util.TypedValue
import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.elevation.SlopeSampler
import io.github.nexgus.jiudge.core.map.MapOverlay
import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.map.RudyMapView
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 疊圖上的文字為 M3 的 label medium (UX §5.6). */
private const val TEXT_SIZE_SP = 12f

/** 手勢或動畫進行中, 檢查是否已結束的間隔. */
private const val MOVING_CHECK_MS = 50L

/**
 * 把路線與其標記畫在 [view] 上 (PIS §4.2.3). 只在主執行緒使用.
 *
 * 須列於 [RudyMapView.overlays], 並取代其中的 [RudyMapView.labels], 因為地名畫在路線與里程標記之間, 由本類別繪製.
 * 幾何與坡度在背景計算, 完成之前以縮放的比例顯示上一次的結果. 使用完畢不須釋放.
 */
class PathOverlayLayer(
    private val view: RudyMapView,
) : MapOverlay {
    /** 決定 [PathScene] 的全部條件. */
    private data class Key(
        val version: Int,
        val zoom: Double,
        val density: Float,
        /** 坡度所依的地圖資料清單的版本. 坡度開關關閉時為 null. */
        val slopeGeneration: Int?,
    )

    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private var worker: Job? = null

    // 以下兩者只由 worker 在背景使用.
    private val builder = SceneBuilder()
    private val dem = DemElevation()

    private var paths = emptyList<PaintedPath>()
    private var version = 0
    private var wanted: Key? = null
    private var done: Key? = null
    private var scene = PathScene(emptyList(), 0.0)
    private var painter: Pair<Pair<Float, Float>, PathPainter>? = null

    var options = PaintOptions()
        set(value) {
            if (field == value) return
            field = value
            prepareMarkings()
            view.invalidate()
        }

    /** 設定全部路線, 由下而上排列. 內容與目前相同時不重繪. 傳入後不得再改變其內容. */
    fun setPaths(paths: List<PaintedPath>) {
        if (paths == this.paths) return
        this.paths = paths
        version++
        prepareMarkings()
        view.invalidate()
    }

    /**
     * 畫出的線距畫面座標 ([x], [y]) 在 [toleranceDp] 以內的路線, 由上而下排列 (PIS §5.8).
     * 為 [setPaths] 最近一次完成計算的內容, 剛設定的路線可能尚未包含在內.
     */
    fun pathsAt(
        x: Float,
        y: Float,
        toleranceDp: Double,
    ): List<PaintedPath> {
        if (scene.items.isEmpty()) return emptyList()
        val frame = ScreenFrame(view.projection, scene.worldDp)
        val at = frame.planeAt(x.toDouble(), y.toDouble())
        val limit = toleranceDp * view.resources.displayMetrics.density / frame.scale
        return scene.items
            .asReversed()
            .filter { it.shape.isWithin(at.x, at.y, limit) }
            .map { it.path }
    }

    private fun prepareMarkings() {
        view.markingsEnabled = options.drawsMarkings(paths.isNotEmpty())
    }

    override fun draw(
        canvas: Canvas,
        projection: MapProjection,
    ) {
        request(projection)
        currentPainter().draw(
            canvas = canvas,
            projection = projection,
            scene = scene,
            options = options,
            drawMarkings = { view.drawMarkings(it, projection) },
            drawLabels = { view.labels.draw(it, projection) },
        )
    }

    /** 字級與顯示大小可能在畫面存續期間改變. */
    private fun currentPainter(): PathPainter {
        val metrics = view.resources.displayMetrics
        val key = metrics.density to TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, TEXT_SIZE_SP, metrics)
        painter?.let { (previous, painter) -> if (previous == key) return painter }
        return PathPainter(key.first, key.second).also { painter = key to it }
    }

    private fun request(projection: MapProjection) {
        val key =
            Key(
                version = version,
                zoom = projection.camera.zoom,
                density = view.resources.displayMetrics.density,
                slopeGeneration = if (options.slope) MapDataManifest.generation.value else null,
            )
        wanted = key
        if (key != done && worker?.isActive != true) worker = scope.launch { update() }
    }

    private suspend fun update() {
        while (true) {
            val latest = wanted ?: return
            val previous = done
            // 手勢或動畫結束之前沿用原本的縮放, 不在每一格重新計算.
            val key = if (previous != null && view.isMoving) latest.copy(zoom = previous.zoom) else latest
            if (key == previous) {
                if (latest == previous) return
                delay(MOVING_CHECK_MS)
                continue
            }
            val paths = paths
            val projection = view.projection
            val sampling = samplingOf(projection.at(key.zoom), key.density)
            val drawn = withContext(Dispatchers.Default) { builder.update(paths, sampling) }
            if (key.slopeGeneration == null) {
                scene = drawn
            } else {
                // 新加入的路線在坡度計算完成之前, 先以種類的顏色顯示 (PES §7).
                if (builder.hasNewPath) {
                    scene = drawn
                    view.invalidate()
                }
                scene =
                    withContext(Dispatchers.Default) {
                        if (key.slopeGeneration != previous?.slopeGeneration) builder.forgetSlopes()
                        builder.withSlopes { part, known ->
                            if (known == null) SlopeSampler.sample(part, dem) else SlopeSampler.extend(known, part, dem)
                        }
                    }
            }
            done = key
            view.invalidate()
        }
    }

    private fun MapProjection.at(zoom: Double) = MapProjection(camera.copy(zoom = zoom), width, height, tileSize)
}
