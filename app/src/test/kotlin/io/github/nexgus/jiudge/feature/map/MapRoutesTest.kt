package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.overlay.PaintedPath
import io.github.nexgus.jiudge.core.overlay.PathStyleKind
import io.github.nexgus.jiudge.core.paths.PlanSegment
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.paths.plan
import io.github.nexgus.jiudge.core.paths.track
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.feature.planning.PlanDialog
import io.github.nexgus.jiudge.feature.planning.PlanKey
import io.github.nexgus.jiudge.feature.planning.PlanMode
import io.github.nexgus.jiudge.feature.transfer.MapMode
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong

/** 地圖畫面上已開啟的路線, 編輯與量測 (PES 表 11-3 至表 11-5). */
internal class MapRoutesTest : MapScreenFixture() {
    private val ui get() = state.ui.value
    private val north = LatLong(24.002, 121.0)

    /** 往返同一段路. */
    private val roundTrip = plan(PlanSegment(listOf(here, north, here)))

    private fun open(
        name: String,
        path: SavedPath = plan(),
    ): String = runBlocking { store.saveNew(path, name).also { opened.open(it) } }

    private fun idOf(file: String) =
        opened.paths.value
            .single { it.file == file }
            .id

    private fun painted(file: String): PaintedPath {
        val parts =
            opened.paths.value
                .single { it.file == file }
                .parts
        return map.paths.single { it.parts === parts }
    }

    private fun keys() =
        state.planView.value!!
            .keys
            .map { it.key }

    private fun press(
        key: PlanKey,
        at: LatLong? = null,
    ) {
        at?.let(::aim)
        state.plan.onKey(key)
    }

    private fun aim(at: LatLong) {
        map.camera = map.camera.copy(center = at)
        state.onCameraChanged(byUser = true)
    }

    // 開啟與框住.

    @Test
    fun openingShowsCardAndFramesPath() {
        settle()
        state.onLongPress(10f, 10f)
        val file = open("a")
        assertEquals(MapUi(card = MapCard.RouteCard(idOf(file))), ui)
        assertEquals(store.load(file).parts().flatten(), map.framed)
        assertTrue(painted(file).isSelected)
        assertTrue(host.messages.isEmpty())
        assertTrue(state.hasPaths.value)
    }

    /** 版面改變後重新框住, 使用者移動地圖後不再框住 (PES §11.2). */
    @Test
    fun pathStaysFramedUntilUserMoves() {
        settle()
        open("a")
        state.onLayout(layout.copy(card = MapLayout.CardBounds(top = 1200, right = 1000)))
        assertEquals(1200.0, map.fitted!!.bottom, 0.0)
        state.onCameraChanged(byUser = true)
        state.onLayout(layout.copy(card = MapLayout.CardBounds(top = 900, right = 1000)))
        assertEquals(1200.0, map.fitted!!.bottom, 0.0)
    }

    /** banner 出現或消失時地圖不移動, 畫面旋轉時重新框住 (PIS §5.14). */
    @Test
    fun framedPathMovesOnlyWithScreenSizeOnceSettled() {
        settle()
        open("a")
        Thread.sleep(1_200)
        val before = map.fitted
        state.onLayout(layout.copy(bannersBottom = layout.bannersBottom + 100))
        assertEquals(before, map.fitted)
        state.onLayout(layout.copy(width = layout.height, height = layout.width, barTop = 900))
        assertEquals(900.0, map.fitted!!.bottom, 0.0)
    }

    @Test
    fun pendingCenterDoesNotMoveMapAwayFromOpenedPath() {
        settle()
        state.onLocationKey()
        open("a")
        device.locate(far)
        assertTrue(map.moves.isEmpty())
    }

    @Test
    fun restoredPathsAreShownWithoutCardOrFraming() {
        val file = open("a")
        opened = OpenedPaths(scope, store, { true }, Dispatchers.Unconfined)
        settle()
        runBlocking { opened.restore() }
        assertFalse(painted(file).isSelected)
        assertNull(ui.card)
        assertTrue(map.framed.isEmpty())
    }

    // 點選.

