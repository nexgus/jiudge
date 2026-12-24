package io.github.nexgus.jiudge.feature.photo

import io.github.nexgus.jiudge.app.Screen
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.core.paths.PhotoMark
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.feature.transfer.QueuedDispatcher
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong

private const val FILE = "大屯山.jsonl"

private fun mark(
    file: String,
    takenAt: Long,
    fromSource: Boolean = false,
) = PhotoMark(file, takenAt, LatLong(25.0, 121.5), fromSource)

private val THREE = listOf(mark("a.jpg", 1), mark("b.jpg", 2), mark("c.jpg", 3))

private class FakeSaved : SavedPhotos {
    var photos = THREE
    var loadError: ErrorCode? = null
    var removeError: ErrorCode? = null
    var loads = 0
    val removed = mutableListOf<String>()
    val changed = mutableListOf<String>()

    override fun load(file: String): TrackPhotos {
        loads++
        loadError?.let { throw JiudgeException(it) }
        return TrackPhotos("rec", photos)
    }

    override fun remove(
        file: String,
        photo: String,
    ) {
        removeError?.let { throw JiudgeException(it) }
        removed += photo
        photos = photos.filter { it.file != photo }
    }

    override suspend fun changed(file: String) {
        changed += file
    }
}

private class FakeLive : LivePhotos {
    override var recId: String? = "live"
    override val photos = MutableStateFlow(THREE)
    val deleted = mutableListOf<Pair<String, String>>()
    val commands = mutableListOf<String>()

    override fun delete(
        recId: String,
        photo: String,
    ) {
        deleted += recId to photo
    }

    // 錄製服務稍後才更新清單.
    override fun removed(photo: String) {
        commands += photo
    }
}

class PhotoViewerStateTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val navigator = ScreenNavigator().apply { reset(Screen.Map) }
    private val saved = FakeSaved()
    private val live = FakeLive()
    private val io = QueuedDispatcher()
    private val state = PhotoViewerState(scope, navigator, saved, live, io)

    @After
    fun tearDown() = scope.cancel()

    private fun open(
        file: String? = FILE,
        photos: List<String> = listOf("a.jpg", "b.jpg", "c.jpg"),
        current: String = photos.first(),
    ) = navigator.open(Screen.Photos(file, photos, current))

    private fun remove(photo: String) {
        state.showPhoto(photo)
        state.requestRemove(photo)
        state.confirmRemove()
    }

    private val shown: String?
        get() = state.ui.value.let { it.photos.getOrNull(it.index)?.file }

    private val files get() =
        state.ui.value.photos
            .map { it.file }

    @Test
    fun showsOnlyThePhotosOfTheMarker() {
        open(photos = listOf("a.jpg", "c.jpg"))
        assertEquals(listOf("a.jpg", "c.jpg"), files)
        assertEquals("a.jpg", shown)
        assertEquals("rec", state.ui.value.recId)
    }

    @Test
    fun removingTheFirstShowsTheNext() {
        open()
        remove("a.jpg")
        assertEquals(listOf("b.jpg", "c.jpg"), files)
        assertEquals("b.jpg", shown)
        assertEquals(listOf("a.jpg"), saved.removed)
        assertEquals(listOf(FILE), saved.changed)
    }

    @Test
    fun removingTheMiddleShowsTheNext() {
        open()
        remove("b.jpg")
        assertEquals("c.jpg", shown)
    }

    @Test
    fun removingTheLastShowsThePrevious() {
        open()
        remove("c.jpg")
        assertEquals("b.jpg", shown)
    }

    @Test
    fun removingTheOnlyOneClosesTheScreenAndStillRefreshesTheMap() {
        saved.photos = THREE.take(1)
        open(photos = listOf("a.jpg"))
        remove("a.jpg")
        assertEquals(Screen.Map, navigator.current)
        assertEquals(listOf(FILE), saved.changed)
        assertEquals(PhotoViewerUi(), state.ui.value)
    }

    @Test
    fun removalNeedsConfirmation() {
        open()
        state.requestRemove("a.jpg")
        assertEquals("a.jpg", state.ui.value.confirming)
        state.cancelRemove()
        state.confirmRemove()
        assertTrue(saved.removed.isEmpty())
    }

    @Test
    fun aSecondRemovalWaitsForTheFirst() {
        open()
        io.isPaused = true
        remove("a.jpg")
        state.requestRemove("b.jpg")
        assertNull(state.ui.value.confirming)
        io.runAll()
        state.requestRemove("b.jpg")
        assertEquals("b.jpg", state.ui.value.confirming)
    }

    @Test
    fun failedRemovalKeepsThePhotoAndTellsWhy() {
        saved.removeError = ErrorCode.NO_SPACE
        open()
        remove("b.jpg")
        assertEquals(listOf("a.jpg", "b.jpg", "c.jpg"), files)
        assertEquals(PhotoFailure(Messages.Photos.REMOVE_FAILED_TITLE, "儲存空間不足", false), state.ui.value.failure)
        assertTrue(saved.changed.isEmpty())
        state.dismissFailure()
        assertTrue(navigator.current is Screen.Photos)
    }

    @Test
    fun unreadableTrackClosesAfterTheMessage() {
        saved.loadError = ErrorCode.NOT_FOUND
        open()
        assertEquals(
            "檔案已不存在",
            state.ui.value.failure
                ?.reason,
        )
        state.dismissFailure()
        assertEquals(Screen.Map, navigator.current)
    }

    @Test
    fun reopeningReadsTheTrackAgain() {
        open()
        navigator.close()
        saved.photos = THREE.drop(1)
        open()
        assertEquals(2, saved.loads)
        assertEquals(listOf("b.jpg", "c.jpg"), files)
    }

    @Test
    fun photosAlreadyGoneAreSkipped() {
        saved.photos = listOf(THREE[2])
        open()
        assertEquals(listOf("c.jpg"), files)
        assertEquals("c.jpg", shown)
    }

    @Test
    fun noRemainingPhotoClosesTheScreen() {
        saved.photos = emptyList()
        open()
        assertEquals(Screen.Map, navigator.current)
    }

    @Test
    fun livePhotosGoingAwayWhileViewedAreDropped() {
        open(file = null, current = "b.jpg")
        live.photos.value = listOf(THREE[0], THREE[2])
        assertEquals(listOf("a.jpg", "c.jpg"), files)
        assertEquals("c.jpg", shown)
        live.photos.value = emptyList()
        assertEquals(Screen.Map, navigator.current)
    }

    @Test
    fun photosAddedWhileViewingDoNotJoin() {
        open(file = null)
        live.photos.value = THREE + mark("d.jpg", 4)
        assertEquals(listOf("a.jpg", "b.jpg", "c.jpg"), files)
    }

    @Test
    fun removingALivePhotoDeletesTheCopyThenTellsTheService() {
        open(file = null)
        remove("b.jpg")
        assertEquals(listOf("live" to "b.jpg"), live.deleted)
        assertEquals(listOf("b.jpg"), live.commands)
        assertEquals(listOf("a.jpg", "c.jpg"), files)
        assertEquals("c.jpg", shown)
        assertTrue(saved.removed.isEmpty())
    }

    @Test
    fun photosFromTheContinuedTrackCannotBeRemoved() {
        live.photos.value = listOf(mark("a.jpg", 1, fromSource = true), mark("b.jpg", 2))
        open(file = null, photos = listOf("a.jpg", "b.jpg"))
        assertEquals(
            listOf(false, true),
            state.ui.value.photos
                .map { it.removable },
        )
        state.requestRemove("a.jpg")
        assertNull(state.ui.value.confirming)
    }

    @Test
    fun withoutARecordingIdNothingCanBeRemoved() {
        live.recId = null
        open(file = null)
        assertFalse(
            state.ui.value.photos
                .any { it.removable },
        )
    }
}
