package io.github.nexgus.jiudge.core.overlay

import io.github.nexgus.jiudge.core.geo.GeoMath
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Rectangle
import kotlin.math.abs
import kotlin.random.Random

class PathShapeTest {
    private fun sampling(metersPerDp: Double) = samplingOf(viewOf(metersPerDp), 1f)

    private fun shapeOf(
        vararg parts: List<LatLong>,
        metersPerDp: Double = 1.0,
    ) = PathShape.of(PathLine.of(parts.toList()), sampling(metersPerDp))

    private fun assertSame(
        expected: PathShape,
        actual: PathShape,
    ) {
        assertArrayEquals(expected.starts, actual.starts)
        assertArrayEquals(expected.x, actual.x, 0.0)
        assertArrayEquals(expected.y, actual.y, 0.0)
        assertArrayEquals(expected.meters, actual.meters, 0.0)
        assertArrayEquals(expected.length, actual.length, 0.0)
    }

    @Test
    fun `the sampling step and the smoothing window follow the scale`() {
        val wide = sampling(4.0)
        assertEquals(10.0, wide.stepM, 0.01)
        assertEquals(1, wide.smoothing)
        assertEquals(16.0, wide.reach, 0.0)
        val close = sampling(0.25)
        assertEquals(2.0, close.stepM, 0.0)
        assertEquals(60.0, close.reach, 0.1)
    }

    @Test
    fun `samples are evenly spaced and end exactly at the last point`() {
        val part = walk(0.0 to 0.0, 101.0 to 0.0)
        val shape = shapeOf(part)
        assertEquals(42, shape.size)
        for (i in 1 until shape.size - 1) assertEquals(2.5, shape.meters[i] - shape.meters[i - 1], 1e-3)
        assertEquals(GeoMath.length(part), shape.meters.last(), 1e-9)
        val end = unitPoint(part.last())
        assertEquals(end.x * shape.sampling.worldSize, shape.x.last(), 1e-6)
        assertEquals(end.y * shape.sampling.worldSize, shape.y.last(), 1e-6)
        assertEquals(101.0, shape.endOf(0), 0.2)
    }

    @Test
    fun `smoothing flattens position noise but keeps the ends in place`() {
        val part = List(200) { ground(it * 2.0, if (it % 2 == 0) 0.0 else 3.0) }
        val shape = shapeOf(part)
        val from = unitPoint(part.first())
        assertEquals(from.x * shape.sampling.worldSize, shape.x.first(), 1e-6)
        assertEquals(from.y * shape.sampling.worldSize, shape.y.first(), 1e-6)
        val raw = PathShape.of(PathLine.of(listOf(part)), Sampling(shape.sampling.worldSize, shape.sampling.stepM, 0, 1.0))

        fun swing(of: PathShape) = (of.size / 4 until of.size * 3 / 4).maxOf { abs(of.y[it] - of.y[it - 1]) }
        assertTrue(swing(shape) < swing(raw) / 2)
    }

    @Test
    fun `separate parts are not connected`() {
        val shape = shapeOf(walk(0.0 to 0.0, 50.0 to 0.0), walk(500.0 to 0.0, 550.0 to 0.0))
        assertEquals(2, shape.partCount)
        assertEquals(100.0, shape.meters.last(), 0.1)
        assertEquals(shape.endOf(0), shape.startOf(1), 0.0)
        val at = DoubleArray(2)
        shape.positionAt(1, shape.startOf(1), at)
        assertEquals(shape.x[shape.starts[1]], at[0], 1e-9)
    }

    @Test
    fun `positions beyond the ends continue in the direction of the line`() {
        val shape = shapeOf(walk(0.0 to 0.0, 100.0 to 0.0))
        val at = DoubleArray(2)
        shape.positionAt(0, -3.0, at)
        assertEquals(shape.x.first() - 3, at[0], 1e-3)
        shape.positionAt(0, shape.endOf(0) + 3, at)
        assertEquals(shape.x.last() + 3, at[0], 1e-3)
    }

    @Test
    fun `distances convert both ways between the ground and the drawn line`() {
        val shape = shapeOf(walk(0.0 to 0.0, 300.0 to 0.0, 300.0 to 200.0), metersPerDp = 4.0)
        for (meters in listOf(0.0, 3.0, 299.0, 377.7, 500.0)) {
            assertEquals(meters, shape.metersAt(0, shape.lengthAt(0, meters)), 0.2)
        }
    }

