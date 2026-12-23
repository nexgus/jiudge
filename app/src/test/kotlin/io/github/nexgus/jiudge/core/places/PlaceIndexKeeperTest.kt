package io.github.nexgus.jiudge.core.places

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mapsforge.core.model.LatLong
import java.io.File
import java.util.Collections

class PlaceIndexKeeperTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val built = Collections.synchronizedList(mutableListOf<File>())
    private var map: File? = null
    private var build: suspend (File) -> List<Place> = { listOf(placeOf(it)) }
    private lateinit var index: File

    @Before
    fun setUp() {
        index = File(folder.root, "places.index")
        map = basemap("a.map", "a")
    }

    @After
    fun tearDown() = scope.cancel()

    private fun basemap(
        name: String,
        content: String,
    ) = File(folder.root, name).apply { writeText(content) }

    private fun placeOf(source: File) = Place(source.name, "summit", null, LatLong(23.0, 121.0), null)

    private fun keeper() =
        PlaceIndexKeeper(
            scope = scope,
            basemap = { map },
            indexFile = { index },
            build = { source, _ ->
                built += source
                build(source)
            },
            awaitStartup = {},
        )

    private fun PlaceIndexKeeper.check() = runBlocking { withTimeout(5_000) { ensureUpToDate().join() } }

    private fun PlaceIndexKeeper.names() = places()?.map { it.name }

    @Test
    fun `builds a missing index once and reuses the file in the next process`() {
        val first = keeper()
        first.check()
        first.check()
        assertEquals(PlaceIndexState.Ready, first.state.value)
        assertEquals(listOf("a.map"), first.names())

        val second = keeper()
        second.check()
        assertEquals(listOf("a.map"), second.names())
        assertEquals(1, built.size)
    }

    @Test
    fun `rebuilds when the basemap differs`() {
        val keeper = keeper()
        keeper.check()
        map = basemap("b.map", "bb")
        keeper.check()
        assertEquals(listOf("b.map"), keeper.names())
    }

    @Test
    fun `is idle without a basemap`() {
        map = null
        val keeper = keeper()
        keeper.check()
        assertEquals(PlaceIndexState.Idle, keeper.state.value)
        assertNull(keeper.places())
    }

    @Test
    fun `a failure is not retried for the same basemap`() {
        build = { error("broken") }
        val keeper = keeper()
        keeper.check()
        keeper.check()
        assertEquals(PlaceIndexState.Failed, keeper.state.value)
        assertNull(keeper.places())
        assertEquals(1, built.size)
    }

    @Test
    fun `calls during a build are ignored`() {
        val gate = CompletableDeferred<Unit>()
        build = {
            gate.await()
            listOf(placeOf(it))
        }
        val keeper = keeper()
        val job = keeper.ensureUpToDate()
        keeper.ensureUpToDate()
        gate.complete(Unit)
        runBlocking { withTimeout(5_000) { job.join() } }
        assertEquals(1, built.size)
        assertEquals(PlaceIndexState.Ready, keeper.state.value)
    }

    @Test
    fun `a replaced basemap cancels the scan and builds the new one`() {
        val scanning = CompletableDeferred<Unit>()
        build = {
            if (it.name == "a.map") {
                scanning.complete(Unit)
                CompletableDeferred<Unit>().await()
            }
            listOf(placeOf(it))
        }
        val keeper = keeper()
        keeper.ensureUpToDate()
        runBlocking { withTimeout(5_000) { scanning.await() } }
        map = basemap("b.map", "bb")
        keeper.basemapMayHaveChanged()
        keeper.check()
        assertEquals(listOf("b.map"), keeper.names())
        assertEquals(PlaceIndexState.Ready, keeper.state.value)
    }

    @Test
    fun `a manifest change before the first check does nothing`() {
        val keeper = keeper()
        keeper.basemapMayHaveChanged()
        assertEquals(PlaceIndexState.Idle, keeper.state.value)
        assertEquals(0, built.size)
    }
}
