package io.github.nexgus.jiudge.core.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationRulesTest {
    private fun timed(
        gps: Boolean,
        atMs: Long,
    ) = TimedFix(LocationFix(25.0, 121.5, atMs, gps, null, null, null, null, null), atMs)

    @Test
    fun `network does not replace gps within 30 seconds`() {
        val gps = timed(gps = true, atMs = 100_000)
        assertFalse(replacesCurrent(gps, timed(gps = false, atMs = 125_000)))
        assertFalse(replacesCurrent(gps, timed(gps = false, atMs = 130_000)))
        assertTrue(replacesCurrent(gps, timed(gps = false, atMs = 130_001)))
    }

    @Test
    fun `gps replaces network even when slightly older`() {
        val network = timed(gps = false, atMs = 100_000)
        assertTrue(replacesCurrent(network, timed(gps = true, atMs = 99_000)))
    }

    @Test
    fun `older fix of the same source is ignored`() {
        assertFalse(replacesCurrent(timed(gps = true, atMs = 100_000), timed(gps = true, atMs = 99_000)))
        assertFalse(replacesCurrent(timed(gps = false, atMs = 100_000), timed(gps = false, atMs = 99_000)))
        assertTrue(replacesCurrent(timed(gps = false, atMs = 100_000), timed(gps = false, atMs = 101_000)))
        assertTrue(replacesCurrent(null, timed(gps = false, atMs = 0)))
    }

    @Test
    fun `fix becomes stale after 10 seconds`() {
        assertEquals(0L, freshForMs(null, 50_000))
        assertEquals(10_000L, freshForMs(50_000, 50_000))
        assertEquals(1L, freshForMs(50_000, 59_999))
        assertEquals(0L, freshForMs(50_000, 60_000))
        assertEquals(0L, freshForMs(50_000, 90_000))
    }

    @Test
    fun `bearing only while moving`() {
        assertEquals(90f, movementBearing(90f, 0.5f))
        assertNull(movementBearing(90f, 0.49f))
        assertNull(movementBearing(90f, null))
        assertNull(movementBearing(null, 2f))
    }

    @Test
    fun `smoothing crosses north along the short arc`() {
        assertEquals(359.3f, smoothHeading(359f, 1f), 0.001f)
        assertEquals(0.7f, smoothHeading(1f, 359f), 0.001f)
        assertEquals(0.5f, smoothHeading(359f, 9f), 0.001f)
        assertEquals(359.5f, smoothHeading(1f, 351f), 0.001f)
        assertEquals(103f, smoothHeading(100f, 120f), 0.001f)
        assertEquals(350f, smoothHeading(null, -10f), 0.001f)
    }

    @Test
    fun `normalized degrees stay below 360`() {
        assertEquals(0f, normalizeDegrees(-1e-7f), 0f)
        assertEquals(0f, normalizeDegrees(360f), 0f)
        assertEquals(270f, normalizeDegrees(-450f), 0f)
    }

    @Test
    fun `subscription follows permission`() {
        val all = listOf("passive", "gps", "network")
        assertEquals(SubscriptionPlan(setOf("gps", "network"), true), subscriptionPlan(true, true, true, all))
        assertEquals(SubscriptionPlan(setOf("network"), false), subscriptionPlan(true, false, true, all))
        assertEquals(SubscriptionPlan(emptySet(), false), subscriptionPlan(true, false, false, all))
        assertEquals(SubscriptionPlan(emptySet(), false), subscriptionPlan(false, true, true, all))
        assertEquals(SubscriptionPlan(setOf("gps"), true), subscriptionPlan(true, true, true, listOf("gps")))
    }
}
