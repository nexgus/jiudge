package io.github.nexgus.jiudge.feature.photo

import io.github.nexgus.jiudge.app.Screen
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.paths.track
import io.github.nexgus.jiudge.core.photos.FakeMedia
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.put
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.feature.map.PhotoLookup
import io.github.nexgus.jiudge.feature.map.RecordingStatusRule
import io.github.nexgus.jiudge.feature.transfer.QueuedDispatcher
import io.github.nexgus.jiudge.service.recording.PhotoEdit
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordedPhoto
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mapsforge.core.model.LatLong
import java.io.File

private fun key(name: String) = PhotoKey("$name.jpg", 1_000L * name.first().code)

private val THREE = listOf(key("a"), key("b"), key("c"))

class PhotoViewerStateTest {
    @get:Rule
    val dirs = StorageRule()

    @get:Rule
    internal val status = RecordingStatusRule()

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val navigator = ScreenNavigator().apply { reset(Screen.Map) }
    private val store = PathStore()
    private val opened = OpenedPaths(scope, store, { true }, Dispatchers.Unconfined)
    private val media = FakeMedia()
    private val albumIo = QueuedDispatcher()
    private val lookup = PhotoLookup(scope, PhotoAlbum(media), opened, albumIo)
    private val io = QueuedDispatcher()

    /** 錄製服務收到的移除命令. */
    private val commands = mutableListOf<PhotoKey>()
    private val descriptions =
        PhotoDescriptionEditor(scope, store, opened, { old, new -> renamed(old, new) }, { _, _ -> }, io)
    private val state =
        PhotoViewerState(scope, navigator, lookup, descriptions, store, opened, { commands += it }, ::renamed, io)

    private suspend fun renamed(
        old: String,
        new: String,
    ) {
        navigator.renamed(old, new)
        opened.renamed(old, new)
    }

    @After
    fun tearDown() = scope.cancel()

    /** 開啟一條含三張照片的路線, 照片皆在相簿中. */
    private fun openTrack(description: String? = null): String {
        THREE.forEach { media.put(it) }
        val file = store.saveNew(track(photos = THREE.map { PathPhoto(it, description) }), "a")
        runBlocking { opened.open(file) }
        return file
    }

    private fun view(
        file: String?,
        photos: List<PhotoKey> = THREE,
        current: PhotoKey = photos.first(),
    ) = navigator.open(Screen.Photos(file, photos, current))

    private fun record(vararg photos: PathPhoto) {
        for (photo in photos) if (media.photos.none { it.name == photo.key.file }) media.put(photo.key)
        RecordingStatus.mutableState.value = RecState.RECORDING
        RecordingStatus.mutablePhotos.value = photos.map { RecordedPhoto(it, LatLong(24.0, 121.0)) }
    }

    private fun remove(photo: PhotoKey) {
        state.showPhoto(photo)
        state.requestRemove(photo)
        state.confirmRemove()
    }

    private val shown get() = state.ui.value.let { ui -> ui.photos.getOrNull(ui.index)?.key }
    private val keys get() =
        state.ui.value.photos
            .map { it.key }

    @Test
    fun showsOnlyThePhotosOfTheMarker() {
        view(openTrack("描述"), listOf(key("a"), key("c")))
        assertEquals(listOf(key("a"), key("c")), keys)
        assertEquals(key("a"), shown)
        assertEquals(
            listOf("描述" to true),
            state.ui.value.photos
                .map { it.description to it.isEditable }
                .distinct(),
        )
    }

    @Test
    fun removingShowsTheNextAndTheLastShowsThePrevious() {
        val file = openTrack()
        view(file)
        remove(key("a"))
        assertEquals(listOf(key("b"), key("c")), keys)
        assertEquals(key("b"), shown)
        remove(key("c"))
        assertEquals(key("b"), shown)
        assertEquals(listOf(key("b")), store.load(file).photos.map { it.key })
        assertEquals(listOf(key("b")), lookup.opened.value[file]!!.map { it.photo.key })
        assertEquals(3, media.photos.size)
    }

    @Test
    fun removingTheOnlyOneClosesTheScreen() {
        val file = openTrack()
        view(file, listOf(key("b")))
        remove(key("b"))
        assertEquals(Screen.Map, navigator.current)
        assertEquals(PhotoViewerUi(), state.ui.value)
        assertEquals(listOf(key("a"), key("c")), lookup.opened.value[file]!!.map { it.photo.key })
    }

    @Test
    fun removalNeedsConfirmation() {
        val file = openTrack()
        view(file)
        state.requestRemove(key("a"))
        assertEquals(key("a"), state.ui.value.confirming)
        state.cancelRemove()
        state.confirmRemove()
        assertEquals(3, store.load(file).photos.size)
    }