    @Test
    fun tapOrder() {
        settle()
        val (a, b) = listOf(open("a"), open("b"))
        state.closeCard()
        device.locate(here)
        map.framed = emptyList()
        map.hits = { listOf(painted(b)) }
        state.onTap(500f, 1000f)
        assertEquals("現在位置標記優先於路線", MapDialog.LOCATION_INFO, ui.dialog)
        state.closeDialog()

        state.onTap(10f, 10f)
        assertEquals(MapCard.RouteCard(idOf(b)), ui.card)
        assertTrue("單擊路線時地圖不移動", map.framed.isEmpty())

        map.hits = { listOf(painted(b), painted(a)) }
        state.onTap(10f, 10f)
        assertEquals(listOf(idOf(b), idOf(a)), ui.choices)
        state.chooseRoute(idOf(a))
        assertEquals(MapUi(card = MapCard.RouteCard(idOf(a))), ui)

        map.hits = { emptyList() }
        state.onTap(10f, 10f)
        assertNull(ui.card)
        assertFalse(ui.isHidden)
        state.onTap(10f, 10f)
        assertTrue(ui.isHidden)
        map.hits = { listOf(painted(b)) }
        state.onTap(10f, 10f)
        assertEquals("按鍵隱藏時只恢復按鍵", MapUi(), ui)
    }

    @Test
    fun pathReplacedSinceItWasDrawnIsNotTappable() {
        settle()
        val stale = painted(open("a"))
        opened.closeAll()
        open("b")
        state.closeCard()
        map.hits = { listOf(stale) }
        state.onTap(10f, 10f)
        assertNull(ui.card)
    }

    // 路線清單與路線卡.

    @Test
    fun listOpensCardAndClosingReturnsToList() {
        settle()
        val (a, b) = listOf(open("a"), open("b"))
        state.onRoutesKey()
        assertEquals(MapCard.RouteList, ui.card)
        map.framed = emptyList()
        state.openRoute(idOf(a))
        assertEquals(MapCard.RouteCard(idOf(a), isFromList = true), ui.card)
        assertTrue(map.framed.isNotEmpty())
        assertTrue(state.back())
        assertEquals(MapCard.RouteList, ui.card)

        state.openRoute(idOf(a))
        state.closeRoute()
        assertEquals(MapCard.RouteList, ui.card)
        assertEquals(listOf(b), opened.paths.value.map { it.file })
        state.openRoute(idOf(b))
        state.closeRoute()
        assertNull(ui.card)
        assertFalse(state.hasPaths.value)
        assertTrue(map.paths.isEmpty())
    }

    @Test
    fun closingAllClosesList() {
        settle()
        open("a")
        open("b")
        state.onRoutesKey()
        state.closeAllRoutes()
        assertEquals(MapUi(), ui)
    }

    @Test
    fun cardFollowsRenamingButNotDeletionOrReplacement() =
        runBlocking {
            settle()
            val file = open("a")
            val card = ui.card
            val renamed = store.rename(file, "b")
            opened.renamed(file, renamed)
            assertEquals(card, ui.card)
            assertTrue(painted(renamed).isSelected)
            state.openRouteStats()
            state.saveRouteImage()
            state.makeRouteVideo()
            assertEquals(listOf<StatsTarget>(StatsTarget.Saved(renamed)), host.stats)
            assertEquals(listOf(renamed) to listOf(renamed), host.images to host.videos)

            opened.replaced(renamed, store.replace(renamed, store.load(renamed), "c"))
            assertNull("取代後為另一條路線", ui.card)

            val other = open("d")
            store.delete(other)
            opened.deleted(other)
            assertNull(ui.card)
        }

    @Test
    fun nextPassChangesTopOnly() {
        settle()
        val file = open("a", roundTrip)
        queries.ascents.single().complete(12.0)
        state.nextPass()
        assertEquals(2, painted(file).topPass)
        assertEquals("不重新計算爬升", 12.0, state.ascent.value!!, 0.0)
        assertEquals(1, queries.ascents.size)
    }

    @Test
    fun ascentBelongsToShownRoute() {
        settle()
        open("a")
        val file = open("b")
        assertNull(state.ascent.value)
        queries.ascents[0].complete(1.0)
        assertNull("前一條路線的結果不採用", state.ascent.value)
        queries.ascents[1].complete(2.0)
        assertEquals(2.0, state.ascent.value!!, 0.0)
        opened.close(file)
        assertNull(state.ascent.value)
    }

    @Test
    fun filesAndStatsNeedPermission() {
        settle()
        open("a")
        host.filesGranted = false
        state.openFiles()
        state.openRouteStats()
        state.saveRouteImage()
        state.makeRouteVideo()
        assertEquals(0 to 0, host.filesOpened to host.stats.size)
        assertEquals(0 to 0, host.images.size to host.videos.size)
        host.filesGranted = true
        state.openFiles()
        assertEquals(1, host.filesOpened)
    }

