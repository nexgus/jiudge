package io.github.nexgus.jiudge.feature.stats

import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.elevation.Elevation
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.paths.AddedPlace
import io.github.nexgus.jiudge.core.paths.HiddenPlace
import io.github.nexgus.jiudge.core.paths.PlanSegment
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.TrackPoint
import io.github.nexgus.jiudge.core.paths.TrackSection
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.places.PlaceIndexState
import io.github.nexgus.jiudge.core.profile.Axis
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.FakePreferences
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.StatsAxis
import io.github.nexgus.jiudge.ui.SnackbarAction
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong

class StatsScreenStateTest {
    private class FakeSource : StatsSource {
        override val placeIndex = MutableStateFlow<PlaceIndexState>(PlaceIndexState.Ready)
        val files = mutableMapOf<String, SavedPath>()
        var edited: SavedPath? = null
        var index: List<Place> = emptyList()
        var error: ErrorCode? = null
        var elevation: Elevation = Elevation.Value(500f)

        /** 取代時改用的檔名. */
        var movedTo: String? = null
        var writeGate: CompletableDeferred<Unit>? = null
        var loadGate: CompletableDeferred<Unit>? = null
        var computed = 0
        val replaced = mutableListOf<Pair<String, String>>()

        override fun editing() = edited!!

        override suspend fun load(file: String): SavedPath {
            loadGate?.await()
            return files[file] ?: throw JiudgeException(ErrorCode.NOT_FOUND)
        }

        override suspend fun replace(
            file: String,
            path: SavedPath,
        ): String {
            writeGate?.await()
            error?.let { throw JiudgeException(it) }
            if (files.remove(file) == null) throw JiudgeException(ErrorCode.NOT_FOUND)
            val saved = movedTo ?: file
            files[saved] = path
            return saved
        }

        override suspend fun onReplaced(
            file: String,
            saved: String,
        ) {
            replaced += file to saved
        }

        override fun compute(path: SavedPath): TraceStats {
            computed++
            val times = path.sections.map { section -> section.points.map { it.timeMs } }.takeIf { path.kind == PathKind.TRACK }
            return TraceStatsCalculator.compute(path.parts(), times, times?.map { null }) { _, _ -> elevation }
        }

        override fun places() = index.takeIf { placeIndex.value == PlaceIndexState.Ready }
    }

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val settings = AppSettings(FakePreferences())
    private val source = FakeSource()
    private val messages = mutableListOf<Pair<String, SnackbarAction?>>()
    private val state =
        StatsScreenState(scope, settings, source, { text, action -> messages += text to action }, Dispatchers.Unconfined)
    private val ui get() = state.ui.value

    // 往北再原路返回, 因此經過 summit 兩次.
    private val out = List(21) { LatLong(24.0 + it * 0.0005, 121.0) }
    private val line = out + out.dropLast(1).reversed()
    private val summit = Place("大屯山", "summit", 1092, LatLong(24.005, 121.0), null)

    @After
    fun tearDown() = scope.cancel()

    private fun track(
        name: String = "a",
        stepMs: Long = 60_000,
    ) = SavedPath(
        name,
        PathKind.TRACK,
        1,
        SavedPath.ORIGIN_JIUDGE,
        sections = listOf(TrackSection(line.mapIndexed { i, p -> TrackPoint(p.latitude, p.longitude, 1_000 + i * stepMs) })),
    )

    private fun plan(name: String) = SavedPath(name, PathKind.PLAN, 1, SavedPath.ORIGIN_JIUDGE, segments = listOf(PlanSegment(line)))

    private fun open(path: SavedPath = track()) {
        source.files["a.jsonl"] = path
        state.show(StatsTarget.Saved("a.jsonl"))
    }

    private fun add(
        name: String,
        sample: Int,
    ) {
        state.moveCursor(sample)
        state.openAdd()
        state.confirmName(name)
    }

    private fun undo(message: Int = messages.lastIndex) = messages[message].second!!.onClick()

    private fun saved(file: String = "a.jsonl") = source.files.getValue(file)

    @Test
    fun `a saved track shows its name and can be edited`() {
        open(track("大屯山"))
        assertEquals("大屯山", ui.title)
        assertTrue(ui.isTrack && ui.canEditPlaces && ui.hasElevation)
        assertFalse(ui.canRestorePlaces)
    }

    @Test
    fun `the path being edited cannot be edited here but keeps its places`() {
        val hidden = HiddenPlace(summit.name, summit.kind, summit.at)
        val added = AddedPlace("0a1b2c3d", "休息", line[4], 220.0)
        source.index = listOf(summit)
        source.edited = plan("原名").copy(added = listOf(added), hidden = listOf(hidden))
        state.show(StatsTarget.Editing)
        assertEquals("原名", ui.title)
        assertFalse(ui.isTrack || ui.canEditPlaces || ui.canRestorePlaces)
        assertEquals(listOf("休息"), ui.marks.map { it.name })

        source.edited = plan("")
        state.show(StatsTarget.Editing)
        assertEquals("新規劃", ui.title)
    }

