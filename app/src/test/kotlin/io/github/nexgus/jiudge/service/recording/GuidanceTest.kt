package io.github.nexgus.jiudge.service.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong

class GuidanceTest {
    private val guidance = Guidance()

    private fun path(
        vararg parts: List<LatLong>,
        reversed: Boolean = false,
    ) = GuidanceTarget.Path("a.jsonl", "稜線", parts.toList(), reversed)

    private fun begin(
        target: GuidanceTarget,
        x: Double,
        y: Double = 0.0,
    ) = guidance.start(target, emptyList(), fix(x, y))!!

    private fun go(
        x: Double,
        y: Double = 0.0,
    ) = guidance.onFix(fix(x, y))!!

    private fun assertRemaining(
        expected: Double,
        state: GuidanceState,
    ) = assertEquals(expected, state.remainingM, 3.0)

    private val straight = line(0 to 0, 700 to 0, 2000 to 0)

    @Test
    fun `remaining distance is measured along the route from the nearest point on a segment`() {
        begin(path(line(0 to 0, 1000 to 0, 1000 to 500)), 0.0)
        assertRemaining(1100.0, go(400.0, 30.0))
        assertRemaining(200.0, go(1010.0, 300.0))
    }

    @Test
    fun `walking against the direction increases the remaining distance`() {
        begin(path(straight), 1000.0)
        assertRemaining(1000.0, go(1000.0))
        for (x in 990 downTo 300 step 10) assertRemaining(2000.0 - x, go(x.toDouble()))
    }

    @Test
    fun `the gap between parts is not counted`() {
        begin(path(line(0 to 0, 500 to 0), line(900 to 0, 1000 to 0)), 0.0)
        assertRemaining(300.0, go(300.0))
        assertRemaining(100.0, go(500.0))
        // 兩部分之間為空隙, 最近的點為前一部分的終點或後一部分的起點.
        assertRemaining(100.0, go(700.0))
        assertRemaining(60.0, go(940.0))
    }

    @Test
    fun `without a fix the whole route remains`() {
        val state = guidance.start(path(straight), emptyList(), null)!!
        assertRemaining(2000.0, state)
        assertFalse(state.arrived)
        // 第一個定位依導引開始時的規則判定.
        assertRemaining(500.0 + 50, go(1500.0))
    }

    @Test
    fun `the start takes the first place on the route within 50 m`() {
        assertRemaining(1050.0, begin(path(straight), 1000.0))
        assertRemaining(1000.0, go(1000.0))
    }

    @Test
    fun `starting far away takes the nearest point of the whole route`() {
        assertRemaining(800.0, begin(path(straight), 1200.0, 300.0))
    }

    @Test
    fun `starting beside the end from far away is not arrival`() {
        val state = begin(path(straight), 5000.0)
        assertRemaining(0.0, state)
        assertFalse(state.arrived)
        assertTrue(go(1990.0).arrived)
    }

    @Test
    fun `arrival is within 30 m of the end and stays when walking past it`() {
        begin(path(straight), 1500.0)
        assertFalse(go(1965.0).arrived)
        assertTrue(go(1975.0).arrived)
        for (x in 2000..2300 step 3) assertTrue(go(x.toDouble()).arrived)
        assertFalse(go(1900.0).arrived)
    }

    @Test
    fun `an out and back route never jumps to the return before the turn nor back after it`() {
        for (route in listOf(line(0 to 0, 1000 to 0, 0 to 0), track(0 to 0, 1000 to 0, 0 to 0).map { LatLong(it.lat, it.lon) })) {
            assertRemaining(2000.0, begin(path(route), 0.0))
            // 距折返點 10 m 以內時, 兩側無法分辨, 剩餘距離相差不超過 20 m.
            for (x in 0..980 step 10) assertRemaining(2000.0 - x, go(x.toDouble()))
            assertEquals(1000.0, go(990.0).remainingM, 13.0)
            assertRemaining(1000.0, go(1000.0))
            for (x in 960 downTo 0 step 10) assertRemaining(x.toDouble(), go(x.toDouble()))
            assertTrue(go(0.0).arrived)
        }
    }

