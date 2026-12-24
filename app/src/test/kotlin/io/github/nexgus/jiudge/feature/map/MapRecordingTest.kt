package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.overlay.PathStyleKind
import io.github.nexgus.jiudge.core.overlay.ProvisionalLink
import io.github.nexgus.jiudge.core.paths.PhotoMark
import io.github.nexgus.jiudge.core.paths.PlanSegment
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.TrackSection
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.put
import io.github.nexgus.jiudge.feature.transfer.MapMode
import io.github.nexgus.jiudge.service.recording.GuidanceState
import io.github.nexgus.jiudge.service.recording.GuidanceTarget
import io.github.nexgus.jiudge.service.recording.RecInfo
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.service.recording.RecoveryInfo
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong

/** 地圖畫面上的錄製, 導引與照片 (PES 表 4-3, 表 11-3 至表 11-5). */
internal class MapRecordingTest : MapScreenFixture() {
    private val ui get() = state.ui.value
    private val north = LatLong(24.002, 121.0)

    private fun openPlan(name: String) =
        open(
            name,
            SavedPath(name, PathKind.PLAN, 1, SavedPath.ORIGIN_JIUDGE, segments = listOf(PlanSegment(listOf(here, north)))),
        )

    private fun openTrack(
        name: String,
        photos: List<PhotoMark> = emptyList(),
    ): OpenedPath {
        photos.forEach { dirs.jiudge.put("photos/$REC_ID/${it.file}", "x") }
        return open(name, track(name, photos))
    }

    private fun track(
        name: String,
        photos: List<PhotoMark>,
    ) = SavedPath(
        name,
        PathKind.TRACK,
        1,
        SavedPath.ORIGIN_JIUDGE,
        recId = REC_ID,
        sections = listOf(TrackSection(section(24.0 to 121.0, 24.002 to 121.0), 5000)),
        photos = photos,
    )

    private fun open(
        name: String,
        path: SavedPath,
    ): OpenedPath {
        val file = store.saveNew(path, name)
        runBlocking { opened.open(file) }
        return opened.paths.value.single { it.file == file }
    }

    private fun record(vararg at: Pair<Double, Double>) {
        RecordingStatus.mutableParts.value = listOf(section(*at))
        RecordingStatus.mutableInfo.value = RecInfo(runningSince = 0)
        RecordingStatus.mutableState.value = RecState.RECORDING
    }

    private fun kinds() = map.paths.map { it.kind }

    /** 使用者移動地圖後停下. */
    private fun drag(center: LatLong) {
        map.camera = map.camera.copy(center = center)
        state.onCameraChanged(byUser = true)
        state.onCameraIdle()
    }

    // 錄製中的軌跡.

    @Test
    fun `a new point leaves the other paths untouched`() {
        settle()
        val other = openTrack("a")
        record(24.0 to 121.0, 24.001 to 121.0)
        val painted = map.paths.first { it.kind == PathStyleKind.TRACK }
        assertSame(other.parts, painted.parts)
        record(24.0 to 121.0, 24.001 to 121.0, 24.002 to 121.0)
        assertSame(painted, map.paths.first { it.kind == PathStyleKind.TRACK })
        val own = map.paths.single { it.kind == PathStyleKind.RECORDING }
        assertEquals(3, own.parts.single().size)
        assertTrue(state.hasPaths.value)
    }

    @Test
    fun `unchanged content is not painted again`() {
        settle()
        record(24.0 to 121.0)
        val updates = map.pathUpdates
        RecordingStatus.mutableAccuracyM.value = 10f
        RecordingStatus.mutableInfo.value = RecordingStatus.info.value.copy(distanceM = 1.0)
        assertEquals(updates, map.pathUpdates)
    }

    @Test
    fun `tapping the recording counts as no path`() {
        settle()
        record(24.0 to 121.0, 24.001 to 121.0)
        map.hits = { map.paths.filter { it.kind == PathStyleKind.RECORDING } }
        state.onTap(500f, 900f)
        assertTrue(ui.isHidden)
    }

    @Test
    fun `the provisional link runs from the last point to the current location while recording`() {
        settle()
        record(24.0 to 121.0)
        device.locate(north)
        assertEquals(ProvisionalLink(here, north), map.options.provisional)
        device.fixStale.value = true
        assertNull(map.options.provisional)
        device.fixStale.value = false
        RecordingStatus.mutableState.value = RecState.PAUSED
        assertNull(map.options.provisional)
    }

