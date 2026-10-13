package io.github.nexgus.jiudge.feature.map

import android.util.Log
import org.mapsforge.core.mapelements.MapElementContainer
import org.mapsforge.core.model.Tile
import org.mapsforge.map.layer.cache.TileCache
import org.mapsforge.map.layer.labels.TileBasedLabelStore
import org.mapsforge.map.layer.renderer.DatabaseRenderer
import org.mapsforge.map.layer.renderer.TileRendererLayer

/**
 * A label store that keeps every label the renderer produced for a tile, instead of the
 * collision-filtered subset mapsforge's [TileBasedLabelStore] stores. Collision filtering is left
 * entirely to [LabelOverlayView], which already runs it over the visible set and can therefore
 * pin a searched place's labels so a neighbour does not crowd them out - impossible when the
 * loser is discarded at store time, before the overlay ever sees it.
 */
class RawLabelStore(
    capacity: Int,
) : TileBasedLabelStore(capacity) {
    @Synchronized
    override fun storeMapItems(
        tile: Tile,
        mapItems: List<MapElementContainer>,
    ) {
        // The superclass bumps the version (private) and stores the filtered list; overwrite the
        // entry with the raw one afterwards so the version bump is kept.
        super.storeMapItems(tile, mapItems)
        put(tile, ArrayList(mapItems))
    }

    companion object {
        private const val TAG = "RawLabelStore"

        /**
         * Swaps [layer]'s label store for a [RawLabelStore]. mapsforge offers no injection point:
         * the store and the renderer holding it are private final fields, so both are replaced via
         * reflection. Must run before the layer is added to the map (before any render job). On
         * any failure the layer is left untouched and the map keeps mapsforge's default behaviour,
         * minus the pinning.
         */
        fun install(
            layer: TileRendererLayer,
            tileCache: TileCache,
        ) {
            runCatching {
                val store = RawLabelStore(tileCache.capacityFirstLevel)
                val layerField = TileRendererLayer::class.java.getDeclaredField("tileBasedLabelStore")
                val rendererField = TileRendererLayer::class.java.getDeclaredField("databaseRenderer")
                val storeField = DatabaseRenderer::class.java.getDeclaredField("labelStore")
                layerField.isAccessible = true
                rendererField.isAccessible = true
                storeField.isAccessible = true
                val renderer = rendererField.get(layer) ?: error("no databaseRenderer")
                layerField.set(layer, store)
                storeField.set(renderer, store)
            }.onFailure { Log.w(TAG, "cannot install raw label store, label pinning disabled", it) }
        }
    }
}