    @Test
    fun `the title is shown while calculating`() {
        source.loadGate = CompletableDeferred()
        open()
        assertEquals(StatsUi(), ui)
        source.loadGate!!.complete(Unit)
        assertEquals("a", ui.title)
    }

    @Test
    fun `failures are told with the reason`() {
        state.show(StatsTarget.Saved("none.jsonl"))
        assertEquals(ErrorCode.NOT_FOUND.reason, ui.failure)
        assertNull(ui.stats)
        state.show(null)
        assertEquals(StatsUi(), ui)
    }

    @Test
    fun `closing discards the result of a reading in progress`() {
        val gate = CompletableDeferred<Unit>()
        source.loadGate = gate
        open()
        state.show(null)
        source.loadGate = null
        gate.complete(Unit)
        assertEquals(StatsUi(), ui)
        assertEquals(0, source.computed)
    }

    @Test
    fun `the axis is remembered`() {
        open()
        assertEquals(Axis.DISTANCE, ui.axis)
        state.moveCursor(5)
        state.selectAxis(Axis.TIME)
        assertEquals(5, ui.cursor)
        assertEquals(StatsAxis.TIME, settings.statsAxis)
        state.show(null)
        open()
        assertEquals(Axis.TIME, ui.axis)
    }

    @Test
    fun `paths without a time axis use the distance and keep the remembered axis`() {
        settings.statsAxis = StatsAxis.TIME
        open(track(stepMs = 0))
        assertEquals(Axis.DISTANCE, ui.axis)
        open(plan("p"))
        assertEquals(Axis.DISTANCE, ui.axis)
        source.elevation = Elevation.Unreadable
        open()
        assertFalse(ui.hasElevation)
        assertEquals(Axis.DISTANCE, ui.axis)
        state.selectAxis(Axis.DISTANCE)
        assertEquals(StatsAxis.TIME, settings.statsAxis)
    }

    @Test
    fun `sections without a length are accepted`() {
        val points = track().sections.single().points
        val odd = listOf(emptyList(), points.take(1), points, points.takeLast(1), emptyList(), List(2) { points.last() })
        source.index = listOf(summit)
        open(track().copy(sections = odd.map { TrackSection(it) }))
        assertNull(ui.failure)
        assertEquals(2, ui.marks.size)
        open(track().copy(sections = listOf(TrackSection(emptyList()))))
        assertNull(ui.failure)
        assertFalse(ui.hasElevation)
    }

    @Test
    fun `an added place is marked at the cursor and can be renamed`() {
        open()
        val stats = ui.stats
        add("休息", 7)
        val mark = ui.cursorMark!!
        assertEquals("休息" to 7, mark.name to mark.sample)
        val sample = ui.cursorSample!!
        assertEquals(listOf(AddedPlace(mark.addedId!!, "休息", sample.at, sample.distanceM)), saved().added)
        assertTrue(Regex("[0-9a-f]{8}").matches(mark.addedId))

        state.openRename()
        assertEquals(StatsDialog.Rename(mark.addedId, "休息"), ui.dialog)
        state.confirmName("午餐")
        assertNull(ui.dialog)
        assertEquals("午餐", ui.cursorMark!!.name)
        assertEquals(listOf("午餐"), saved().added.map { it.name })
        assertEquals(emptyList<Any>(), messages)

        // 地點增減時不重新計算, 使剖面圖的縮放不變.
        assertSame(stats, ui.stats)
        assertEquals(1, source.computed)
    }

    @Test
    fun `places may share a name and a position`() {
        open()
        add("休息", 7)
        add("休息", 7)
        assertEquals(2, saved().added.size)
        assertNotEquals(saved().added[0].id, saved().added[1].id)
        assertEquals(saved().added[1].id, ui.cursorMark!!.addedId)
    }

    @Test
    fun `cancelling changes nothing`() {
        open()
        state.moveCursor(7)
        state.openAdd()
        state.closeDialog()
        assertNull(ui.dialog)
        assertEquals(track(), saved())
    }

    @Test
    fun `removing one pass of a place removes all of them until it is undone`() {
        source.index = listOf(summit)
        open()
        assertEquals(2, ui.marks.size)
        state.moveCursorTo(ui.marks[1])
        state.removePlace()
        assertEquals(emptyList<Any>(), ui.marks)
        assertNull(ui.cursorMark)
        assertTrue(ui.canRestorePlaces)
        assertEquals("已移除「大屯山」。" to "復原", messages.single().let { it.first to it.second!!.label })
        undo()
        assertEquals(2, ui.marks.size)
        assertEquals(emptyList<Any>(), saved().hidden)
    }