    @Test
    fun `continuing a line gives the same result as computing it again`() {
        val random = Random(7)
        val points = mutableListOf(0.0 to 0.0)
        repeat(400) { points += points.last().first + random.nextDouble(-4.0, 9.0) to points.last().second + random.nextDouble(-6.0, 7.0) }
        val track = points.map { ground(it.first, it.second) }
        for (scale in listOf(0.2, 1.0, 9.0)) {
            val sampling = sampling(scale)
            val index = PassIndex()
            var line = PathLine.of(listOf(track.take(1)))
            var shape = PathShape.of(line, sampling)
            index.update(shape, 0)
            val steps = (2..track.size step 7).map { listOf(track.take(it)) }.toMutableList()
            steps += listOf(track, track.take(1))
            steps += listOf(track, track.reversed())
            // 移動最後一點, 刪去一段, 改變開頭.
            steps += listOf(track.dropLast(1) + ground(0.0, 0.0), track.reversed().take(90))
            steps += listOf(track.take(120))
            steps += listOf(track.take(100) + track.drop(200))
            steps += listOf(track.drop(1))
            for (parts in steps) {
                val nextLine = PathLine.of(parts, line)
                val next = PathShape.of(nextLine, sampling, shape)
                assertSame(PathShape.of(PathLine.of(parts), sampling), next)
                val runs = index.update(next, PathShape.keptSamples(next, shape))
                val expected = PassIndex().update(next, 0)
                assertEquals(expected.map { it.first to it.pass }, runs.map { it.first to it.pass })
                line = nextLine
                shape = next
            }
        }
    }

    @Test
    fun `appending a point keeps all but the tail`() {
        val track = walk(0.0 to 0.0, 5000.0 to 0.0)
        val sampling = sampling(1.0)
        val before = PathShape.of(PathLine.of(listOf(track.dropLast(1))), sampling)
        val after = PathShape.of(PathLine.of(listOf(track), before.line), sampling, before)
        assertTrue(PathShape.keptSamples(after, before) >= before.size - 2 * sampling.smoothing - 2)
    }

    @Test
    fun `only the stretches near the visible area are returned`() {
        val shape = shapeOf(walk(-3000.0 to 0.0, 3000.0 to 0.0, 3000.0 to 3000.0, -3000.0 to 3000.0))
        val middle = ScreenFrame(viewOf(1.0), shape.sampling.worldSize).visibleArea(16.0)
        val visible = shape.visibleIn(middle)
        assertEquals(1, visible.spans.size)
        val span = visible.spans.single()
        assertTrue(span.from <= 2800 && span.to >= 3200)
        assertTrue(span.to - span.from < 700)
        val bounds = checkNotNull(visible.bounds)
        assertTrue(bounds.left <= middle.left && bounds.right >= middle.right)
        val elsewhere =
            shape.visibleIn(
                middle.shift(
                    org.mapsforge.core.model
                        .Point(0.0, 2000.0),
                ),
            )
        assertTrue(elsewhere.spans.isEmpty())
        assertEquals(null, elsewhere.bounds)
    }

    @Test
    fun `every sample inside the area lies in a visible stretch`() {
        val random = Random(3)
        val track = List(3000) { ground(random.nextDouble(-900.0, 900.0), it - 1500.0) }
        val shape = shapeOf(track)
        val frame = ScreenFrame(viewOf(1.0, rotation = 33f), shape.sampling.worldSize)
        val area: Rectangle = frame.visibleArea(0.0)
        val spans = shape.visibleIn(area).spans
        for (i in 0 until shape.size) {
            if (!area.contains(
                    org.mapsforge.core.model
                        .Point(shape.x[i], shape.y[i]),
                )
            ) {
                continue
            }
            assertTrue(spans.any { shape.length[i] in it.from..it.to })
        }
    }

    @Test
    fun `distance to the drawn line`() {
        val shape = shapeOf(walk(0.0 to 0.0, 1000.0 to 0.0))
        val middle = shape.size / 2
        assertTrue(shape.isWithin(shape.x[middle], shape.y[middle] + 23.9, 24.0))
        assertTrue(!shape.isWithin(shape.x[middle], shape.y[middle] + 24.1, 24.0))
        assertTrue(!shape.isWithin(shape.x.last() + 24.1, shape.y.last(), 24.0))
    }
}
