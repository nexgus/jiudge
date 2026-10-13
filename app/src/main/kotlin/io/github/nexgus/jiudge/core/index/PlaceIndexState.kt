package io.github.nexgus.jiudge.core.index

/**
 * Observable state of the on-device place-index build. The map is usable regardless of this state -
 * only the place-name search depends on the index - so the UI surfaces it as a small
 * non-blocking banner, never a gate.
 */
sealed interface PlaceIndexState {
    /** No build needed or none attempted yet (e.g. map data not installed). */
    data object Idle : PlaceIndexState

    /** The index is present and matches the installed basemap; search can use it. */
    data object Ready : PlaceIndexState

    /** A build is in progress; [fraction] is 0..1 over the tiles scanned. */
    data class Building(
        val fraction: Float,
    ) : PlaceIndexState

    /** The build failed; it will be retried on the next launch. */
    data object Failed : PlaceIndexState
}
