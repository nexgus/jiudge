package io.github.nexgus.jiudge.core.elevation

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.mapsforge.core.model.LatLong

class TraceStatsCalculatorTest {
    @Test
    fun `climb counts once the change from the base reaches 10 m`() {
        // 取樣點的海拔依序為 100, 109, 111, 105, 100, 100. 100 至 111 計入爬升, 111 至 100 計入下降, 其餘不足 10 m.
        val stats = plan(terrain(0 to 100, 30 to 109, 60 to 111, 90 to 105, 120 to 100, 150 to 100), north(0, 150))

        assertEquals(11.0, stats.ascentM!!, 0.01)
        assertEquals(60.0, stats.uphillM!!, 0.01)
        assertEquals(11.0, stats.descentM!!, 0.01)
        assertEquals(60.0, stats.downhillM!!, 0.01)
        assertEquals(111f, stats.maxElevationM!!, 0.01f)
        assertEquals(100f, stats.minElevationM!!, 0.01f)
        assertEquals(150.0, stats.distanceM, 0.01)
        assertNull(stats.time)
    }

    @Test
    fun `undulation below 10 m is not counted`() {
        val stats = plan(terrain(0 to 100, 60 to 109, 120 to 100, 180 to 109, 240 to 100), north(0, 240))

        assertEquals(0.0, stats.ascentM!!, 0.0)
        assertEquals(0.0, stats.descentM!!, 0.0)
        assertEquals(0.0, stats.uphillM!!, 0.0)
        assertEquals(0.0, stats.downhillM!!, 0.0)
    }

    @Test
    fun `gap between parts is neither distance nor climb`() {
        val stats = plan(terrain(0 to 100, 1000 to 1100), north(0, 60), north(500, 560))

        assertEquals(120.0, stats.distanceM, 0.01)
        assertEquals(120.0, stats.ascentM!!, 0.1)
        assertEquals(listOf(3), stats.profile.breaks)
        assertEquals(listOf(0, 30, 60, 60, 90, 120), stats.profile.samples.map { Math.round(it.distanceM).toInt() })
        assertEquals(0.0, GeoMath.distance(north(500.0), stats.profile.samples[3].at), 0.01)
    }

    @Test
    fun `samples without elevation take no part in the climb`() {
        val stats = plan(terrain(0 to 100, 300 to 400).except(20.0..200.0, Elevation.OutOfCoverage), north(0, 300))

        assertEquals(300.0, stats.ascentM!!, 0.1)
        assertEquals(300.0, stats.uphillM!!, 0.01)
        assertNull(stats.profile.samples[2].elevationM)
        assertNull(stats.profile.samples[2].slopeDeg)
    }

    @Test
    fun `base is the first sample with an elevation`() {
        val stats = plan(terrain(0 to 0, 90 to 90).except(-1.0..20.0, Elevation.OutOfCoverage), north(0, 90))

        assertEquals(60.0, stats.ascentM!!, 0.1)
        assertEquals(60.0, stats.uphillM!!, 0.01)
    }

    @Test
    fun `items based on elevation are null when nothing is readable`() {
        val stats = plan({ _, _ -> Elevation.Unreadable }, north(0, 90))

        assertEquals(90.0, stats.distanceM, 0.01)
        assertEquals(
            List(6) { null },
            listOf(stats.ascentM, stats.descentM, stats.uphillM, stats.downhillM, stats.maxElevationM, stats.minElevationM),
        )
        assertEquals(4, stats.profile.samples.size)
        assertEquals(
            listOf(null),
            stats.profile.samples
                .map { it.elevationM }
                .distinct(),
        )
    }

    @Test
    fun `route outside the coverage has no elevation but a climb of zero`() {
        val stats = plan({ _, _ -> Elevation.OutOfCoverage }, north(0, 90))

        assertEquals(0.0, stats.ascentM!!, 0.0)
        assertNull(stats.maxElevationM)
    }

