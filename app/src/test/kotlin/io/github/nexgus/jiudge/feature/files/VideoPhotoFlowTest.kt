package io.github.nexgus.jiudge.feature.files

import io.github.nexgus.jiudge.app.Screen
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.paths.at
import io.github.nexgus.jiudge.core.paths.track
import io.github.nexgus.jiudge.core.photos.FakeMedia
import io.github.nexgus.jiudge.core.photos.FakeReader
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.FakePreferences
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.feature.map.PhotoLookup
import io.github.nexgus.jiudge.feature.map.RecordingStatusRule
import io.github.nexgus.jiudge.feature.photo.PhotoDescriptionEditor
import io.github.nexgus.jiudge.feature.transfer.ExportCoordinator
import io.github.nexgus.jiudge.feature.transfer.ExportHost
import io.github.nexgus.jiudge.ui.SnackbarAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** 製作影片前搜尋照片的整段流程 (PIS §5.4.6), 模組的連接與主 Activity 相同. */
class VideoPhotoFlowTest {
    @get:Rule
    val dirs = StorageRule()

    @get:Rule
    internal val status = RecordingStatusRule()

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val navigator = ScreenNavigator().apply { reset(Screen.Map) }
    private val settings = AppSettings(FakePreferences())
    private val store = PathStore()
    private val media = FakeMedia()
    private val album = PhotoAlbum(media)
    private val opened = OpenedPaths(scope, store, { true }, Dispatchers.Unconfined)
    private val lookup = PhotoLookup(scope, album, opened, Dispatchers.Unconfined)
    private val videos = mutableListOf<List<PhotoKey>>()
    private val exporter =
        ExportCoordinator(
            scope,
            store,
            opened,
            album,
            FakeReader(),
            { ByteArray(0) },
            Host(),
            settings,
            ::onRenamed,
            Dispatchers.Unconfined,
        )
    private val descriptions = PhotoDescriptionEditor(scope, store, opened, ::onRenamed, { _, _ -> }, Dispatchers.Unconfined)
    private val files =
        FileManagerState(
            scope,
            navigator,
            settings,
            store,
            opened,
            {},
            { _, _ -> },
            descriptions,
            FakeReader(),
            exporter::videoPhotos,
            exporter::searchPhotos,
            exporter::makeVideo,
            Dispatchers.Unconfined,
        )

    private suspend fun onRenamed(
        old: String,
        new: String,
    ) {
        navigator.renamed(old, new)
        files.renamed(old, new)
        opened.renamed(old, new)
    }

    private inner class Host : ExportHost {
        override suspend fun requireFileAccess() = true

        override fun shareGpx(file: File) = Unit

        override fun openFolder(dir: File) = true

        override fun startVideo(
            file: String,
            target: String,
            lengthSec: Int,
            photos: List<PhotoKey>,
        ) {
            videos += photos
        }

        override fun showMessage(
            text: String,
            action: SnackbarAction?,
        ) = Unit
    }

    @After
    fun tearDown() = scope.cancel()

    private fun video() = files.dialog.value as FileDialog.Video

    @Test
    fun `photos found by the search stay on the track after the video is cancelled`() {
        val file = store.saveNew(track(), "a")
        runBlocking { opened.open(file) }
        val (a, b) = PhotoKey("a.jpg", at(3)) to PhotoKey("b.jpg", at(8))
        media.put(b)
        media.put(a)
        assertEquals(0, lookup.opened.value[file]!!.size)

        files.askVideo(file)
        assertEquals(FileDialog.SearchPhotos(file), files.dialog.value)
        files.searchPhotos()
        assertEquals(2, video().found)
        assertEquals(listOf(a, b), video().photos.map { it.album.key })
        files.dismissDialog()

        assertNull(files.dialog.value)
        assertTrue(videos.isEmpty())
        assertEquals("地圖上的照片標記", listOf(a, b), lookup.opened.value[file]!!.map { it.photo.key })
        assertEquals(listOf(a, b), store.load(file).photos.map { it.key })
        files.askVideo(file)
        assertEquals("有照片後不再詢問", 2, video().photos.size)
        assertNull(video().found)
    }

    @Test
    fun `a file left in the old folder is followed from the search to the video`() {
        val saved = store.saveNew(track(), "a")
        val old = saved.replace("tracks/", "paths/")
        File(dirs.jiudge, "paths").mkdirs()
        File(dirs.jiudge, saved).renameTo(File(dirs.jiudge, old))
        runBlocking { opened.open(old) }
        val photo = PhotoKey("a.jpg", at(3))
        media.put(photo)

        files.askVideo(old)
        files.searchPhotos()
        val new = video().file
        assertTrue(new.startsWith("tracks/"))
        assertEquals(listOf(new), opened.paths.value.map { it.file })
        assertEquals(1, lookup.opened.value[new]!!.size)
        files.describeVideoPhoto(photo)
        descriptions.save("山頂")
        assertEquals(
            "山頂",
            lookup.opened.value[new]!!
                .single()
                .photo.description,
        )
        assertEquals("山頂", video().photos.single().description)
        files.startVideo()
        assertEquals(listOf(listOf(photo)), videos)
    }
}
