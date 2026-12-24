package io.github.nexgus.jiudge.core.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PaintOptionsTest {
    @Test
    fun `only the trails switch decides whether trails are drawn over the paths`() {
        for (slope in listOf(false, true)) {
            for (trailsOnTop in listOf(false, true)) {
                val options = PaintOptions(slope = slope, trailsOnTop = trailsOnTop)
                assertEquals("$options", trailsOnTop, options.drawsMarkings(hasPaths = true))
                assertFalse("$options", options.drawsMarkings(hasPaths = false))
            }
        }
    }

    @Test
    fun `paths are over the trails by default`() {
        assertFalse(PaintOptions().drawsMarkings(hasPaths = true))
    }
}