    @Test
    fun `before the first point the link starts at the provisional start`() {
        settle()
        device.locate(north)
        RecordingStatus.mutableState.value = RecState.RECORDING
        assertNull(map.options.provisional)
        RecordingStatus.mutableProvisional.value = far
        assertEquals(ProvisionalLink(far, north), map.options.provisional)
    }

    // 錄製面板.

    @Test
    fun `the panel opens from the bar and closes with the recording`() {
        settle()
        record(24.0 to 121.0)
        state.onRecordingBar()
        assertEquals(MapCard.RecordingPanel, ui.card)
        state.onRecordingBar()
        assertNull(ui.card)
        state.onRecordingBar()
        state.openRecordingStats()
        assertEquals(listOf<StatsTarget>(StatsTarget.Recording), host.stats)
        RecordingStatus.mutableState.value = RecState.IDLE
        assertNull(ui.card)
    }

    @Test
    fun `the panel closes when another mode begins`() {
        settle()
        record(24.0 to 121.0)
        state.onRecordingBar()
        state.onIdentifyKey()
        assertEquals(MapMode.SYMBOL, state.mode.value)
        assertNull(ui.card)
    }

    // 地圖的移動.

    @Test
    fun `starting centers the location once`() {
        settle()
        device.locate(far)
        assertTrue(map.moves.isEmpty())
        RecordingStatus.mutableState.value = RecState.RECORDING
        assertEquals(listOf(far), map.moves)
        device.locate(LatLong(23.0001, 120.5))
        assertEquals(1, map.moves.size)
    }

    @Test
    fun `the map follows only a location the user can see`() {
        settle()
        device.locate(here)
        RecordingStatus.mutableState.value = RecState.RECORDING
        state.setVisible(true)
        state.onCameraIdle()
        device.locate(LatLong(24.0001, 121.0))
        assertEquals(1, map.moves.size)
        val outside = map.projection.toLatLong(500.0, -50.0)
        device.locate(outside)
        assertEquals(outside, map.moves.last())
        assertEquals(2, map.moves.size)

        // 使用者把現在位置移出畫面後, 不移回.
        drag(far)
        device.locate(LatLong(outside.latitude + 0.0001, outside.longitude))
        assertEquals(2, map.moves.size)
    }

    @Test
    fun `the map does not follow when paused`() {
        settle()
        device.locate(here)
        record(24.0 to 121.0)
        state.setVisible(true)
        state.onCameraIdle()
        device.locate(LatLong(24.0001, 121.0))
        RecordingStatus.mutableState.value = RecState.PAUSED
        device.locate(map.projection.toLatLong(500.0, -50.0))
        assertEquals(1, map.moves.size)
    }

    /** 畫面重建時, 只有錄製中才移動地圖一次 (PES 表 4-3, 表 9-2). */
    @Test
    fun `a rebuilt screen centers once only while recording`() {
        settings.mapLat = here.latitude
        settings.mapLon = here.longitude
        settings.mapZoom = 14.0
        device.locate(far)

        fun movesAfterRebuild(): Int {
            map.moves.clear()
            state = newState()
            state.attach(map)
            state.onLayout(layout)
            return map.moves.size
        }
        assertEquals(0, movesAfterRebuild())
        RecordingStatus.mutableState.value = RecState.RECORDING
        assertEquals(1, movesAfterRebuild())
        device.locate(LatLong(far.latitude + 0.0001, far.longitude))
        assertEquals(1, map.moves.size)
        RecordingStatus.mutableState.value = RecState.PAUSED
        assertEquals(0, movesAfterRebuild())
        // 上一個行程留下的錄製轉為已暫停.
        RecordingStatus.mutableRecovered.value = RecoveryInfo(1, 1.0)
        assertEquals(0, movesAfterRebuild())
    }

    // 導引.

