package io.github.nexgus.jiudge.core.overlay

import org.junit.Assert.assertEquals
import org.junit.Test
import org.mapsforge.core.model.LatLong
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class PathPassesTest {
    private val out = walk(0.0 to 0.0, 600.0 to 0.0, 600.0 to 600.0)

    private fun runsOf(
        metersPerDp: Double,
        vararg parts: List<LatLong>,
    ): List<PassRun> = PassIndex().update(PathShape.of(PathLine.of(parts.toList()), samplingOf(viewOf(metersPerDp), 1f)), 0)

    @Test
    fun `the way back is the second pass`() {
        val runs = runsOf(1.0, out + out.reversed())
        assertEquals(listOf(1, 2), runs.map { it.pass })
        assertEquals(1200.0, runs[0].to, 5.0)
        assertEquals(runs[0].last, runs[1].first)
    }

    @Test
    fun `the way back starts where the path turns, also beside the way out`() {
        val beside = walk(0.0 to 0.0, 600.0 to 0.0, 600.0 to 10.0, 0.0 to 10.0)
        assertEquals(605.0, runsOf(1.0, beside).first().to, 10.0)
        val again = runsOf(1.0, out + out.reversed() + out)
        assertEquals(listOf(1, 2, 3), again.map { it.pass })
        assertEquals(1200.0, again[0].to, 5.0)
        assertEquals(2400.0, again[1].to, 10.0)
    }

    @Test
    fun `a round tour walked twice has no turn`() {
        val loop = List(200) { ground(300 * cos(it * PI / 100), 300 * sin(it * PI / 100)) }
        val runs = runsOf(1.0, loop + loop + loop.first())
        assertEquals(listOf(1, 2), runs.map { it.pass })
        assertEquals(2 * PI * 300, runs[0].to, 30.0)
    }

    @Test
    fun `the way back recorded as another part is the second pass`() {
        val runs = runsOf(1.0, out, out.reversed())
        assertEquals(listOf(0 to 1, 1 to 1, 1 to 2), runs.map { it.part to it.pass })
    }

    @Test
    fun `every further pass counts`() {
        assertEquals(1, countPasses(listOf(out)))
        assertEquals(2, countPasses(listOf(out + out.reversed())))
        assertEquals(3, countPasses(listOf(out + out.reversed() + out)))
        assertEquals(3, countPasses(listOf(out, out.reversed(), out)))
    }

    @Test
    fun `crossings and short wanderings are not repeated passes`() {
        val crossing = walk(-300.0 to 0.0, 300.0 to 0.0, 300.0 to 300.0, 0.0 to 300.0, 0.0 to -300.0)
        assertEquals(1, countPasses(listOf(crossing)))
        val wandering = walk(0.0 to 0.0, 300.0 to 0.0, 270.0 to 5.0, 300.0 to 10.0, 600.0 to 10.0)
        assertEquals(1, countPasses(listOf(wandering)))
        val loop = List(200) { ground(300 * cos(it * PI / 100), 300 * sin(it * PI / 100)) }
        assertEquals(1, countPasses(listOf(loop + loop.first())))
    }

    @Test
    fun `parallel paths are one path only when they look like one`() {
        val beside = walk(600.0 to 40.0, 0.0 to 40.0)
        assertEquals(1, countPasses(listOf(walk(0.0 to 0.0, 600.0 to 0.0) + beside)))
        val near = walk(600.0 to 12.0, 0.0 to 12.0)
        assertEquals(2, countPasses(listOf(walk(0.0 to 0.0, 600.0 to 0.0) + near)))
        // 縮小到 30 m 不足路線總寬時, 畫面上的兩段疊在一起.
        assertEquals(1, runsOf(1.0, walk(0.0 to 0.0, 600.0 to 0.0) + beside).maxOf { it.pass })
        assertEquals(2, runsOf(4.0, walk(0.0 to 0.0, 1800.0 to 0.0) + walk(1800.0 to 30.0, 0.0 to 30.0)).maxOf { it.pass })
    }

    @Test
    fun `paths without a stretch have one pass`() {
        assertEquals(1, countPasses(emptyList()))
        assertEquals(1, countPasses(listOf(emptyList())))
        assertEquals(1, countPasses(listOf(listOf(ground(0.0, 0.0)))))
    }

    @Test
    fun `the chosen pass is on top and the others follow from the first`() {
        assertEquals(listOf(4, 3, 1, 2), listOf(1, 2, 3, 4).sortedBy { passRank(it, topPass = 2) })
    }
}
