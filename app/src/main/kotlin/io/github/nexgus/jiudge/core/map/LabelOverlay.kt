package io.github.nexgus.jiudge.core.map

import android.graphics.Canvas
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mapsforge.core.mapelements.MapElementContainer
import org.mapsforge.core.mapelements.PointTextContainer
import org.mapsforge.core.mapelements.WayTextContainer
import org.mapsforge.core.model.Rotation
import org.mapsforge.core.model.Tile
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.util.LayerUtil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import org.mapsforge.core.graphics.Canvas as MapCanvas

/**
 * 在畫面座標畫出底圖的地名與圖示, 使其在地圖旋轉時保持正立, 縮放時維持大小. 由 [RudyMapView.labels] 取得.
 *
 * 只在主執行緒使用.
 */
class LabelOverlay internal constructor(
    private val scope: CoroutineScope,
    private val requestDraw: () -> Unit,
) : MapOverlay {
    /** 決定版面的全部條件. 相同時不重新計算. */
    private data class Key(
        val source: MapTileLayer,
        val version: Int,
        val upperLeft: Tile,
        val lowerRight: Tile,
        val rotation: Int,
        val pinned: PinnedPlace?,
    ) {
        val zoom: Byte get() = upperLeft.zoomLevel
        val tiles: Set<Tile> get() = LayerUtil.getTiles(upperLeft, lowerRight)
    }

    private val matrix = AndroidGraphicFactory.INSTANCE.createMatrix()
    private var source: MapTileLayer? = null
    private var wanted: Key? = null
    private var done: Key? = null
    private var zoomChangedAt = 0L
    private var layout: LabelLayout? = null
    private var worker: Job? = null

    /** 使用者選擇的地點. 底圖的地名讓開它的名稱 (PES §4.5). */
    var pinned: PinnedPlace? = null
        set(value) {
            if (field == value) return
            field = value
            requestDraw()
        }

    /** 改用 [layer] 的地名. 版面引用的圖示屬於原本的圖層, 須在釋放該圖層之前呼叫. */
    internal fun attach(layer: MapTileLayer?) {
        worker?.cancel()
        worker = null
        source = layer
        wanted = null
        done = null
        layout = null
        requestDraw()
    }

    override fun draw(
        canvas: Canvas,
        projection: MapProjection,
    ) {
        request(projection)
        val shown = layout ?: return
        val scale = 2.0.pow(projection.camera.zoom - shown.zoom)
        if (scale !in MIN_STALE_SCALE..MAX_STALE_SCALE) return
        val center = MercatorProjection.getPixel(projection.camera.center, MercatorProjection.getMapSize(shown.zoom, projection.tileSize))
        val degrees = projection.camera.rotation
        val sin = sin(Math.toRadians(degrees.toDouble()))
        val cos = cos(Math.toRadians(degrees.toDouble()))
        val context = AndroidGraphicFactory.createGraphicContext(canvas)
        for (item in shown.items) {
            // 沿線的名稱以線的中央定位, 使縮放的小數部分造成的偏移最小.
            val anchor = if (item is WayTextContainer) item.getClashRect(Rotation.NULL_ROTATION).center else item.point
            val dx = (anchor.x - center.x) * scale
            val dy = (anchor.y - center.y) * scale
            canvas.save()
            canvas.translate(
                (projection.width / 2.0 + dx * cos - dy * sin).toFloat(),
                (projection.height / 2.0 + dx * sin + dy * cos).toFloat(),
            )
            draw(item, context, canvas, degrees, item.point.x - anchor.x, item.point.y - anchor.y)
            canvas.restore()
        }
    }

    /** 文字一律正立. 圖示與沿線的名稱由 mapsforge 依旋轉決定朝向, 須畫在旋轉後的座標上. */
    private fun draw(
        item: MapElementContainer,
        context: MapCanvas,
        canvas: Canvas,
        degrees: Float,
        offsetX: Double,
        offsetY: Double,
    ) {
        if (item is PointTextContainer) {
            item.draw(context, item.point, matrix, Rotation.NULL_ROTATION)
            return
        }
        canvas.rotate(degrees)
        canvas.translate(offsetX.toFloat(), offsetY.toFloat())
        item.draw(context, item.point, matrix, Rotation(degrees, 0f, 0f))
    }

    private fun request(projection: MapProjection) {
        val layer = source ?: return
        val labels = layer.labels ?: return
        val zoom = floor(projection.camera.zoom).toInt().toByte()
        val bounds = projection.bounds
        val key =
            Key(
                source = layer,
                version = labels.version,
                upperLeft = LayerUtil.getUpperLeft(bounds, zoom, projection.tileSize),
                lowerRight = LayerUtil.getLowerRight(bounds, zoom, projection.tileSize),
                rotation = projection.camera.rotation.roundToInt(),
                pinned = pinned,
            )
        if (key.zoom != wanted?.zoom) zoomChangedAt = SystemClock.uptimeMillis()
        wanted = key
        if (key != done && worker?.isActive != true) worker = scope.launch { update(labels) }
    }

    private suspend fun update(labels: LabelStore) {
        while (true) {
            val key = wanted ?: return
            if (key == done) return
            if (keepsStale(key, labels)) {
                delay(STALE_CHECK_MS)
                continue
            }
            layout =
                withContext(Dispatchers.Default) {
                    LabelLayout.of(
                        labels.getVisibleItems(key.upperLeft, key.lowerRight),
                        key.zoom,
                        Rotation(key.rotation.toFloat(), 0f, 0f),
                        key.pinned,
                        key.upperLeft.tileSize,
                    )
                }
            done = key
            requestDraw()
        }
    }

    /** 剛改變縮放而新的圖磚尚未繪製完成時, 暫時沿用原本的版面, 避免地名逐塊出現. */
    private fun keepsStale(
        key: Key,
        labels: LabelStore,
    ): Boolean {
        val shown = layout ?: return false
        if (shown.zoom == key.zoom || SystemClock.uptimeMillis() - zoomChangedAt >= MAX_STALE_MS) return false
        return key.tiles.any { !labels.has(it) && key.source.covers(it) }
    }

    private companion object {
        const val STALE_CHECK_MS = 50L
        const val MAX_STALE_MS = 1000L
        const val MIN_STALE_SCALE = 0.5
        const val MAX_STALE_SCALE = 4.0
    }
}