    @Test
    fun aSecondRemovalWaitsForTheFirst() {
        view(openTrack())
        io.isPaused = true
        remove(key("a"))
        assertTrue(state.ui.value.isRemoving)
        state.requestRemove(key("b"))
        assertNull(state.ui.value.confirming)
        io.runAll()
        assertFalse(state.ui.value.isRemoving)
        state.requestRemove(key("b"))
        assertEquals(key("b"), state.ui.value.confirming)
    }

    @Test
    fun failedRemovalKeepsThePhotoAndTellsWhy() {
        val file = openTrack()
        view(file)
        store.lock(file)
        try {
            remove(key("b"))
        } finally {
            store.unlock(file)
        }
        assertEquals(THREE, keys)
        assertEquals(ErrorCode.LOCKED.reason, state.ui.value.failure)
        state.dismissFailure()
        assertNull(state.ui.value.failure)
        assertTrue(navigator.current is Screen.Photos)
    }

    @Test
    fun aRemovalThatMovesTheFileKeepsTheScreenOpen() {
        // 開啟時未能搬移的先前版本的檔案, 於寫入時搬到錄製軌跡的子資料夾.
        THREE.forEach { media.put(it) }
        val file = store.saveNew(track(photos = THREE.map { PathPhoto(it) }), "a")
        File(dirs.jiudge, "tracks").renameTo(File(dirs.jiudge, "paths"))
        val blocker = dirs.jiudge.put("tracks", "")
        val old = file.replace("tracks/", "paths/")
        runBlocking { opened.open(old) }
        view(old)
        assertEquals(THREE, keys)
        blocker.delete()

        albumIo.isPaused = true
        remove(key("a"))
        assertEquals(Screen.Photos(file, THREE.drop(1), key("b")), navigator.current)
        assertEquals(listOf(file), opened.paths.value.map { it.file })
        // 以新的指稱尋找完成之前, 其餘的照片維持顯示.
        assertNull(lookup.opened.value[file])
        assertEquals(THREE.drop(1), keys)
        assertFalse(state.ui.value.isRemoving)
        albumIo.runAll()
        assertEquals(THREE.drop(1), keys)
    }

    @Test
    fun aPhotoDeletedFromTheAlbumIsDroppedAndKeptInTheFile() {
        val file = openTrack()
        view(file, current = key("b"))
        media.photos.removeAll { it.name == "b.jpg" }
        lookup.refresh()
        assertEquals(listOf(key("a"), key("c")), keys)
        assertEquals(key("c"), shown)
        media.photos.clear()
        lookup.refresh()
        assertEquals(Screen.Map, navigator.current)
        assertEquals(3, store.load(file).photos.size)
    }

    @Test
    fun leavingTheMapClosesTheScreenAndItsDialogs() {
        val file = openTrack()
        view(file)
        state.requestRemove(key("a"))
        File(dirs.jiudge, file).delete()
        runBlocking { opened.dropMissing() }
        assertEquals(Screen.Map, navigator.current)
        assertEquals(PhotoViewerUi(), state.ui.value)
    }

    @Test
    fun photosAddedWhileViewingDoNotJoin() {
        record(PathPhoto(key("a")), PathPhoto(key("b")))
        view(null, listOf(key("a")))
        record(PathPhoto(key("a")), PathPhoto(key("b")), PathPhoto(key("c")))
        assertEquals(listOf(key("a")), keys)
    }

    @Test
    fun removingALivePhotoWaitsForTheService() {
        record(PathPhoto(key("a")), PathPhoto(key("b")))
        view(null, listOf(key("a"), key("b")))
        // 先前沒有處理的結果不視為這次的結果.
        RecordingStatus.mutablePhotoEdit.value = PhotoEdit(key("a"), isRemoval = true, ErrorCode.IO_ERROR)
        remove(key("a"))
        assertEquals(listOf(key("a")), commands)
        assertTrue(state.ui.value.isRemoving)
        // 描述的結果與移除無關.
        RecordingStatus.mutablePhotoEdit.value = PhotoEdit(key("a"), isRemoval = false, null)
        assertTrue(state.ui.value.isRemoving)
        record(PathPhoto(key("b")))
        RecordingStatus.mutablePhotoEdit.value = PhotoEdit(key("a"), isRemoval = true, null)
        assertEquals(listOf(key("b")), keys)
        assertFalse(state.ui.value.isRemoving)
        assertNull(RecordingStatus.photoEdit.value)
    }

    @Test
    fun aFailedLiveRemovalTellsWhy() {
        record(PathPhoto(key("a")))
        view(null, listOf(key("a")))
        remove(key("a"))
        RecordingStatus.mutablePhotoEdit.value = PhotoEdit(key("a"), isRemoval = true, ErrorCode.NO_SPACE)
        assertEquals(ErrorCode.NO_SPACE.reason, state.ui.value.failure)
        assertEquals(listOf(key("a")), keys)
    }