    @Test
    fun `turning just short of the end of an out and back route moves on to the return`() {
        begin(path(line(0 to 0, 1000 to 0, 0 to 0)), 0.0)
        for (x in 0..985 step 5) go(x.toDouble())
        for (x in 985 downTo 940 step 5) go(x.toDouble())
        assertRemaining(900.0, go(900.0))
        assertRemaining(500.0, (890 downTo 500 step 10).map { go(it.toDouble()) }.last())
    }

    @Test
    fun `drifting backwards on the way out does not jump to the return`() {
        begin(path(line(0 to 0, 1000 to 0, 0 to 0)), 0.0)
        for (x in 0..900 step 10) go(x.toDouble())
        assertRemaining(1120.0, go(880.0, 12.0))
        assertRemaining(1095.0, go(905.0))
    }

    @Test
    fun `an out and back route recorded a few metres apart stays on the outbound side`() {
        begin(path(line(0 to 0, 1000 to 0, 1000 to 8, 0 to 8)), 0.0)
        // 定位較接近回程的一側.
        for (x in 0..990 step 10) assertRemaining(2008.0 - x, go(x.toDouble(), 7.0))
        assertRemaining(600.0, (980 downTo 600 step 10).map { go(it.toDouble(), 1.0) }.last())
    }

    @Test
    fun `mistaking the way out for a separate return is corrected at the turn`() {
        begin(path(line(0 to 0, 1000 to 0, 1000 to 15, 0 to 15)), 0.0)
        for (x in 0..840 step 10) go(x.toDouble())
        // 飄移的定位只接近回程, 兩側的距離相差超過定位的誤差.
        go(850.0, 15.0)
        for (x in 860..1000 step 10) go(x.toDouble())
        for (x in 990 downTo 900 step 10) assertRemaining(x.toDouble(), go(x.toDouble(), 15.0))
    }

    @Test
    fun `leaving and rejoining an out and back route stays on the same side`() {
        begin(path(line(0 to 0, 2000 to 0, 0 to 0)), 0.0)
        for (x in 0..2000 step 10) go(x.toDouble())
        for (x in 1990 downTo 500 step 10) go(x.toDouble())
        go(480.0, 90.0)
        assertRemaining(460.0, go(460.0, 120.0))
        assertRemaining(440.0, go(440.0))
    }

    @Test
    fun `a loop starts with the full length and arrives only after walking it`() {
        begin(path(line(0 to 0, 400 to 0, 400 to 400, 0 to 400, 0 to 0)), 0.0).let {
            assertRemaining(1600.0, it)
            assertFalse(it.arrived)
        }
        assertRemaining(1600.0, go(-5.0, 3.0))
        for (x in 0..400 step 20) assertRemaining(1600.0 - x, go(x.toDouble()))
        for (y in 0..400 step 20) assertRemaining(1200.0 - y, go(400.0, y.toDouble()))
        for (x in 400 downTo 0 step 20) assertRemaining(400.0 + x, go(x.toDouble(), 400.0))
        for (y in 400 downTo 40 step 20) assertFalse(go(0.0, y.toDouble()).arrived)
        assertTrue(go(0.0, 10.0).arrived)
    }

    @Test
    fun `a loop shorter than the search range does not arrive at the start`() {
        begin(path(line(0 to 0, 100 to 0, 100 to 100, 0 to 100, 0 to 0)), 0.0)
        assertRemaining(395.0, go(5.0))
        assertRemaining(400.0, go(0.0, 2.0))
    }

    @Test
    fun `leaving the route searches the whole route again`() {
        begin(path(line(0 to 0, 3000 to 0)), 0.0)
        go(0.0)
        assertRemaining(500.0, go(2500.0))
        assertRemaining(2800.0, go(200.0))
    }

