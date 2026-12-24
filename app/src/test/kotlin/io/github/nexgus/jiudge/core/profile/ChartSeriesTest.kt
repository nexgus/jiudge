package io.github.nexgus.jiudge.core.profile

import io.github.nexgus.jiudge.core.elevation.Elevation
import io.github.nexgus.jiudge.core.elevation.Profile
import io.github.nexgus.jiudge.core.elevation.RecordedPoint
import io.github.nexgus.jiudge.core.elevation.SlopeClass
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.geo.GeoMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import kotlin.math.abs
import kotlin.math.sin

class ChartSeriesTest {
    @Test
    fun `colour changes halfway between samples of different classes`() {
        val runs = runs(profile(sample(0, 0, 10), sample(30, 6, 10), sample(60, 20, 20), sample(90, 20, 0)))

        assertEquals(
            listOf(
                run(SlopeClass.UP, 0 to 0, 30 to 6, 45 to 13),
                run(SlopeClass.STEEP_UP, 45 to 13, 60 to 20, 75 to 20),
                run(SlopeClass.GENTLE, 75 to 20, 90 to 20),
            ),
            runs,
        )
    }

    @Test
    fun `no line is drawn next to samples without elevation`() {
        val runs =
            runs(profile(sample(0, 0), sample(30, 0), sample(60, null), sample(90, 5), sample(120, null), sample(150, 7), sample(180, 7)))

        assertEquals(listOf(run(SlopeClass.GENTLE, 0 to 0, 30 to 0), run(SlopeClass.GENTLE, 150 to 7, 180 to 7)), runs)
    }

    @Test
    fun `parts are not joined by a line`() {
        val runs = runs(profile(sample(0, 0), sample(30, 0), sample(30, 100), sample(60, 100), breaks = listOf(2)))

        assertEquals(listOf(run(SlopeClass.GENTLE, 0 to 0, 30 to 0), run(SlopeClass.GENTLE, 30 to 100, 60 to 100)), runs)
        assertEquals(emptyList<Double>(), ChartSeries(TWO_SECTIONS, Axis.DISTANCE, 60.0).junctions)
    }

    @Test
    fun `rest before a pause and before the end is level in time`() {
        val series = ChartSeries(TWO_SECTIONS, Axis.TIME, 30 * MIN)

        assertEquals(listOf(15 * MIN), series.junctions)
        assertEquals(
            listOf(listOf(0.0, 10.0, 15.0) to listOf(0.0, 8.0, 8.0), listOf(15.0, 20.0, 30.0) to listOf(100.0, 108.0, 108.0)),
            series.runs.map { run -> run.points.map { it.x / MIN } to run.points.map { it.elevationM } },
        )
    }

    @Test
    fun `section with a single point is a level line in time`() {
        val series = ChartSeries(profile(sample(0, 50, slopeDeg = null, elapsedMin = 0)), Axis.TIME, 5 * MIN)

        assertEquals(listOf(CurveRun(SlopeClass.GENTLE, listOf(CurvePoint(0.0, 50.0), CurvePoint(5 * MIN, 50.0)))), series.runs)
    }

    @Test
    fun `rest within a section is level in time`() {
        // 每分鐘走 60 m, 於 100 m 處停留 30 分鐘後, 在 103 m 處寫入下一點.
        val stats =
            track(
                listOf(listOf(0 to 0, 60 to 60, 100 to 100, 103 to 1900, 160 to 1957)),
                listOf(null),
            )
        val rest = pointsInTime(stats).zipWithNext().single { (a, b) -> b.x - a.x > 10 * MIN }

        assertEquals(100.0, rest.first.x / 1000, 0.1)
        assertEquals(1900.0, rest.second.x / 1000, 0.1)
        assertEquals(sampledAt(100), rest.first.elevationM, 0.05)
        assertEquals(sampledAt(103), rest.second.elevationM, 0.05)
    }

    @Test
    fun `rest at a single place is level in time`() {
        val stats = track(listOf(listOf(0 to 0, 100 to 100, 100 to 1000, 100 to 1900, 160 to 1960)), listOf(null))

        assertEquals(sampledAt(100), elevationAt(stats, 101.0), 0.05)
        assertEquals(sampledAt(100), elevationAt(stats, 1899.0), 0.05)
    }

