package io.github.nexgus.jiudge.core.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MapDataHealth
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle
import org.mapsforge.core.model.Rotation
import org.mapsforge.core.model.Tile
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.layer.hills.HillsRenderConfig
import org.mapsforge.map.layer.renderer.DatabaseRenderer
import org.mapsforge.map.layer.renderer.RendererJob
import org.mapsforge.map.model.DisplayModel
import org.mapsforge.map.rendertheme.rule.RenderThemeFuture
import kotlin.math.roundToInt

/** [MapImageRenderer] 繪製的內容. */
enum class MapLayerKind {
    /** 地圖, 不含地名與圖示. */
    BASE,

    /** 地名與圖示, 背景透明. */
    LABELS,

    /** 地圖, 不含地名, 等高線的數字, 圖示與地形陰影. */
    TEXTURE,
}

/**
 * 不經畫面把地圖繪製成圖片 (PIS §4.2.2). 不改變地圖檢視使用的狀態, 兩者可以同時繪製.
 */
object MapImageRenderer {
    private val lock = Any()

    /**
     * 以淺色的地圖樣式把 [bounds] 以 [zoom] 繪製成圖片. 使用目前的地圖資料清單, 一次只繪製一張, 其他呼叫等待.
     * 不可在主執行緒呼叫.
     *
     * 結果的大小為 [bounds] 在該縮放下的像素數, 四捨五入為整數. 圖磚對齊整數像素, 因此內容的位置與 [bounds] 相差至多半個像素.
     *
     * @param tilePx 圖磚的邊長, 線寬, 字級與圖示的大小與它等比例. null 時為地圖檢視使用的邊長.
     * @param maxPixels 像素數大於此值時不繪製, 以 [ErrorCode.TOO_LARGE] 失敗.
     */
    fun render(
        bounds: BoundingBox,
        zoom: Int,
        tilePx: Int?,
        maxPixels: Long,
        layer: MapLayerKind,
    ): Result<Bitmap> =
        synchronized(lock) {
            try {
                val model = displayModel(tilePx)
                val area = PixelArea.of(bounds, zoom, model.tileSize)
                if (area.width.toLong() * area.height > maxPixels) throw JiudgeException(ErrorCode.TOO_LARGE)
                Result.success(render(area, model, layer))
            } catch (e: JiudgeException) {
                Result.failure(e)
            } catch (e: UnreadableMapException) {
                MapDataHealth.markUnreadable(e.item)
                Result.failure(JiudgeException(ErrorCode.MAP_UNREADABLE, e))
            } catch (e: OutOfMemoryError) {
                Result.failure(JiudgeException(ErrorCode.OUT_OF_MEMORY, e))
            }
        }

    // 線寬, 字級與圖示的大小取自 DisplayModel 的倍率. 倍率為全域的螢幕密度乘以各實例的值, 只設定後者.
    private fun displayModel(tilePx: Int?): DisplayModel =
        DisplayModel().apply {
            if (tilePx == null) return@apply
            setUserScaleFactor(tilePx.toFloat() / DEFAULT_TILE_SIZE / DisplayModel.getDeviceScaleFactor())
            setFixedTileSize(tilePx)
        }

    private fun render(
        area: PixelArea,
        model: DisplayModel,
        layer: MapLayerKind,
    ): Bitmap {
        val installed = InstalledMap(MapDataManifest.current())
        val theme = compileTheme(openTheme(installed), model)
        var isUnreadable = false
        val basemap = openBasemap(installed, theme) { isUnreadable = true }
        val hills = if (layer == MapLayerKind.BASE) openHills(installed) else null
        val image = OffscreenMap(area, model, basemap, theme, hills)
        try {
            return if (layer == MapLayerKind.LABELS) image.drawLabels() else image.drawTiles()
        } catch (e: UndrawnTileException) {
            // 底圖以外的原因不屬於任何一項地圖資料, 不要求重新下載.
            throw if (isUnreadable) UnreadableMapException(MapDataManifest.BASEMAP, e) else JiudgeException(ErrorCode.MAP_UNREADABLE, e)
        } finally {
            hills?.interruptAndDestroy()
            basemap.close()
            theme.decrementRefCount()
        }
    }

    /** 螢幕密度為 1 時圖磚的邊長. */
    private const val DEFAULT_TILE_SIZE = 256
}

/** mapsforge 沒有繪出圖磚, 且不說明原因. */
private class UndrawnTileException : Exception()

