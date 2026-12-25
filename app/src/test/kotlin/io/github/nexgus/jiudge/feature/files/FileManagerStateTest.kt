package io.github.nexgus.jiudge.feature.files

import io.github.nexgus.jiudge.app.Screen
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.paths.plan
import io.github.nexgus.jiudge.core.paths.track
import io.github.nexgus.jiudge.core.photos.FakeReader
import io.github.nexgus.jiudge.core.photos.albumPhoto
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.FakePreferences
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.ManagerSort
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.put
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.feature.map.RecordingStatusRule
import io.github.nexgus.jiudge.feature.photo.PhotoDescriptionEditor
import io.github.nexgus.jiudge.feature.transfer.PhotoSearchResult
import io.github.nexgus.jiudge.feature.transfer.VideoPhoto
import io.github.nexgus.jiudge.feature.transfer.VideoPhotos
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CompletableDeferred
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
import java.io.File

private fun key(number: Int) = PhotoKey("$number.jpg", number * 1_000L)

private fun videoPhotosOf(vararg numbers: Int) = VideoPhotos(numbers.map { VideoPhoto(albumPhoto(key(it)), null) })

class FileManagerStateTest {
    @get:Rule
    val dirs = StorageRule()

    @get:Rule
    internal val status = RecordingStatusRule()

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val navigator = ScreenNavigator().apply { reset(Screen.Map) }
    private val settings = AppSettings(FakePreferences())
    private val store = PathStore()
    private val opened = OpenedPaths(scope, store, { true }, Dispatchers.Unconfined)
    private val messages = mutableListOf<String>()

    @After
    fun tearDown() = scope.cancel()

    private var videoPhotos: suspend (String) -> VideoPhotos? = { VideoPhotos() }
    private var searchPhotos: suspend (String) -> PhotoSearchResult = { error("沒有搜尋") }
    private val videos = mutableListOf<String>()
    private var state: FileManagerState? = null
    private val descriptions =
        PhotoDescriptionEditor(
            scope,
            store,
            opened,
            onRenamed = { old, new -> state!!.renamed(old, new) },
            describeRecorded = { _, _ -> error("不是本次錄製") },
            io = Dispatchers.Unconfined,
        )

    private fun create() =
        FileManagerState(
            scope,
            navigator,
            settings,
            store,
            opened,
            { messages += it },
            onRenamed = { _, _ -> },
            descriptions = descriptions,
            reader = FakeReader(),
            videoPhotos = { videoPhotos(it) },
            searchPhotos = { searchPhotos(it) },
            makeVideo = { file, lengthSec, photos -> videos += "$file $lengthSec ${photos.map { it.file }}" },
            io = Dispatchers.Unconfined,
        )

    private fun FileManagerState.video() = dialog.value as FileDialog.Video

    private fun askThreePhotos(): Pair<FileManagerState, String> {
        store.saveNew(track(), "a")
        videoPhotos = { videoPhotosOf(1, 2, 3) }
        val state = shown()
        state.askVideo(state.row("a").file)
        return state to state.row("a").file
    }

    @Test
    fun `the video dialog starts at 45 seconds with every photo selected`() {
        val (state, file) = askThreePhotos()
        assertEquals(file, state.video().file)
        assertEquals(45, state.video().lengthSec)
        assertEquals(setOf(key(1), key(2), key(3)), state.video().selected)
        assertEquals(51, state.video().totalSec)
        assertEquals("0:51", lengthText(state.video().totalSec))
        assertEquals("1:05", lengthText(65))
    }

    @Test
    fun `selecting photos changes the total length and keeps their order`() {
        val (state, file) = askThreePhotos()
        state.setVideoLength(60)
        state.toggleVideoPhoto(key(2))
        assertEquals(64, state.video().totalSec)
        state.selectNoVideoPhotos()
        assertEquals(60, state.video().totalSec)
        state.toggleVideoPhoto(key(3))
        state.toggleVideoPhoto(key(1))
        state.startVideo()
        assertNull(state.dialog.value)
        assertEquals(listOf("$file 60 [1.jpg, 3.jpg]"), videos)
        state.askVideo(state.row("a").file)
        assertEquals(45, state.video().lengthSec)
        assertEquals(3, state.video().selected.size)
        state.selectNoVideoPhotos()
        state.selectAllVideoPhotos()
        assertEquals(3, state.video().selected.size)
    }

