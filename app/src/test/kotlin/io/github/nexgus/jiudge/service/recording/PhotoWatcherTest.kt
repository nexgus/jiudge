package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.photos.FakeMedia
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.storage.ErrorCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoWatcherTest {
    private val time = RecordingAlertsTime()
    private val scope = CoroutineScope(time)
    private val media = FakeMedia()
    private val added = mutableListOf<List<PhotoKey>>()
    private val watcher = PhotoWatcher(PhotoAlbum(media), scope, time) { added += it }
    private val names get() = added.flatten().map { it.file }

    private fun begin(sinceId: Long = 10) {
        watcher.setRecordingIntervals(listOf(1_000L..Long.MAX_VALUE))
        watcher.start(sinceId)
        time.runFor(0)
    }

    private fun changed() {
        media.notifyChanged()
        time.runFor(0)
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
        media.put(11)
        repeat(3) { media.notifyChanged() }
        assertTrue(checkNow()())
        changed()
        assertEquals(listOf(listOf(PhotoKey("11.jpg", 5_000))), added)
    }

    @Test
    fun `photos found together are delivered together`() {
        begin()
        media.put(11)
        media.put(12)
        changed()
        assertEquals(listOf(listOf("11.jpg", "12.jpg")), added.map { photos -> photos.map { it.file } })
    }

    @Test
    fun `a change during the query is examined afterwards`() {
        begin()
        media.put(11)
        media.onQuery = {
            media.onQuery = {}
            media.put(12).also { media.photos -= it }.let { late ->
                scope.launch {
                    media.photos += late
                    media.notifyChanged()
                }
            }
        }
        changed()
        assertEquals(listOf("11.jpg", "12.jpg"), names)
    }

    @Test
    fun `photos that existed before are ignored and those added while starting are not`() {
        media.put(9)
        media.put(10)
        media.put(11)
        begin(sinceId = 10)
        assertEquals(listOf("11.jpg"), names)
    }

    @Test
    fun `photos from other apps or outside the recorded periods are not added`() {
        begin()
        media.put(11, owner = "chat")
        media.put(14, dateTaken = 500)
        media.put(16)
        changed()
        assertEquals(listOf("16.jpg"), names)
    }

    @Test
    fun `a photo taken during a pause is not added`() {
        begin()
        watcher.setRecordingIntervals(listOf(1_000L..4_000L, 8_000L..Long.MAX_VALUE))
        media.put(11, dateTaken = 5_000)
        media.put(12, dateTaken = 3_999)
        media.put(13, dateTaken = 8_000)
        changed()
        assertEquals(listOf("12.jpg", "13.jpg"), names)
    }

    @Test
    fun `a photo published late is added even if a newer one was handled first`() {
        begin()
        media.put(12)
        changed()
        media.put(11)
        changed()
        assertEquals(listOf("12.jpg", "11.jpg"), names)
    }

    @Test
    fun `a photo whose EXIF cannot be read yet is examined again`() {
        begin()
        media.put(11, dateTaken = null)
        media.exifs[11] = null
        changed()
        assertEquals(emptyList<String>(), names)
        media.exifs -= 11
        changed()
        assertEquals(listOf(PhotoKey("11.jpg", 6_000)), added.single())
    }

    @Test
    fun `an album that cannot be queried neither blocks the save nor loses photos`() {
        begin()
        media.put(11)
        media.failure = ErrorCode.SOURCE_UNREADABLE
        assertTrue(checkNow()())
        assertEquals(emptyList<String>(), names)
        media.failure = null
        assertTrue(checkNow()())
        assertEquals(listOf("11.jpg"), names)
    }

    @Test
    fun `checking without anything new returns at once`() {
        assertTrue(checkNow()())
        begin()
        assertTrue(checkNow()())
    }

    @Test
    fun `nothing is delivered after stopping, and a waiting check ends`() {
        begin()
        media.put(11)
        media.onQuery = { watcher.stop() }
        assertTrue(checkNow()())
        assertEquals(emptyList<String>(), names)
        assertEquals(0, media.observerCount)
        watcher.stop()
    }

    @Test
    fun `starting again replaces the previous watch`() {
        begin()
        watcher.start(10)
        media.put(11)
        changed()
        assertEquals(1, media.observerCount)
        assertEquals(listOf("11.jpg"), names)
    }

    @Test
    fun `the latest photo is the starting point`() {
        media.put(3)
        media.put(8)
        val found = mutableListOf<Long>()
        scope.launch { found += watcher.latestPhotoId() }
        time.runFor(0)
        media.failure = ErrorCode.NO_ACCESS
        scope.launch { found += watcher.latestPhotoId() }
        time.runFor(0)
        assertEquals(listOf(8L, 0L), found)
    }
}
