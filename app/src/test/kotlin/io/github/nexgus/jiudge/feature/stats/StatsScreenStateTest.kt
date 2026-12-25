package io.github.nexgus.jiudge.feature.stats

import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.elevation.Elevation
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.paths.HiddenPlace
import io.github.nexgus.jiudge.core.paths.PlanSegment
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.TrackPoint
import io.github.nexgus.jiudge.core.paths.TrackSection
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.paths.planSections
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
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

        var recorded: RecordingSnapshot? = null
        var recordingFile: String? = null

        override fun recording() = recorded!!

        override fun isBeingRecorded(file: String) = file == recordingFile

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
            val times = path.statsTimes()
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

    // 往北再原路返回, 因此經過 summit 與 spring 各兩次.
    private val out = List(21) { LatLong(24.0 + it * 0.0005, 121.0) }
    private val line = out + out.dropLast(1).reversed()
    private val summit = Place("大屯山", "summit", 1092, LatLong(24.005, 121.0), null)
    private val spring = Place("水源", "spring", null, LatLong(24.0085, 121.0), null)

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

    private fun plan(name: String) = SavedPath(name, PathKind.PLAN, 1, SavedPath.ORIGIN_JIUDGE, sections = planSections(PlanSegment(line)))

    private fun open(path: SavedPath = track()) {
        source.files["a.jsonl"] = path
        state.show(StatsTarget.Saved("a.jsonl"))
    }

    /** 移除名稱為 [name] 的地點. */
    private fun remove(name: String) {
        state.moveCursorTo(ui.marks.first { it.name == name })
        state.removePlace()
    }

    private fun undo(message: Int = messages.lastIndex) = messages[message].second!!.onClick()

    private fun names() = ui.marks.map { it.name }.toSet()

    private fun saved(file: String = "a.jsonl") = source.files.getValue(file)

    @Test
    fun `a saved track shows its name and can be edited`() {
        open(track("大屯山"))
        assertEquals("大屯山", ui.title)
        assertTrue(ui.hasTime && ui.canRemovePlaces && ui.hasElevation)
    }

    @Test
    fun `time and speed depend on the content, not on the kind`() {
        val timed = track()
        val untimed = timed.sections.map { s -> s.copy(points = s.points.map { it.copy(timeMs = null) }) }
        for (kind in PathKind.entries) {
            open(timed.copy(kind = kind))
            assertTrue(ui.hasTime && ui.canSelectTime)
            assertEquals(listOf("距離與高程", "時間", "速度"), statGroups(ui.stats!!).map { it.title })
            assertNull(ui.timeNotice)
            assertTrue(
                ui.stats!!
                    .profile.samples
                    .all { it.timeMs != null && it.elapsedMs != null },
            )
            open(timed.copy(kind = kind, sections = untimed))
            assertFalse(ui.hasTime || ui.canSelectTime)
            assertEquals(listOf("距離與高程"), statGroups(ui.stats!!).map { it.title })
            assertNull(ui.timeNotice)
            assertTrue(
                ui.stats!!
                    .profile.samples
                    .all { it.timeMs == null && it.elapsedMs == null },
            )
        }
    }

    @Test
    fun `a path with some times is told to be counted in part`() {
        val section = track().sections.single()
        val points = section.points.mapIndexed { i, point -> if (i in 5..20) point else point.copy(timeMs = null) }
        open(track().copy(sections = listOf(section.copy(points = points.toList()))))
        assertTrue(ui.hasTime && ui.canSelectTime)
        assertEquals("時間與速度只包含有記錄時間的部分。", ui.timeNotice)
        assertEquals(15 * 60_000L, ui.stats!!.time!!.totalMs)
        val samples = ui.stats!!.profile.samples
        assertNull(samples.first().timeMs)
        assertNull(samples.last().timeMs)
    }

    @Test
    fun `an imported path whose times go back shows neither time nor speed`() {
        val section = track().sections.single()
        val points = section.points.toMutableList()
        points[7] = points[7].copy(timeMs = points[3].timeMs)
        val reversed = track().copy(sections = listOf(section.copy(points = points.toList())))
        open(reversed.copy(origin = SavedPath.ORIGIN_IMPORT))
        assertFalse(ui.hasTime)
        assertEquals("時間的先後順序不正確，因此不顯示時間與速度。", ui.timeNotice)
        assertNull(ui.stats!!.time)
        // 沒有時刻的點不影響先後順序的判定.
        points[5] = points[5].copy(timeMs = null)
        open(reversed.copy(origin = SavedPath.ORIGIN_IMPORT, sections = listOf(section.copy(points = points.toList()))))
        assertFalse(ui.hasTime)
        // 部分之間的順序同樣須正確.
        open(track().copy(origin = SavedPath.ORIGIN_IMPORT, sections = listOf(section, section)))
        assertFalse(ui.hasTime)
        // Jiudge 錄製的軌跡不受影響.
        open(reversed)
        assertTrue(ui.hasTime)
        assertNull(ui.timeNotice)
    }

    @Test
    fun `a recording that continues an imported track is counted like the saved one`() {
        val section = track().sections.single()
        source.files["a.jsonl"] = track().copy(origin = SavedPath.ORIGIN_IMPORT)
        source.recorded = RecordingSnapshot(listOf(section.points, section.points), listOf(null, null), "a.jsonl")
        state.show(StatsTarget.Recording)
        assertEquals(TimeRecord.REVERSED, ui.timeRecord)
    }

    @Test
    fun `the path being edited cannot be edited here but keeps its places`() {
        val hidden = HiddenPlace(summit.name, summit.kind, summit.at)
        source.index = listOf(summit, spring)
        source.edited = plan("原名").copy(hidden = listOf(hidden))
        state.show(StatsTarget.Editing)
        assertEquals("原名", ui.title)
        assertFalse(ui.hasTime || ui.canRemovePlaces)
        assertEquals(setOf("水源"), names())

        source.edited = plan("")
        state.show(StatsTarget.Editing)
        assertEquals("新規劃", ui.title)
    }

    @Test
    fun `the current recording is a snapshot with the places of its source`() {
        source.index = listOf(summit, spring)
        source.files["a.jsonl"] = track().copy(hidden = listOf(HiddenPlace(summit.name, summit.kind, summit.at)))
        val points =
            track()
                .sections
                .single()
                .points
        source.recorded = RecordingSnapshot(listOf(points), listOf(points.last().timeMs!! + 5_000), "a.jsonl")
        state.show(StatsTarget.Recording)
        assertEquals("本次錄製", ui.title)
        assertTrue(ui.hasTime)
        assertFalse(ui.canRemovePlaces)
        assertEquals(setOf("水源"), names())

        // 原檔無法讀取時仍可統計.
        source.files.clear()
        state.show(StatsTarget.Recording)
        assertNull(ui.failure)
        assertTrue(ui.stats != null)
        assertEquals(setOf("大屯山", "水源"), names())
    }

    @Test
    fun `each section of the current recording keeps its end`() {
        val points =
            track()
                .sections
                .single()
                .points
        val snapshot = RecordingSnapshot(listOf(points, points, points), listOf(777, null, 999), "a.jsonl")
        assertEquals(listOf(777L, null, 999L), snapshot.toPath(null).sections.map { it.endedAt })
    }

    @Test
    fun `the track being continued cannot be edited`() {
        source.recordingFile = "a.jsonl"
        open()
        assertFalse(ui.canRemovePlaces)
    }

    @Test
    fun `the title is shown while calculating`() {
        source.loadGate = CompletableDeferred()
        open()
        assertEquals(StatsUi(isSaved = true), ui)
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
    fun `removing one pass of a place removes all of them until it is undone`() {
        source.index = listOf(summit)
        open()
        assertEquals(2, ui.marks.size)
        val stats = ui.stats
        state.moveCursorTo(ui.marks[1])
        state.removePlace()
        assertEquals(emptyList<Any>(), ui.marks)
        assertNull(ui.cursorMark)
        assertEquals(listOf(HiddenPlace(summit.name, summit.kind, summit.at)), saved().hidden)
        assertEquals("已移除「大屯山」。" to "復原", messages.single().let { it.first to it.second!!.label })
        undo()
        assertEquals(2, ui.marks.size)
        assertEquals(emptyList<Any>(), saved().hidden)

        // 移除地點時不重新計算, 使剖面圖的縮放不變.
        assertSame(stats, ui.stats)
        assertEquals(1, source.computed)
    }

    @Test
    fun `a place removed earlier stays hidden and stays in the file`() {
        val hidden = HiddenPlace(summit.name, summit.kind, summit.at)
        source.index = listOf(summit, spring)
        open(track().copy(hidden = listOf(hidden)))
        assertEquals(setOf("水源"), names())
        remove("水源")
        assertEquals(emptySet<String>(), names())
        assertEquals(listOf(hidden, HiddenPlace(spring.name, spring.kind, spring.at)), saved().hidden)
    }

    @Test
    fun `a failed writing keeps the places and tells the reason`() {
        source.index = listOf(summit)
        open()
        val before = ui
        source.error = ErrorCode.NO_SPACE
        state.moveCursorTo(ui.marks.first())
        state.removePlace()
        assertEquals("儲存空間不足", state.placeFailure.value)
        assertEquals(before.marks, ui.marks)
        assertEquals(emptyList<Any>(), messages)
        state.dismissPlaceFailure()
        assertNull(state.placeFailure.value)

        source.error = null
        state.removePlace()
        assertEquals(1, saved().hidden.size)
    }

    @Test
    fun `operations during a writing are all kept in order`() {
        source.index = listOf(summit, spring)
        open()
        val gate = CompletableDeferred<Unit>()
        source.writeGate = gate
        remove("大屯山")
        remove("大屯山")
        remove("水源")
        assertEquals(track(), saved())
        gate.complete(Unit)
        assertEquals(listOf("大屯山", "水源"), saved().hidden.map { it.name })
        // 同一個地點只移除一次.
        assertEquals(2, messages.size)
        assertEquals(2, source.replaced.size)
    }

    @Test
    fun `a new file name is used from then on`() {
        source.index = listOf(summit, spring)
        open()
        source.movedTo = "b.jsonl"
        remove("大屯山")
        remove("水源")
        assertEquals(listOf("a.jsonl" to "b.jsonl", "b.jsonl" to "b.jsonl"), source.replaced)
        assertEquals(listOf("大屯山", "水源"), saved("b.jsonl").hidden.map { it.name })
        undo()
        assertEquals(listOf("大屯山"), saved("b.jsonl").hidden.map { it.name })
        assertNull(state.placeFailure.value)
    }

    @Test
    fun `only a saved path can become an image`() {
        source.index = listOf(summit)
        source.edited = plan("新規劃")
        state.show(StatsTarget.Editing)
        assertFalse(ui.isSaved)
        assertNull(state.savedTarget)
        open()
        assertTrue(ui.isSaved)
        assertEquals(StatsTarget.Saved("a.jsonl"), state.savedTarget)
        source.movedTo = "b.jsonl"
        remove("大屯山")
        assertEquals(StatsTarget.Saved("b.jsonl"), state.savedTarget)
        state.show(null)
        assertNull(state.savedTarget)
    }

    @Test
    fun `undoing after renaming uses the new file name`() {
        source.index = listOf(summit)
        open()
        remove("大屯山")
        state.show(null)
        source.files["b.jsonl"] = source.files.remove("a.jsonl")!!
        runBlocking { state.renamed("a.jsonl", "b.jsonl") }
        undo()
        assertEquals(emptyList<Any>(), saved("b.jsonl").hidden)
        assertNull(state.placeFailure.value)
    }

    @Test
    fun `undoing after the screen is closed keeps later changes`() {
        source.index = listOf(summit, spring)
        open()
        remove("大屯山")
        state.show(null)
        state.show(StatsTarget.Saved("a.jsonl"))
        remove("水源")
        undo(0)
        assertEquals(listOf("水源"), saved().hidden.map { it.name })
        assertEquals(setOf("大屯山"), names())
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
        source.index = listOf(summit, spring)
        open()
        val gate = CompletableDeferred<Unit>()
        source.writeGate = gate
        remove("大屯山")
        state.show(null)
        state.show(StatsTarget.Saved("a.jsonl"))
        assertNull(ui.stats)
        gate.complete(Unit)
        assertEquals(setOf("水源"), names())
    }

    @Test
    fun `places of the index appear once it is ready`() {
        source.index = listOf(summit)
        source.placeIndex.value = PlaceIndexState.Building(10)
        open()
        assertEquals(emptySet<String>(), names())
        state.moveCursor(3)
        source.placeIndex.value = PlaceIndexState.Ready
        assertEquals(setOf("大屯山"), names())
        assertEquals(3, ui.cursor)
    }
}