    @Test
    fun `samples and recorded points lie on the curve in time`() {
        val stats = WALK

        for (sample in stats.profile.samples) {
            assertEquals(sample.elevationM!!.toDouble(), elevationAt(stats, sample.elapsedMs!! / 1000.0), 1e-9)
        }
        val runs = runsInTime(stats)
        val secondStart = stats.profile.breaks.single()
        val samples = stats.profile.samples.let { listOf(it.take(secondStart), it.drop(secondStart)) }
        stats.profile.recorded.zip(samples).forEach { (points, part) ->
            val heights = part.map { it.distanceM to it.elevationM!!.toDouble() }
            for (point in points) {
                val at = point.elapsedMs.toDouble()
                val onCurve =
                    runs
                        .filter { at in it.points.first().x..it.points.last().x }
                        .map { run -> interpolate(run.points.map { it.x to it.elevationM }, at) }
                val expected = interpolate(heights, point.distanceM)
                assertTrue(onCurve.any { abs(it - expected) < 1e-6 })
            }
        }
    }

    @Test
    fun `colours change at the same places on both axes`() {
        val stats = WALK
        val byDistance = ChartSeries(stats.profile, Axis.DISTANCE, stats.distanceM).runs
        val byTime = runsInTime(stats)
        val recorded = stats.profile.recorded.flatten()

        assertTrue(byDistance.size > 5)
        assertEquals(byDistance.map { it.slope }, byTime.map { it.slope })
        for ((distance, time) in byDistance.zip(byTime)) {
            assertEquals(distance.points.first().elevationM, time.points.first().elevationM, 1e-9)
            val startM = interpolate(recorded.map { it.elapsedMs.toDouble() to it.distanceM }, time.points.first().x)
            assertEquals(distance.points.first().x, startM, 0.01)
        }
    }

    @Test
    fun `recorded points do not change the curve by distance`() {
        val withoutPoints = WALK.profile.copy(recorded = emptyList())

        assertEquals(runs(withoutPoints), runs(WALK.profile))
    }

    @Test
    fun `no line is drawn through recorded points next to missing elevation`() {
        val samples = profile(sample(0, 0, elapsedMin = 0), sample(30, 0, elapsedMin = 1), sample(60, null, elapsedMin = 2))
        val series = ChartSeries(samples.copy(recorded = listOf(listOf(point(0, 0), point(45, 90), point(60, 120)))), Axis.TIME, 2 * MIN)

        assertEquals(listOf(listOf(0.0, MIN)), series.runs.map { run -> run.points.map { it.x } })
    }

    @Test
    fun `only the range with times is drawn by time`() {
        // 時刻由 40 m 處開始, 於 100 m 處結束, 兩者皆在取樣點之間. 第二部分沒有時刻.
        val stats =
            track(
                listOf(
                    listOf(0 to null, 40 to 0, 100 to 60, 180 to null),
                    listOf(180 to null, 240 to null),
                    listOf(240 to 500, 300 to 560),
                ),
                listOf(900, null, null),
            )
        val series = ChartSeries(stats.profile, Axis.TIME, stats.time!!.totalMs.toDouble())
        val points = series.runs.flatMap { it.points }

        assertEquals(listOf(60_000.0), series.junctions)
        assertEquals(0.0 to 120_000.0, points.first().x to points.last().x)
        assertEquals(points.map { it.x }.sorted(), points.map { it.x })
        assertEquals(sampledAt(40), points.first().elevationM, 0.05)
        assertEquals(sampledAt(100), points.first { it.x == 60_000.0 }.elevationM, 0.05)
        val timed =
            stats.profile.samples
                .withIndex()
                .filter { it.value.elapsedMs != null }
        assertEquals(timed.first().index, series.nearestSample(-1.0))
        assertEquals(timed.last().index, series.nearestSample(1e9))
        assertEquals(null, series.xOf(0))
    }

    @Test
    fun `without samples on the axis there is nothing to select`() {
        val series = ChartSeries(profile(sample(0, 5), sample(30, 5)), Axis.TIME, 0.0)

        assertEquals(null, series.nearestSample(0.0))
        assertEquals(emptyList<CurveRun>(), series.runs)
    }

