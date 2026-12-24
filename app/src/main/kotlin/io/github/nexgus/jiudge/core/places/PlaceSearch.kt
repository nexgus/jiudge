package io.github.nexgus.jiudge.core.places

import io.github.nexgus.jiudge.core.geo.CoordinateFormat
import org.mapsforge.core.model.BoundingBox
import java.util.Locale

/** 地點搜尋的比對, 排序與筆數上限 (PES §4.5, PIS §5.5). */
object PlaceSearch {
    const val MAX_RESULTS = 50

    /**
     * 地點索引未就緒時只回傳座標的解讀. [coverage] 為底圖的範圍.
     */
    fun search(
        query: String,
        coverage: BoundingBox,
    ): SearchResult = searchIn(query, PlaceIndex.places(), coverage)

    internal fun searchIn(
        query: String,
        places: List<Place>?,
        coverage: BoundingBox,
    ): SearchResult {
        val text = query.trim()
        if (text.isEmpty()) return SearchResult(emptyList(), emptyList(), false)
        val coordinates = CoordinateFormat.parse(text, coverage)
        val needle = text.lowercase(Locale.ROOT)
        val matched =
            places
                .orEmpty()
                .mapNotNull { place ->
                    val index = place.name.lowercase(Locale.ROOT).indexOf(needle)
                    if (index < 0) null else Match(place, index == 0)
                }.sortedWith(order)
        return SearchResult(matched.take(MAX_RESULTS).map { it.place }, coordinates, matched.size > MAX_RESULTS)
    }

    private class Match(
        val place: Place,
        val prefix: Boolean,
    )

    private val order =
        compareByDescending<Match> { it.prefix }
            .thenByDescending { it.place.elevationM ?: Int.MIN_VALUE }
            .thenComparator { a, b -> compareCodePoints(a.place.name, b.place.name) }

    // String.compareTo 比較 UTF-16 單元, 擴充漢字會排在部分全形字元之前, 與碼位順序不同.
    private fun compareCodePoints(
        a: String,
        b: String,
    ): Int {
        var i = 0
        while (i < a.length && i < b.length) {
            val x = a.codePointAt(i)
            val y = b.codePointAt(i)
            if (x != y) return x.compareTo(y)
            i += Character.charCount(x)
        }
        return a.length.compareTo(b.length)
    }
}
