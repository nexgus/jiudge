package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.photos.AlbumPhoto
import io.github.nexgus.jiudge.core.photos.FakeMedia
import io.github.nexgus.jiudge.core.photos.FakeReader
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.photos.PhotoReader
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.StorageRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.FileNotFoundException

class VideoSnapshotTest {
    @get:Rule
    val storage = StorageRule()

    private val dir get() = File(storage.app, "video/x")
    private val media = FakeMedia()

    /** 拍攝的順序與 [names] 相反. 描述為檔名加上 "的描述", 名稱為 c 者沒有描述. */
    private fun savedWith(vararg names: String): String {
        val photos = names.map { PathPhoto(key(it), "$it 的描述".takeIf { _ -> it != "c.jpg" }) }
        val path = recorded(listOf(Triple(0.0, 0.0, 0), Triple(100.0, 0.0, 100))).copy(photos = photos)
        photos.forEach { media.put(it.key) }
        return PathStore().saveNew(path, "測試")
    }

    private fun key(name: String) = PhotoKey(name, STARTED + ('e' - name.first()) * 10_000L)

    private fun take(
        file: String,
        vararg names: String,
        reader: PhotoReader = FakeReader(),
    ) = VideoSnapshot.take(file, names.map(::key).toSet(), dir, PhotoAlbum(media), reader)

    private fun contents(snapshot: VideoSnapshot) = snapshot.photos.map { it.file.readText() }

    @Test
    fun `selected photos are copied with their descriptions in the order they were taken`() {
        val snapshot = take(savedWith("a.jpg", "b.jpg", "c.jpg"), "a.jpg", "c.jpg")

        assertEquals(listOf("c.jpg", "a.jpg"), contents(snapshot))
        assertEquals(listOf(20_000L, 40_000L), snapshot.photos.map { it.takenAt - STARTED })
        assertEquals(listOf(null, "a.jpg 的描述"), snapshot.photos.map { it.description })
        assertEquals("測試", snapshot.path.name)
    }

    @Test
    fun `copies survive the removal of the track and of the photo`() {
        val file = savedWith("a.jpg")
        val snapshot = take(file, "a.jpg")

        PathStore().delete(file)
        media.photos.clear()

        assertEquals(listOf("a.jpg"), contents(snapshot))
    }

    @Test
    fun `missing and unreadable photos are skipped`() {
        val file = savedWith("a.jpg", "b.jpg", "c.jpg")
        media.photos.removeAll { it.name == "a.jpg" }

        assertEquals(listOf("c.jpg"), contents(take(file, "a.jpg", "b.jpg", "c.jpg", reader = FakeReader(setOf("b.jpg")))))
    }

    @Test
    fun `a photo that disappears while it is copied is skipped`() {
        val file = savedWith("a.jpg", "b.jpg")
        val reader =
            object : PhotoReader({ true }, { if (it.key.file == "b.jpg") throw FileNotFoundException() else "x".byteInputStream() }) {
                override fun isReadable(photo: AlbumPhoto) = true
            }

        assertEquals(1, take(file, "a.jpg", "b.jpg", reader = reader).photos.size)
    }

    @Test
    fun `an album that cannot be queried fails instead of losing the photos`() {
        val file = savedWith("a.jpg")
        for (code in listOf(ErrorCode.SOURCE_UNREADABLE, ErrorCode.NO_ACCESS)) {
            media.failure = code
            assertEquals(code, assertThrows(JiudgeException::class.java) { take(file, "a.jpg") }.code)
        }
        // 沒有選取照片時不必查詢.
        assertEquals(0, take(file).photos.size)
    }

    @Test
    fun `track that no longer exists is not found`() {
        val error = assertThrows(JiudgeException::class.java) { take("tracks/x-1.jsonl") }

        assertEquals(ErrorCode.NOT_FOUND, error.code)
    }
}