    @Test
    fun `time and speed of a paused recording`() {
        // 第一段 60 s 走 60 m, 停留 100 s 移動 10 m, 之後 20 s 才暫停. 休息 1000 s 後的第二段 30 s 走 60 m.
        val stats =
            track(
                parts = listOf(north(0, 60, 70), north(70, 130)),
                seconds = listOf(listOf(0, 60, 160), listOf(1180, 1210)),
                ends = listOf(180, null),
            )
        val time = stats.time!!

        assertEquals(0L, time.startedAt)
        assertEquals(1_210_000L, time.endedAt)
        assertEquals(210_000L, time.totalMs)
        assertEquals(90_000L, time.movingMs)
        assertEquals(130.0 / 210, time.avgMps!!, 1e-4)
        assertEquals(130.0 / 90, time.movingAvgMps!!, 1e-4)
        assertEquals(2.0, time.maxMps!!, 1e-4)
    }

    @Test
    fun `samples carry the time of passing and the elapsed time without pauses`() {
        val samples =
            track(
                parts = listOf(north(0, 60, 70), north(70, 130)),
                seconds = listOf(listOf(0, 60, 160), listOf(1180, 1210)),
                ends = listOf(180, null),
            ).profile.samples

        assertEquals(listOf(0L, 30L, 60L, 160L, 180L, 195L, 210L), samples.map { Math.round(it.elapsedMs!! / 1000.0) })
        assertEquals(listOf(0L, 30L, 60L, 160L, 1180L, 1195L, 1210L), samples.map { Math.round(it.timeMs!! / 1000.0) })
    }

    @Test
    fun `recorded points are kept per section without the pauses`() {
        val profile =
            track(
                parts = listOf(north(0, 60, 70), north(170, 230)),
                seconds = listOf(listOf(0, 60, 160), listOf(1180, 1210)),
                ends = listOf(180, null),
            ).profile

        assertEquals(
            listOf(listOf(0L to 0L, 60L to 60L, 70L to 160L), listOf(70L to 180L, 130L to 210L)),
            profile.recorded.map { part -> part.map { Math.round(it.distanceM) to it.elapsedMs / 1000 } },
        )
        assertEquals(emptyList<Any>(), plan(terrain(0 to 0, 90 to 90), north(0, 90)).profile.recorded)
    }

    @Test
    fun `sample at a resting place has the time of arrival`() {
        val samples = track(listOf(north(0, 60, 60, 60)), listOf(listOf(0, 60, 500, 900)), listOf(null)).profile.samples

        assertEquals(60L, Math.round(samples.last().elapsedMs!! / 1000.0))
    }

    @Test
    fun `speeds are null when no time passed`() {
        val time = track(listOf(north(0, 60)), listOf(listOf(5, 5)), listOf(null)).time!!

        assertEquals(0L, time.totalMs)
        assertNull(time.avgMps)
        assertNull(time.movingAvgMps)
        assertNull(time.maxMps)
    }

    @Test
    fun `elapsed time never goes back when times do`() {
        val stats = track(listOf(north(0, 30, 60, 90)), listOf(listOf(0, 50, 20, 60)), listOf(40))

        assertEquals(60_000L, stats.time!!.totalMs)
        val elapsed = stats.profile.samples.map { it.elapsedMs!! }
        assertEquals(elapsed.sorted(), elapsed)
    }

    @Test
    fun `parts without points are skipped together with their times`() {
        val stats = track(listOf(emptyList(), north(0, 60)), listOf(emptyList(), listOf(0, 60)), listOf(null, 70))

        assertEquals(emptyList<Int>(), stats.profile.breaks)
        assertEquals(70_000L, stats.time!!.totalMs)
        assertNotNull(TraceStatsCalculator.compute(emptyList(), null, null, ::bumpy).ascentM)
    }

