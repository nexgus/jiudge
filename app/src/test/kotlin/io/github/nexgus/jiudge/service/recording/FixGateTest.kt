package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.location.LocationFix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 位置以距基準點向北的公尺數表示. */
class FixGateTest {
    private val gate = FixGate().apply { reset(null) }

    private fun fix(
        north: Double,
        second: Long,
        accuracy: Float? = 5f,
        speed: Float? = 1f,
        gps: Boolean = true,
    ) = LocationFix(24.0 + north / METERS_PER_DEGREE, 121.0, second * 1000, gps, accuracy, speed, null, null, null)

    private fun network(
        north: Double,
        second: Long,
        accuracy: Float? = 20f,
    ) = fix(north, second, accuracy, speed = null, gps = false)

    /** 依序交付 [fixes], 寫入的點須為 [expected]. */
    private fun assertWritten(
        vararg expected: Int,
        fixes: List<LocationFix>,
    ) = assertEquals(expected.toList(), fixes.flatMap(gate::offer).map(::north))

    private fun north(fix: LocationFix): Int = Math.round((fix.lat - 24.0) * METERS_PER_DEGREE).toInt()

    /** 使 [north] 為上一個寫入點. */
    private fun startAt(
        north: Double = 0.0,
        second: Long = 0,
    ) = assertWritten(north.toInt(), fixes = listOf(fix(north, second)))

    @Test
    fun `satellite accuracy must be within 30 m`() {
        startAt()
        assertWritten(fixes = listOf(fix(40.0, 40, accuracy = 30.1f)))
        assertWritten(41, fixes = listOf(fix(41.0, 41, accuracy = 30f)))
    }

    @Test
    fun `network accuracy must be within 100 m`() {
        startAt()
        assertWritten(fixes = listOf(network(200.0, 40, accuracy = 100.1f)))
        assertWritten(201, fixes = listOf(network(201.0, 41, accuracy = 100f)))
    }

    @Test
    fun `network is used only after 30 seconds without satellites`() {
        startAt()
        assertWritten(fixes = listOf(network(50.0, 30)))
        assertWritten(50, fixes = listOf(network(50.0, 31)))
        // 衛星定位恢復後立即改回, 即使它的精度不足以寫入.
        assertWritten(fixes = listOf(fix(60.0, 40, accuracy = 80f), network(100.0, 50)))
        assertWritten(90, fixes = listOf(fix(90.0, 55), network(150.0, 60)))
    }

    @Test
    fun `network stays held off across a short pause`() {
        startAt()
        gate.reset(fix(0.0, 0))
        assertWritten(fixes = listOf(network(50.0, 10)))
        assertWritten(50, fixes = listOf(network(50.0, 31)))
    }

    @Test
    fun `spacing follows the accuracy with a floor of 5 m`() {
        startAt()
        assertWritten(fixes = listOf(fix(4.9, 10, accuracy = 2f), fix(19.0, 20, accuracy = 20f), fix(4.9, 30, accuracy = null)))
        assertWritten(21, fixes = listOf(fix(21.0, 40, accuracy = 20f)))
        assertWritten(27, fixes = listOf(fix(27.0, 50, accuracy = 2f)))
        assertWritten(33, fixes = listOf(fix(33.0, 60, accuracy = null)))
        assertWritten(fixes = listOf(network(110.0, 100, accuracy = 80f)))
        assertWritten(114, fixes = listOf(network(114.0, 110, accuracy = 80f)))
    }

    @Test
    fun `resting never adds points`() {
        startAt()
        assertWritten(fixes = (1L..600L).map { fix(if (it % 2 == 0L) 4.0 else -4.0, it, accuracy = 4f, speed = 0f) })
    }

    @Test
    fun `the same fix again is not written`() {
        startAt()
        assertWritten(fixes = listOf(fix(0.0, 0)))
        // 暫緩的定位不能以自己證實.
        assertWritten(fixes = listOf(fix(50.0, 1), fix(50.0, 1)))
        assertWritten(50, 55, fixes = listOf(fix(55.0, 2)))
    }

    @Test
    fun `a jump is dropped when the next fix does not confirm it`() {
        startAt()
        assertWritten(fixes = listOf(fix(50.0, 1), fix(1.0, 2)))
        // 上一個寫入點仍為 0.
        assertWritten(6, fixes = listOf(fix(6.0, 8)))
    }

