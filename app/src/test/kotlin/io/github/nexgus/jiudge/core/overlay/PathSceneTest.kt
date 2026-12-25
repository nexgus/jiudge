package io.github.nexgus.jiudge.core.overlay

import io.github.nexgus.jiudge.core.elevation.SlopeProfile
import io.github.nexgus.jiudge.core.elevation.SlopeSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import kotlin.math.hypot

class PathSceneTest {
    private fun track(
        vararg parts: List<LatLong>,
        selected: Boolean = false,
        topPass: Int = 1,
    ) = PaintedPath(PathStyleKind.TRACK, parts.toList(), isSelected = selected, topPass = topPass)

    /** [arrow] 在路線起點以東的距離, dp. 投影為每 dp 1 m. */
    private fun SceneItem.eastOf(arrow: ArrowSpot) = arrow.x - shape.x.first()

    private fun distances(item: SceneItem) = item.arrows.map { Math.round(item.eastOf(it)).toInt() }

    @Test
    fun `arrows are placed every 64 dp from 32 dp and stay clear of the end`() {
        assertEquals(listOf(32, 96, 160), distances(sceneOf(track(walk(0.0 to 0.0, 175.0 to 0.0))).items.single()))
        assertEquals(listOf(32, 96), distances(sceneOf(track(walk(0.0 to 0.0, 172.0 to 0.0))).items.single()))
        assertEquals(emptyList<Int>(), distances(sceneOf(track(walk(0.0 to 0.0, 45.0 to 0.0))).items.single()))
    }

    @Test
    fun `arrows start again on every part and point forward`() {
        val scene = sceneOf(track(walk(0.0 to 0.0, 100.0 to 0.0), walk(0.0 to 300.0, 0.0 to 200.0)))
        val arrows = scene.items.single().arrows
        val shape = scene.items.single().shape
        assertEquals(2, arrows.size)
        assertEquals(32.0, arrows[0].x - shape.x[shape.starts[0]], 0.5)
        assertEquals(32.0, arrows[1].y - shape.y[shape.starts[1]], 0.5)
        assertEquals(1.0, arrows[0].directionX, 1e-3)
        assertEquals(0.0, arrows[0].directionY, 1e-3)
        // 平面座標的 y 向南遞增.
        assertEquals(1.0, arrows[1].directionY, 1e-3)
    }

    @Test
    fun `only the pass on top has arrows`() {
        val out = walk(0.0 to 0.0, 600.0 to 0.0)
        val there = sceneOf(track(out + out.reversed(), topPass = 1)).items.single()
        assertTrue(there.arrows.count { it.directionX > 0 } >= 8)
        assertTrue(there.arrows.none { it.directionX < 0 })
        assertEquals(listOf(2, 1), there.runs.map { it.pass })
        for (top in listOf(0, 2, 5)) {
            val back = sceneOf(track(out + out.reversed(), topPass = top)).items.single()
            assertTrue(back.arrows.count { it.directionX < 0 } >= 7)
            assertTrue(back.arrows.filter { it.directionX > 0 }.all { back.eastOf(it) > 592 })
            assertEquals(listOf(1, 2), back.runs.map { it.pass })
        }
    }

    @Test
    fun `later passes are above earlier ones while recording`() {
        val out = walk(0.0 to 0.0, 600.0 to 0.0)
        val line = out + out.reversed() + out

        fun passes(topPass: Int) =
            sceneOf(track(line, topPass = topPass))
                .items
                .single()
                .runs
                .map { it.pass }
        assertEquals(listOf(1, 2, 3), passes(0))
        assertEquals(listOf(3, 2, 1), passes(1))
        assertEquals(listOf(3, 1, 2), passes(2))
    }

