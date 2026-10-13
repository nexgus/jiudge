package io.github.nexgus.jiudge.feature.search

import io.github.nexgus.jiudge.core.index.Place

/**
 * Pure substring search over the loaded place index. Matching is case-insensitive on the raw label
 * (RudyMap bakes the height into the name, e.g. "玉山, 3952m", so a bare "玉山" query still matches).
 *
 * Ordering favours the most likely target: names that *start* with the query come first (so "玉山"
 * ranks 玉山 above 南玉山), then higher elevations before lower ones with elevation-less entries last
 * (a hiker searching a common name usually wants the famous high peak), then alphabetical for
 * stability. Category does not affect ranking.
 */
object PlaceSearch {
    /** Max rows the dialog shows; a wider match set is capped with a "refine your query" hint. */
    const val MAX_RESULTS = 50

    fun search(
        places: List<Place>,
        query: String,
    ): List<Place> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val lower = q.lowercase()
        return places
            .filter { it.name.lowercase().contains(lower) }
            .sortedWith(
                compareByDescending<Place> { it.name.lowercase().startsWith(lower) }
                    .thenByDescending { it.eleMeters ?: Int.MIN_VALUE }
                    .thenBy { it.name },
            )
    }
}
