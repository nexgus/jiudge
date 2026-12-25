package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.paths.photo
import io.github.nexgus.jiudge.core.paths.photoPosition
import io.github.nexgus.jiudge.core.paths.track
import io.github.nexgus.jiudge.core.photos.FakeMedia
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.photos.PhotoMark
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.feature.transfer.QueuedDispatcher
import io.github.nexgus.jiudge.service.recording.RecordedPhoto
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.mapsforge.core.model.LatLong

class PhotoLookupTest {
    @get:Rule
    val dirs = StorageRule()

    @get:Rule
    internal val status = RecordingStatusRule()

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val store = PathStore()
    private val opened = OpenedPaths(scope, store, { true }, Dispatchers.Unconfined)
    private val media = FakeMedia()
    private val io = QueuedDispatcher()
    private val lookup = PhotoLookup(scope, PhotoAlbum(media), opened, io)

    @After
    fun tearDown() = scope.cancel()

    private fun open(
        name: String,
        vararg photos: PathPhoto,
    ): String = store.saveNew(track(photos = photos.toList()), name).also { runBlocking { opened.open(it) } }

    private fun names(file: String) =
        lookup.opened.value[file]?.map {
            it.photo.key.file
                .substringBefore('.')
        }

    private fun live(vararg photos: Pair<PhotoKey, LatLong?>) {
        RecordingStatus.mutablePhotos.value = photos.map { (key, at) -> RecordedPhoto(PathPhoto(key), at) }
    }

    @Test
    fun `only the photos in the album are listed, with their place on the route`() {
        val photo = photo("a.jpg", 5, "描述")
        media.put(photo.key, id = 8)
        val file = open("甲", photo, photo("gone.jpg", 6))
        val mark = lookup.opened.value[file]!!.single()
        assertEquals(photo, mark.photo)
        assertEquals(8, mark.album.id)
        assertEquals(
            photoPosition(
                opened.paths.value[0]
                    .path.sections,
                photo.key.takenAt,
            ),
            mark.at,
        )
    }

    @Test
    fun `a route without photos is known to have none, and one being searched is not known`() {
        val without = open("甲")
        assertEquals(emptyList<PhotoMark>(), lookup.opened.value[without])
        io.isPaused = true
        val file = open("乙", photo("a.jpg"))
        assertNull(lookup.opened.value[file])
        io.runAll()
        assertEquals(emptyList<PhotoMark>(), lookup.opened.value[file])
    }

    @Test
    fun `photos that leave and return follow the album while it is watched`() {
        val photo = photo("a.jpg")
        val file = open("甲", photo)
        lookup.start()
        lookup.start()
        assertEquals(1, media.observerCount)
        media.put(photo.key)
        media.notifyChanged()
        assertEquals(listOf("a"), names(file))
        media.photos.clear()
        media.notifyChanged()
        assertEquals(emptyList<String>(), names(file))

        lookup.stop()
        lookup.stop()
        assertEquals(0, media.observerCount)
        media.put(photo.key)
        assertEquals(emptyList<String>(), names(file))
        lookup.start()
        assertEquals(listOf("a"), names(file))
    }

    @Test
    fun `only the routes that changed are searched`() {
        val first = open("甲", photo("a.jpg"))
        media.nameQueries.clear()
        val second = open("乙", photo("b.jpg"))
        assertEquals(listOf(listOf("b.jpg")), media.nameQueries)
        media.nameQueries.clear()
        opened.nextPass(first)
        opened.close(second)
        assertEquals(emptyList<List<String>>(), media.nameQueries)
        assertEquals(setOf(first), lookup.opened.value.keys)
        media.put(photo("c.jpg").key)
        store.addPhotos(first, listOf(photo("c.jpg").key))
        runBlocking { opened.reload(first) }
        assertEquals(listOf("c"), names(first))
    }

    @Test
    fun `changes during a search are searched once more`() {
        val file = open("甲", photo("a.jpg"))
        io.isPaused = true
        media.nameQueries.clear()
        repeat(3) { lookup.refresh() }
        media.onQuery = {
            media.onQuery = {}
            repeat(3) { lookup.refresh() }
            media.put(photo("a.jpg").key)
        }
        io.runAll()
        assertEquals(listOf("a"), names(file))
        assertEquals("第一次尋找, 以及其餘的要求合為一次", 2, media.nameQueries.size)
    }

    @Test
    fun `a failed query keeps the previous result and lost access does not`() {
        val photo = photo("a.jpg")
        media.put(photo.key)
        val file = open("甲", photo)
        media.failure = ErrorCode.SOURCE_UNREADABLE
        lookup.refresh()
        assertEquals(listOf("a"), names(file))
        // 內容改變而無法查詢時, 沿用先前找到的照片與新的描述.
        store.describePhoto(file, photo.key, "描述")
        runBlocking { opened.reload(file) }
        assertEquals(
            "描述",
            lookup.opened.value[file]!!
                .single()
                .photo.description,
        )
        assertEquals(emptyList<String>(), names(open("乙", photo)))
        media.failure = ErrorCode.NO_ACCESS
        lookup.refresh()
        assertEquals(emptyList<String>(), names(file))
        media.failure = null
        lookup.refresh()
        assertEquals(listOf("a"), names(file))
    }

    @Test
    fun `live photos appear when they are in the album and have a place`() {
        val at = LatLong(24.0, 121.0)
        val (a, b) = photo("a.jpg", 1).key to photo("b.jpg", 2).key
        media.put(a)
        live(a to null, b to null)
        assertEquals(emptyList<PhotoMark>(), lookup.recording.value)
        media.nameQueries.clear()
        live(a to at, b to at)
        assertEquals(listOf(a), lookup.recording.value.map { it.photo.key })
        // 位置隨新的點改變時不必再次尋找.
        live(a to LatLong(24.1, 121.0), b to at)
        assertEquals(
            24.1,
            lookup.recording.value
                .single()
                .at.latitude,
            0.0,
        )
        assertEquals(emptyList<List<String>>(), media.nameQueries)
        media.put(b)
        lookup.refresh()
        assertEquals(listOf(a, b), lookup.recording.value.map { it.photo.key })
        live()
        assertEquals(emptyList<PhotoMark>(), lookup.recording.value)
    }
}