    @Test
    fun `being more than 50 m off the route is not arrival`() {
        begin(path(straight), 1500.0)
        assertRemaining(10.0, go(1990.0, 52.0).also { assertFalse(it.arrived) })
        assertTrue(go(1990.0, 49.0).arrived)
        assertTrue(go(1990.0, 300.0).arrived)
        assertFalse(begin(path(straight), 1990.0, 52.0).arrived)
    }

    @Test
    fun `reversing beside the new end is arrival only within 50 m of the route`() {
        begin(path(straight), 10.0, 80.0)
        assertFalse(guidance.reverse()!!.arrived)
        assertTrue(go(10.0, 40.0).arrived)
        begin(path(straight), 10.0, 40.0)
        assertTrue(guidance.reverse()!!.arrived)
    }

    @Test
    fun `reversed guidance walks towards the start and reversing keeps the place`() {
        begin(path(line(0 to 0, 500 to 0), line(600 to 0, 1100 to 0), reversed = true), 1100.0)
        assertRemaining(1000.0, go(1100.0))
        assertRemaining(300.0, (1090 downTo 300 step 10).map { go(it.toDouble()) }.last())
        val turned = guidance.reverse()!!
        assertRemaining(700.0, turned)
        assertFalse((turned.target as GuidanceTarget.Path).reversed)
        assertEquals(at(0.0), turned.route.first().first())
        assertEquals(at(1100.0), turned.route.last().last())
        assertRemaining(600.0, (300..400 step 10).map { go(it.toDouble()) }.last())
    }

    @Test
    fun `reversing on the way out of an out and back route leads straight back`() {
        begin(path(line(0 to 0, 1000 to 0, 0 to 0)), 0.0)
        for (x in 0..300 step 10) go(x.toDouble())
        assertRemaining(300.0, guidance.reverse()!!)
        assertRemaining(200.0, (300 downTo 200 step 10).map { go(it.toDouble()) }.last())
    }

    @Test
    fun `reversing after arrival starts over`() {
        begin(path(straight), 1990.0)
        assertTrue(go(1990.0).arrived)
        guidance.reverse()!!.let {
            assertFalse(it.arrived)
            assertRemaining(1990.0, it)
        }
    }

    @Test
    fun `backtracking follows the recorded track without its detours`() {
        val recorded = listOf(track(0 to 0, 500 to 0, 500 to 400), track(500 to 400, 500 to 0, 1000 to 0))
        val state = guidance.start(GuidanceTarget.Backtrack, recorded, fix(1000.0))!!
        assertEquals(1000.0, state.remainingM, 45.0)
        assertEquals(1, state.route.size)
        assertEquals(400.0, (990 downTo 400 step 10).map { go(it.toDouble()) }.last().remainingM, 3.0)
        // 原路返回起點不可反轉.
        assertEquals(400.0, guidance.reverse()!!.remainingM, 3.0)
    }

    @Test
    fun `a route with fewer than two points does not replace the current guidance`() {
        begin(path(straight), 500.0)
        assertNull(guidance.start(GuidanceTarget.Backtrack, listOf(track(0 to 0)), null))
        assertNull(guidance.start(path(emptyList()), emptyList(), null))
        assertRemaining(1400.0, go(600.0))
    }

    @Test
    fun `starting again replaces the target`() {
        begin(path(straight), 1990.0)
        assertRemaining(450.0, begin(path(line(0 to 0, 900 to 0)), 500.0).also { assertFalse(it.arrived) })
        assertRemaining(400.0, go(500.0, 80.0))
    }

    @Test
    fun `nothing happens without guidance`() {
        assertNull(guidance.reverse())
        assertNull(guidance.onFix(fix(0.0)))
        begin(path(straight), 500.0)
        guidance.end()
        assertNull(guidance.onFix(fix(0.0)))
    }
}