    @Test
    fun `the guided path is marked and the way back is a path of its own`() {
        settle()
        val path = openPlan("a")
        record(24.0 to 121.0, 24.001 to 121.0)
        guide(GuidanceTarget.Path(path.file, "a", path.parts, reversed = true), path.parts)
        assertEquals(path.id, state.guided.value)
        assertTrue(map.paths.single { it.kind == PathStyleKind.PLAN }.isGuided)
        assertFalse(PathStyleKind.GUIDANCE in kinds())
        guide(GuidanceTarget.Backtrack, listOf(listOf(north, here)))
        assertNull(state.guided.value)
        assertFalse(map.paths.single { it.kind == PathStyleKind.PLAN }.isGuided)
        assertTrue(PathStyleKind.GUIDANCE in kinds())
        RecordingStatus.mutableGuidance.value = null
        assertFalse(PathStyleKind.GUIDANCE in kinds())
    }

    @Test
    fun `the remaining distance does not repaint the map`() {
        settle()
        val path = openPlan("a")
        val target = GuidanceTarget.Path(path.file, "a", path.parts, reversed = false)
        guide(target, path.parts)
        val updates = map.pathUpdates
        guide(target, path.parts, remainingM = 50.0)
        assertEquals(updates, map.pathUpdates)
    }

    @Test
    fun `editing the guided path ends the guidance`() {
        settle()
        val path = openPlan("a")
        record(24.0 to 121.0, 24.001 to 121.0)
        guide(GuidanceTarget.Path(path.file, "a", path.parts, reversed = false), path.parts)
        state.editRoute()
        assertEquals(MapMode.EDITING, state.mode.value)
        assertEquals(listOf("end OTHER"), commands.sent)
    }

    @Test
    fun `the route card guides to its path and continues its track`() {
        settle()
        val path = openTrack("a")
        state.continueRoute()
        assertEquals(RecordingDialog.Continue(path.file, "a"), state.recording.dialog.value)
        state.recording.closeDialog()
        record(24.0 to 121.0, 24.001 to 121.0)
        state.guideRoute()
        assertEquals(path.file, (commands.target as GuidanceTarget.Path).file)
    }

    // 照片.

    @Test
    fun `the photo key appears with the first photo and hides the marks`() {
        settings.showPhotoMarkers = true
        settle()
        openPlan("a")
        assertFalse(state.hasPhotos.value)
        openTrack("b", listOf(PhotoMark("1.jpg", 1, here), PhotoMark("2.jpg", 2, here)))
        assertTrue(state.hasPhotos.value)
        assertEquals(1, map.paths.sumOf { it.photos.size })
        state.onPhotosKey()
        assertEquals(0, map.paths.sumOf { it.photos.size })
        assertFalse(settings.showPhotoMarkers)
        assertTrue(state.photoSpots.value.isEmpty())
        state.onPhotosKey()
        state.startMeasure()
        assertFalse("only on the map", state.hasPhotos.value)
    }

    @Test
    fun `tapping a photo mark opens the photos and keeps the keys hidden`() {
        settings.showPhotoMarkers = true
        settle()
        val path = openTrack("a", listOf(PhotoMark("1.jpg", 1, here), PhotoMark("2.jpg", 2, here)))
        state.closeCard()
        drag(here)
        map.hits = { emptyList() }
        state.onTap(500f, 300f)
        assertTrue(ui.isHidden)
        val spot = state.photoSpots.value.single()
        assertEquals(2, spot.count)
        state.onTap(spot.at.x.toFloat(), spot.at.y.toFloat())
        assertEquals(listOf(path.file to listOf("1.jpg", "2.jpg")), host.photos)
        assertTrue(ui.isHidden)
    }

    @Test
    fun `the photos of the current recording need its id`() {
        settings.showPhotoMarkers = true
        settle()
        RecordingStatus.mutablePhotos.value = listOf(PhotoMark("1.jpg", 1, here))
        record(24.0 to 121.0, 24.001 to 121.0)
        assertEquals(0, map.paths.sumOf { it.photos.size })
        RecordingStatus.mutableRecId.value = REC_ID
        assertEquals(
            1,
            map.paths
                .single { it.kind == PathStyleKind.RECORDING }
                .photos.size,
        )
        drag(here)
        val spot = state.photoSpots.value.single()
        state.onTap(spot.at.x.toFloat(), spot.at.y.toFloat())
        assertEquals(listOf(null to listOf("1.jpg")), host.photos)
    }

    private companion object {
        const val REC_ID = "20261223-080000-abcd"
    }

    private fun guide(
        target: GuidanceTarget,
        route: List<List<LatLong>>,
        remainingM: Double = 100.0,
    ) {
        RecordingStatus.mutableGuidance.value = GuidanceState(target, route, remainingM, false)
    }
}
