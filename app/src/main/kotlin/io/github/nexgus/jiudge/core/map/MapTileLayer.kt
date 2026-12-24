package io.github.nexgus.jiudge.core.map

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import org.mapsforge.core.graphics.TileBitmap
import org.mapsforge.core.mapelements.MapElementContainer
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rotation
import org.mapsforge.core.model.Tile
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.datastore.MapReadResult
import org.mapsforge.map.layer.TileLayer
import org.mapsforge.map.layer.cache.TileCache
import org.mapsforge.map.layer.hills.HillsRenderConfig
import org.mapsforge.map.layer.labels.TileBasedLabelStore
import org.mapsforge.map.layer.queue.JobQueue
import org.mapsforge.map.layer.renderer.DatabaseRenderer
import org.mapsforge.map.layer.renderer.MapWorkerPool
import org.mapsforge.map.layer.renderer.RendererJob
import org.mapsforge.map.model.DisplayModel
import org.mapsforge.map.model.MapViewPosition
import org.mapsforge.map.model.common.Observer
import org.mapsforge.map.reader.MapFile
import org.mapsforge.map.rendertheme.rule.RenderThemeFuture
import org.mapsforge.map.util.LayerUtil
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.floor
import kotlin.math.pow
import android.graphics.Rect as PixelRect
import org.mapsforge.core.graphics.Canvas as MapCanvas

/**
 * 繪圖用的底圖. mapsforge 讀取失敗時回傳 null, 並把該圖磚當成空白保存, 因此改為拋出例外並以 [onUnreadable] 告知.
 * [onUnreadable] 可能由任何執行緒呼叫多次.
 */
internal class OpenBasemap(
    file: File,
    private val onUnreadable: () -> Unit,
) : MapFile(file) {
    @Volatile
    private var isRetired = false

    /** 不再告知讀取失敗. 停止繪製會中斷進行中的讀取, 這時的失敗不是檔案的問題. */
    fun retire() {
        isRetired = true
    }

    override fun readMapData(tile: Tile): MapReadResult {
        readOrNull { super.readMapData(tile) }?.let { return it }
        if (!isRetired) onUnreadable()
        throw IOException("unreadable basemap")
    }
}

/** 執行對底圖的一次讀取. 讀取失敗時 mapsforge 回傳 null, 內容損毀時拋出各種執行期例外, 皆為 null. */
internal fun readOrNull(read: () -> MapReadResult?): MapReadResult? =
    try {
        read()
    } catch (_: RuntimeException) {
        null
    }

/** 保留每個圖磚全部的地名與圖示. mapsforge 的實作在存入時即刪除重疊者, 旋轉與釘選名稱時無法重新取捨. */
internal class LabelStore(
    capacity: Int,
) : TileBasedLabelStore(capacity) {
    @Synchronized
    override fun storeMapItems(
        tile: Tile,
        items: List<MapElementContainer>,
    ) {
        // 由上層更新版本號, 內容再以未篩選者取代.
        super.storeMapItems(tile, ArrayList(items))
        put(tile, ArrayList(items))
    }

    @Synchronized
    fun has(tile: Tile): Boolean = containsKey(tile)
}

/** 依與畫面中央的距離安排圖磚的繪製. [visible] 不為 null 時, 只接受其中的圖磚. */
private class VisibleFirstQueue(
    position: MapViewPosition,
    model: DisplayModel,
) : JobQueue<RendererJob>(position, model) {
    @Volatile
    var visible: Set<Tile>? = null

    @Synchronized
    override fun add(job: RendererJob) {
        if (visible?.contains(job.tile) != false) super.add(job)
    }
}

/**
 * 在背景把底圖繪製成圖磚的圖層. mapsforge 的 TileRendererLayer 不能更換存放地名的方式, 也不能得知底圖無法讀取.
 *
 * 畫面內的圖磚第一次全部繪出之後, 才開始繪製畫面外預先準備的圖磚 (PIS §5.10). 兩者同時繪製時互相佔用處理器, 地圖較晚出現.
 *
 * [theme] 須已完成解析. 移出地圖後以 [discard] 釋放. [onDrawn] 於那時呼叫一次, 可能由任何執行緒呼叫.
 */
