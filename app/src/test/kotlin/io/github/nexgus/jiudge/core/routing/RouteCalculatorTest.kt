package io.github.nexgus.jiudge.core.routing

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.MapDataHealth
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.put
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mapsforge.core.model.LatLong
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class RouteCalculatorTest {
    @get:Rule
    val storage = StorageRule()

    private val a = LatLong(25.1700, 121.5100)
    private val b = LatLong(25.1800, 121.5200)

    /** 約在 [LatLong] 北方 [meters] 公尺處. */
    private fun LatLong.north(meters: Double) = LatLong(latitude + meters / 110_760.0, longitude)

    private class Call(
        val from: LatLong,
        val to: LatLong,
        val profile: String,
        val segmentDir: File,
    )

    private class FakeRun(
        override val points: List<LatLong>,
        override val errorMessage: String? = null,
        val block: Boolean = false,
    ) : RoutingRun {
        val started = CountDownLatch(1)
        private val stop = CountDownLatch(1)

        @Volatile
        override var terminated = false

        @Volatile
        var finished = false

        override fun run(timeLimitMs: Long) {
            started.countDown()
            if (block) check(stop.await(5, TimeUnit.SECONDS)) { "not terminated" }
            finished = true
        }

        override fun terminate() {
            terminated = true
            stop.countDown()
        }
    }

    private val calls = mutableListOf<Call>()
    private var reply: (Call) -> FakeRun = { FakeRun(listOf(it.from, it.to)) }
    private var tough: (LatLong) -> Boolean = { false }

    private fun calculator(timeLimitMs: Long = 60_000L) =
        RouteCalculator(
            { from, to, profile, segmentDir ->
                val call = Call(from, to, profile.name, segmentDir)
                calls += call
                reply(call)
            },
            { tough(it) },
            {},
            timeLimitMs,
        )

    @Before
    fun installRouting() {
        val dir = File(storage.app, "mapdata/routing-1")
        dir.put("segments4/E120_N25.rd5", "segment")
        dir.put("profiles2/lookups.dat", "lookups")
        MapDataManifest.commitItem(
            ManifestItem(
                id = MapDataManifest.ROUTING,
                dir = "mapdata/routing-1",
                files = listOf(ManifestFile("segments4/E120_N25.rd5", 7), ManifestFile("profiles2/lookups.dat", 7)),
                sources = emptyList(),
            ),
        )
        for (name in listOf("hiking-mountain.brf", "hiking-mountain-tough.brf")) {
            AppPaths.routingProfiles.put(name)
        }
    }

    private fun failed(result: RouteResult) = (result as RouteResult.Failed).error

    private fun success(result: RouteResult) = result as RouteResult.Success

    @Test
    fun `snap computes towards 1 m east and returns the first point`() =
        runBlocking {
            val on = a.north(10.0)
            reply = { FakeRun(listOf(on, on.north(1.0))) }

            val result = success(calculator().snap(a, 20.0))

            assertEquals(on, result.snappedTo)
            assertEquals(listOf(on), result.points)
            val call = calls.single()
            assertEquals(a, call.from)
            assertEquals(a.latitude, call.to.latitude, 0.0)
            assertTrue(call.to.longitude > a.longitude)
            assertEquals(1.0, GeoMath.distance(call.from, call.to), 0.01)
            assertEquals("hiking-mountain.brf", call.profile)
            assertEquals(File(storage.app, "mapdata/routing-1/segments4"), call.segmentDir)
            assertEquals("lookups", File(AppPaths.routingProfiles, "lookups.dat").readText())
        }

    @Test
    fun `snap farther than the limit is no road nearby`() =
        runBlocking {
            reply = { FakeRun(listOf(a.north(30.0))) }

            assertEquals(ErrorCode.NO_ROAD_NEARBY, failed(calculator().snap(a, 29.0)))
            assertEquals(a.north(30.0), success(calculator().snap(a, 31.0)).snappedTo)
        }

    @Test
    fun `either end of a new leg moving past the limit is no road nearby`() =
        runBlocking {
            for (moved in listOf(listOf(a.north(50.0), b), listOf(a, b.north(50.0)))) {
                reply = { FakeRun(moved) }

                assertEquals(ErrorCode.NO_ROAD_NEARBY, failed(calculator().route(a, b, 40.0)))
                assertEquals(moved, success(calculator().route(a, b, 60.0)).points)
                assertEquals(moved, success(calculator().route(a, b, null)).points)
            }
        }

    @Test
    fun `a leg collapsed to one point still has two points`() =
        runBlocking {
            reply = { FakeRun(listOf(a)) }

            assertEquals(listOf(a, a), success(calculator().route(a, a, null)).points)
        }

    @Test
    fun `the tough profile is used when either end is on a tough path`() =
        runBlocking {
            for (end in listOf(a, b)) {
                calls.clear()
                tough = { it == end }
                calculator().route(a, b, null)
                assertEquals(listOf("hiking-mountain-tough.brf"), calls.map { it.profile })
            }
            calls.clear()
            tough = { false }
            calculator().route(a, b, 1_000.0)
            assertEquals(listOf("hiking-mountain.brf"), calls.map { it.profile })
        }

    @Test
    fun `a new point that lands on a tough path is computed again with the tough profile`() =
        runBlocking {
            val landed = b.north(80.0)
            tough = { it == landed }
            reply = { FakeRun(listOf(a, landed)) }

            calculator().route(a, b, 100.0)

            assertEquals(listOf("hiking-mountain.brf", "hiking-mountain-tough.brf"), calls.map { it.profile })
        }

    @Test
    fun `cancelling the caller terminates the computation before returning`() =
        runBlocking {
            val run = FakeRun(emptyList(), "operation killed", block = true)
            reply = { run }
            val calculator = calculator()
            val job = launch(Dispatchers.Default) { calculator.route(a, b, null) }
            assertTrue(run.started.await(5, TimeUnit.SECONDS))

            job.cancelAndJoin()

            assertTrue(run.terminated)
            assertTrue(run.finished)
        }

    @Test
    fun `a new call cancels the previous one`() =
        runBlocking {
            val first = FakeRun(emptyList(), "operation killed", block = true)
            reply = { if (it.from == a) first else FakeRun(listOf(b, a)) }
            val calculator = calculator()
            val previous =
                async(Dispatchers.Default) {
                    try {
                        calculator.route(a, b, null)
                        false
                    } catch (_: CancellationException) {
                        true
                    }
                }
            assertTrue(first.started.await(5, TimeUnit.SECONDS))

            val next = calculator.route(b, a, null)

            assertEquals(listOf(b, a), success(next).points)
            assertTrue(first.terminated)
            assertTrue(previous.await())
        }

    @Test
    fun `an engine error at the time limit is a timeout`() =
        runBlocking {
            reply = { FakeRun(emptyList(), "re-tracking timeout") }

            assertEquals(ErrorCode.ROUTE_TIMEOUT, failed(calculator(timeLimitMs = 0).route(a, b, null)))
            assertEquals(ErrorCode.ROUTE_NOT_FOUND, failed(calculator().route(a, b, null)))
        }

    @Test
    fun `engine messages map to error codes`() {
        val segments = setOf("E120_N25.rd5")

        fun of(
            message: String?,
            hasTrack: Boolean = false,
        ) = failureOf(message, hasTrack, 10, 60_000, segments)

        assertEquals(null, of(null, hasTrack = true))
        assertEquals(ErrorCode.ROUTE_NOT_FOUND, of(null))
        assertEquals(ErrorCode.ROUTE_NOT_FOUND, of("target island detected for section 0"))
        assertEquals(ErrorCode.NO_ROAD_NEARBY, of("to-position not mapped in existing datafile"))
        // 澎湖不在已安裝的路網資料範圍內, 不可當成資料損毀.
        assertEquals(ErrorCode.NO_ROAD_NEARBY, of("datafile E115_N20.rd5 not found"))
        val unreadable =
            listOf(
                "datafile E120_N25.rd5 not found",
                "segment directory /x does not exist",
                "error reading datafile E120_N25: x",
                "file of size 3000000 too short, should be 12716284",
                "top index checksum error",
                "sub index checksum error",
                "checkum error",
                "old, unsupported data-format",
                "lookup version mismatch (old rd5?) lookups.dat=11 E120_N25.rd5=10",
            )
        for (message in unreadable) assertEquals(message, ErrorCode.ROUTING_UNREADABLE, of(message))
    }

    @Test
    fun `missing or short data files are unreadable and recorded`() =
        runBlocking {
            File(storage.app, "mapdata/routing-1/segments4/E120_N25.rd5").writeText("cut")

            assertEquals(ErrorCode.ROUTING_UNREADABLE, failed(calculator().route(a, b, null)))
            assertEquals(setOf(MapDataManifest.ROUTING), MapDataHealth.unreadableItems())
            assertTrue(calls.isEmpty())
        }

    @Test
    fun `a failure to set up the engine is unreadable and recorded`() =
        runBlocking {
            reply = { throw IllegalStateException("lookup table") }

            assertEquals(ErrorCode.ROUTING_UNREADABLE, failed(calculator().snap(a, 10.0)))
            assertEquals(setOf(MapDataManifest.ROUTING), MapDataHealth.unreadableItems())
        }

    @Test
    fun `a missing profile is not recorded against the routing data`() =
        runBlocking {
            File(AppPaths.routingProfiles, "hiking-mountain.brf").delete()

            assertEquals(ErrorCode.ROUTING_UNREADABLE, failed(calculator().route(a, b, null)))
            assertTrue(MapDataHealth.unreadableItems().isEmpty())
        }
}
