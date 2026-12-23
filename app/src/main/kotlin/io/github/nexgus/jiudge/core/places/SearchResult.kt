package io.github.nexgus.jiudge.core.places

import io.github.nexgus.jiudge.core.geo.CoordinateReading

/**
 * 一次地點搜尋的結果 (PES §4.5). [coordinates] 在畫面上列於 [places] 之前.
 *
 * @property overflow 符合的地點超過 [PlaceSearch.MAX_RESULTS] 個.
 */
data class SearchResult(
    val places: List<Place>,
    val coordinates: List<CoordinateReading>,
    val overflow: Boolean,
)