    @Test
    fun `a jump is written with the next fix that confirms it`() {
        startAt()
        assertWritten(fixes = listOf(fix(50.0, 1)))
        // 精度不足的定位不參與證實.
        assertWritten(fixes = listOf(fix(0.0, 2, accuracy = 50f)))
        assertWritten(50, 60, fixes = listOf(fix(60.0, 3)))
    }

    @Test
    fun `a confirming fix still obeys the spacing`() {
        startAt()
        assertWritten(50, fixes = listOf(fix(50.0, 1), fix(52.0, 2)))
    }

    @Test
    fun `speed over 10 mps is allowed up to three times the reported speed`() {
        startAt()
        assertWritten(29, fixes = listOf(fix(29.0, 1, speed = 10f)))
        assertWritten(fixes = listOf(fix(61.0, 2, speed = 10f)))
        gate.reset(fix(0.0, 0))
        assertWritten(9, fixes = listOf(fix(9.0, 1, speed = null)))
        assertWritten(fixes = listOf(fix(20.0, 2, speed = null)))
    }

    @Test
    fun `an anchor in the future does not block writing`() {
        gate.reset(fix(0.0, 1_000_000))
        assertWritten(50, 60, fixes = listOf(fix(50.0, 100), fix(60.0, 110)))
        assertWritten(70, fixes = listOf(fix(70.0, 120)))
    }

    @Test
    fun `reset with an anchor skips the first point rules`() {
        gate.offer(fix(0.0, 0))
        gate.offer(fix(80.0, 1))
        gate.reset(fix(100.0, 2))
        // 暫緩的定位已捨棄, 且以 100 為上一個寫入點.
        assertWritten(fixes = listOf(fix(81.0, 3, accuracy = 25f), fix(97.0, 10)))
        assertWritten(fixes = listOf(fix(200.0, 200, accuracy = 40f)))
        assertNull(gate.provisional)
        assertWritten(110, fixes = listOf(fix(110.0, 210)))
    }

    @Test
    fun `first point is the first accurate satellite fix`() {
        assertWritten(fixes = listOf(fix(20.0, 0, accuracy = 31f)))
        assertWritten(0, fixes = listOf(fix(0.0, 1, accuracy = 30f)))
        assertNull(gate.provisional)
    }

    @Test
    fun `first point accepts a satellite fix without accuracy`() = assertWritten(0, fixes = listOf(fix(0.0, 0, accuracy = null)))

    @Test
    fun `provisional is the most accurate fix within 100 m`() {
        fun provisional() = gate.provisional?.let(::north)
        assertWritten(fixes = listOf(fix(1.0, 0, accuracy = 101f)))
        assertNull(provisional())
        assertWritten(fixes = listOf(fix(2.0, 1, accuracy = 100f)))
        assertEquals(2, provisional())
        assertWritten(fixes = listOf(fix(3.0, 2, accuracy = 40f), fix(4.0, 3, accuracy = 50f)))
        assertEquals(3, provisional())
        assertWritten(fixes = listOf(fix(5.0, 4, accuracy = 40f)))
        assertEquals(5, provisional())
    }

    @Test
    fun `moving off writes the provisional as the first point`() {
        assertWritten(fixes = listOf(fix(0.0, 0, accuracy = 50f), fix(59.0, 60, accuracy = 60f)))
        // 超過兩者精度的較大者. 後一個定位的精度不足, 因此只寫入暫定起點.
        assertWritten(0, fixes = listOf(fix(61.0, 61, accuracy = 60f)))
        assertNull(gate.provisional)
        assertWritten(70, fixes = listOf(fix(70.0, 70)))
    }

    @Test
    fun `network alone starts a track only after moving`() {
        assertWritten(fixes = listOf(network(0.0, 0), network(19.0, 10)))
        assertWritten(19, 60, fixes = listOf(network(60.0, 60)))
    }

    @Test
    fun `network without accuracy still starts a track`() {
        assertWritten(fixes = listOf(network(0.0, 0, accuracy = null), network(4.0, 10, accuracy = null)))
        assertWritten(4, 20, fixes = listOf(network(20.0, 20, accuracy = null)))
    }

    @Test
    fun `latest ignores network held off by satellites`() {
        gate.offer(fix(0.0, 0, accuracy = 60f))
        gate.offer(network(0.0, 10))
        assertEquals(60f, gate.latest?.accuracyM)
        gate.offer(network(0.0, 31))
        assertEquals(20f, gate.latest?.accuracyM)
    }

    private companion object {
        /** 緯度 24 度附近, 每度的南北距離. */
        const val METERS_PER_DEGREE = 110_757.0
    }
}
