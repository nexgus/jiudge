package io.github.nexgus.jiudge.core.routing

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Tag
import org.mapsforge.map.datastore.Way

class ToughPathDetectorTest {
    private val point = LatLong(25.0, 121.5)

    /** 在 [point] 北方 [northM] 公尺處的東西向線條. */
    private fun way(
        northM: Double,
        vararg tags: Pair<String, String>,
    ): Way {
        val latitude = point.latitude + northM / 110_760.0
        val line = arrayOf(LatLong(latitude, 121.499), LatLong(latitude, 121.501))
        return Way(0, tags.map { Tag(it.first, it.second) }, arrayOf(line), null)
    }

    private fun path(northM: Double) = way(northM, "highway" to "path")

    private fun tough(northM: Double) = way(northM, "highway" to "path", "trail_visibility" to "bad")

    @Test
    fun `tough sac_scale values are tough`() {
        for (v in listOf("demanding_alpine_hiking", "difficult_alpine_hiking")) {
            assertTrue(v, ToughPathDetector.isTough(mapOf("sac_scale" to v)))
        }
    }

    @Test
    fun `easier sac_scale values are not tough`() {
        for (v in listOf("hiking", "mountain_hiking", "demanding_mountain_hiking", "alpine_hiking")) {
            assertFalse(v, ToughPathDetector.isTough(mapOf("sac_scale" to v)))
        }
    }

    @Test
    fun `only poor trail_visibility is tough`() {
        for (v in listOf("bad", "horrible", "no")) {
            assertTrue(v, ToughPathDetector.isTough(mapOf("trail_visibility" to v)))
        }
        for (v in listOf("excellent", "good", "intermediate")) {
            assertFalse(v, ToughPathDetector.isTough(mapOf("trail_visibility" to v)))
        }
    }

    @Test
    fun `either condition alone makes a way tough`() {
        assertTrue(ToughPathDetector.isTough(mapOf("sac_scale" to "hiking", "trail_visibility" to "no")))
        assertFalse(ToughPathDetector.isTough(mapOf("highway" to "path")))
    }

    @Test
    fun `a tough way counts within 30 m`() {
        assertTrue(ToughPathDetector.judge(point, listOf(tough(29.0))))
        assertFalse(ToughPathDetector.judge(point, listOf(tough(31.0))))
    }

    @Test
    fun `a tough way beside a nearer path counts only within 12 m of it`() {
        assertTrue(ToughPathDetector.judge(point, listOf(path(1.0), tough(12.0))))
        assertFalse(ToughPathDetector.judge(point, listOf(path(1.0), tough(14.0))))
    }

    @Test
    fun `lines that are not ways do not count as the nearest path`() {
        assertTrue(ToughPathDetector.judge(point, listOf(way(0.0, "contour_ext" to "elevation_minor"), tough(20.0))))
    }
}
