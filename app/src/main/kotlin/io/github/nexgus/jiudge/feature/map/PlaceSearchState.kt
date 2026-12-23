package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.places.PlaceIndexState
import io.github.nexgus.jiudge.core.places.SearchResult
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** 結果清單的一列. */
internal sealed interface SearchRow {
    val picked: PickedPlace

    /** [settlement] 為鄰近的行政區, 尚未查得或沒有時為 null. */
    data class Coordinate(
        override val picked: PickedPlace.Typed,
        val settlement: String?,
    ) : SearchRow

    data class Named(
        override val picked: PickedPlace.Named,
    ) : SearchRow
}

/** 結果清單的內容. [note] 為清單末尾的說明, 沒有任何結果時為唯一的內容. */
internal data class SearchContent(
    val rows: List<SearchRow> = emptyList(),
    val note: String? = null,
)

/** 輸入 [query] 而得到 [result] 時的清單 (PES §4.5). */
internal fun searchContent(
    query: String,
    result: SearchResult,
    index: PlaceIndexState,
): SearchContent {
    val rows =
        result.coordinates.map { SearchRow.Coordinate(PickedPlace.Typed(it), settlement = null) } +
            result.places.map { SearchRow.Named(PickedPlace.Named(it)) }
    val note =
        when {
            query.isBlank() -> Messages.Search.EMPTY
            result.overflow -> Messages.Search.TOO_MANY
            rows.isNotEmpty() -> null
            index == PlaceIndexState.Ready -> Messages.Search.NO_RESULT
            index == PlaceIndexState.Failed -> Messages.Search.FAILED_COORDINATES_ONLY
            else -> Messages.Search.PREPARING_COORDINATES_ONLY
        }
    return SearchContent(rows, note)
}

/** 搜尋檢視的狀態. 關鍵字保留到行程結束 (PES 表 4-7). */
internal class PlaceSearchState(
    private val queries: MapQueries,
    private val index: Flow<PlaceIndexState>,
) {
    private val _query = MutableStateFlow("")
    private val _content = MutableStateFlow(SearchContent(note = Messages.Search.EMPTY))

    val query: StateFlow<String> = _query.asStateFlow()
    val content: StateFlow<SearchContent> = _content.asStateFlow()

    fun setQuery(text: String) {
        _query.value = text
    }

    /** 搜尋檢視顯示期間執行. 輸入或地點索引的狀態改變時, 取消前一次搜尋而重新搜尋. */
    suspend fun run() {
        // 建立的進度不影響結果.
        val stages = index.map { if (it is PlaceIndexState.Building) PlaceIndexState.Building(0) else it }.distinctUntilChanged()
        combine(_query, stages, ::Pair).collectLatest { (query, stage) ->
            val content = searchContent(query, queries.search(query), stage)
            _content.value = content
            addSettlements(content)
        }
    }

    private suspend fun addSettlements(content: SearchContent) {
        var rows = content.rows
        for ((position, row) in content.rows.withIndex()) {
            if (row !is SearchRow.Coordinate) continue
            val name = queries.settlement(row.picked.at) ?: continue
            rows = rows.toMutableList().also { it[position] = row.copy(settlement = name) }
            _content.value = content.copy(rows = rows)
        }
    }
}