    // 坡度, 步道在上, 里程與效能.

    @Test
    fun switchesAreRemembered() {
        settle()
        open("a")
        assertTrue(!map.options.slope && map.options.distanceMarkers)
        state.onSlopeKey()
        state.onMileageKey()
        assertTrue(map.options.slope && !map.options.distanceMarkers)
        assertTrue(settings.showSlope && !settings.showDistanceMarkers)
        state.onSlopeKey()
        assertFalse(map.options.slope)
    }

    @Test
    fun trailsOnTopAndSlopeDoNotAffectEachOther() {
        settle()
        open("a")
        assertFalse("預設為路線在上", map.options.trailsOnTop)
        state.onTrailsKey()
        assertTrue(map.options.trailsOnTop && !map.options.slope)
        assertTrue(settings.showTrailsOnTop && state.showTrailsOnTop.value)
        state.onSlopeKey()
        assertTrue(map.options.trailsOnTop && map.options.slope)
        state.onTrailsKey()
        assertTrue(!map.options.trailsOnTop && map.options.slope)
        assertFalse(settings.showTrailsOnTop)
    }

    @Test
    fun switchesOfTheLastRunStayInEffect() {
        settings.showSlope = true
        settings.showTrailsOnTop = true
        settings.showDistanceMarkers = false
        settle()
        open("a")
        assertTrue(state.showSlope.value && state.showTrailsOnTop.value && !state.showMileage.value)
        assertTrue(map.options.slope && map.options.trailsOnTop && !map.options.distanceMarkers)
    }

    @Test
    fun slopeWithoutElevationIsToldOnlyWhenSwitchedOn() {
        settle()
        open("a")
        host.messages.clear()
        queries.hasElevation = false
        state.onSlopeKey()
        assertEquals(listOf(Messages.MapRoutes.NO_DEM_FOR_SLOPE), host.messages)
        assertTrue(state.showSlope.value)
        assertFalse("路線維持種類的顏色", map.options.slope)
        open("b")
        assertEquals(1, host.messages.size)
    }

    @Test
    fun pathsAreNotRedrawnWhileMapMovesOrLocationChanges() {
        settle()
        open("a")
        val count = map.pathUpdates
        repeat(5) { state.onCameraChanged(byUser = true) }
        device.locate(here)
        device.heading.value = 30f
        state.openMenu()
        state.onLongPress(10f, 10f)
        assertEquals("選擇改變時更新一次", count + 1, map.pathUpdates)
    }

    // 編輯與量測.

    @Test
    fun editingHidesOriginalAndReturnsToMap() {
        settle()
        val file = open("a")
        val other = open("b", track())
        state.chooseRoute(idOf(file))
        state.editRoute()
        assertEquals(MapMode.EDITING, state.mode.value)
        assertEquals(MapUi(), ui)
        assertEquals(listOf(PathStyleKind.TRACK, PathStyleKind.EDITING), map.paths.map { it.kind })
        assertTrue("進入編輯時框住路線", map.framed.isNotEmpty())
        assertTrue(state.back())
        assertEquals("沒有變更時直接離開", MapMode.MAP, state.mode.value)
        assertEquals(setOf(file, other), opened.paths.value.mapTo(mutableSetOf()) { it.file })
        assertEquals(2, map.paths.size)
        assertNull(ui.card)
    }

    @Test
    fun savingShowsNewPathOnTop() {
        settle()
        state.startPlan()
        press(PlanKey.ADD, here)
        press(PlanKey.ADD, north)
        press(PlanKey.STATS)
        assertEquals(listOf<StatsTarget>(StatsTarget.Editing), host.stats)
        press(PlanKey.SAVE)
        state.plan.save("新路線")
        assertEquals(MapMode.MAP, state.mode.value)
        assertEquals(listOf(PathStyleKind.PLAN), map.paths.map { it.kind })
        assertEquals(
            "新路線",
            opened.paths.value
                .single()
                .path.name,
        )
    }

    @Test
    fun cancellingChangedPlanAsksFirst() {
        settle()
        state.startPlan()
        press(PlanKey.ADD, here)
        assertTrue(state.back())
        assertEquals(PlanDialog.Discard, state.plan.dialog.value)
        assertEquals(MapMode.EDITING, state.mode.value)
        state.plan.confirmDiscard()
        assertEquals(MapMode.MAP, state.mode.value)
        assertFalse(state.hasPaths.value)
    }

