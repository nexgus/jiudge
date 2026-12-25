package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.elevation.Elevation
import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.parts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class VideoContentTest {
    /** 每向東 10 m 上升 1 m. */
    private fun contentOf(
        path: SavedPath,
        hasElevation: Boolean = true,
    ): Pair<VideoContent, RouteSamples> {
        val plane = LocalPlane(ORIGIN)
        val samples = RouteSamples.of(path.parts(), plane)

        fun height(longitude: Double) = (100 + plane.x(longitude) / 10).toFloat()
        val times = shownTimes(path)
        val stats =
            TraceStatsCalculator.compute(path.parts(), times, times?.let { path.sections.map { it.endedAt } }) { _, longitude ->
                if (hasElevation) Elevation.Value(height(longitude)) else Elevation.Unreadable
            }
        val elevations = if (hasElevation) samples.points.map { height(it.longitude) } else null
        return VideoContent.of(path, stats, samples, elevations, ZoneOffset.ofHours(8)) to samples
    }

    private fun VideoContent.labels() = readouts.map { it(0).label } to totals.map { it.label }

    @Test
    fun `track with times and elevations shows every item`() {
        val (content, samples) = contentOf(recorded(listOf(Triple(0.0, 0.0, 0), Triple(2_000.0, 0.0, 3_600))))

        assertEquals("2025-12-19", content.day)
        assertEquals(
            listOf("距離", "時刻", "海拔") to listOf("距離", "總時間", "最高海拔", "累計爬升", "累計下降"),
            content.labels(),
        )
        assertEquals(listOf("0", "10:40", "100"), content.readouts.map { it(0).value })
        val middle = samples.distanceM.indexOfFirst { it >= 1_001 }
        assertEquals(listOf("1.0", "11:10", "200"), content.readouts.map { it(middle).value })
        assertEquals("公里", content.readouts[0](middle).unit)
        assertEquals("公尺", content.readouts[0](middle - 5).unit)
        assertEquals(listOf("2.0", "1:00:00", "300"), content.totals.take(3).map { it.value })
    }

    @Test
    fun `track without times shows neither the date nor the times`() {
        val (content, _) = contentOf(recorded(listOf(Triple(0.0, 0.0, null), Triple(2_000.0, 0.0, null))))

        assertNull(content.day)
        assertEquals(listOf("距離", "海拔") to listOf("距離", "最高海拔", "累計爬升", "累計下降"), content.labels())
    }

    @Test
    fun `imported track whose times go backwards shows no times`() {
        val points = listOf(Triple(0.0, 0.0, 0), Triple(1_000.0, 0.0, 900), Triple(2_000.0, 0.0, 300))

        assertNull(shownTimes(recorded(points, origin = SavedPath.ORIGIN_IMPORT)))
        assertNotNull(shownTimes(recorded(points)))
    }

    @Test
    fun `items based on the elevation are left out when it is unreadable`() {
        val (content, _) = contentOf(recorded(listOf(Triple(0.0, 0.0, 0), Triple(2_000.0, 0.0, 3_600))), hasElevation = false)

        assertEquals(listOf("距離", "時刻") to listOf("距離", "總時間"), content.labels())
    }

    @Test
    fun `section without times shows a dash and the gap is not counted`() {
        val path =
            recorded(
                listOf(Triple(0.0, 0.0, 0), Triple(1_000.0, 0.0, 600)),
                listOf(Triple(3_000.0, 0.0, null), Triple(4_000.0, 0.0, null)),
            )
        val (content, samples) = contentOf(path)

        assertEquals("10:40", content.readouts[1](0).value)
        assertEquals("--", content.readouts[1](samples.size - 1).value)
        assertEquals("2.0", content.totals[0].value)
        assertEquals("2.0", content.readouts[0](samples.size - 1).value)
    }

    @Test
    fun `clock of a later section follows its own times`() {
        val path =
            recorded(
                listOf(Triple(0.0, 0.0, 0), Triple(1_000.0, 0.0, 600)),
                listOf(Triple(1_000.0, 500.0, 7_200), Triple(2_000.0, 500.0, 7_800)),
            )
        val (content, samples) = contentOf(path)
        val second = samples.section.indexOfFirst { it == 1 }

        assertEquals("12:40", content.readouts[1](second).value)
        assertEquals("12:50", content.readouts[1](samples.size - 1).value)
    }

    @Test
    fun `name is wrapped by its width`() {
        val width = { text: String -> text.length * 10f }

        assertEquals(listOf("大屯山"), wrapName("大屯山", 30f, width))
        assertEquals(listOf("大屯山", "西峰"), wrapName("大屯山西峰", 35f, width))
        assertEquals(listOf("甲", "乙"), wrapName("甲乙", 5f, width))
        // 由兩個字元組成的文字不拆開.
        assertEquals(listOf("山\uD83D\uDEB6", "路"), wrapName("山\uD83D\uDEB6路", 35f, width))
    }

    @Test
    fun `source that is too long is continued after its label`() {
        val width = { text: String -> text.length * 10f }

        assertEquals(listOf(IndentedLine("地圖：魯地圖", 0f)), wrapSource("地圖：魯地圖", 100f, width))
        assertEquals(
            listOf(IndentedLine("樣式：甲乙丙丁", 0f), IndentedLine("（戊己庚）", 30f)),
            wrapSource("樣式：甲乙丙丁（戊己庚）", 90f, width),
        )
        val long = wrapSource("樣式：" + "字".repeat(30), 100f, width)
        assertTrue(long.all { width(it.text) + it.indent <= 100f })
        assertEquals("樣式：" + "字".repeat(30), long.joinToString("") { it.text })
    }

    @Test
    fun `flags face right unless they collide or leave the picture`() {
        fun at(
            x: Double,
            y: Double,
        ) = ScreenPoint(x, y, 1_000.0)

        assertEquals(FlagSides(1, 1), FlagSides.choose(listOf(at(200.0, 900.0) to at(700.0, 600.0))))
        assertEquals(FlagSides(-1, 1), FlagSides.choose(listOf(at(500.0, 900.0) to at(505.0, 902.0))))
        assertEquals(FlagSides(1, -1), FlagSides.choose(listOf(at(200.0, 900.0) to at(1_060.0, 600.0))))
        assertEquals(FlagSides(-1, 1), FlagSides.choose(listOf(at(1_060.0, 900.0) to at(300.0, 600.0))))
    }

    @Test
    fun `progress never decreases and ends at one hundred`() {
        val reported = mutableListOf<Int>()
        val progress = VideoProgress(45.0) { reported += it }
        progress.advance(VideoStep.FAR_TEXTURE)
        progress.advance(VideoStep.NEAR_TEXTURE)
        progress.advance(VideoStep.FRAMES, 0.5)
        progress.advance(VideoStep.FRAMES, 0.2)
        progress.advance(VideoStep.SCENE)
        progress.advance(VideoStep.MIDDLE_TEXTURE)
        progress.advance(VideoStep.TERRAIN)
        progress.advance(VideoStep.FRAMES)
        assertTrue(reported.last() < 100)
        progress.advance(VideoStep.PUBLISH)

        assertEquals(100, reported.last())
        assertEquals(reported.distinct().sorted(), reported)
    }
}
