package io.github.nexgus.jiudge.core.elevation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import kotlin.math.atan
import kotlin.math.sin

class SlopeSamplerTest {
    private val rising = terrain(0 to 100, 1000 to 200)

    @Test
    fun `samples lie every 30 m and at the end`() {
        val samples = SlopeSampler.sample(north(0, 50, 100), rising).samples

        assertDistances(listOf(0.0, 30.0, 60.0, 90.0, 100.0), samples)
        assertEquals(listOf(100f, 103f, 106f, 109f, 110f), samples.map { Math.round(it.elevationM!! * 10) / 10f })
    }

    @Test
    fun `end that coincides with a sample is not added`() {
        assertEquals(4, SlopeSampler.sample(north(0, 90), rising).samples.size)
    }

    @Test
    fun `slope is taken between the neighbours and at the ends from one side`() {
        // 0, 30, 60, 90 m 處的海拔為 0, 0, 30, 30.
        val samples = SlopeSampler.sample(north(0, 90), terrain(0 to 0, 30 to 0, 60 to 30, 90 to 30)).samples

        assertSlopes(listOf(0.0, 0.5, 0.5, 0.0), samples)
    }

    @Test
    fun `slope of the short last stretch uses its actual length`() {
        val samples = SlopeSampler.sample(north(0, 40), terrain(0 to 0, 30 to 0, 40 to 10)).samples

        assertSlopes(listOf(0.0, 0.25, 1.0), samples)
    }

    @Test
    fun `neighbour without elevation takes the nearest valid value`() {
        // 60 與 90 m 處沒有海拔, 分別以 30 與 120 m 處的值代替.
        val gap = terrain(0 to 0, 150 to 150).except(50.0..100.0, Elevation.OutOfCoverage)
        val samples = SlopeSampler.sample(north(0, 150), gap).samples

        assertNull(samples[2].elevationM)
        assertNull(samples[2].slopeDeg)
        assertNull(samples[3].slopeDeg)
        assertEquals(slopeOf(30.0 / 60), samples[1].slopeDeg!!, 0.05f)
        assertEquals(slopeOf(30.0 / 60), samples[4].slopeDeg!!, 0.05f)
        assertEquals(slopeOf(1.0), samples[5].slopeDeg!!, 0.05f)
    }

    @Test
    fun `part without any elevation has no slope`() {
        val samples = SlopeSampler.sample(north(0, 90)) { _, _ -> Elevation.Unreadable }.samples

        assertEquals(4, samples.size)
        assertTrue(samples.all { it.elevationM == null && it.slopeDeg == null })
    }

    @Test
    fun `single point has an elevation but no slope`() {
        val samples = SlopeSampler.sample(north(0), rising).samples

        assertEquals(listOf(SlopeSample(0.0, 100f, null)), samples)
        assertEquals(emptyList<SlopeSample>(), SlopeSampler.sample(emptyList(), rising).samples)
    }

    @Test
    fun `extending point by point equals sampling the whole part`() {
        val points = winding(200)
        var grown = SlopeSampler.sample(emptyList(), ::bumpy)
        for (count in 1..points.size) {
            val part = points.take(count)
            grown = SlopeSampler.extend(grown, part, ::bumpy)
            assertEquals(SlopeSampler.sample(part, ::bumpy), grown)
        }
    }

    @Test
    fun `extending looks up only the new samples`() {
        val points = winding(200)
        val previous = SlopeSampler.sample(points.dropLast(1), ::bumpy)
        var lookups = 0
        SlopeSampler.extend(previous, points) { lat, lon -> bumpy(lat, lon).also { lookups++ } }

        assertTrue("$lookups", lookups in 1..3)
    }

    @Test
    fun `changed or shortened front is sampled again`() {
        val previous = SlopeSampler.sample(north(0, 100, 200), rising)
        // 向東平移, 各段的長度與原本相同.
        val moved = north(0, 100, 200, 300).map { LatLong(it.latitude, it.longitude + 0.01) }
        val eastern: (Double, Double) -> Elevation = { _, lon -> Elevation.Value(if (lon > 121.005) 500f else 0f) }

        assertEquals(SlopeSampler.sample(moved, eastern), SlopeSampler.extend(previous, moved, eastern))
        assertEquals(SlopeSampler.sample(north(0, 100), rising), SlopeSampler.extend(previous, north(0, 100), rising))
    }

    @Test
    fun `result does not follow later changes of the caller's list`() {
        val points = north(0, 100).toMutableList()
        val previous = SlopeSampler.sample(points, rising)
        points[1] = north(50.0)
        points += north(200.0)

        assertEquals(SlopeSampler.sample(points, rising), SlopeSampler.extend(previous, points, rising))
    }

    private fun assertDistances(
        expected: List<Double>,
        samples: List<SlopeSample>,
    ) = assertEquals(expected, samples.map { Math.round(it.distanceM * 1000) / 1000.0 })

    private fun assertSlopes(
        gradients: List<Double>,
        samples: List<SlopeSample>,
    ) {
        assertEquals(gradients.size, samples.size)
        gradients.zip(samples).forEach { (gradient, sample) -> assertEquals(slopeOf(gradient), sample.slopeDeg!!, 0.05f) }
    }

    private fun slopeOf(gradient: Double): Float = Math.toDegrees(atan(gradient)).toFloat()
}

/** 曲折且各段長短不一的路線, 含重複的點. */
internal fun winding(count: Int): List<LatLong> =
    List(count) { i -> LatLong(24.0 + (i / 2) * 0.00013, 121.0 + 0.0004 * sin((i / 2) * 0.7)) }

/** 起伏大於 10 m, 且有一段沒有高程資料的地形. */
internal fun bumpy(
    lat: Double,
    lon: Double,
): Elevation =
    if (lat in 24.004..24.005) Elevation.OutOfCoverage else Elevation.Value((500 + 60 * sin(lat * 9000) + 25 * sin(lon * 20000)).toFloat())