    @Test
    fun `time covers only the points between the first and the last time of each part`() {
        // 第一部分只有 50 m 至 130 m 有時刻, 其後的 end 不採用. 第二部分沒有時刻. 第三部分的起點沒有時刻.
        val stats =
            track(
                parts = listOf(north(0, 50, 90, 130, 180), north(500, 560), north(600, 620, 680)),
                seconds = listOf(listOf(null, 0, null, 80, null), listOf(null, null), listOf(null, 1000, 1030)),
                ends = listOf(500, 800, 1040),
            )
        val time = stats.time!!

        assertEquals(320.0, stats.distanceM, 0.01)
        assertEquals(0L to 1_040_000L, time.startedAt to time.endedAt)
        assertEquals(120_000L, time.totalMs)
        assertEquals(110_000L, time.movingMs)
        assertEquals(140.0 / 120, time.avgMps!!, 1e-4)
        assertEquals(140.0 / 110, time.movingAvgMps!!, 1e-4)
        assertEquals(2.0, time.maxMps!!, 1e-4)
        assertEquals(
            listOf(null, null, 10L, 40L, 70L, null, null) + listOf(null, null, null) + listOf(null, 85L, 100L, 110L),
            stats.profile.samples.map { sample -> sample.elapsedMs?.let { Math.round(it / 1000.0) } },
        )
        assertEquals(
            listOf(listOf(50L to 0L, 90L to 40L, 130L to 80L), emptyList(), listOf(260L to 80L, 320L to 110L)),
            stats.profile.recorded.map { part -> part.map { Math.round(it.distanceM) to Math.round(it.elapsedMs / 1000.0) } },
        )
    }

    @Test
    fun `the recorded periods run to the end of each part and add up to the total time`() {
        val part = listOf(LatLong(24.0, 121.0), LatLong(24.001, 121.0))
        val times =
            listOf(listOf(1_500L, 11_500L), listOf(null, null), listOf(null, 30_000L), listOf(50_000L, null), listOf(60_000L, 61_000L))
        val ends = listOf(20_000L, 25_000L, 40_000L, 55_000L, null)
        val periods = TraceStatsCalculator.recordedPeriods(times, ends)
        // 停留到暫停為止的時間列入. 最後一點沒有時刻時, 止於最後一個時刻.
        assertEquals(listOf(1_500L..20_000L, 30_000L..40_000L, 50_000L..50_000L, 60_000L..61_000L), periods)
        val stats = TraceStatsCalculator.compute(List(5) { part }, times, ends) { _, _ -> Elevation.OutOfCoverage }
        assertEquals(periods.sumOf { it.last - it.first }, stats.time!!.totalMs)
        assertEquals(emptyList<LongRange>(), TraceStatsCalculator.recordedPeriods(listOf(listOf(null)), listOf(5L)))
    }

    @Test
    fun `a line without any time has no time statistics`() {
        val stats = track(listOf(north(0, 60), north(60, 90)), List(2) { listOf(null, null) }, listOf(100, null))

        assertEquals(plan(terrain(0 to 100, 1000 to 1100), north(0, 60), north(60, 90)), stats)
        assertNull(stats.time)
    }

    @Test
    fun `content that cannot be calculated is reported as such`() {
        val error = assertThrows(JiudgeException::class.java) { track(listOf(north(0, 60)), listOf(listOf(0)), listOf(null)) }

        assertEquals(ErrorCode.STATS_FAILED, error.code)
    }

    private fun plan(
        elevationAt: (Double, Double) -> Elevation,
        vararg parts: List<LatLong>,
    ): TraceStats = TraceStatsCalculator.compute(parts.toList(), null, null, elevationAt)

    private fun track(
        parts: List<List<LatLong>>,
        seconds: List<List<Int?>>,
        ends: List<Int?>,
    ): TraceStats =
        TraceStatsCalculator.compute(
            parts,
            seconds.map { part -> part.map { it?.times(1000L) } },
            ends.map { it?.times(1000L) },
            terrain(0 to 100, 1000 to 1100),
        )
}