    @Test
    fun `cancelling the video dialog makes nothing`() {
        val (state, _) = askThreePhotos()
        state.dismissDialog()
        assertNull(state.dialog.value)
        state.startVideo()
        assertTrue(videos.isEmpty())
    }

    @Test
    fun `no video dialog appears without access or after leaving the screen`() {
        store.saveNew(track(), "a")
        val state = shown()
        val file = state.row("a").file
        videoPhotos = { null }
        state.askVideo(file)
        assertNull(state.dialog.value)
        val answer = CompletableDeferred<VideoPhotos>()
        videoPhotos = { answer.await() }
        state.askVideo(file)
        navigator.close()
        answer.complete(VideoPhotos())
        assertNull(state.dialog.value)
    }

    @Test
    fun `the video dialog also opens on the map`() {
        val file = store.saveNew(track(), "a")
        val state = create()
        videoPhotos = { videoPhotosOf(1) }
        state.askVideo(file)
        assertEquals(file, state.video().file)
        state.startVideo()
        assertEquals(listOf("$file 45 [1.jpg]"), videos)

        val answer = CompletableDeferred<VideoPhotos>()
        videoPhotos = { answer.await() }
        state.askVideo(file)
        navigator.open(Screen.Files)
        answer.complete(VideoPhotos())
        assertNull("讀取期間已離開地圖畫面", state.dialog.value)
    }

    @Test
    fun `photos that cannot be read are told`() {
        store.saveNew(track(), "a")
        val state = shown()
        videoPhotos = { throw JiudgeException(ErrorCode.NOT_FOUND) }
        state.askVideo(state.row("a").file)
        assertEquals(FileDialog.Failed(Messages.MakeVideo.FAILED_TITLE, ErrorCode.NOT_FOUND.reason), state.dialog.value)
    }

    /** 沒有照片而詢問是否搜尋的錄製軌跡. */
    private fun askSearch(): Pair<FileManagerState, String> {
        store.saveNew(track(), "a")
        videoPhotos = { VideoPhotos(canSearch = true) }
        val state = shown()
        val file = state.row("a").file
        state.askVideo(file)
        assertEquals(FileDialog.SearchPhotos(file), state.dialog.value)
        return state to file
    }

    @Test
    fun `without searching only the length can be set, and the next time asks again`() {
        val (state, file) = askSearch()
        state.skipPhotoSearch()
        assertEquals(FileDialog.Video(file, emptyList()), state.dialog.value)
        assertEquals(45, state.video().totalSec)
        state.dismissDialog()
        state.askVideo(file)
        assertEquals(FileDialog.SearchPhotos(file), state.dialog.value)
    }

    @Test
    fun `the back key before the search makes no video`() {
        val (state, _) = askSearch()
        state.dismissDialog()
        assertNull(state.dialog.value)
        assertTrue(videos.isEmpty())
    }

    @Test
    fun `nothing closes the dialog or starts again during a search`() {
        val (state, file) = askSearch()
        val answer = CompletableDeferred<PhotoSearchResult>()
        var count = 0
        searchPhotos = {
            count++
            answer.await()
        }
        state.searchPhotos()
        val searching = FileDialog.SearchPhotos(file, isSearching = true)
        assertEquals(searching, state.dialog.value)
        state.dismissDialog()
        state.skipPhotoSearch()
        state.searchPhotos()
        state.askVideo(file)
        assertEquals(searching, state.dialog.value)
        assertEquals(1, count)
        videoPhotos = { videoPhotosOf(1, 2) }
        answer.complete(PhotoSearchResult.Added(file, 2))
        assertEquals(FileDialog.Video(file, videoPhotosOf(1, 2).photos, found = 2), state.dialog.value)
        assertEquals(setOf(key(1), key(2)), state.video().selected)
    }

    @Test
    fun `finding no photo is told and does not ask again`() {
        val (state, file) = askSearch()
        searchPhotos = { PhotoSearchResult.Added(it, 0) }
        state.searchPhotos()
        assertEquals(FileDialog.Video(file, emptyList(), found = 0), state.dialog.value)
        assertEquals("找不到錄製這條軌跡時拍攝的照片。", Messages.MakeVideo.found(0))
        assertEquals("已找到 3 張照片，並加入這條錄製軌跡。", Messages.MakeVideo.found(3))
    }

    @Test
    fun `an album that fails after the photos were added is not a failed search`() {
        val (state, file) = askSearch()
        searchPhotos = { PhotoSearchResult.Added(it, 3) }
        videoPhotos = { VideoPhotos(albumError = ErrorCode.SOURCE_UNREADABLE) }
        state.searchPhotos()
        assertEquals(FileDialog.Video(file, emptyList(), found = 3), state.dialog.value)
    }

