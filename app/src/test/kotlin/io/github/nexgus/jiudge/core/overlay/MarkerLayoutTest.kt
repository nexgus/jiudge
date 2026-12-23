package io.github.nexgus.jiudge.core.overlay

import io.github.nexgus.jiudge.core.paths.PhotoMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point

class MarkerLayoutTest {
    /** 每字寬 8 像素, 高 16 像素. */
    private val text = TextSize(16.0) { it.length * 8.0 }

    private fun path(
        vararg corners: Pair<Double, Double>,
        kind: PathStyleKind = PathStyleKind.TRACK,
        photos: List<PhotoGroup> = emptyList(),
        selected: Boolean = false,
    ) = PaintedPath(kind, listOf(walk(*corners, step = 100.0)), photos = photos, isSelected = selected)

    private fun layoutOf(
        vararg paths: PaintedPath,
        metersPerPixel: Double = 10.0,
        rotation: Float = 0f,
        hasDistances: Boolean = true,
        hasPhotos: Boolean = true,
    ): MarkerLayout {
        val view = viewOf(metersPerPixel, rotation = rotation)
        return MarkerLayout.of(PathScene.of(paths.toList(), view, 1f), ScreenFrame(view, 1.0), 1f, text, hasDistances, hasPhotos)
    }

    private fun photo(at: LatLong) = PhotoGroup(listOf(PhotoMark("a.jpg", 0L, at)), null)

    private fun texts(marks: ItemMarks) = marks.distances.map { it.text }

    private fun facings(
        start: Point,
        end: Point,
        kind: PathStyleKind = PathStyleKind.TRACK,
        hasLength: Boolean = true,
    ) = MarkerLayout.flagsOf(kind, start, end, hasLength, 1.0).map { it.isEnd to it.facing }

    @Test
    fun `flags face right unless they collide`() {
        assertEquals(listOf(false to 1, true to 1), facings(Point(0.0, 0.0), Point(100.0, 1.0)))
        // 旗面重疊時, 較左者朝左.
        assertEquals(listOf(false to -1, true to 1), facings(Point(0.0, 0.0), Point(10.0, 1.0)))
        assertEquals(listOf(false to 1, true to -1), facings(Point(10.0, 0.0), Point(0.0, 1.0)))
        assertEquals(listOf(false to -1, true to 1), facings(Point(0.0, 0.0), Point(0.0, 0.0)))
        // 起點的旗面蓋住終點的位置圓圈.
        assertEquals(listOf(true to 1, false to -1), facings(Point(0.0, 0.0), Point(12.0, -25.0)))
        // 旗面的垂直範圍錯開而未蓋住圓圈.
        assertEquals(listOf(true to 1, false to 1), facings(Point(0.0, 0.0), Point(12.0, -60.0)))
    }

    @Test
    fun `the lower flag is drawn last`() {
        assertEquals(listOf(true to 1, false to 1), facings(Point(0.0, 100.0), Point(200.0, 0.0)))
    }

    @Test
    fun `some paths have one flag only`() {
        val far = Point(100.0, 0.0)
        assertEquals(listOf(false to 1), facings(Point(0.0, 0.0), far, PathStyleKind.RECORDING))
        assertEquals(listOf(true to -1), facings(Point(0.0, 0.0), far, PathStyleKind.GUIDANCE))
        assertEquals(listOf(false to 1), facings(Point(0.0, 0.0), Point(0.0, 0.0), hasLength = false))
    }

    @Test
    fun `mileage uses the smallest interval without overlaps`() {
        // 1 km 為 100 像素, 足以每公里一個.
        assertEquals(listOf("4.5 km", "1", "2", "3", "4"), texts(layoutOf(path(-2250.0 to 0.0, 2250.0 to 0.0)).items.single()))
        // 1 km 為 14 像素, 標記寬 16 像素, 改為每 2 km.
        val wide = layoutOf(path(-4550.0 to 0.0, 4550.0 to 0.0), metersPerPixel = 71.0).items.single()
        assertEquals(listOf("9.1 km", "2", "4", "6", "8"), texts(wide))
        // 總長不足 10 km 而 5 km 以下的間隔皆重疊時, 只有總距離.
        val far = layoutOf(path(0.0 to 0.0, 4900.0 to 0.0), metersPerPixel = 500.0).items.single()
        assertEquals(listOf("4.9 km"), texts(far))
    }

    @Test
    fun `mileage is centred on the actual position`() {
        val marks = layoutOf(path(0.0 to 0.0, 1500.0 to 0.0)).items.single()
        val box = marks.distances.single { it.text == "1" }.box
        val view = viewOf(10.0)
        val frame = ScreenFrame(view, 1.0)
        val at = view.toScreen(ground(1000.0, 0.0))
        assertEquals(at.x, box.centerX + frame.shiftX, 0.1)
        assertEquals(at.y, box.centerY + frame.shiftY, 0.1)
        assertEquals(8.0 + 8, box.width, 1e-6)
        assertEquals(16.0 + 2, box.height, 1e-6)
    }

