package io.github.nexgus.jiudge.feature.stats

import io.github.nexgus.jiudge.core.elevation.Profile
import io.github.nexgus.jiudge.core.elevation.ProfileSample
import io.github.nexgus.jiudge.core.elevation.TimeStats
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.places.ProfileMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import java.time.ZoneId

class StatsModelTest {
    private val zone = ZoneId.of("Asia/Taipei")
    private val at = LatLong(24.0, 121.0)

    // 2026-10-09 07:19:20.
    private val start = 1_791_501_560_000L

    private fun sample(
        elevation: Float?,
        timeMs: Long? = null,
        elapsedMs: Long? = null,
        slope: Float? = null,
    ) = ProfileSample(3_424.6, elapsedMs, timeMs, elevation, slope, at)

    private val time = TimeStats(start, start + 37_000_000, 36_610_900, 30_000_950, 0.5, null, 2.777_8)

    private fun stats(
        elevation: Float? = 500f,
        time: TimeStats? = null,
    ) = TraceStats(
        distanceM = 3_424.6,
        ascentM = 1_234.4,
        descentM = 987.5,
        uphillM = 999.4,
        downhillM = 1_500.0,
        maxElevationM = 1_119.6f,
        minElevationM = 420.4f,
        profile = Profile(listOf(sample(elevation), sample(elevation)), emptyList()),
        time = time,
    )

    private fun List<StatGroup>.values() = flatMap { it.items }.associate { it.label to it.value }

    @Test
    fun `a planned path has no time and speed`() {
        val groups = statGroups(stats(), zone)
        assertEquals(listOf("距離與高程"), groups.map { it.title })
        assertEquals(
            mapOf(
                "距離" to "3.42 km",
                "累計爬升" to "1234 m",
                "累計下降" to "988 m",
                "上坡里程" to "999 m",
                "下坡里程" to "1.50 km",
                "最高海拔" to "1120 m",
                "最低海拔" to "420 m",
                "高低差" to "700 m",
            ),
            groups.values(),
        )
    }

    @Test
    fun `a track has time and speed`() {
        val groups = statGroups(stats(time = time), zone)
        assertEquals(listOf("距離與高程", "時間", "速度"), groups.map { it.title })
        assertEquals(
            mapOf(
                "開始時刻" to "2026-10-09 07:19",
                "結束時刻" to "2026-10-09 17:36",
                "總時間" to "10:10:10",
                "移動時間" to "8:20:00",
                "靜止時間" to "1:50:10",
                "平均速率" to "1.8 km/h",
                "移動均速" to "--",
                "最高速率" to "10.0 km/h",
            ),
            groups.drop(1).values(),
        )
    }

    @Test
    fun `figures from the elevation are missing when it cannot be read`() {
        val unreadable =
            stats(elevation = null).copy(
                ascentM = null,
                descentM = null,
                uphillM = null,
                downhillM = null,
                maxElevationM = null,
                minElevationM = null,
            )
        val values = statGroups(unreadable, zone).values()
        assertEquals("3.42 km", values["距離"])
        assertEquals(setOf("--"), (values - "距離").values.toSet())
        assertEquals(listOf("3.42 km", "--", "--"), summaryItems(unreadable).map { it.value })
        assertFalse(StatsUi(stats = unreadable).hasElevation)
        assertEquals(listOf("--", "--", "--"), summaryItems(null).map { it.value })
    }

    @Test
    fun `durations are written as hours, minutes and seconds`() {
        assertEquals("0:00:00", durationText(999))
        assertEquals("0:01:05", durationText(65_000))
        assertEquals("123:59:59", durationText(446_399_999))
    }

    @Test
    fun `the cursor lists the clock and the elapsed time only for a track`() {
        assertEquals(
            listOf("距離" to "3.42 km", "海拔" to "501 m", "坡度" to "-12°"),
            cursorItems(sample(500.6f, slope = -12.4f), zone).map { it.label to it.value },
        )
        assertEquals(
            listOf("距離" to "3.42 km", "海拔" to "--", "坡度" to "--", "時刻" to "07:19:20", "經過時間" to "1:00:01"),
            cursorItems(sample(null, start, 3_601_000), zone).map { it.label to it.value },
        )
    }

    @Test
    fun `the time axis needs both an elevation and a duration`() {
        assertTrue(StatsUi(stats = stats(time = time)).canSelectTime)
        assertFalse(StatsUi(stats = stats(time = time.copy(totalMs = 0))).canSelectTime)
        assertFalse(StatsUi(stats = stats(elevation = null, time = time)).canSelectTime)
        assertFalse(StatsUi(stats = stats()).canSelectTime)
    }

    @Test
    fun `the tapped place wins over the others at the same sample`() {
        val own = ProfileMark("休息", 1, "0a1b2c3d", null)
        val summit = ProfileMark("大屯山", 1, null, Place("大屯山", "summit", 1092, at, null))
        val ui = StatsUi(stats = stats(), marks = listOf(own, summit), cursor = 1)
        assertEquals(own, ui.cursorMark)
        assertEquals(summit, ui.copy(picked = summit).cursorMark)
        // 改名後仍為同一個地點.
        assertEquals(own, ui.copy(picked = own.copy(name = "舊名")).cursorMark)
        assertNull(ui.copy(cursor = 0).cursorMark)
        assertEquals(listOf("改名", "移除"), ui.placeActions.map { it.label })
        assertEquals(listOf("移除"), ui.copy(picked = summit).placeActions.map { it.label })
        assertEquals(listOf("加入地點"), ui.copy(cursor = 0).placeActions.map { it.label })
        assertEquals(emptyList<PlaceAction>(), ui.copy(cursor = null).placeActions)
        assertEquals("自行加入", own.kindName)
        assertEquals("山頭", summit.kindName)
    }
}