    @Test
    fun `a track that cannot be read after the search fails the video`() {
        val (state, _) = askSearch()
        searchPhotos = { PhotoSearchResult.Added(it, 3) }
        videoPhotos = { throw JiudgeException(ErrorCode.UNREADABLE) }
        state.searchPhotos()
        assertEquals(FileDialog.Failed(Messages.MakeVideo.FAILED_TITLE, ErrorCode.UNREADABLE.reason), state.dialog.value)
        state.dismissDialog()
        assertNull(state.dialog.value)
    }

    @Test
    fun `a failed search or saving is told before the length can be set`() {
        val (state, file) = askSearch()
        val results =
            mapOf(
                PhotoSearchResult.SearchFailed(ErrorCode.SOURCE_UNREADABLE) to ("搜尋失敗" to "無法讀取照片"),
                PhotoSearchResult.SaveFailed(ErrorCode.NO_SPACE) to ("儲存失敗" to "儲存空間不足"),
            )
        for ((result, text) in results) {
            searchPhotos = { result }
            state.askVideo(file)
            state.searchPhotos()
            val failed = state.dialog.value as FileDialog.Failed
            assertEquals(text, failed.title to failed.message)
            state.dismissDialog()
            assertEquals(FileDialog.Video(file, emptyList()), state.dialog.value)
            state.dismissDialog()
            assertNull(state.dialog.value)
        }
    }

    @Test
    fun `an album that cannot be queried is told instead of asking to search`() {
        store.saveNew(track(), "a")
        val state = shown()
        val file = state.row("a").file
        videoPhotos = { VideoPhotos(albumError = ErrorCode.SOURCE_UNREADABLE) }
        state.askVideo(file)
        val failed = state.dialog.value as FileDialog.Failed
        assertEquals("搜尋失敗" to "無法讀取照片", failed.title to failed.message)
        state.dismissDialog()
        assertEquals(FileDialog.Video(file, emptyList()), state.dialog.value)
        state.startVideo()
        assertEquals(listOf("$file 45 []"), videos)
    }

    @Test
    fun `tracks that cannot be searched open the video dialog directly`() {
        store.saveNew(track(), "a")
        val state = shown()
        videoPhotos = { VideoPhotos(canSearch = false) }
        state.askVideo(state.row("a").file)
        assertNull(state.video().found)
        assertTrue(state.video().photos.isEmpty())
    }

    @Test
    fun `the search follows a file that is moved by adding the photos`() {
        val (state, file) = askSearch()
        searchPhotos = {
            state.renamed(file, "tracks/new.jsonl")
            assertEquals(FileDialog.SearchPhotos("tracks/new.jsonl", isSearching = true), state.dialog.value)
            PhotoSearchResult.Added("tracks/new.jsonl", 1)
        }
        val asked = mutableListOf<String>()
        videoPhotos = {
            asked += it
            videoPhotosOf(1)
        }
        state.searchPhotos()
        assertEquals(listOf("tracks/new.jsonl"), asked)
        assertEquals("tracks/new.jsonl", state.video().file)
    }

    /** 顯示 [file] 中的照片的 "製作影片" 對話框. */
    private fun askDescribed(
        file: String,
        canDescribe: Boolean = true,
    ): FileManagerState {
        videoPhotos = { asked ->
            val photos = store.load(asked).photos.map { VideoPhoto(albumPhoto(it.key), it.description) }
            VideoPhotos(photos, canDescribe = canDescribe)
        }
        return create().also {
            state = it
            it.askVideo(file)
        }
    }

    @Test
    fun `a description edited in the video dialog is saved at once and changes the total length`() {
        val file = store.saveNew(track(photos = listOf(PathPhoto(key(1), "舊"), PathPhoto(key(2)))), "a")
        val state = askDescribed(file)
        assertEquals(45 + 5, state.video().totalSec)
        state.toggleVideoPhoto(key(1))
        state.setVideoLength(30)
        assertEquals(32, state.video().totalSec)
        state.describeVideoPhoto(key(2))
        assertEquals("", descriptions.dialog.value!!.text)
        descriptions.save("字".repeat(18))
        assertNull(descriptions.dialog.value)
        assertEquals(listOf("舊", "字".repeat(18)), state.video().photos.map { it.description })
        assertEquals("長度與選取不變", 34, state.video().totalSec)
        assertEquals(setOf(key(2)), state.video().selected)
        state.dismissDialog()
        assertEquals("取消製作不還原", "字".repeat(18), store.load(file).photos[1].description)
        state.askVideo(file)
        state.describeVideoPhoto(key(1))
        assertEquals("舊", descriptions.dialog.value!!.text)
        descriptions.save("")
        assertNull(
            state
                .video()
                .photos[0]
                .description,
        )
    }

