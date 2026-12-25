package io.github.nexgus.jiudge.core.profile

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.nexgus.jiudge.core.elevation.Profile
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.places.PlaceKind
import io.github.nexgus.jiudge.core.places.ProfileMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong

/** 1 dp 為 1 px, 每字寬 10 px, 高 14 px. 繪圖區因此為 x 72 至 372, y 22 至 222. */
class ChartLayoutTest {
    private val flat = profile(*Array(101) { sample(it * 30, 500) })
    private val climb = profile(*Array(101) { sample(it * 30, it * 10) })

    @Test
    fun `plot leaves room for the axis labels`() {
        assertEquals(Rect(72f, 22f, 372f, 222f), layout(flat).plot)
    }

    @Test
    fun `plot leaves room for wide axis labels of a very long path`() {
        val layout = layout(profile(sample(0, 10), sample(250_000, 900), sample(490_000, 10)))
        val widest = layout.elevation.ticks.maxOf { it.label.length } * 10f

        assertTrue(widest > 60f)
        assertEquals(widest + 12f, layout.plot.left, 0f)
    }

    @Test
    fun `vertical exaggeration is limited to 25 times`() {
        val layout = layout(profile(sample(0, 10), sample(18_600, 237), sample(37_200, 10)))
        val perMeterY = layout.plot.height / (layout.elevation.high - layout.elevation.low)
        val perMeterX = layout.plot.width / 37_200.0

        assertTrue(perMeterY / perMeterX <= 25)
        assertTrue(layout.elevation.low <= 10 && layout.elevation.high >= 237)
    }

    @Test
    fun `resting does not stretch the elevation axis`() {
        // 停留期間沒有移動, 以 300 m 計算誇大的上限, 範圍不小於 300 * 200 / (25 * 300) = 8 m.
        val rest = profile(sample(0, 500, elapsedMin = 0), sample(30, 501, elapsedMin = 60))
        val layout = layout(rest, axis = Axis.TIME, viewport = Viewport(10 * 60_000.0, 20 * 60_000.0))

        assertTrue(layout.elevation.high - layout.elevation.low >= 8)
    }

    @Test
    fun `elevation axis follows the visible part including its edges`() {
        // 可見範圍 1000 至 2000 m 之內沒有取樣點, 曲線由 200 m 升至 400 m.
        val climb = profile(sample(0, 0), sample(5000, 1000), sample(10_000, 0))
        val layout = layout(climb, viewport = Viewport(1000.0, 2000.0))

        assertEquals(200.0, layout.elevation.low, 0.0)
        assertEquals(400.0, layout.elevation.high, 0.0)
    }

    @Test
    fun `thinning keeps the ends and extremes of each pixel column`() {
        val line = listOf(1.0 to 5, 1.1 to 9, 1.2 to 7, 1.3 to 2, 1.4 to 3, 1.9 to 4, 40.0 to 4, 40.5 to 6, 41.0 to 6)
        val expected = listOf(1.0 to 5, 1.1 to 9, 1.3 to 2, 1.9 to 4, 40.0 to 4, 40.5 to 6, 41.0 to 6)

        fun offsets(points: List<Pair<Double, Int>>) = points.map { (x, y) -> Offset(x.toFloat(), y.toFloat()) }
        assertEquals(offsets(expected), ChartLayout.thin(offsets(line)))
    }

    @Test
    fun `name is placed above the mark, or below when that is taken`() {
        val marks = listOf(mark(50, "甲", elevationM = 3000), mark(50, "乙", elevationM = 2000))

        assertEquals(listOf(Side.ABOVE, Side.BELOW), layout(flat, marks).marks.map(::side))
    }

    @Test
    fun `name at either end stays inside the plot`() {
        val marks = layout(flat, listOf(mark(0, "登山口"), mark(100, "登山口"))).marks

        assertEquals(listOf(Side.RIGHT, Side.LEFT), marks.map(::side))
    }

    @Test
    fun `names that find no room are left out by priority`() {
        // 五個標記擠在 12 px 之內, 名稱依山頭 (高者在前), 其他的順序取得位置.
        val marks =
            listOf(
                mark(48, "瀑布瀑布瀑布", kind = PlaceKind.WATERFALL),
                mark(49, "低山低山低山", elevationM = 900),
                mark(50, "高山高山高山", elevationM = 3000),
                mark(51, "中山中山中山", elevationM = 2000),
                mark(52, "無高度的山頭", elevationM = null),
            )
        val placed = layout(flat, marks).marks

        assertEquals(listOf("高山高山高山", "中山中山中山", "低山低山低山", "無高度的山頭", "瀑布瀑布瀑布"), placed.map { it.mark.name })
        assertEquals("高山高山高山", placed.first().name!!.text)
        assertNull(placed.last().name)
        val names = placed.mapNotNull { it.name?.bounds }
        names.forEachIndexed { i, name ->
            assertFalse(names.drop(i + 1).any(name::overlaps))
            assertFalse(placed.any { it.bounds.overlaps(name) })
        }
    }

