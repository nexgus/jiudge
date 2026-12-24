package io.github.nexgus.jiudge.core.map

import android.content.Context
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.android.util.AndroidUtil
import org.mapsforge.map.layer.cache.TileCache
import org.mapsforge.map.layer.hills.DemFolderFS
import org.mapsforge.map.layer.hills.HillsRenderConfig
import org.mapsforge.map.layer.hills.MemoryCachingHgtReaderTileSource
import org.mapsforge.map.model.Model
import org.mapsforge.map.reader.header.MapFileException
import org.mapsforge.map.rendertheme.ExternalRenderTheme
import org.mapsforge.map.rendertheme.XmlRenderTheme
import org.mapsforge.map.rendertheme.rule.RenderThemeFuture
import java.io.File
import java.io.FileNotFoundException
import java.util.concurrent.ExecutionException
import java.util.concurrent.atomic.AtomicInteger

/** [item] 無法開啟或解析. */
internal class UnreadableMapException(
    val item: String,
    cause: Throwable?,
) : Exception(cause)

/**
 * 開啟 [InstalledMap] 的檔案並建立地圖檢視的圖層. 失敗時拋出 [UnreadableMapException]. 不可在主執行緒使用.
 *
 * [projection] 為地圖檢視目前的位置, 可能由任何執行緒呼叫.
 */
internal class MapTileFiles(
    private val context: Context,
    private val model: Model,
    private val projection: () -> MapProjection,
) {
    /**
     * [onBasemapUnreadable] 於之後讀取底圖失敗時呼叫, 可能呼叫多次. [onDrawn] 於畫面內的圖磚第一次全部繪出時呼叫一次.
     * 兩者皆可能由任何執行緒呼叫.
     */
    fun openBase(
        installed: InstalledMap,
        onBasemapUnreadable: () -> Unit,
        onDrawn: () -> Unit,
    ): MapTileLayer {
        val theme = compile(themeFile(installed).let(::externalTheme))
        val basemap = openBasemap(installed, theme, onBasemapUnreadable)
        val cache = createCache()
        // 沒有高程資料時, 地圖仍可顯示, 只是沒有地形陰影.
        val hills =
            installed.dem?.let {
                val source = MemoryCachingHgtReaderTileSource(DemFolderFS(it), ParallelShading(), AndroidGraphicFactory.INSTANCE)
                HillsRenderConfig(source).indexOnThread()
            }
        return MapTileLayer(
            basemap = basemap,
            theme = theme,
            cache = cache,
            position = model.mapViewPosition,
            projection = projection,
            isTransparent = false,
            labels = LabelStore(cache.capacityFirstLevel),
            hills = hills,
            onDrawn = onDrawn,
        )
    }

    fun markingTheme(installed: InstalledMap): XmlRenderTheme =
        MarkingTheme.from(themeFile(installed)).getOrElse { throw UnreadableMapException(MapDataManifest.THEME, it) }

    fun openMarkings(
        installed: InstalledMap,
        markings: XmlRenderTheme,
        onBasemapUnreadable: () -> Unit,
    ): MarkingLayer {
        val theme = compile(markings)
        return MarkingLayer(openBasemap(installed, theme, onBasemapUnreadable), theme, createCache(), model.mapViewPosition, projection)
    }

    private fun themeFile(installed: InstalledMap): File = installed.theme ?: throw UnreadableMapException(MapDataManifest.THEME, null)

    private fun externalTheme(file: File): XmlRenderTheme =
        try {
            ExternalRenderTheme(file, ThemeStyle)
        } catch (e: FileNotFoundException) {
            throw UnreadableMapException(MapDataManifest.THEME, e)
        }

    // 先完成解析. 交由圖層在背景解析時, 失敗只使每個圖磚反覆重試.
    private fun compile(theme: XmlRenderTheme): RenderThemeFuture =
        RenderThemeFuture(AndroidGraphicFactory.INSTANCE, theme, model.displayModel).apply {
            run()
            try {
                get()
            } catch (e: ExecutionException) {
                throw UnreadableMapException(MapDataManifest.THEME, e)
            }
        }

    /** 失敗時一併釋放 [theme]. */
    private fun openBasemap(
        installed: InstalledMap,
        theme: RenderThemeFuture,
        onUnreadable: () -> Unit,
    ): OpenBasemap =
        try {
            OpenBasemap(installed.basemap ?: throw MapFileException("no basemap"), onUnreadable)
        } catch (e: MapFileException) {
            theme.decrementRefCount()
            throw UnreadableMapException(MapDataManifest.BASEMAP, e)
        }

    /** 每次皆為新的快取, 因為圖磚只以座標識別, 沿用時會顯示前一版的圖磚. */
    private fun createCache(): TileCache =
        AndroidUtil.createTileCache(
            context,
            cacheRoot(context),
            "tiles-${cacheCount.incrementAndGet()}",
            model.displayModel.tileSize,
            SCREEN_RATIO,
            model.frameBufferModel.overdrawFactor,
            false,
        )

    private companion object {
        /** 使斜角的角落仍在快取中 (PIS §5.10, AD-2). */
        const val SCREEN_RATIO = 2.0f

        val cacheCount = AtomicInteger()
        var root: File? = null

        /** 圖磚快取的位置. 每個行程第一次使用時刪除先前的行程異常終止而留下的圖磚. */
        @Synchronized
        fun cacheRoot(context: Context): File =
            root ?: File(context.cacheDir, "map-tiles").also {
                it.deleteRecursively()
                it.mkdirs()
                root = it
            }
    }
}