    @Test
    fun `arrows under another path are left out`() {
        val under = track(walk(-300.0 to 0.0, 300.0 to 0.0))
        val alone = sceneOf(under).items.single()
        val at = alone.eastOf(alone.arrows[4]) - 300
        val over = PaintedPath(PathStyleKind.PLAN, listOf(walk(at + 4 to -20.0, at + 4 to 20.0)))
        val scene = sceneOf(under, over)
        assertEquals(alone.arrows.size - 1, scene.items[0].arrows.size)
        val clear = PaintedPath(PathStyleKind.PLAN, listOf(walk(at + 6 to -20.0, at + 6 to 20.0)))
        assertEquals(alone.arrows.size, sceneOf(under, clear).items[0].arrows.size)
    }

    @Test
    fun `arrows are never closer than 14 dp to each other`() {
        val winding = List(500) { ground((it % 40) * 6.0, (it / 40) * 20.0) }
        val scene = sceneOf(track(winding), track(winding.map { LatLong(it.latitude + 0.0001, it.longitude) }))
        val arrows = scene.items.flatMap { it.arrows }
        assertTrue(arrows.size > 10)
        for ((i, a) in arrows.withIndex()) {
            for (b in arrows.drop(i + 1)) assertTrue(hypot(a.x - b.x, a.y - b.y) >= 14)
        }
    }

    @Test
    fun `each kind has one colour and both recorded states share it`() {
        val expected = listOf(0xFFB90C55, 0xFF8E24FF, 0xFF8E24FF, 0xFF212121, 0xFFB90C55).map { it.toInt() }
        val kinds =
            listOf(PathStyleKind.TRACK, PathStyleKind.PLAN, PathStyleKind.EDITING, PathStyleKind.MEASURE, PathStyleKind.RECORDING)
        assertEquals(expected, kinds.map { it.color })
    }

    @Test
    fun `paths are stacked by kind and the selected one is on top`() {
        val line = listOf(walk(0.0 to 0.0, 100.0 to 0.0))
        val selected = track(line[0], selected = true)
        val kinds = listOf(PathStyleKind.RECORDING, PathStyleKind.PLAN)
        val paths = listOf(selected) + kinds.map { PaintedPath(it, line) } + track(line[0])
        val order = stacked(paths)
        val expected = listOf(PathStyleKind.PLAN, PathStyleKind.TRACK, PathStyleKind.RECORDING, PathStyleKind.TRACK)
        assertEquals(expected, order.map { it.kind })
        assertSame(selected, order.last())
    }

    @Test
    fun `other paths are muted while one is selected or being placed`() {
        val line = listOf(walk(0.0 to 0.0, 100.0 to 0.0))
        val selected = PaintedPath(PathStyleKind.TRACK, line, isSelected = true)
        val opened = PaintedPath(PathStyleKind.PLAN, line)
        val recording = PaintedPath(PathStyleKind.RECORDING, line)
        val editing = PaintedPath(PathStyleKind.EDITING, line)

        fun muted(vararg paths: PaintedPath) = paths.filter { isMuted(it, paths.toList()) }
        assertEquals(emptyList<PaintedPath>(), muted(opened, recording))
        assertEquals(listOf(opened), muted(selected, opened, recording))
        assertEquals(listOf(opened, recording), muted(opened, recording, editing))
    }

    @Test
    fun `other paths are muted before the first point is placed`() {
        val opened = track(walk(0.0 to 0.0, 900.0 to 0.0))
        val editing = PaintedPath(PathStyleKind.EDITING, emptyList())
        val scene = SceneBuilder().update(listOf(opened, editing), samplingOf(viewOf(1.0), 1f))
        assertEquals(listOf(true), scene.items.map { it.isMuted })
    }

    @Test
    fun `unchanged paths are not traced again`() {
        val builder = SceneBuilder()
        val sampling = samplingOf(viewOf(1.0), 1f)
        val first = track(walk(0.0 to 0.0, 900.0 to 0.0))
        val second = track(walk(0.0 to 200.0, 900.0 to 200.0))
        val before = builder.update(listOf(first, second), sampling)
        val after = builder.update(listOf(second.copy(isSelected = true), first), sampling)
        assertSame(before.items[1].shape, after.items[1].shape)
        assertSame(before.items[0].shape, after.items[0].shape)
        val zoomed = builder.update(listOf(first), samplingOf(viewOf(2.0), 1f))
        assertNotSame(before.items[0].shape, zoomed.items[0].shape)
    }