    @Test
    fun endingTheRecordingClosesTheScreenEvenWhileRemoving() {
        record(PathPhoto(key("a")), PathPhoto(key("b")))
        view(null, listOf(key("a"), key("b")))
        remove(key("a"))
        RecordingStatus.mutableState.value = RecState.IDLE
        RecordingStatus.mutablePhotos.value = emptyList()
        assertEquals(Screen.Map, navigator.current)
        assertEquals(PhotoViewerUi(), state.ui.value)
    }

    @Test
    fun photosFromTheContinuedTrackCannotBeRemoved() {
        record(PathPhoto(key("a"), fromSource = true), PathPhoto(key("b")))
        view(null, listOf(key("a"), key("b")))
        assertEquals(
            listOf(false, true),
            state.ui.value.photos
                .map { it.isEditable },
        )
        state.requestRemove(key("a"))
        assertNull(state.ui.value.confirming)
    }

    @Test
    fun theNewDescriptionIsShownBeforeTheAlbumIsSearchedAgain() {
        view(openTrack("舊"))
        albumIo.isPaused = true
        state.describe(key("a"))
        descriptions.save("新")
        assertEquals(
            "新",
            state.ui.value.photos
                .first()
                .description,
        )
        albumIo.runAll()
        assertEquals(
            listOf("新", "舊", "舊"),
            state.ui.value.photos
                .map { it.description },
        )
    }

    @Test
    fun photosAreNotJudgedGoneWhileSavingADescription() {
        val file = openTrack()
        view(file)
        io.isPaused = true
        state.describe(key("a"))
        descriptions.save("新")
        media.photos.clear()
        lookup.refresh()
        assertEquals(THREE, keys)
        assertTrue(navigator.current is Screen.Photos)
        io.runAll()
        assertEquals(Screen.Map, navigator.current)
    }

    @Test
    fun aDescriptionSaveThatMovesTheFileKeepsTheScreenOpen() {
        THREE.forEach { media.put(it) }
        val file = store.saveNew(track(photos = THREE.map { PathPhoto(it) }), "a")
        File(dirs.jiudge, "tracks").renameTo(File(dirs.jiudge, "paths"))
        val blocker = dirs.jiudge.put("tracks", "")
        val old = file.replace("tracks/", "paths/")
        runBlocking { opened.open(old) }
        view(old)
        blocker.delete()

        albumIo.isPaused = true
        state.describe(key("a"))
        descriptions.save("新")
        assertEquals(Screen.Photos(file, THREE, key("a")), navigator.current)
        assertEquals(
            "新",
            state.ui.value.photos
                .first()
                .description,
        )
        albumIo.runAll()
        assertEquals(THREE, keys)
    }

    @Test
    fun theDialogClosesWithItsPhoto() {
        view(openTrack(), current = key("b"))
        state.describe(key("b"))
        media.photos.removeAll { it.name == "b.jpg" }
        lookup.refresh()
        assertNull(descriptions.dialog.value)
        assertEquals(listOf(key("a"), key("c")), keys)
    }

    @Test
    fun anotherScreensDialogIsLeftOpen() {
        val file = openTrack()
        view(file)
        state.describe(key("a"))
        descriptions.cancel()
        navigator.close()
        descriptions.open(file, PathPhoto(key("b")))
        media.photos.removeAll { it.name == "a.jpg" }
        lookup.refresh()
        runBlocking { opened.open(store.saveNew(track(), "b")) }
        assertEquals(DescriptionDialog(""), descriptions.dialog.value)
    }

    @Test
    fun aFailureIsStillToldAfterTheRouteHasGone() {
        val file = openTrack()
        view(file)
        io.isPaused = true
        state.describe(key("a"))
        descriptions.save("新")
        File(dirs.jiudge, file).delete()
        runBlocking { opened.dropMissing() }
        io.runAll()
        assertEquals(Screen.Map, navigator.current)
        assertEquals(ErrorCode.NOT_FOUND, descriptions.dialog.value?.failure)
        descriptions.dismissFailure()
        assertNull(descriptions.dialog.value)
    }

    @Test
    fun removalAndDescriptionDoNotOverlap() {
        view(openTrack())
        state.describe(key("a"))
        state.requestRemove(key("a"))
        assertNull(state.ui.value.confirming)
        descriptions.cancel()
        io.isPaused = true
        remove(key("a"))
        state.describe(key("b"))
        assertNull(descriptions.dialog.value)
    }

    @Test
    fun photosFromTheContinuedTrackCannotBeDescribed() {
        record(PathPhoto(key("a"), fromSource = true), PathPhoto(key("b")))
        view(null, listOf(key("a"), key("b")))
        state.describe(key("a"))
        assertNull(descriptions.dialog.value)
        state.describe(key("b"))
        assertEquals(DescriptionDialog(""), descriptions.dialog.value)
    }
}
