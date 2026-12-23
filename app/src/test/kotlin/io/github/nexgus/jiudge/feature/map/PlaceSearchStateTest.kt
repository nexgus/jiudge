package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.geo.CoordFormat
import io.github.nexgus.jiudge.core.geo.CoordinateReading
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.places.PlaceIndexState
import io.github.nexgus.jiudge.core.places.SearchResult
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mapsforge.core.model.LatLong

class PlaceSearchStateTest {
    private val at = LatLong(24.0, 121.0)
    private val place = Place("玉山主峰", "summit", 3952, at, "信義鄉")
    private val reading = CoordinateReading(at, CoordFormat.DECIMAL, null)
    private val nothing = SearchResult(emptyList(), emptyList(), false)

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val searched = mutableListOf<String>()
    private val slow = CompletableDeferred<SearchResult>()
    private val town = CompletableDeferred<String?>()
    private val queries =
        object : MapQueries {
            override suspend fun ascent(parts: List<List<LatLong>>): Double? = null

            override suspend fun canReadElevation(parts: List<List<LatLong>>) = false

            override suspend fun elevation(at: LatLong): Float? = null

            override suspend fun settlement(at: LatLong): String? = town.await()

            override suspend fun search(query: String): SearchResult {
                searched += query
                return when (query) {
                    "玉山" -> SearchResult(listOf(place), emptyList(), false)
                    "24, 121" -> SearchResult(emptyList(), listOf(reading), false)
                    "慢" -> slow.await()
                    else -> nothing
                }
            }

            override suspend fun identify(
                at: LatLong,
                zoom: Int,
            ) = Result.success(emptyList<SymbolCandidate>())
        }
    private val index = MutableStateFlow<PlaceIndexState>(PlaceIndexState.Ready)
    private val state = PlaceSearchState(queries, index)

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun notes() {
        assertEquals(Messages.Search.EMPTY, searchContent(" ", nothing, PlaceIndexState.Failed).note)
        assertEquals(Messages.Search.NO_RESULT, searchContent("a", nothing, PlaceIndexState.Ready).note)
        assertEquals(Messages.Search.PREPARING_COORDINATES_ONLY, searchContent("a", nothing, PlaceIndexState.Idle).note)
        assertEquals(Messages.Search.PREPARING_COORDINATES_ONLY, searchContent("a", nothing, PlaceIndexState.Building(3)).note)
        assertEquals(Messages.Search.FAILED_COORDINATES_ONLY, searchContent("a", nothing, PlaceIndexState.Failed).note)
        val many = SearchResult(listOf(place), emptyList(), true)
        assertEquals(Messages.Search.TOO_MANY, searchContent("a", many, PlaceIndexState.Ready).note)
        assertNull(searchContent("a", many.copy(overflow = false), PlaceIndexState.Ready).note)
    }

    @Test
    fun coordinatesComeBeforePlaces() {
        val rows = searchContent("a", SearchResult(listOf(place), listOf(reading), false), PlaceIndexState.Ready).rows
        assertEquals(listOf(PickedPlace.Typed(reading), PickedPlace.Named(place)), rows.map { it.picked })
    }

    @Test
    fun newQueryCancelsPreviousSearch() {
        scope.launch { state.run() }
        state.setQuery("慢")
        state.setQuery("玉山")
        slow.complete(nothing)
        assertEquals(listOf(SearchRow.Named(PickedPlace.Named(place))), state.content.value.rows)
    }

    @Test
    fun settlementIsAddedLater() {
        scope.launch { state.run() }
        state.setQuery("24, 121")
        assertEquals(listOf(SearchRow.Coordinate(PickedPlace.Typed(reading), null)), state.content.value.rows)
        town.complete("信義鄉")
        assertEquals(listOf(SearchRow.Coordinate(PickedPlace.Typed(reading), "信義鄉")), state.content.value.rows)
    }

    /** 建立的進度改變時不重新搜尋, 完成時才重新搜尋. */
    @Test
    fun searchesAgainWhenIndexIsReady() {
        index.value = PlaceIndexState.Building(1)
        scope.launch { state.run() }
        state.setQuery("無")
        index.value = PlaceIndexState.Building(2)
        assertEquals(listOf("", "無"), searched)
        assertEquals(Messages.Search.PREPARING_COORDINATES_ONLY, state.content.value.note)
        index.value = PlaceIndexState.Ready
        assertEquals(listOf("", "無", "無"), searched)
        assertEquals(Messages.Search.NO_RESULT, state.content.value.note)
    }

    @Test
    fun queryIsKeptWhenReopened() {
        val first = scope.launch { state.run() }
        state.setQuery("玉山")
        first.cancel()
        scope.launch { state.run() }
        assertEquals("玉山", state.query.value)
        assertEquals(1, state.content.value.rows.size)
    }
}