    @Test
    fun `descriptions cannot be edited while the track is being continued`() {
        val file = store.saveNew(track(photos = listOf(PathPhoto(key(1)))), "a")
        val state = askDescribed(file, canDescribe = false)
        assertFalse(state.video().canDescribe)
        state.describeVideoPhoto(key(1))
        assertNull(descriptions.dialog.value)
    }

    @Test
    fun `a description that moves the file updates the video dialog`() {
        val saved = store.saveNew(track(photos = listOf(PathPhoto(key(1)))), "a")
        val old = saved.replace("tracks/", "paths/")
        File(dirs.jiudge, "paths").mkdirs()
        File(dirs.jiudge, saved).renameTo(File(dirs.jiudge, old))
        val state = askDescribed(old)
        state.describeVideoPhoto(key(1))
        descriptions.save("新")
        assertTrue(state.video().file.startsWith("tracks/"))
        assertEquals(
            "新",
            state
                .video()
                .photos
                .single()
                .description,
        )
    }

    private fun shown() = create().also { navigator.open(Screen.Files) }

    private fun FileManagerState.names() = list.value.rows.map { it.name }

    private fun FileManagerState.row(name: String) = list.value.rows.single { it.name == name }

    @Test
    fun `every opening lists the current files and clears the search`() {
        store.saveNew(track(), "a")
        val state = shown()
        assertEquals(listOf("a"), state.names())
        state.search("x")
        assertEquals(Messages.Files.NO_MATCH, state.list.value.note)
        store.saveNew(track(), "b")
        dirs.jiudge.put("tracks/壞-1.jsonl", "damaged")
        navigator.close()
        assertEquals("", state.list.value.query)
        navigator.open(Screen.Files)
        assertEquals(listOf("a", "b"), state.names())
        assertEquals(1, state.list.value.unreadable)
        assertTrue(dirs.app.walk().any { it.isFile && "readable" in it.readText() })
    }

    @Test
    fun `the search survives a visit to the statistics`() {
        store.saveNew(track(), "a")
        val state = shown()
        state.search("A")
        val file = state.row("a").file
        state.openStats(state.row("a"))
        assertEquals(Screen.Stats(StatsTarget.Saved(file)), navigator.current)
        store.saveNew(track(), "ab")
        navigator.close()
        assertEquals("A", state.list.value.query)
        assertEquals("統計畫面期間的改變", listOf("a", "ab"), state.names())
    }

    @Test
    fun `changes made elsewhere appear only while the screen is open`() {
        val state = create()
        store.saveNew(track(), "a")
        state.filesChanged()
        assertTrue(state.names().isEmpty())
        navigator.open(Screen.Files)
        store.saveNew(track(), "b")
        state.filesChanged()
        assertEquals(listOf("a", "b"), state.names())
    }

    @Test
    fun `the tab and the order are remembered`() {
        store.saveNew(plan(), "p")
        val state = shown()
        assertEquals(PathKind.TRACK, state.list.value.kind)
        assertEquals(ManagerSort.ADDED, state.list.value.sort)
        state.selectKind(PathKind.PLAN)
        state.selectSort(ManagerSort.ACTIVITY)
        assertEquals(listOf("p"), state.names())
        val next = create().list.value
        assertEquals(PathKind.PLAN, next.kind)
        assertEquals(ManagerSort.ACTIVITY, next.sort)
    }

    @Test
    fun `opening a path returns to the map`() {
        val file = store.saveNew(track(), "a")
        val state = shown()
        state.open(state.row("a"))
        assertEquals(Screen.Map, navigator.current)
        assertEquals(listOf(file), opened.paths.value.map { it.file })
    }

    @Test
    fun `the track being continued is already on the map`() {
        val file = store.saveNew(track(), "a")
        val state = shown()
        RecordingStatus.mutableSourceFile.value = file
        state.open(state.row("a"))
        assertEquals(Screen.Files, navigator.current)
        assertTrue(opened.paths.value.isEmpty())
        assertEquals(listOf(Messages.Files.ALREADY_ON_MAP), messages)
    }