internal open class MapTileLayer(
    private val basemap: OpenBasemap,
    private val theme: RenderThemeFuture,
    cache: TileCache,
    private val position: MapViewPosition,
    private val projection: () -> MapProjection,
    isTransparent: Boolean,
    val labels: LabelStore?,
    hills: HillsRenderConfig?,
    private val onDrawn: () -> Unit = {},
) : TileLayer<RendererJob>(cache, position, AndroidGraphicFactory.INSTANCE.createMatrix(), isTransparent),
    Observer {
    private val renderer = DatabaseRenderer(basemap, AndroidGraphicFactory.INSTANCE, cache, labels, false, labels != null, hills)
    private var workers: MapWorkerPool? = null
    private var queue: VisibleFirstQueue? = null
    private var isDrawn = false
    private val isDestroyed = AtomicBoolean()

    @Synchronized
    override fun setDisplayModel(model: DisplayModel?) {
        super.setDisplayModel(model)
        if (model == null || workers != null) return
        val created = VisibleFirstQueue(position, model)
        queue = created
        jobQueue = created
        workers = MapWorkerPool(tileCache, created, renderer, this)
    }

    override fun draw(
        bounds: BoundingBox,
        zoom: Byte,
        canvas: MapCanvas,
        topLeft: Point,
        rotation: Rotation,
    ) {
        putVisibleFirst(zoom)
        super.draw(bounds, zoom, canvas, topLeft, rotation)
    }

    /**
     * 安排圖磚之前呼叫. 每繪出一塊圖磚即重繪一次, 因此畫面內的圖磚齊備後, 其餘圖磚隨即排入.
     * 之後不再限制, 否則快速拖曳時畫面外的圖磚來不及準備, 空白較多.
     */
    protected fun putVisibleFirst(zoom: Byte) {
        if (isDrawn) return
        val projection = projection()
        if (projection.width == 0 || projection.height == 0) return
        val size = projection.tileSize
        val visible =
            LayerUtil.getTiles(
                LayerUtil.getUpperLeft(projection.bounds, zoom, size),
                LayerUtil.getLowerRight(projection.bounds, zoom, size),
            )
        isDrawn = visible.all { tileCache.containsKey(createJob(it)) }
        queue?.visible = if (isDrawn) null else visible
        if (isDrawn) onDrawn()
    }

    public override fun createJob(tile: Tile): RendererJob = RendererJob(tile, basemap, theme, displayModel, 1f, isTransparent, false)

    override fun isTileStale(
        tile: Tile,
        bitmap: TileBitmap,
    ): Boolean = basemap.getDataTimestamp(tile) > bitmap.timestamp

    /** 圖磚已在快取中而地名已被捨棄時, 只重新讀取地名. */
    override fun retrieveLabelsOnly(job: RendererJob) {
        if (labels == null || !labels.requiresTile(job.tile) || !basemap.supportsTile(job.tile)) return
        job.setRetrieveLabelsOnly()
        jobQueue.add(job)
    }

    fun covers(tile: Tile): Boolean = basemap.supportsTile(tile)

    override fun onAdd() {
        workers?.start()
        tileCache.addObserver(this)
        super.onAdd()
    }

    override fun onRemove() {
        stopRendering()
        tileCache.removeObserver(this)
        super.onRemove()
    }

    /** 停止繪製新的圖磚, 已繪出者仍顯示. */
    fun stopRendering() {
        basemap.retire()
        workers?.stop()
    }

    /** 釋放圖層與圖磚快取. 須先移出地圖. */
    fun discard() {
        onDestroy()
        tileCache.destroy()
    }

    override fun onDestroy() {
        // 更換清單與釋放地圖檢視同時發生時, 兩者皆會釋放圖層.
        if (isDestroyed.getAndSet(true)) return
        theme.decrementRefCount()
        basemap.close()
        super.onDestroy()
    }

    override fun onChange() = requestRedraw()
}

/**
 * 標示層的圖磚. 它不畫到地圖本身, 由路線疊圖以 [drawTo] 疊在路線的範圍內 (PIS §5.10).
 */
internal class MarkingLayer(
    basemap: OpenBasemap,
    theme: RenderThemeFuture,
    cache: TileCache,
    position: MapViewPosition,
    projection: () -> MapProjection,
) : MapTileLayer(basemap, theme, cache, position, projection, isTransparent = true, labels = null, hills = null) {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    // 繪圖指令在 drawTo 返回後才由系統執行, 圖磚保留到下一次繪製, 避免期間被重複使用.
    private val held = ArrayList<TileBitmap>()

    /** 只安排缺少的圖磚, 不繪製. */
    override fun draw(
        bounds: BoundingBox,
        zoom: Byte,
        canvas: MapCanvas,
        topLeft: Point,
        rotation: Rotation,
    ) {
        putVisibleFirst(zoom)
        val jobs = LayerUtil.getTilePositions(bounds, zoom, topLeft, displayModel.tileSize).map { createJob(it.tile) }
        tileCache.setWorkingSet(jobs.toSet())
        for (job in jobs) if (!tileCache.containsKey(job)) jobQueue.add(job)
        jobQueue.notifyWorkers()
    }

    /** 把已繪出的圖磚畫到檢視的 [canvas]. 尚未繪出者以較小縮放的圖磚放大代替. 只在主執行緒呼叫. */
    fun drawTo(
        canvas: Canvas,
        projection: MapProjection,
    ) {
        releaseHeld()
        val camera = projection.camera
        val zoom = floor(camera.zoom).toInt().toByte()
        val tileSize = projection.tileSize
        val mapSize = MercatorProjection.getMapSize(zoom, tileSize)
        val center = MercatorProjection.getPixel(camera.center, mapSize)
        val scale = 2.0.pow(camera.zoom - zoom).toFloat()
        canvas.save()
        canvas.translate(projection.width / 2f, projection.height / 2f)
        canvas.rotate(camera.rotation)
        canvas.scale(scale, scale)
        for (position in LayerUtil.getTilePositions(projection.bounds, zoom, center, tileSize)) {
            val left = position.point.x.toFloat()
            val top = position.point.y.toFloat()
            drawTile(canvas, position.tile, RectF(left, top, left + tileSize, top + tileSize))
        }
        canvas.restore()
    }

    private fun drawTile(
        canvas: Canvas,
        tile: Tile,
        target: RectF,
    ) {
        var source: Tile? = tile
        for (levels in 0..MAX_PARENT_LEVELS) {
            val candidate = source ?: return
            val bitmap = tileCache.getImmediately(createJob(candidate))
            if (bitmap != null) {
                held += bitmap
                val side = tile.tileSize shr levels
                val x = tile.getShiftX(candidate) * side
                val y = tile.getShiftY(candidate) * side
                canvas.drawBitmap(AndroidGraphicFactory.getBitmap(bitmap), PixelRect(x, y, x + side, y + side), target, paint)
                return
            }
            source = candidate.parent
        }
    }

    override fun onDestroy() {
        releaseHeld()
        super.onDestroy()
    }

    private fun releaseHeld() {
        held.forEach { it.decrementRefCount() }
        held.clear()
    }

    private companion object {
        const val MAX_PARENT_LEVELS = 4
    }
}