    @Test
    fun `zooming in gives room to more names`() {
        val marks = listOf(mark(44, "甲甲甲甲甲甲"), mark(48, "乙乙乙乙乙乙"), mark(52, "丙丙丙丙丙丙"))

        assertTrue(layout(flat, marks).marks.any { it.name == null })
        assertTrue(layout(flat, marks, viewport = Viewport(1280.0, 1600.0)).marks.none { it.name == null })
    }

    @Test
    fun `long name is cut after eight characters`() {
        assertEquals("七星山冷水坑登山", ChartLayout.shorten("七星山冷水坑登山"))
        assertEquals("七星山冷水坑登山…", ChartLayout.shorten("七星山冷水坑登山口"))
        // 𡶐 在 UTF-16 中佔兩個單元.
        assertEquals("𡶐𡶐𡶐𡶐𡶐𡶐𡶐𡶐…", ChartLayout.shorten("𡶐".repeat(9)))
    }

    @Test
    fun `mark outside the range or without elevation is not shown`() {
        val gap = profile(sample(0, 500), sample(30, 500), sample(60, null), sample(90, 500))

        assertEquals(
            listOf("乙"),
            layout(gap, listOf(mark(0, "甲"), mark(1, "乙"), mark(2, "丙")), viewport = Viewport(20.0, 90.0)).marks.map {
                it.mark.name
            },
        )
    }

    @Test
    fun `tap picks the nearest mark within 24 dp of its centre`() {
        val layout = layout(flat, listOf(mark(50, "甲"), mark(55, "乙")))
        val (first, second) = layout.marks

        assertEquals("甲", layout.markAt(first.center + Offset(5f, 20f))?.name)
        assertEquals("乙", layout.markAt(second.center - Offset(5f, 20f))?.name)
        assertNull(layout.markAt(first.center - Offset(25f, 0f)))
    }

    @Test
    fun `drag snaps to a mark within 8 dp horizontally`() {
        // 取樣點 n 位於 x = 72 + 3n.
        val layout = layout(flat, listOf(mark(50, "甲")))

        val placed = layout.marks.single()
        assertEquals(222f, placed.center.x, 0f)
        val near = listOf(214f, 217f, 222f, 227f, 230f)
        assertEquals(List(near.size) { "甲" }, near.map { layout.markNear(it)?.name })
        assertNull(layout.markNear(213.5f))
        assertNull(layout.markNear(230.5f))
    }

    @Test
    fun `drag snaps to the horizontally nearest mark`() {
        // 兩個標記在 x = 222 與 237, 高度不同. 距離相同時取名稱優先者, 即海拔高的山頭.
        val marks = listOf(mark(50, "甲", elevationM = 2000), mark(55, "乙", elevationM = 3000))
        val layout = layout(climb, marks)

        assertEquals("甲", layout.markNear(229f)?.name)
        assertEquals("乙", layout.markNear(230f)?.name)
        assertEquals("乙", layout.markNear(229.5f)?.name)
    }

    @Test
    fun `drag does not snap to a mark outside the visible range`() {
        // 取樣點 20 位於繪圖區左緣之外 5 px.
        val layout = layout(flat, listOf(mark(20, "甲")), viewport = Viewport(610.0, 1210.0))

        assertNull(layout.markNear(layout.plot.left))
    }

    @Test
    fun `drag snaps to a mark on the time axis`() {
        val timed = profile(*Array(101) { sample(it * 30, 500, elapsedMin = it) })
        val layout = layout(timed, listOf(mark(50, "甲")), axis = Axis.TIME, viewport = Viewport(0.0, 100 * 60_000.0))

        assertEquals("甲", layout.markNear(230f)?.name)
        assertNull(layout.markNear(230.5f))
    }

    @Test
    fun `snapping leaves the neighbouring samples free at the zoom limit`() {
        val timed = profile(*Array(101) { sample(it * 30, 500, elapsedMin = it) })
        val zoomed =
            listOf(
                Axis.DISTANCE to Viewport(1350.0, 1350.0 + Axis.DISTANCE.minSpan),
                Axis.TIME to Viewport(47.5 * 60_000, 47.5 * 60_000 + Axis.TIME.minSpan),
            )
        for ((axis, viewport) in zoomed) {
            val layout = layout(timed, listOf(mark(50, "甲")), axis = axis, viewport = viewport)

            assertEquals("甲", layout.markNear(layout.cursorX(50)!!)?.name)
            assertNull(layout.markNear(layout.cursorX(49)!!))
            assertNull(layout.markNear(layout.cursorX(51)!!))
        }
    }