    @Test
    fun `the total takes the first side without flags or photos`() {
        fun offset(layout: MarkerLayout): Pair<Int, Int> {
            val marks = layout.items.single()
            val flag = marks.flags.single { it.isEnd }
            val box = marks.distances.first().box
            return Math.round(box.centerX - flag.x).toInt() to Math.round(box.centerY - flag.y).toInt()
        }
        val beside = 6 + 3 + (6 * 8 + 8) / 2
        assertEquals(beside to 0, offset(layoutOf(path(0.0 to 0.0, 1500.0 to 0.0))))
        val right = photo(ground(1500.0 + 520, 0.0))
        assertEquals(-beside to 0, offset(layoutOf(path(0.0 to 0.0, 1500.0 to 0.0, photos = listOf(right)))))
        val left = photo(ground(1500.0 - 520, 0.0))
        assertEquals(0 to 18, offset(layoutOf(path(0.0 to 0.0, 1500.0 to 0.0, photos = listOf(right, left)))))
        val everywhere = listOf(right, left, photo(ground(1500.0, -300.0)), photo(ground(1500.0, 300.0)))
        assertEquals(beside to 0, offset(layoutOf(path(0.0 to 0.0, 1500.0 to 0.0, photos = everywhere))))
        // 照片標記關閉時不避讓.
        val hidden = layoutOf(path(0.0 to 0.0, 1500.0 to 0.0, photos = listOf(right)), hasPhotos = false)
        assertEquals(beside to 0, offset(hidden))
        assertEquals(emptyList<PhotoSpot>(), hidden.items.single().photos)

        // 準心在終點或移動終點時, 讓出準心圓圈.
        val ends = listOf(PathPoint(ground(0.0, 0.0)), PathPoint(ground(1500.0, 0.0)))
        for (end in listOf(ends[1].copy(isAtCrosshair = true), ends[1].copy(isMoving = true))) {
            val edited = path(0.0 to 0.0, 1500.0 to 0.0, kind = PathStyleKind.EDITING).copy(points = listOf(ends[0], end))
            assertEquals(48, offset(layoutOf(edited)).first)
        }
    }

    @Test
    fun `mileage gives way to photos and points`() {
        val covered = path(0.0 to 0.0, 3500.0 to 0.0, photos = listOf(photo(ground(2000.0, 100.0))))
        assertEquals(listOf("3.5 km", "1", "3"), texts(layoutOf(covered).items.single()))
        val points = listOf(0.0, 1050.0, 3500.0).map { PathPoint(ground(it, 0.0)) }
        val plan = path(0.0 to 0.0, 3500.0 to 0.0, kind = PathStyleKind.PLAN).copy(points = points)
        val marks = layoutOf(plan).items.single()
        assertEquals(listOf("3.5 km", "2", "3"), texts(marks))
        assertEquals(1, marks.points.size)
    }

    @Test
    fun `the selected path is labelled first`() {
        val line = arrayOf(0.0 to 0.0, 3500.0 to 0.0)
        val layout = layoutOf(path(*line, selected = true), path(*line))
        assertEquals(emptyList<String>(), texts(layout.items[0]))
        assertEquals(4, texts(layout.items[1]).size)
    }

    @Test
    fun `recordings and the way back have no distances`() {
        for (kind in listOf(PathStyleKind.RECORDING, PathStyleKind.GUIDANCE)) {
            assertEquals(emptyList<String>(), texts(layoutOf(path(0.0 to 0.0, 3500.0 to 0.0, kind = kind)).items.single()))
        }
        assertEquals(emptyList<String>(), texts(layoutOf(path(0.0 to 0.0, 3500.0 to 0.0), hasDistances = false).items.single()))
    }

    @Test
    fun `labels stay upright and clear of each other when the map turns`() {
        val layout = layoutOf(path(-2250.0 to 0.0, 2250.0 to 0.0), rotation = 90f)
        val boxes =
            layout.items
                .single()
                .distances
                .map { it.box }
        assertTrue(boxes.all { it.width >= 16.0 && it.height == 18.0 })
        assertEquals(boxes[1].centerX, boxes[2].centerX, 1.0)
        for ((a, b) in boxes.zipWithNext()) assertFalse(a.intersects(b))
    }

    @Test
    fun `points show what can be done with them`() {
        val at = listOf(0.0, 500.0, 1000.0, 1500.0, 2000.0, 2500.0).map { ground(it, 0.0) }
        val points =
            listOf(
                PathPoint(at[0]),
                PathPoint(at[1], isImported = true),
                PathPoint(at[2], isAtCrosshair = true),
                PathPoint(at[3], isMoving = true),
                PathPoint(at[4]),
                PathPoint(at[5]),
            )

        fun marks(kind: PathStyleKind) = layoutOf(PaintedPath(kind, listOf(at), points)).items.single().points
        val editing = marks(PathStyleKind.EDITING)
        assertEquals(listOf(true, false, false), editing.map { it.isSquare })
        assertEquals(listOf(false, true, false), editing.map { it.isFilled })
        assertEquals(listOf(5.0, 6.0, 6.0), editing.map { it.radiusDp })
        assertEquals(listOf(4.0, 4.0, 4.0), marks(PathStyleKind.PLAN).map { it.radiusDp })
        assertTrue(marks(PathStyleKind.PLAN).none { it.isSquare })
        assertEquals(listOf(5.0, 5.0, 5.0), marks(PathStyleKind.MEASURE).map { it.radiusDp })
    }
}
