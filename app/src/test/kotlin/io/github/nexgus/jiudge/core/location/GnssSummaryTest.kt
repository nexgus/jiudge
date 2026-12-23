package io.github.nexgus.jiudge.core.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GnssSummaryTest {
    private fun rating(cn0: Float?) = GnssSummary(10, 5, cn0).rating

    @Test
    fun `rating thresholds`() {
        assertEquals(SignalRating.GOOD, rating(35f))
        assertEquals(SignalRating.FAIR, rating(34.9f))
        assertEquals(SignalRating.FAIR, rating(25f))
        assertEquals(SignalRating.WEAK, rating(24.9f))
        assertNull(rating(null))
    }

    @Test
    fun `average counts only satellites used in fix`() {
        val cn0 = floatArrayOf(40f, 10f, 30f)
        val used = booleanArrayOf(true, false, true)
        assertEquals(GnssSummary(3, 2, 35f), summarizeGnss(3, used::get, cn0::get))
        assertEquals(GnssSummary(3, 0, null), summarizeGnss(3, { false }, cn0::get))
    }
}