    @Test
    fun `cursor snaps to the nearest sample`() {
        val series =
            ChartSeries(
                profile(sample(0, 0), sample(30, null), sample(60, 0), sample(60, 9), sample(70, 0), breaks = listOf(3)),
                Axis.DISTANCE,
                70.0,
            )

        assertEquals(listOf(0, 0, 1, 1, 2, 3, 4, 4), listOf(-5.0, 15.0, 16.0, 44.0, 59.0, 61.0, 66.0, 99.0).map(series::nearestSample))
    }

    private fun runs(profile: Profile) = ChartSeries(profile, Axis.DISTANCE, 0.0).runs

    private fun run(
        slope: SlopeClass,
        vararg points: Pair<Int, Int>,
    ) = CurveRun(slope, points.map { (x, y) -> CurvePoint(x.toDouble(), y.toDouble()) })

    private fun point(
        distanceM: Int,
        seconds: Int,
    ) = RecordedPoint(distanceM.toDouble(), seconds * 1000L)

    private fun runsInTime(stats: TraceStats) = ChartSeries(stats.profile, Axis.TIME, stats.time!!.totalMs.toDouble()).runs

    private fun pointsInTime(stats: TraceStats) = runsInTime(stats).flatMap { it.points }

    private fun elevationAt(
        stats: TraceStats,
        seconds: Double,
    ): Double {
        val run = runsInTime(stats).first { seconds * 1000 in it.points.first().x..it.points.last().x }
        return interpolate(run.points.map { it.x to it.elevationM }, seconds * 1000)
    }

    private companion object {
        const val MIN = 60_000.0

        fun terrainAt(distanceM: Double) = 500 + 40 * sin(distanceM / 60)

        /** 由前後兩個 30 m 取樣點內插的海拔. */
        fun sampledAt(distanceM: Int): Double {
            val before = distanceM / 30 * 30
            return interpolate(listOf(before, before + 30).map { it.toDouble() to terrainAt(it.toDouble()) }, distanceM.toDouble())
        }

        /** 各區段的點以 (距離, 秒) 表示, 路線筆直向北. */
        fun track(
            sections: List<List<Pair<Int, Int?>>>,
            endSeconds: List<Int?>,
        ): TraceStats {
            val metersPerDegree = GeoMath.distance(LatLong(24.0, 121.0), LatLong(25.0, 121.0))
            return TraceStatsCalculator.compute(
                sections.map { section -> section.map { (meters, _) -> LatLong(24 + meters / metersPerDegree, 121.0) } },
                sections.map { section -> section.map { (_, seconds) -> seconds?.times(1000L) } },
                endSeconds.map { it?.times(1000L) },
            ) { lat, _ -> Elevation.Value(terrainAt((lat - 24) * metersPerDegree).toFloat()) }
        }

        /** 兩個相接的區段, 步速不一, 途中與第一段結束前各有停留. */
        val WALK: TraceStats =
            run {
                var seconds = 0
                val points =
                    List(300) { i ->
                        seconds += if (i % 97 == 50) 1500 else 1 + i * 7 % 11
                        i * 4 to seconds
                    }
                val first = points.take(180)
                track(listOf(first, points.drop(179).map { (meters, at) -> meters to at + 900 }), listOf(first.last().second + 600, null))
            }

        /** [line] 的 x 皆不減少, [x] 在其範圍內. */
        fun interpolate(
            line: List<Pair<Double, Double>>,
            x: Double,
        ): Double {
            line.firstOrNull { it.first == x }?.let { return it.second }
            val after = line.indexOfFirst { it.first > x }
            if (after < 0) return line.last().second
            val (x0, y0) = line[after - 1]
            val (x1, y1) = line[after]
            return y0 + (y1 - y0) * (x - x0) / (x1 - x0)
        }

        val TWO_SECTIONS =
            profile(
                sample(0, 0, 10, elapsedMin = 0),
                sample(30, 8, 10, elapsedMin = 10),
                sample(30, 100, 10, elapsedMin = 15),
                sample(60, 108, 10, elapsedMin = 20),
                breaks = listOf(2),
            )
    }
}