    @Test
    fun `a removed own place is not listed and can be undone`() {
        open()
        add("休息", 7)
        val place = saved().added.single()
        state.removePlace()
        assertEquals(emptyList<Any>(), saved().added)
        assertFalse(ui.canRestorePlaces)
        undo()
        assertEquals(listOf(place), saved().added)
        assertEquals("休息", ui.cursorMark!!.name)
    }

    @Test
    fun `restoring the last place closes the dialog`() {
        val other = summit.copy(name = "小觀音山", at = line[4])
        source.index = listOf(summit, other)
        open(track().copy(hidden = listOf(summit, other).map { HiddenPlace(it.name, it.kind, it.at) }))
        assertEquals(emptyList<Any>(), ui.marks)
        state.openHidden()
        state.restorePlace(ui.hidden.first())
        assertEquals(StatsDialog.Hidden, ui.dialog)
        assertEquals(setOf("大屯山"), ui.marks.map { it.name }.toSet())
        state.restorePlace(ui.hidden.single())
        assertNull(ui.dialog)
        assertFalse(ui.canRestorePlaces)
        assertEquals(emptyList<Any>(), messages)
    }

    @Test
    fun `a failed writing keeps the places and tells the reason`() {
        source.index = listOf(summit)
        open()
        add("休息", 7)
        val before = ui
        source.error = ErrorCode.NO_SPACE
        state.moveCursorTo(ui.marks.first { it.addedId == null })
        state.removePlace()
        assertEquals("儲存空間不足", state.placeFailure.value)
        assertEquals(before.marks to before.hidden, ui.marks to ui.hidden)
        assertEquals(emptyList<Any>(), messages)
        state.dismissPlaceFailure()
        assertNull(state.placeFailure.value)

        source.error = null
        state.removePlace()
        assertEquals(1, saved().hidden.size)
    }

    @Test
    fun `operations during a writing are all kept in order`() {
        source.index = listOf(summit)
        open()
        val gate = CompletableDeferred<Unit>()
        source.writeGate = gate
        add("第一", 3)
        add("第二", 5)
        state.moveCursorTo(ui.marks.first())
        state.removePlace()
        state.removePlace()
        assertEquals(track(), saved())
        gate.complete(Unit)
        assertEquals(listOf("第一", "第二"), saved().added.map { it.name })
        assertEquals(1, saved().hidden.size)
        assertEquals(1, messages.size)
        assertEquals(3, source.replaced.size)
        // 寫入期間移動的游標不被拉回.
        assertNotEquals(3, ui.cursor)
        assertNotEquals(5, ui.cursor)
    }

    @Test
    fun `a new file name is used from then on`() {
        open()
        source.movedTo = "b.jsonl"
        add("第一", 3)
        add("第二", 5)
        assertEquals(listOf("a.jsonl" to "b.jsonl", "b.jsonl" to "b.jsonl"), source.replaced)
        assertEquals(listOf("第一", "第二"), saved("b.jsonl").added.map { it.name })
        state.removePlace()
        undo()
        assertEquals(2, saved("b.jsonl").added.size)
        assertNull(state.placeFailure.value)
    }

    @Test
    fun `undoing after the screen is closed keeps later changes`() {
        source.index = listOf(summit)
        open()
        state.moveCursorTo(ui.marks.first())
        state.removePlace()
        state.show(null)
        state.show(StatsTarget.Saved("a.jsonl"))
        add("休息", 7)
        undo(0)
        assertEquals(emptyList<Any>(), saved().hidden)
        assertEquals(listOf("休息"), saved().added.map { it.name })
        assertEquals(setOf("大屯山", "休息"), ui.marks.map { it.name }.toSet())
    }

    @Test
    fun `undoing does not affect another path shown meanwhile`() {
        source.index = listOf(summit)
        source.files["other.jsonl"] = track("other")
        open()
        state.moveCursorTo(ui.marks.first())
        state.removePlace()
        state.show(StatsTarget.Saved("other.jsonl"))
        val before = ui
        undo()
        assertEquals(before, ui)
        assertEquals(emptyList<Any>(), saved().hidden)
    }

    @Test
    fun `reopening waits for the writing in progress`() {
        open()
        val gate = CompletableDeferred<Unit>()
        source.writeGate = gate
        add("休息", 7)
        state.show(null)
        state.show(StatsTarget.Saved("a.jsonl"))
        assertNull(ui.stats)
        gate.complete(Unit)
        assertEquals(listOf("休息"), ui.marks.map { it.name })
    }

    @Test
    fun `places of the index appear once it is ready`() {
        source.index = listOf(summit)
        source.placeIndex.value = PlaceIndexState.Building(10)
        open(track().copy(added = listOf(AddedPlace("0a1b2c3d", "休息", line[4], 220.0))))
        assertEquals(listOf("休息"), ui.marks.map { it.name })
        state.moveCursor(3)
        source.placeIndex.value = PlaceIndexState.Ready
        assertEquals(setOf("休息", "大屯山"), ui.marks.map { it.name }.toSet())
        assertEquals(3, ui.cursor)
    }
}
