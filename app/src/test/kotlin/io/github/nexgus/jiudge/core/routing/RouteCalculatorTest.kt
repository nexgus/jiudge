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
        points: List<LatLong>,
        override val errorMessage: String? = null,
        val block: Boolean = false,
        val takesMs: Long = 0,
        tough: List<Boolean> = List((points.size - 1).coerceAtLeast(0)) { false },
    ) : RoutingRun {
        override val line = if (points.isEmpty()) null else RoadLine(points, tough)
        val started = CountDownLatch(1)
        private val stop = CountDownLatch(1)

        @Volatile
        override var terminated = false

        @Volatile
        var finished = false

        var givenMs = 0L
            private set

        override fun run(timeLimitMs: Long) {
            givenMs = timeLimitMs
            started.countDown()
            Thread.sleep(takesMs)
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

    private fun calculator(timeLimitMs: Long = 60_000L) =
        RouteCalculator(
            { from, to, profile, segmentDir ->
                val call = Call(from, to, profile.name, segmentDir)
                calls += call
                reply(call)
            },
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
        for (name in listOf(AVOID, ALL)) {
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
            assertEquals(ALL, call.profile)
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

    // 以下各測試的點由南到北為 a, p1, p2, p3, end, 彼此相距 1 km. 不經過艱難路線時向東繞行.
    private val p1 = a.north(1_000.0)
    private val p2 = a.north(2_000.0)
    private val p3 = a.north(3_000.0)
    private val end = a.north(4_000.0)
    private val aside = LatLong(p2.latitude, p2.longitude + 0.01)
    private val whole = listOf(a, p1, p2, p3, end)

    /** [tough] 為 [whole] 相鄰兩點之間是否為艱難路線, [roadside] 為附近另有一般步道的端點, [around] 為繞行的計算. */
    private fun network(
        vararg tough: Boolean,
        roadside: Set<LatLong> = emptySet(),
        around: (Call) -> FakeRun = { FakeRun(listOf(it.from, aside, it.to)) },
    ) {
        reply = { call ->
            when {
                call.profile == ALL -> FakeRun(whole, tough = tough.toList())
                GeoMath.distance(call.from, call.to) > 2.0 -> around(call)
                else -> FakeRun(listOf(call.from.north(if (call.from in roadside) 3.0 else 100.0)))
            }
        }
    }

    private suspend fun routed() = success(calculator().route(a, end, null)).points

    @Test
    fun `a leg without tough parts is computed once`() =
        runBlocking {
            network(false, false, false, false)

            assertEquals(whole, routed())
            assertEquals(listOf(ALL), calls.map { it.profile })
        }

    @Test
    fun `a tough path no point was placed on is avoided`() =
        runBlocking {
            network(false, true, true, false)

            assertEquals(listOf(a, aside, end), routed())
            assertEquals(listOf(ALL, AVOID), calls.map { it.profile })
        }

    @Test
    fun `the tough path connected to a point placed on it is kept`() =
        runBlocking {
            network(true, true, false, false)
            assertEquals(whole, routed())
            network(false, false, true, true)
            assertEquals(whole, routed())
            network(true, false, false, true)
            assertEquals(whole, routed())
            network(true, true, true, true)
            assertEquals(whole, routed())
        }

    @Test
    fun `another tough path beyond the one a point was placed on is avoided`() =
        runBlocking {
            network(true, false, true, false)
            assertEquals(listOf(a, p1, aside, end), routed())
            network(false, true, false, true)
            assertEquals(listOf(a, aside, p3, end), routed())
        }

    @Test
    fun `a point beside an ordinary way is not placed on the tough path`() =
        runBlocking {
            network(true, true, false, false, roadside = setOf(a))
            assertEquals(listOf(a, aside, end), routed())
            network(true, true, true, true, roadside = setOf(a, end))
            assertEquals(listOf(a, aside, end), routed())
            // 另一端加在同一段艱難路線上.
            network(true, true, true, true, roadside = setOf(a))
            assertEquals(whole, routed())
        }

    @Test
    fun `a leg that needs a tough path fails instead of using it`() =
        runBlocking {
            val none =
                listOf<(Call) -> FakeRun>(
                    { FakeRun(emptyList(), "target island detected for section 0") },
                    { FakeRun(emptyList(), "to-position not mapped in existing datafile") },
                    // 附近沒有相通的路時, 端點移到遠處的路.
                    { FakeRun(listOf(it.from, aside)) },
                )
            for (around in none) {
                network(false, true, true, false, around = around)
                assertEquals(ErrorCode.ROUTE_TOUGH_ONLY, failed(calculator().route(a, end, null)))
            }
        }

    @Test
    fun `a new point too far from any way is reported before the tough path`() =
        runBlocking {
            network(false, true, true, false, around = { FakeRun(emptyList()) })

            assertEquals(ErrorCode.NO_ROAD_NEARBY, failed(calculator().route(a, end.north(50.0), 40.0)))
        }

    @Test
    fun `tags of tough paths match the map theme`() {
        val tough =
            listOf("bad", "horrible", "no").map { "trail_visibility=$it" } +
                listOf("demanding_alpine_hiking", "difficult_alpine_hiking").map { "sac_scale=$it" }
        for (tag in tough) assertTrue(tag, isTough("highway=path $tag surface=ground"))
        for (tags in listOf("", "highway=path", "highway=path trail_visibility=intermediate sac_scale=alpine_hiking")) {
            assertEquals(tags, false, isTough(tags))
        }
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
            reply = { FakeRun(emptyList(), "re-tracking timeout", takesMs = 60) }

            assertEquals(ErrorCode.ROUTE_TIMEOUT, failed(calculator(timeLimitMs = 50).route(a, b, null)))
            assertEquals(ErrorCode.ROUTE_NOT_FOUND, failed(calculator().route(a, b, null)))
        }

    @Test
    fun `the computations of a leg share the time limit`() =
        runBlocking {
            val runs = mutableListOf<FakeRun>()
            reply = { call ->
                val points = if (call.profile == ALL) whole else listOf(call.from, aside, call.to)
                FakeRun(points, tough = points.drop(1).map { call.profile == ALL && it == p2 }, takesMs = 100).also { runs += it }
            }

            success(calculator().route(a, end, null))
            assertEquals(2, runs.size)
            assertTrue(runs[1].givenMs <= runs[0].givenMs - 50)

            runs.clear()
            assertEquals(ErrorCode.ROUTE_TIMEOUT, failed(calculator(timeLimitMs = 90).route(a, end, null)))
            assertEquals("沒有剩餘時間時不再計算", 1, runs.count { it.finished })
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
            File(AppPaths.routingProfiles, ALL).delete()

            assertEquals(ErrorCode.ROUTING_UNREADABLE, failed(calculator().route(a, b, null)))
            assertTrue(MapDataHealth.unreadableItems().isEmpty())
        }

    private companion object {
        const val AVOID = "hiking-mountain.brf"
        const val ALL = "hiking-mountain-tough.brf"
    }
}
