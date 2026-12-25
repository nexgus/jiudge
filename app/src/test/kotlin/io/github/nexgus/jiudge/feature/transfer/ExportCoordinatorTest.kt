package io.github.nexgus.jiudge.feature.transfer

import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.TrackSection
import io.github.nexgus.jiudge.core.paths.at
import io.github.nexgus.jiudge.core.paths.track
import io.github.nexgus.jiudge.core.photos.FakeMedia
import io.github.nexgus.jiudge.core.photos.FakeReader
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.FakePreferences
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.VideoResult
import io.github.nexgus.jiudge.core.storage.has
import io.github.nexgus.jiudge.core.storage.put
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.feature.map.RecordingStatusRule
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.service.video.VideoState
import io.github.nexgus.jiudge.service.video.VideoStatus
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.SnackbarAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class ExportCoordinatorTest {
    @get:Rule
    val dirs = StorageRule()

    @get:Rule
    internal val status = RecordingStatusRule()

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val io = QueuedDispatcher()
    private val store = PathStore()
    private val opened = OpenedPaths(scope, store, { true }, Dispatchers.Unconfined)
    private val renames = mutableListOf<Pair<String, String>>()
    private val messages = mutableListOf<Pair<String, SnackbarAction?>>()
    private val openedFolders = mutableListOf<File>()
    private var canOpen = true
    private val shared = mutableListOf<File>()
    private var access = true
    private var png: () -> ByteArray = { PNG }
    private val settings = AppSettings(FakePreferences())
    private val videos = mutableListOf<String>()
    private val media = FakeMedia()
    private val exporter =
        ExportCoordinator(
            scope,
            store,
            opened,
            PhotoAlbum(media),
            FakeReader(unreadable = setOf("bad.jpg")),
            { png() },
            object : ExportHost {
                override suspend fun requireFileAccess(): Boolean = access

                override fun shareGpx(file: File) {
                    shared += file
                }

                override fun openFolder(dir: File): Boolean {
                    openedFolders += dir
                    return canOpen
                }

                override fun startVideo(
                    file: String,
                    target: String,
                    lengthSec: Int,
                    photos: List<PhotoKey>,
                ) {
                    videos += "$file $target $lengthSec ${photos.map { it.file }}"
                }

                override fun showMessage(
                    text: String,
                    action: SnackbarAction?,
                ) {
                    messages += text to action
                }
            },
            settings,
            onRenamed = { old, new ->
                renames += old to new
                opened.renamed(old, new)
            },
            io = io,
        )

    @After
    fun tearDown() {
        VideoStatus.set(VideoState.Idle)
        scope.cancel()
    }

    @Test
    fun `exporting tells the location`() {
        exporter.exportGpx(store.saveNew(track(), "上山"))
        assertNull(exporter.dialog.value)
        val text = File(dirs.jiudge, "exports/上山.gpx").readText()
        assertTrue(text.contains("<trkpt"))
        val (message, action) = messages.single()
        assertEquals("已存到 文件／Jiudge／exports／上山.gpx。", message)
        assertEquals("開啟位置", action!!.label)
        assertTrue(openedFolders.isEmpty())
        assertFalse(exporter.busy.value)
        assertTrue(shared.isEmpty())
    }

    @Test
    fun `the message opens the folder or tells the location when nothing can open it`() {
        exporter.exportGpx(store.saveNew(track(), "上山"))
        val open = messages.single().second!!
        open.onClick()
        assertEquals(listOf(File(dirs.jiudge, "exports")), openedFolders)
        assertEquals(1, messages.size)
        canOpen = false
        open.onClick()
        assertEquals("這支手機無法直接開啟資料夾，檔案位於 文件／Jiudge／exports／上山.gpx。" to null, messages.last())
    }

    private fun exportTwice() {
        val file = store.saveNew(track(), "上山")
        dirs.jiudge.put("exports/上山.gpx", "old")
        exporter.exportGpx(file)
        assertEquals(ExportDialog.Exists("上山.gpx", "上山 (2).gpx"), exporter.dialog.value)
        assertEquals("old", exported("上山"))
        assertTrue(messages.isEmpty())
    }

    private fun exported(name: String) = File(dirs.jiudge, "exports/$name.gpx").readText()

    private fun assertExported(name: String) {
        assertTrue(exported(name).contains("<trkpt"))
        assertEquals("已存到 文件／Jiudge／exports／$name.gpx。", messages.single().first)
        assertNull(exporter.dialog.value)
        assertFalse(exporter.busy.value)
    }

    @Test
    fun `an existing file is replaced only when chosen`() {
        exportTwice()
        exporter.replace()
        assertExported("上山")
        assertFalse(dirs.jiudge.has("exports/上山 (2).gpx"))
    }

    @Test
    fun `numbering keeps the existing files`() {
        dirs.jiudge.put("exports/上山 (2).gpx", "older")
        val file = store.saveNew(track(), "上山")
        dirs.jiudge.put("exports/上山.gpx", "old")
        exporter.exportGpx(file)
        assertEquals(ExportDialog.Exists("上山.gpx", "上山 (3).gpx"), exporter.dialog.value)
        exporter.autoNumber()
        assertExported("上山 (3)")
        assertEquals("old", exported("上山"))
        assertEquals("older", exported("上山 (2)"))
    }

    @Test
    fun `renaming asks again while the name is taken`() {
        exportTwice()
        exporter.askName()
        assertEquals(ExportDialog.Rename("上山"), exporter.dialog.value)
        exporter.rename("上山")
        assertEquals(ExportDialog.Rename("上山", isError = true), exporter.dialog.value)
        exporter.rename("下:山")
        assertExported("下-山")
        assertEquals("old", exported("上山"))
        // 只改變匯出的檔名, 路線本身的名稱不變.
        assertEquals("上山", store.load(store.scan(emptyMap()).keys.single()).name)
    }

    @Test
    fun `cancelling exports nothing`() {
        exportTwice()
        exporter.cancel()
        exporter.replace()
        assertNull(exporter.dialog.value)
        assertFalse(exporter.busy.value)
        assertEquals("old", exported("上山"))
        assertEquals(listOf("上山.gpx"), File(dirs.jiudge, "exports").list()!!.toList())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `sharing opens the menu and replaces the previous shared file`() {
        exporter.shareGpx(store.saveNew(track(), "上山"))
        exporter.shareGpx(store.saveNew(track(), "下山"))
        assertEquals(listOf("上山.gpx", "下山.gpx"), shared.map { it.name })
        assertEquals(
            listOf("下山.gpx"),
            shared
                .last()
                .parentFile!!
                .list()!!
                .toList(),
        )
        assertTrue(shared.last().path.startsWith(dirs.app.path))
        assertFalse(dirs.jiudge.has("exports/下山.gpx"))
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `calls during an export are ignored`() {
        val (a, b) = listOf(store.saveNew(track(), "a"), store.saveNew(track(), "b"))
        io.isPaused = true
        exporter.exportGpx(a)
        assertTrue(exporter.busy.value)
        exporter.exportGpx(b)
        exporter.shareGpx(b)
        io.runAll()
        assertFalse(exporter.busy.value)
        assertEquals(1, messages.size)
        assertTrue(shared.isEmpty())
        assertFalse(dirs.jiudge.has("exports/b.gpx"))
    }

    @Test
    fun `a failure tells the reason and leaves no file`() {
        exporter.exportGpx("tracks/沒有-1.jsonl")
        assertEquals(ExportFailure(isSharing = false, ErrorCode.NOT_FOUND.reason), exporter.failure.value)
        assertFalse(exporter.busy.value)
        exporter.dismissFailure()
        assertNull(exporter.failure.value)

        dirs.jiudge.put("tracks/壞-1.jsonl", "damaged")
        exporter.shareGpx("tracks/壞-1.jsonl")
        assertEquals(ExportFailure(isSharing = true, ErrorCode.UNREADABLE.reason), exporter.failure.value)
        assertTrue(shared.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `nothing is exported without file access`() {
        access = false
        exporter.exportGpx(store.saveNew(track(), "a"))
        assertFalse(dirs.jiudge.has("exports/a.gpx"))
        assertNull(exporter.failure.value)
        assertFalse(exporter.busy.value)
    }

    @Test
    fun `saving an image tells the location`() {
        exporter.saveImage(StatsTarget.Saved(store.saveNew(track(), "上山")))
        assertArrayEquals(PNG, File(dirs.jiudge, "exports/上山.png").readBytes())
        val (message, action) = messages.single()
        assertEquals("已存到 文件／Jiudge／exports／上山.png。", message)
        assertEquals("開啟位置", action!!.label)
        assertFalse(exporter.busy.value)
    }

    @Test
    fun `an image asks only about images of the same name`() {
        val file = store.saveNew(track(), "上山")
        dirs.jiudge.put("exports/上山.gpx", "gpx")
        dirs.jiudge.put("exports/上山.png", "old")
        exporter.saveImage(StatsTarget.Saved(file))
        assertEquals(ExportDialog.Exists("上山.png", "上山 (2).png"), exporter.dialog.value)
        assertTrue(exporter.busy.value)
        exporter.askName()
        exporter.rename("下山")
        assertEquals("old", File(dirs.jiudge, "exports/上山.png").readText())
        assertArrayEquals(PNG, File(dirs.jiudge, "exports/下山.png").readBytes())
        assertEquals("gpx", exported("上山"))
    }

    @Test
    fun `a failed image leaves the existing file`() {
        val file = store.saveNew(track(), "上山")
        dirs.jiudge.put("exports/上山.png", "old")
        png = { throw JiudgeException(ErrorCode.OUT_OF_MEMORY) }
        exporter.saveImage(StatsTarget.Saved(file))
        exporter.replace()
        assertEquals(ExportFailure(isSharing = false, "記憶體不足"), exporter.failure.value)
        assertEquals("old", File(dirs.jiudge, "exports/上山.png").readText())
        assertFalse(exporter.busy.value)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `only saved paths become images`() {
        exporter.saveImage(StatsTarget.Recording)
        exporter.saveImage(StatsTarget.Editing)
        assertFalse(exporter.busy.value)
        assertFalse(dirs.jiudge.has("exports"))
        assertNull(exporter.failure.value)
    }

    private fun key(name: String) = PhotoKey(name, 1_000L * name.first().code)

    private fun trackWith(vararg names: String) = track(photos = names.map { PathPhoto(key(it), "$it 的描述") })

    private fun names(photos: VideoPhotos) = photos.photos.map { it.album.key.file to it.description }

    @Test
    fun `video photos are those found in the album and readable, ordered by the time taken`() =
        runBlocking {
            for (name in listOf("a.jpg", "b.jpg", "c.jpg", "bad.jpg")) media.put(key(name))
            val file = store.saveNew(trackWith("c.jpg", "a.jpg", "gone.jpg", "bad.jpg", "b.jpg"), "上山")
            val found = exporter.videoPhotos(file)!!
            assertEquals(listOf("a.jpg", "b.jpg", "c.jpg").map { it to "$it 的描述" }, names(found))
            assertEquals(VideoPhotos(found.photos), found)
            access = false
            assertNull(exporter.videoPhotos(file))
        }

    @Test
    fun `a search is possible only for a timed track without any photo in the album`() =
        runBlocking {
            val timed = trackWith("gone.jpg")
            assertTrue(exporter.videoPhotos(store.saveNew(timed, "a"))!!.canSearch)
            val sections = timed.sections.map { part -> part.copy(points = part.points.map { it.copy(timeMs = null) }) }
            assertFalse(exporter.videoPhotos(store.saveNew(timed.copy(sections = sections, createdAt = 2), "b"))!!.canSearch)
            // 有照片而全部無法讀取時不詢問.
            media.put(key("bad.jpg"))
            val unreadable = exporter.videoPhotos(store.saveNew(trackWith("bad.jpg").copy(createdAt = 3), "c"))!!
            assertEquals(VideoPhotos(), unreadable)
        }

    @Test
    fun `an imported track whose times go backwards is not searched, one with some times is`() =
        runBlocking {
            val backwards = track(listOf(0, 20, 10)).copy(origin = SavedPath.ORIGIN_IMPORT)
            assertFalse(exporter.videoPhotos(store.saveNew(backwards, "a"))!!.canSearch)
            val timed = track(listOf(0, 10, 20))
            val points = timed.sections.single().points
            val partial = timed.copy(sections = listOf(TrackSection(points.take(2) + points[2].copy(timeMs = null))), createdAt = at(1))
            assertTrue(exporter.videoPhotos(store.saveNew(partial, "b"))!!.canSearch)
        }

    @Test
    fun `the original of a running continuation can be neither searched nor described`() =
        runBlocking {
            val file = store.saveNew(track(), "a")
            RecordingStatus.mutableSourceFile.value = file
            assertEquals(VideoPhotos(canSearch = false, canDescribe = false), exporter.videoPhotos(file))
        }

    @Test
    fun `an album that cannot be queried is not a track without photos`() =
        runBlocking {
            media.failure = ErrorCode.SOURCE_UNREADABLE
            val found = exporter.videoPhotos(store.saveNew(trackWith("a.jpg"), "a"))
            assertEquals(VideoPhotos(albumError = ErrorCode.SOURCE_UNREADABLE), found)
        }

    private fun search(file: String) = runBlocking { exporter.searchPhotos(file) }

    private fun photoNames(file: String) = store.load(file).photos.map { it.key.file }

    @Test
    fun `a search adds the camera photos taken while recording`() {
        // 第一部分停留 5 秒後暫停, 第二部分直到最後一點.
        val path = track(listOf(0, 10), listOf(30, 40))
        val first = path.sections[0].copy(endedAt = at(15))
        val file = store.saveNew(path.copy(sections = listOf(first, path.sections[1])), "上山")
        runBlocking { opened.open(file) }
        for ((i, second) in listOf(-1, 0, 5, 14, 20, 35, 41).withIndex()) media.put(i + 1L, "$second.jpg", dateTaken = at(second))
        media.put(20, "chat.jpg", owner = "chat", dateTaken = at(6))
        // 沒有存入的 App 的紀錄, 且 EXIF 無法讀取.
        media.put(21, "broken.jpg", owner = null, dateTaken = at(7))
        media.exifs[21] = null

        assertEquals(PhotoSearchResult.Added(file, 4), search(file))
        assertEquals(listOf("0.jpg", "5.jpg", "14.jpg", "35.jpg"), photoNames(file))
        assertEquals(
            "已開啟的路線一併更新",
            4,
            opened.paths.value
                .single()
                .path.photos.size,
        )
        assertTrue(renames.isEmpty())
        assertEquals("加入後不再詢問", false, runBlocking { exporter.videoPhotos(file) }!!.canSearch)
    }

    @Test
    fun `photos already recorded and copies in the album are added once`() {
        val gone = PathPhoto(PhotoKey("a.jpg", at(5)), "還在別處")
        val file = store.saveNew(track(photos = listOf(gone)), "上山")
        media.put(PhotoKey("a.jpg", at(5)))
        media.put(PhotoKey("b.jpg", at(6)))
        media.put(PhotoKey("b.jpg", at(6)))
        assertEquals(PhotoSearchResult.Added(file, 1), search(file))
        assertEquals(listOf(gone, PathPhoto(PhotoKey("b.jpg", at(6)))), store.load(file).photos)
        assertEquals(PhotoSearchResult.Added(file, 0), search(file))
    }

    @Test
    fun `a search without any photo writes nothing`() {
        val file = store.saveNew(track(), "上山")
        val before = dirs.snapshot()
        media.put(1, dateTaken = at(100))
        assertEquals(PhotoSearchResult.Added(file, 0), search(file))
        assertEquals(before, dirs.snapshot())
    }

    @Test
    fun `an album that cannot be queried fails the search`() {
        val file = store.saveNew(track(), "上山")
        val before = dirs.snapshot()
        media.failure = ErrorCode.SOURCE_UNREADABLE
        assertEquals(PhotoSearchResult.SearchFailed(ErrorCode.SOURCE_UNREADABLE), search(file))
        assertEquals(before, dirs.snapshot())
    }

    @Test
    fun `photos that cannot be saved leave the track as it was`() {
        assertEquals(PhotoSearchResult.SaveFailed(ErrorCode.NOT_FOUND), search("tracks/沒有-1.jsonl"))
        val file = store.saveNew(track(), "上山")
        media.put(PhotoKey("a.jpg", at(5)))
        val before = dirs.snapshot()
        store.lock(file)
        assertEquals(PhotoSearchResult.SaveFailed(ErrorCode.LOCKED), search(file))
        store.unlock(file)
        assertEquals(before, dirs.snapshot())
    }

    @Test
    fun `a file left in the old folder moves and every module is told`() {
        val saved = store.saveNew(track(), "上山")
        val old = saved.replace("tracks/", "paths/")
        File(dirs.jiudge, "paths").mkdirs()
        File(dirs.jiudge, saved).renameTo(File(dirs.jiudge, old))
        runBlocking { opened.open(old) }
        media.put(PhotoKey("a.jpg", at(5)))
        val result = search(old) as PhotoSearchResult.Added
        assertEquals(1, result.count)
        assertTrue(result.file.startsWith("tracks/"))
        assertEquals(listOf(old to result.file), renames)
        val path = opened.paths.value.single()
        assertEquals(result.file to 1, path.file to path.path.photos.size)
    }

    @Test
    fun `the switches of the map do not change the command to make a video`() {
        val file = store.saveNew(track(), "上山")
        for (isOn in listOf(true, false)) {
            settings.showPhotoMarkers = isOn
            settings.showDistanceMarkers = isOn
            settings.showSlope = isOn
            settings.showTrailsOnTop = isOn
            exporter.makeVideo(file, 45, listOf(PhotoKey("a.jpg", 1)))
        }
        assertEquals(2, videos.size)
        assertEquals(1, videos.distinct().size)
    }

    @Test
    fun `making a video starts the service and tells where to see the progress`() {
        val file = store.saveNew(track(), "上山")
        exporter.makeVideo(file, 50, listOf(PhotoKey("a.jpg", 1)))
        assertEquals(listOf("$file 上山.mp4 50 [a.jpg]"), videos)
        assertEquals(listOf(Messages.MakeVideo.STARTED), messages.map { it.first })
        assertFalse(exporter.busy.value)
    }

    @Test
    fun `an existing video is asked about before making`() {
        val file = store.saveNew(track(), "上山")
        dirs.jiudge.put("exports/上山.mp4", "old")
        exporter.makeVideo(file, 45, emptyList())
        assertEquals(ExportDialog.Exists("上山.mp4", "上山 (2).mp4"), exporter.dialog.value)
        assertTrue(videos.isEmpty())
        exporter.cancel()
        assertTrue(videos.isEmpty())
        assertTrue(messages.isEmpty())
        exporter.makeVideo(file, 45, emptyList())
        exporter.autoNumber()
        assertEquals(listOf("$file 上山 (2).mp4 45 []"), videos)
        assertEquals("old", File(dirs.jiudge, "exports/上山.mp4").readText())
    }

    @Test
    fun `a video waits for the dialog of an export and the other way round`() {
        val file = store.saveNew(track(), "上山")
        dirs.jiudge.put("exports/上山.gpx", "old")
        dirs.jiudge.put("exports/上山.mp4", "old")
        exporter.exportGpx(file)
        exporter.makeVideo(file, 45, emptyList())
        assertEquals(ExportDialog.Exists("上山.gpx", "上山 (2).gpx"), exporter.dialog.value)
        exporter.autoNumber()
        assertTrue(File(dirs.jiudge, "exports/上山 (2).gpx").isFile)
        assertEquals(ExportDialog.Exists("上山.mp4", "上山 (2).mp4"), exporter.dialog.value)
        exporter.exportGpx(file)
        assertEquals("匯出等待影片的對話框", ExportDialog.Exists("上山.mp4", "上山 (2).mp4"), exporter.dialog.value)
        exporter.replace()
        assertEquals(listOf("$file 上山.mp4 45 []"), videos)
        assertEquals(ExportDialog.Exists("上山.gpx", "上山 (3).gpx"), exporter.dialog.value)
        exporter.cancel()
        assertNull(exporter.dialog.value)
    }

    @Test
    fun `no second video is started while one is pending or running`() {
        val file = store.saveNew(track(), "上山")
        io.isPaused = true
        exporter.makeVideo(file, 45, emptyList())
        exporter.makeVideo(file, 45, emptyList())
        io.runAll()
        assertEquals(1, videos.size)
        VideoStatus.set(VideoState.Running(file, 10))
        exporter.makeVideo(file, 45, emptyList())
        assertEquals(1, videos.size)
    }

    @Test
    fun `a video of a missing path fails with its reason`() {
        exporter.makeVideo("tracks/沒有-1.jsonl", 45, emptyList())
        assertEquals(ErrorCode.NOT_FOUND.reason, exporter.videoFailure.value)
        assertNull(exporter.failure.value)
        exporter.dismissVideoFailure()
        assertNull(exporter.videoFailure.value)
        assertTrue(videos.isEmpty())
    }

    @Test
    fun `a finished video is told once`() {
        exporter.tellVideoResult()
        assertTrue(messages.isEmpty())
        settings.endVideo(VideoResult.Done("上山.mp4"))
        exporter.tellVideoResult()
        exporter.tellVideoResult()
        val (message, action) = messages.single()
        assertEquals("影片已存到 文件／Jiudge／exports／上山.mp4。", message)
        assertEquals("開啟位置", action!!.label)
        assertNull(settings.videoResult)
        action.onClick()
        assertEquals(listOf(File(dirs.jiudge, "exports")), openedFolders)
    }

    @Test
    fun `a failed video is told with its reason`() {
        settings.endVideo(VideoResult.Failed(ErrorCode.INTERRUPTED))
        exporter.tellVideoResult()
        assertEquals(ErrorCode.INTERRUPTED.reason, exporter.videoFailure.value)
        assertNull(settings.videoResult)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `choosing the notification opens the folder without another message`() {
        settings.endVideo(VideoResult.Done("上山.mp4"))
        exporter.showExports()
        exporter.tellVideoResult()
        assertEquals(listOf(File(dirs.jiudge, "exports")), openedFolders)
        assertTrue(messages.isEmpty())
        canOpen = false
        settings.endVideo(VideoResult.Done("下山.mp4"))
        exporter.showExports()
        assertEquals("這支手機無法直接開啟資料夾，檔案位於 文件／Jiudge／exports／下山.mp4。", messages.single().first)
    }

    private companion object {
        val PNG = byteArrayOf(1, 2, 3)
    }
}
