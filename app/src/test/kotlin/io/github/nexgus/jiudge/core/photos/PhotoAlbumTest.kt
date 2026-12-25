package io.github.nexgus.jiudge.core.photos

import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PhotoAlbumTest {
    private val media = FakeMedia()
    private val album = PhotoAlbum(media)
    private val key = PhotoKey("a.jpg", 5_000)

    private fun find(vararg keys: PhotoKey) = album.find(keys.toList())

    private fun foundId() = find(key)[key]?.id

    @Test
    fun `a photo needs the same name and time, in any folder`() {
        media.put(1, "a.jpg", dateTaken = 5_001)
        media.put(2, "b.jpg")
        media.put(3, "A.jpg")
        assertEquals(emptyMap<PhotoKey, AlbumPhoto>(), find(key))
        media.put(4, "a.jpg", folder = "Pictures/搬移/", modifiedAt = 77)
        assertEquals(mapOf(key to AlbumPhoto(key, 4, 77)), find(key, PhotoKey("gone.jpg", 5_000)))
    }

    @Test
    fun `the photo saved first wins among duplicates`() {
        media.put(1, "a.jpg", addedAt = 9_000)
        media.put(5, "a.jpg", addedAt = 8_000)
        media.put(4, "a.jpg", addedAt = 8_000)
        assertEquals(4L, foundId())
    }

    @Test
    fun `copies in the Jiudge folder are never found, however the folder is written`() {
        media.put(1, "a.jpg", folder = "Documents/Jiudge/photos/20251219-104000-ab12/", addedAt = 1)
        media.put(2, "a.jpg", folder = "documents/jiudge/", addedAt = 1)
        assertEquals(null, foundId())
        media.put(3, "a.jpg", folder = "Documents/Jiudge2/")
        assertEquals(3L, foundId())
    }

    @Test
    fun `without a recorded time the photo is found by EXIF or the time added`() {
        media.put(1, "a.jpg", dateTaken = null, addedAt = 5_000)
        media.exifs[1] = CAMERA_EXIF.copy(dateTimeOriginal = "1970:01:01 00:00:05", offsetTimeOriginal = "+00:00")
        assertEquals(1L, foundId())
        media.exifs[1] = CAMERA_EXIF
        assertEquals(1L, foundId())
        // EXIF 無法讀取時, 不以存入的時刻代替.
        media.exifs[1] = null
        assertEquals(null, foundId())
    }

    @Test
    fun `EXIF is read only when it is needed`() {
        media.put(1, "a.jpg")
        find(key)
        album.newCameraPhotos(0, emptySet())
        album.cameraPhotosIn(listOf(0L..9_000L))
        assertEquals(emptyList<Long>(), media.exifReads)
    }

    @Test
    fun `names are asked for in groups of 200`() {
        val keys = List(450) { PhotoKey("$it.jpg", 5_000) }
        for (i in keys.indices) media.put(i + 1L, "$i.jpg")
        assertEquals(keys.toSet(), album.find(keys + keys).keys)
        assertEquals(listOf(200, 200, 50), media.nameQueries.map { it.size })
        album.find(emptyList())
        assertEquals(3, media.nameQueries.size)
    }

    @Test
    fun `failures of the album are reported`() {
        for (code in listOf(ErrorCode.NO_ACCESS, ErrorCode.SOURCE_UNREADABLE)) {
            media.failure = code
            val queries =
                listOf<() -> Unit>(
                    { find(key) },
                    { album.newCameraPhotos(0, emptySet()) },
                    { album.cameraPhotosIn(listOf(0L..1L)) },
                    { album.latestId() },
                )
            for (query in queries) assertEquals(code, assertThrows(JiudgeException::class.java) { query() }.code)
        }
    }

    @Test
    fun `new photos are split into camera photos and the rest`() {
        media.put(9)
        media.put(11)
        media.put(12, owner = "chat")
        media.put(13, owner = null, folder = "Pictures/")
        media.put(14, owner = null)
        media.put(15, owner = null)
        media.exifs[15] = PhotoExif(null, null, null, null)
        media.put(16, name = "")
        media.put(17, folder = "Documents/Jiudge/exports/")
        media.put(18)
        media.put(19, owner = null)
        media.exifs[19] = null
        media.put(20, dateTaken = null)
        media.exifs[20] = null

        val found = album.newCameraPhotos(sinceId = 10, handled = setOf(18))
        assertEquals(listOf(11L, 14L), found.photos.map { it.id })
        assertEquals(PhotoKey("11.jpg", 5_000), found.photos.first().key)
        // 無法讀取 EXIF 的兩張尚未判定.
        assertEquals(setOf(12L, 13L, 15L, 16L, 17L), found.rejectedIds)
    }

    @Test
    fun `photos of the recorded periods are found by the same rules`() {
        media.put(1, dateTaken = 9_999)
        media.put(2, dateTaken = 10_000)
        media.put(3, dateTaken = 20_300)
        media.put(4, dateTaken = 25_000)
        media.put(5, dateTaken = 30_000)
        media.put(6, dateTaken = 15_000, owner = "chat")
        media.put(7, dateTaken = null, addedAt = 15_000)
        media.put(8, dateTaken = null, addedAt = 25_000)
        media.put(9, dateTaken = null, addedAt = 15_000)
        media.exifs[9] = null
        media.put(10, dateTaken = 15_000, folder = "Documents/Jiudge/photos/x/")
        media.put(11, dateTaken = 15_000, owner = null)
        media.exifs[11] = PhotoExif("Google", null, null, null)

        val found = album.cameraPhotosIn(listOf(10_700L..20_300L, 30_000L..40_000L))
        assertEquals(listOf(2L, 3L, 5L, 7L), found.map { it.id })
        assertEquals(PhotoKey("7.jpg", 15_000), found.last().key)
        assertEquals(emptyList<AlbumPhoto>(), album.cameraPhotosIn(emptyList()))
    }
}