    @Test
    fun `cursor follows the finger in the visible range`() {
        val layout = layout(flat, viewport = Viewport(600.0, 1200.0))

        assertEquals(listOf(20, 30, 40), listOf(0f, 222f, 400f).map(layout::sampleAt))
        assertNull(layout.cursorPoint(19))
        assertEquals(222f, layout.cursorPoint(30)!!.x, 0.01f)
    }

    @Test
    fun `cursor information goes to the end farthest from the cursor`() {
        // 曲線在中央的高度, 上緣與下緣皆未被佔用.
        val layout = layout(flat)
        assertEquals(LEFT, layout.infoPosition(BOX, cursor = 90)!!.left, 0.01f)
        assertEquals(RIGHT, layout.infoPosition(BOX, cursor = 10)!!.right, 0.01f)
    }

    @Test
    fun `cursor information stays off the curve`() {
        // 曲線由左下升至右上, 只有左上與右下未被佔用.
        val climb = layout(climb)
        assertEquals(Rect(Offset(LEFT, TOP), BOX), climb.infoPosition(BOX, cursor = 90))
        assertEquals(Rect(Offset(RIGHT - BOX.width, BOTTOM - BOX.height), BOX), climb.infoPosition(BOX, cursor = 10))
        assertNull(climb.infoPosition(Size(200f, 150f), cursor = 50))
        assertNull(climb.infoPosition(Size(400f, 20f), cursor = 50))
    }

    @Test
    fun `cursor information fits between the ends`() {
        // 兩端各有高峰, 之間為低谷: 上緣只有中央可用.
        val valley = layout(profile(*Array(101) { sample(it * 30, if (it in 25..75) 0 else 1000) }))
        val box = Size(80f, 120f)

        val at = valley.infoPosition(box, cursor = 40)!!
        assertEquals(TOP, at.top, 0.01f)
        // 不遮住游標的垂直線.
        assertTrue(at.left > valley.cursorX(40)!!)
        assertTrue(at.right < valley.cursorX(75)!!)
    }

    @Test
    fun `cursor information avoids marks before the cursor line`() {
        // 地點在左右兩端的上緣與下緣附近時, 寧可遮住游標的垂直線.
        val marks = listOf(mark(2, "甲甲甲"), mark(98, "乙乙乙"))
        val low = layout(profile(*Array(101) { sample(it * 30, if (it in 5..95) 0 else 1000) }), marks)
        val box = Size(200f, 60f)

        val at = low.infoPosition(box, cursor = 50)!!
        assertTrue(low.cursorX(50)!! in at.left..at.right)
        assertFalse(low.marks.any { it.bounds.overlaps(at) || it.name?.bounds?.overlaps(at) == true })
    }

    @Test
    fun `cursor information keeps its place while the cursor passes the middle`() {
        val layout = layout(flat)
        var at: Rect? = null
        val lefts =
            (listOf(30) + (45..55) + (55 downTo 45)).map { cursor ->
                at = layout.infoPosition(BOX, cursor, at)
                at!!.left
            }

        assertEquals(1, lefts.distinct().size)
        // 游標到達資訊之下時, 資訊移到另一端.
        assertEquals(LEFT, layout.infoPosition(BOX, cursor = 90, previous = at)!!.left, 0.01f)
    }

    @Test
    fun `cursor information that changes its size stays at the same end`() {
        val layout = layout(flat)
        val at = layout.infoPosition(BOX, cursor = 30)!!

        assertEquals(RIGHT, layout.infoPosition(Size(140f, 74f), cursor = 45, previous = at)!!.right, 0.01f)
    }

    private enum class Side { ABOVE, BELOW, RIGHT, LEFT }

    private fun side(placed: PlacedMark): Side? {
        val name = placed.name?.bounds ?: return null
        return when {
            name.bottom <= placed.bounds.top -> Side.ABOVE
            name.top >= placed.bounds.bottom -> Side.BELOW
            name.left >= placed.bounds.right -> Side.RIGHT
            else -> Side.LEFT
        }
    }

    private fun layout(
        profile: Profile,
        marks: List<ProfileMark> = emptyList(),
        axis: Axis = Axis.DISTANCE,
        viewport: Viewport = Viewport(0.0, profile.samples.last().distanceM),
    ) = ChartLayout(
        size = Size(384f, 249f),
        series = ChartSeries(profile, axis, viewport.end),
        marks = marks,
        viewport = viewport,
        scale = ChartScale(density = 1f, textPx = 12f),
        text = ChartText(height = 14f) { it.length * 10f },
    )

    private fun mark(
        sample: Int,
        name: String,
        kind: PlaceKind = PlaceKind.SUMMIT,
        elevationM: Int? = 1000,
    ) = ProfileMark(sample, Place(name, kind.code, elevationM, LatLong(24.0, 121.0), null))

    private companion object {
        val BOX = Size(120f, 60f)
        const val LEFT = 80f
        const val TOP = 30f
        const val RIGHT = 364f
        const val BOTTOM = 214f
    }
}
