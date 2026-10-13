package io.github.nexgus.jiudge.core.index

import io.github.nexgus.jiudge.feature.map.RudyMapView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Process-wide entry point for the place-position index that backs place-name search.
 *
 * Lifecycle: on every launch [ensureUpToDate] compares the stored index's stamp against the live
 * basemap. Missing, stale (map re-installed/updated), or corrupt -> rebuild via [PlaceIndexBuilder];
 * matching -> nothing to do. The rebuild runs off the main thread and publishes progress through
 * [state] so the UI can show a non-blocking "building" banner without gating the usable map.
 */
object PlaceIndex {
    private val _state = MutableStateFlow<PlaceIndexState>(PlaceIndexState.Idle)
    val state: StateFlow<PlaceIndexState> = _state.asStateFlow()

    /**
     * Ensures the index matches the installed basemap, building it if needed. Call from a background
     * coroutine ([kotlinx.coroutines.Dispatchers.IO]); it performs blocking file/scan work directly.
     * Safe to call when no map is installed yet (it simply returns [PlaceIndexState.Idle]).
     */
    fun ensureUpToDate(mapDir: File) {
        val basemap = File(mapDir, RudyMapView.BASEMAP_NAME)
        if (!basemap.isFile) {
            _state.value = PlaceIndexState.Idle
            return
        }
        val current = PlaceIndexStore.stampOf(basemap)
        if (PlaceIndexStore.readStamp(mapDir) == current) {
            _state.value = PlaceIndexState.Ready
            return
        }
        _state.value = PlaceIndexState.Building(0f)
        try {
            val places =
                PlaceIndexBuilder.build(basemap) { done, total ->
                    _state.value = PlaceIndexState.Building(done.toFloat() / total)
                }
            PlaceIndexStore.write(mapDir, current, places)
            _state.value = PlaceIndexState.Ready
        } catch (e: Exception) {
            _state.value = PlaceIndexState.Failed
        }
    }

    /**
     * Loads the persisted places for search, or null when the index is absent/unbuilt. Does not
     * trigger a build - callers use this only once [state] is [PlaceIndexState.Ready].
     */
    fun load(mapDir: File): List<Place>? = PlaceIndexStore.readAll(mapDir)
}