    @Test
    fun `slopes are sampled once per part and continued when it grows`() {
        val calls = mutableListOf<Pair<Int, Int?>>()
        val source =
            SlopeSource { part, previous ->
                calls += part.size to previous?.samples?.size
                SlopeProfile(List(part.size) { SlopeSample(it * 5.0, 100f + it, 11f) })
            }
        val builder = SceneBuilder()
        val fixed = walk(0.0 to 0.0, 400.0 to 0.0)
        val growing = walk(0.0 to 50.0, 400.0 to 50.0)
        builder.update(listOf(track(fixed, growing.take(40))), samplingOf(viewOf(1.0), 1f))
        assertEquals(
            1,
            builder
                .withSlopes(source)
                .items
                .single()
                .slopes
                .count { it.part == 0 },
        )
        assertEquals(listOf(81 to null, 40 to null), calls)
        calls.clear()
        // 縮放改變時由原本的取樣重新合併, 不再查詢高程資料.
        assertEquals(
            2,
            builder
                .update(listOf(track(fixed, growing.take(40))), samplingOf(viewOf(2.0), 1f))
                .items
                .single()
                .slopes.size,
        )
        builder.withSlopes(source)
        assertEquals(emptyList<Pair<Int, Int?>>(), calls)
        builder.update(listOf(track(fixed, growing.take(41))), samplingOf(viewOf(2.0), 1f))
        builder.withSlopes(source)
        assertEquals(listOf<Pair<Int, Int?>>(41 to 40), calls)
        calls.clear()
        builder.forgetSlopes()
        builder.withSlopes(source)
        assertEquals(listOf(81 to null, 41 to null), calls)
    }

    @Test
    fun `only a path not shown before is new`() {
        val builder = SceneBuilder()
        val shown = walk(0.0 to 0.0, 400.0 to 0.0)
        val other = walk(0.0 to 200.0, 400.0 to 200.0)

        fun isNew(
            vararg paths: PaintedPath,
            metersPerDp: Double = 1.0,
        ): Boolean {
            builder.update(paths.toList(), samplingOf(viewOf(metersPerDp), 1f))
            return builder.hasNewPath
        }
        assertTrue(isNew(track(shown.take(40))))
        assertFalse(isNew(track(shown.take(40), selected = true)))
        assertFalse(isNew(track(shown)))
        assertFalse(isNew(track(shown), metersPerDp = 2.0))
        assertTrue(isNew(track(shown), track(other), metersPerDp = 2.0))
        assertFalse(isNew(track(other), metersPerDp = 2.0))
    }

    @Test
    fun `a shown path keeps its slope colours while a new one is added`() {
        val source = SlopeSource { part, _ -> SlopeProfile(List(part.size) { SlopeSample(it * 5.0, 100f + it, 11f) }) }
        val builder = SceneBuilder()
        val shown = track(walk(0.0 to 0.0, 400.0 to 0.0))
        val added = track(walk(0.0 to 200.0, 400.0 to 200.0))
        val sampling = samplingOf(viewOf(1.0), 1f)
        builder.update(listOf(shown), sampling)
        val before =
            builder
                .withSlopes(source)
                .items
                .single()
                .slopes
        assertTrue(before.isNotEmpty())
        val drawn = builder.update(listOf(shown, added), sampling).items.associate { it.path to it.slopes }
        assertEquals(before, drawn[shown])
        assertEquals(emptyList<SlopeRun>(), drawn[added])
    }

    @Test
    fun `a path of one point and an empty path can be shown`() {
        val point = PaintedPath(PathStyleKind.MEASURE, listOf(listOf(ground(0.0, 0.0))))
        val scene = sceneOf(point, track(), track(emptyList()), slopes = { _, _ -> SlopeProfile(listOf(SlopeSample(0.0, 10f, null))) })
        assertEquals(1, scene.items.size)
        assertEquals(emptyList<ArrowSpot>(), scene.items.single().arrows)
        assertEquals(emptyList<SlopeRun>(), scene.items.single().slopes)
    }
}