/** 圖片在縮放 [zoom] 的全世界像素中的範圍. */
internal data class PixelArea(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val zoom: Byte,
    val tileSize: Int,
) {
    /** 涵蓋此範圍的圖磚. */
    val tiles: List<Tile>
        get() {
            val last = Tile.getMaxTileNumber(zoom)
            return (top / tileSize..((top + height - 1) / tileSize).coerceAtMost(last)).flatMap { y ->
                (left / tileSize..((left + width - 1) / tileSize).coerceAtMost(last)).map { x -> Tile(x, y, zoom, tileSize) }
            }
        }

    companion object {
        fun of(
            bounds: BoundingBox,
            zoom: Int,
            tileSize: Int,
        ): PixelArea {
            val mapSize = MercatorProjection.getMapSize(zoom.toByte(), tileSize)
            val left = MercatorProjection.longitudeToPixelX(bounds.minLongitude, mapSize)
            val right = MercatorProjection.longitudeToPixelX(bounds.maxLongitude, mapSize)
            val top = MercatorProjection.latitudeToPixelY(bounds.maxLatitude, mapSize)
            val bottom = MercatorProjection.latitudeToPixelY(bounds.minLatitude, mapSize)
            return PixelArea(
                left = left.roundToInt(),
                top = top.roundToInt(),
                width = (right - left).roundToInt().coerceAtLeast(1),
                height = (bottom - top).roundToInt().coerceAtLeast(1),
                zoom = zoom.toByte(),
                tileSize = tileSize,
            )
        }
    }
}

/** 繪製一張圖片所需的資料. */
private class OffscreenMap(
    private val area: PixelArea,
    private val model: DisplayModel,
    private val basemap: OpenBasemap,
    private val theme: RenderThemeFuture,
    private val hills: HillsRenderConfig?,
) {
    // 底圖範圍以外的圖磚沒有內容.
    private val tiles = area.tiles.filter { basemap.supportsTile(it) }

    fun drawTiles(): Bitmap =
        createImage { canvas ->
            fillBackground(canvas)
            val renderer = DatabaseRenderer(basemap, AndroidGraphicFactory.INSTANCE, null, null, false, false, hills)
            for (tile in tiles) {
                // 不透明的圖磚只有 16 位元的顏色, 地形陰影會出現色階.
                val job = RendererJob(tile, basemap, theme, model, 1f, true, false)
                val drawn = renderer.executeJob(job) ?: throw UndrawnTileException()
                val left = tile.tileX * area.tileSize - area.left
                val top = tile.tileY * area.tileSize - area.top
                canvas.drawBitmap(AndroidGraphicFactory.getBitmap(drawn), left.toFloat(), top.toFloat(), null)
                drawn.decrementRefCount()
            }
        }

    private fun fillBackground(canvas: Canvas) {
        val colors = theme.get()
        canvas.drawColor(Color.WHITE)
        if (!colors.hasMapBackgroundOutside()) {
            canvas.drawColor(colors.mapBackground)
            return
        }
        canvas.drawColor(colors.mapBackgroundOutside)
        val covered = PixelArea.of(basemap.boundingBox(), area.zoom.toInt(), area.tileSize)
        canvas.save()
        canvas.translate((covered.left - area.left).toFloat(), (covered.top - area.top).toFloat())
        canvas.clipRect(0f, 0f, covered.width.toFloat(), covered.height.toFloat())
        canvas.drawColor(colors.mapBackground)
        canvas.restore()
    }

    fun drawLabels(): Bitmap {
        val store = LabelStore(tiles.size.coerceAtLeast(1))
        val renderer = DatabaseRenderer(basemap, AndroidGraphicFactory.INSTANCE, null, store, false, true, null)
        for (tile in tiles) {
            val job = RendererJob(tile, basemap, theme, model, 1f, true, true)
            renderer.executeJob(job)
            if (!store.has(tile)) throw UndrawnTileException()
        }
        val origin = Point(area.left.toDouble(), area.top.toDouble())
        val image = Rectangle(origin.x, origin.y, origin.x + area.width, origin.y + area.height)
        // 超出圖片者會被裁切, 先移除, 使與它重疊的其他名稱得以留下.
        val whole = tiles.flatMap { store.getValue(it) }.filter { image.contains(it.getClashRect(Rotation.NULL_ROTATION)) }
        val layout = LabelLayout.of(whole, area.zoom, Rotation.NULL_ROTATION, null, area.tileSize)
        return createImage { canvas ->
            val context = AndroidGraphicFactory.createGraphicContext(canvas)
            val matrix = AndroidGraphicFactory.INSTANCE.createMatrix()
            for (item in layout.items) item.draw(context, origin, matrix, Rotation.NULL_ROTATION)
        }
    }

    private fun Rectangle.contains(other: Rectangle?): Boolean =
        other != null && other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom

    /** 失敗時釋放圖片. */
    private inline fun createImage(draw: (Canvas) -> Unit): Bitmap {
        val image = Bitmap.createBitmap(area.width, area.height, Bitmap.Config.ARGB_8888)
        var isDrawn = false
        try {
            draw(Canvas(image))
            isDrawn = true
        } finally {
            if (!isDrawn) image.recycle()
        }
        return image
    }
}