    @Test
    fun `a path that cannot be opened keeps the screen and updates the list`() {
        val file = store.saveNew(track(), "a")
        val state = shown()
        val row = state.row("a")
        store.delete(file)
        state.open(row)
        assertEquals(FileDialog.Failed("無法開啟", ErrorCode.NOT_FOUND.reason), state.dialog.value)
        assertEquals(Screen.Files, navigator.current)
        assertTrue(state.names().isEmpty())
        state.dismissDialog()
        assertNull(state.dialog.value)
    }

    @Test
    fun `renaming updates the row and the opened path`() =
        runBlocking {
            val file = store.saveNew(track(), "a")
            opened.open(file)
            val state = shown()
            state.askRename(state.row("a"))
            assertEquals(FileDialog.Rename(file, "a"), state.dialog.value)
            state.rename("b")
            assertNull(state.dialog.value)
            assertEquals(listOf("已改名為「b」。"), messages)
            assertEquals(listOf("b"), state.names())
            assertEquals(listOf("b"), opened.paths.value.map { it.path.name })
            assertEquals(
                state.row("b").file,
                opened.paths.value
                    .single()
                    .file,
            )
        }

    @Test
    fun `a taken name keeps the input and asks again`() {
        val file = store.saveNew(track(), "a")
        store.saveNew(plan(), "b")
        val state = shown()
        state.askRename(state.row("a"))
        state.rename("b")
        assertEquals(FileDialog.Rename(file, "b", isError = true), state.dialog.value)
        assertTrue(messages.isEmpty())
        assertEquals(listOf("a"), state.names())
        state.rename("c")
        assertEquals(listOf("c"), state.names())
    }

    @Test
    fun `a failed renaming tells the reason and changes nothing`() {
        val file = store.saveNew(track(), "a")
        val state = shown()
        state.askRename(state.row("a"))
        store.lock(file)
        state.rename("b")
        assertEquals(FileDialog.Failed("改名失敗", ErrorCode.LOCKED.reason), state.dialog.value)
        assertEquals(listOf("a"), state.names())
        assertTrue(messages.isEmpty())
        store.unlock(file)
    }

    @Test
    fun `deleting removes the file from the list and the map`() =
        runBlocking {
            val file = store.saveNew(track(), "a")
            opened.open(file)
            val state = shown()
            state.askDelete(state.row("a"))
            val dialog = state.dialog.value as FileDialog.Delete
            assertEquals("確定要刪除「a」嗎？刪除後無法復原。它會從地圖上移除。", dialog.message())
            state.delete()
            assertNull(state.dialog.value)
            assertEquals(listOf("已刪除「a」。"), messages)
            assertTrue(state.names().isEmpty())
            assertTrue(opened.paths.value.isEmpty())
            assertFalse(File(dirs.jiudge, file).exists())
        }

    @Test
    fun `the video dialog follows a file that is moved by writing its photos`() {
        val (state, file) = askThreePhotos()
        state.toggleVideoPhoto(key(2))
        state.renamed("tracks/other.jsonl", "tracks/x.jsonl")
        assertEquals(file, state.video().file)
        state.renamed(file, "tracks/b.jsonl")
        state.startVideo()
        assertEquals(listOf("tracks/b.jsonl 45 [1.jpg, 3.jpg]"), videos)
    }

    @Test
    fun `a failed deletion tells the reason and keeps the row`() {
        val file = store.saveNew(track(), "a")
        val state = shown()
        state.askDelete(state.row("a"))
        store.lock(file)
        state.delete()
        assertEquals(FileDialog.Failed("刪除失敗", ErrorCode.LOCKED.reason), state.dialog.value)
        assertEquals(listOf("a"), state.names())
        store.unlock(file)
    }

    @Test
    fun `leaving the screen closes the rename dialog`() {
        store.saveNew(track(), "a")
        val state = shown()
        state.askRename(state.row("a"))
        navigator.closeToMap()
        assertNull(state.dialog.value)
    }

    @Test
    fun `an unreadable folder is explained`() {
        val paths = File(dirs.jiudge, "tracks").apply { mkdirs() }
        paths.setReadable(false)
        try {
            val list = shown().list.value
            assertTrue(list.isFailed)
            assertEquals(Messages.Permission.NO_FILE_ACCESS, list.note)
        } finally {
            paths.setReadable(true)
        }
    }
}
