package io.github.nexgus.jiudge.feature.map

import android.graphics.Bitmap
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.photos.photoMark
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.feature.transfer.QueuedDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.mapsforge.core.model.LatLong

private const val DENSITY = 2f
private val CENTER = LatLong(25.0, 121.5)

private fun projection(
    zoom: Double = 15.0,
    center: LatLong = CENTER,
    rotation: Float = 0f,
) = MapProjection(MapCamera(center, zoom, rotation), 1000, 2000, 256)

/** 在縮放 15 時位於畫面中央右方 [dx] 像素的照片. */
private fun mark(
    file: String,
    dx: Double,
    takenAt: Long = dx.toLong(),
) = photoMark(file, takenAt, projection().toLatLong(500 + dx, 1000.0))

/** android.jar 的 Bitmap 沒有可以呼叫的建構子. */
private fun bitmap(): Bitmap {
    val unsafeClass = Class.forName("sun.misc.Unsafe")
    val unsafe = unsafeClass.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
    return unsafeClass.getMethod("allocateInstance", Class::class.java).invoke(unsafe, Bitmap::class.java) as Bitmap
}

class PhotoMarkersTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val io = QueuedDispatcher()
    private val reads = mutableListOf<Pair<String, Int>>()
    private var notified = 0
    private var unreadable = emptySet<String>()
    private val markers =
        PhotoMarkers(
            scope,
            thumbnail = { photo, px ->
                reads += photo.key.file to px
                if (photo.key.file in unreadable) throw JiudgeException(ErrorCode.SOURCE_UNREADABLE)
                bitmap()
            },
            onThumbnail = { notified++ },
            io = io,
        )

    // 46 dp 為 92 像素: a 與 b 合一, c 另立.
    private val track = PhotoTrack("t.jsonl", listOf(mark("a.jpg", 0.0), mark("b.jpg", 80.0), mark("c.jpg", 300.0)))

    @After
    fun tearDown() = scope.cancel()

    private fun update(
        vararg tracks: PhotoTrack = arrayOf(track),
        projection: MapProjection = projection(),
    ) = markers.update(tracks.toList(), projection, DENSITY)

    private fun names(groups: List<List<io.github.nexgus.jiudge.core.overlay.PhotoGroup>>) =
        groups.map { track -> track.map { group -> group.photos.map { it.photo.key.file } } }

    @Test
    fun nearbyPhotosAreMergedAndSplitWhenZoomedIn() {
        assertEquals(listOf(listOf(listOf("a.jpg", "b.jpg"), listOf("c.jpg"))), names(update()))
        assertEquals(3, update(projection = projection(zoom = 17.0)).single().size)
    }

    @Test
    fun panningReturnsTheSameResult() {
        val first = update()
        assertSame(first, update(projection = projection(center = LatLong(25.01, 121.51))))
    }

    @Test
    fun thumbnailOfTheFirstPhotoArrivesLater() {
        io.isPaused = true
        assertNull(update().single().first().thumbnail)
        io.runAll()
        assertEquals(listOf("a.jpg" to 72, "c.jpg" to 72), reads)
        assertEquals(2, notified)
        assertNotNull(update().single().first().thumbnail)
    }

    @Test
    fun eachThumbnailIsReadOnce() {
        io.isPaused = true
        update()
        update(projection = projection(rotation = 90f))
        io.runAll()
        update(projection = projection(zoom = 17.0))
        update()
        assertEquals(listOf("a.jpg", "c.jpg", "b.jpg"), reads.map { it.first })
    }

    @Test
    fun unreadableThumbnailIsNotRetried() {
        unreadable = setOf("a.jpg")
        update()
        update(projection = projection(rotation = 10f))
        assertEquals(1, reads.count { it.first == "a.jpg" })
    }

    @Test
    fun removedPhotosAndTracksDropTheirThumbnails() {
        update()
        reads.clear()
        update(track.copy(photos = track.photos.drop(2)))
        update()
        assertEquals(listOf("a.jpg"), reads.map { it.first })
        reads.clear()
        update(*emptyArray<PhotoTrack>())
        update()
        assertEquals(listOf("a.jpg", "c.jpg"), reads.map { it.first })
    }

    @Test
    fun aPhotoRewrittenInTheAlbumIsReadAgain() {
        update()
        reads.clear()
        val changed = track.photos.first().let { it.copy(album = it.album.copy(modifiedAt = 99)) }
        update(track.copy(photos = listOf(changed) + track.photos.drop(1)))
        assertEquals(listOf("a.jpg"), reads.map { it.first })
    }

    @Test
    fun aLoadFinishingAfterTheTrackLeftIsDiscarded() {
        io.isPaused = true
        update()
        update(*emptyArray<PhotoTrack>())
        io.runAll()
        assertEquals(0, notified)
    }

    @Test
    fun hitReturnsTheGroupWithin48Dp() {
        update()
        val projection = projection()
        // 半邊 24 dp 為 48 像素, 正方形的角也算在內.
        val hit = markers.hit(500.0 - 47, 1000.0 - 47, projection, DENSITY)
        assertEquals("t.jsonl", hit?.file)
        assertEquals(listOf("a.jpg", "b.jpg"), hit?.photos?.map { it.photo.key.file })
        assertNull(markers.hit(500.0 - 50, 1000.0, projection, DENSITY))
    }

    @Test
    fun hitFollowsTheMapAfterPanning() {
        update()
        val panned = projection(center = projection().toLatLong(600.0, 1000.0))
        assertNotNull(markers.hit(400.0, 1000.0, panned, DENSITY))
        assertNull(markers.hit(500.0, 1000.0, panned, DENSITY))
    }

    @Test
    fun hitPicksTheNearestMarkerAcrossTracks() {
        val other = PhotoTrack(null, listOf(mark("d.jpg", 60.0)))
        update(track, other)
        assertEquals("t.jsonl", markers.hit(520.0, 1000.0, projection(), DENSITY)?.file)
        val hit = markers.hit(545.0, 1000.0, projection(), DENSITY)
        assertNull(hit?.file)
        assertEquals(listOf("d.jpg"), hit?.photos?.map { it.photo.key.file })
    }
}
