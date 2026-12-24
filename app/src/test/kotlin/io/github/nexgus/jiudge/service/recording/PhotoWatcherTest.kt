package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoWatcherTest {
    private class File(
        val photo: AlbumPhoto,
        var size: Long? = 100,
        var exif: PhotoExif = PhotoExif("Google", "Pixel", null, null),
        var pending: Boolean = false,
        var copyError: ErrorCode? = null,
    )

    private class FakeAlbum : PhotoAlbum {
        val files = mutableListOf<File>()
        val copied = mutableListOf<Long>()
        var isReadable = true
        var onCopy: () -> Unit = {}
        val observers = mutableListOf<() -> Unit>()

        private fun file(id: Long) = files.firstOrNull { it.photo.id == id } ?: throw JiudgeException(ErrorCode.SOURCE_UNREADABLE)

        override fun latestId(): Long {
            if (!isReadable) throw JiudgeException(ErrorCode.SOURCE_UNREADABLE)
            return files.maxOfOrNull { it.photo.id } ?: 0
        }

        override fun photosAfter(id: Long): List<AlbumPhoto> {
            if (!isReadable) throw JiudgeException(ErrorCode.SOURCE_UNREADABLE)
            return files.filter { it.photo.id > id && !it.pending }.map { it.photo }
        }

        override fun cameraApps() = setOf("camera")

        override fun size(id: Long): Long = file(id).size ?: throw JiudgeException(ErrorCode.SOURCE_UNREADABLE)

        override fun exif(id: Long): PhotoExif = file(id).exif

        override fun copy(
            recId: String,
            id: Long,
            takenAt: Long,
        ): String {
            onCopy()
            file(id).copyError?.let { throw JiudgeException(it) }
            copied += id
            return "$recId-$id.jpg"
        }

        override fun observe(onChange: () -> Unit): () -> Unit {
            observers += onChange
            return { observers -= onChange }
        }
    }

    private val time = RecordingAlertsTime()
    private val scope = CoroutineScope(time)
    private val album = FakeAlbum()
    private val added = mutableListOf<Pair<String, Long>>()
    private val failed = mutableListOf<ErrorCode>()
    private val watcher = PhotoWatcher(album, scope, time, { failed += it }) { file, at -> added += file to at }

    private fun put(
        id: Long,
        owner: String? = "camera",
        dateTaken: Long? = 5_000,
        addedAt: Long = 6_000,
        folder: String = "DCIM/Camera/",
    ) = File(AlbumPhoto(id, owner, folder, dateTaken, addedAt)).also { album.files += it }

    private fun notifyChanged() = album.observers.toList().forEach { it() }

    private fun begin(sinceId: Long = 10) {
        watcher.setRecordingIntervals(listOf(1_000L..Long.MAX_VALUE))
        watcher.start("r", sinceId)
        time.runFor(1)
    }

    /** 儲存前的查詢, 回傳是否已完成. */
    private fun checkNow(): () -> Boolean {
        val job = scope.launch { watcher.checkNow() }
        time.runFor(0)
        return { job.isCompleted }
    }

    @Test
    fun `a new photo is added once however many times the album changes`() {
        begin()
        put(11)
        repeat(3) { notifyChanged() }
        val isDone = checkNow()
        time.runFor(600)
        notifyChanged()
        time.runFor(5_000)
        assertTrue(isDone())
        assertEquals(listOf("r-11.jpg" to 5_000L), added)
        assertEquals(listOf(11L), album.copied)
    }

    @Test
    fun `a change during the copy is examined afterwards`() {
        begin()
        put(11)
        album.onCopy = {
            if (album.files.size == 1) {
                put(12)
                notifyChanged()
            }
        }
        notifyChanged()
        time.runFor(5_000)
        assertEquals(listOf(11L, 12L), album.copied)
    }

    @Test
    fun `photos that existed before are ignored and those added while starting are not`() {
        put(9)
        put(10)
        put(11)
        begin(sinceId = 10)
        time.runFor(1_000)
        assertEquals(listOf(11L), album.copied)
    }

    @Test
    fun `photos from other apps or outside the recorded periods are not added nor counted`() {
        begin()
        put(11, owner = "chat").size = null
        put(12, owner = null, folder = "Pictures/")
        put(13, owner = null).exif = PhotoExif(null, null, null, null)
        put(14, dateTaken = 500)
        put(15, dateTaken = 500).size = null
        put(16, owner = null)
        notifyChanged()
        time.runFor(60_000)
        assertEquals(listOf(16L), album.copied)
        assertEquals(emptyList<ErrorCode>(), failed)
    }

    @Test
    fun `a photo taken during a pause is not added`() {
        begin()
        watcher.setRecordingIntervals(listOf(1_000L..4_000L, 8_000L..Long.MAX_VALUE))
        put(11, dateTaken = 5_000)
        put(12, dateTaken = 3_999)
        put(13, dateTaken = 8_000)
        notifyChanged()
        time.runFor(1_000)
        assertEquals(listOf(12L, 13L), album.copied)
    }

    @Test
    fun `a photo published late is added even if a newer one was handled first`() {
        begin()
        val slow = put(11).apply { pending = true }
        put(12)
        notifyChanged()
        time.runFor(60_000)
        assertEquals(listOf(12L), album.copied)
        slow.pending = false
        notifyChanged()
        time.runFor(1_000)
        assertEquals(listOf(12L, 11L), album.copied)
        assertEquals(emptyList<ErrorCode>(), failed)
    }

    @Test
    fun `a file still being written is copied only when its size settles`() {
        begin()
        val file = put(11).apply { size = 0 }
        notifyChanged()
        val isDone = checkNow()
        repeat(40) {
            time.runFor(500)
            file.size = file.size!! + 1
        }
        assertEquals(emptyList<Long>(), album.copied)
        assertFalse(isDone())
        time.runFor(1_000)
        assertEquals(listOf(11L), album.copied)
        assertTrue(isDone())
        assertEquals(emptyList<ErrorCode>(), failed)
    }

    @Test
    fun `an unreadable photo is counted once and does not block the save forever`() {
        begin()
        put(11).size = null
        put(12).size = 0
        put(13).copyError = ErrorCode.SOURCE_UNREADABLE
        put(14)
        notifyChanged()
        val isDone = checkNow()
        time.runFor(1_000)
        assertEquals(listOf(14L), album.copied)
        assertFalse(isDone())
        time.runFor(10_000)
        assertTrue(isDone())
        assertEquals(List(3) { ErrorCode.SOURCE_UNREADABLE }, failed)
        notifyChanged()
        time.runFor(60_000)
        assertEquals(3, failed.size)
    }

    @Test
    fun `a photo that becomes readable while waiting is added without a failure`() {
        begin()
        val file = put(11).apply { copyError = ErrorCode.SOURCE_UNREADABLE }
        notifyChanged()
        time.runFor(3_000)
        file.copyError = null
        time.runFor(1_000)
        assertEquals(1, added.size)
        assertEquals(0, failed.size)
    }

    @Test
    fun `a copy that cannot be written fails at once and the others go on`() {
        begin()
        put(11).copyError = ErrorCode.NO_SPACE
        put(12)
        notifyChanged()
        time.runFor(1_000)
        assertEquals(listOf(ErrorCode.NO_SPACE), failed)
        assertEquals(listOf(12L), album.copied)
    }

    @Test
    fun `a photo deleted while waiting is neither added nor counted`() {
        begin()
        put(11).size = 0
        notifyChanged()
        time.runFor(1_000)
        album.files.clear()
        time.runFor(60_000)
        assertEquals(0, added.size + failed.size)
    }

    @Test
    fun `the save ends even if the album can no longer be queried`() {
        begin()
        put(11).size = null
        notifyChanged()
        time.runFor(1_000)
        album.isReadable = false
        val isDone = checkNow()
        time.runFor(20_000)
        assertTrue(isDone())
        assertEquals(1, failed.size)
    }

    @Test
    fun `checking without anything new returns at once`() {
        assertTrue(checkNow()())
        begin()
        assertTrue(checkNow()())
    }

    @Test
    fun `stopping delivers the copy in progress and nothing after it`() {
        begin()
        put(11)
        put(12)
        var stopped: kotlinx.coroutines.Job? = null
        album.onCopy = { stopped = stopped ?: watcher.stop() }
        notifyChanged()
        val isDone = checkNow()
        time.runFor(5_000)
        assertTrue(stopped!!.isCompleted)
        assertTrue(isDone())
        assertEquals(listOf("r-11.jpg" to 5_000L), added)
        assertEquals(0, album.observers.size)
        assertNull(watcher.stop())
    }

    @Test
    fun `starting again replaces the previous watch`() {
        begin()
        watcher.start("s", 10)
        put(11)
        notifyChanged()
        time.runFor(5_000)
        assertEquals(1, album.observers.size)
        assertEquals(listOf("s-11.jpg" to 5_000L), added)
    }

    @Test
    fun `the latest photo is the starting point`() {
        put(3)
        put(8)
        val found = mutableListOf<Long>()
        scope.launch { found += watcher.latestPhotoId() }
        time.runFor(0)
        album.isReadable = false
        scope.launch { found += watcher.latestPhotoId() }
        time.runFor(0)
        assertEquals(listOf(8L, 0L), found)
    }
}