    @Test
    fun keysStayTheSameWhereverTheCrosshairIs() {
        settle()
        assertFalse(map.marks.hasCrosshair)
        state.startPlan()
        assertTrue(map.marks.hasCrosshair)
        press(PlanKey.ADD, here)
        press(PlanKey.ADD, north)
        for (at in listOf(here, north, LatLong(24.001, 121.0), far)) {
            aim(at)
            assertEquals(PlanMode.EDITING.keys, keys())
        }
    }

    @Test
    fun tapsDoNothingWhilePlanning() {
        settle()
        val file = open("a")
        device.locate(here)
        map.hits = { listOf(painted(file)) }
        for (start in listOf(state::startPlan, state::startMeasure)) {
            start()
            state.onTap(500f, 1000f)
            state.onTap(10f, 10f)
            state.onLongPress(10f, 10f)
            assertEquals(MapUi(), ui)
            state.back()
            if (state.plan.dialog.value != null) state.plan.confirmDiscard()
            assertEquals(MapMode.MAP, state.mode.value)
        }
    }

    @Test
    fun measuringStartsWithoutPointsAndEndsWithKeyOrBack() {
        settle()
        device.locate(here)
        state.startMeasure()
        assertEquals(MapMode.MEASURE, state.mode.value)
        assertTrue(
            state.plan.state.value!!
                .doc.isEmpty,
        )
        assertTrue(host.messages.isEmpty())
        assertTrue(state.back())
        assertEquals(MapMode.MAP, state.mode.value)
        state.startMeasure()
        press(PlanKey.END_MEASURE)
        assertEquals(MapMode.MAP, state.mode.value)
        assertTrue(map.paths.isEmpty())
    }

    /** 搜尋的結果置於準心而不顯示地點卡, 圖釘保留到放下一點. */
    @Test
    fun pickedPlaceIsPutAtCrosshairWhilePlanning() {
        settle()
        state.startPlan()
        state.onLayout(layout.copy(bannersBottom = 300))
        state.openSearch()
        assertTrue(state.back())
        assertEquals("返回鍵先關閉搜尋", MapMode.EDITING, state.mode.value)
        state.openSearch()
        state.pick(PickedPlace.Named(Place("地點", "summit", null, north, null)))
        assertNull(ui.card)
        assertEquals(north, map.marks.pin)
        assertEquals("地點", map.marks.pinName)
        assertEquals(500.0, map.onScreen(north).x, 0.01)
        assertEquals(1000.0, map.onScreen(north).y, 0.01)
        press(PlanKey.ADD)
        assertNull(map.marks.pin)
    }

    @Test
    fun busyStateIsShownUntilRouteIsFound() {
        settle()
        state.startPlan()
        press(PlanKey.ADD, here)
        roads.gate = CompletableDeferred()
        press(PlanKey.ADD, north)
        assertTrue(state.planView.value!!.isComputing)
        assertTrue(
            state.planView.value!!
                .keys
                .none { it.isEnabled },
        )
        roads.gate!!.complete(Unit)
        assertFalse(state.planView.value!!.isComputing)
        assertEquals(
            2,
            map.paths
                .single()
                .points.size,
        )
    }

    @Test
    fun leavingModeKeepsEditing() {
        settle()
        state.startMeasure()
        state.leaveMode()
        assertEquals(MapMode.MAP, state.mode.value)
        state.onIdentifyKey()
        assertEquals(MapMode.SYMBOL, state.mode.value)
        state.leaveMode()
        assertEquals(MapMode.MAP, state.mode.value)
        state.startPlan()
        state.leaveMode()
        assertEquals(MapMode.EDITING, state.mode.value)
    }

    @Test
    fun tapInIdentifyModeQueriesEvenOnRoute() {
        settle()
        val file = open("a")
        state.onIdentifyKey()
        assertNull(ui.card)
        map.hits = { listOf(painted(file)) }
        queries.found = Result.success(listOf(SymbolCandidate("步道", null, null, null, null, 0.0, here)))
        state.onTap(10f, 10f)
        assertEquals("步道", ui.symbol?.symbol)
        assertNull(ui.card)
    }

    @Test
    fun newViewShowsCurrentPaths() {
        settle()
        open("a")
        state.detach()
        val again = FakeMap()
        state.attach(again)
        assertEquals(map.paths, again.paths)
        assertEquals(MapCamera(here, 14.0), again.camera)
    }
}
