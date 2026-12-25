package io.github.nexgus.jiudge.core.photos

import android.graphics.Bitmap
import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import org.mapsforge.core.model.LatLong

internal val CAMERA_EXIF = PhotoExif("Google", "Pixel", null, null)

/** 記憶體中的媒體資料庫. */
internal class FakeMedia : PhotoMedia {
    val photos = mutableListOf<MediaPhoto>()

    /** 沒有列出者為 [CAMERA_EXIF]. 值為 null 時無法讀取. */
    val exifs = mutableMapOf<Long, PhotoExif?>()

    /** 查詢的錯誤. */
    var failure: ErrorCode? = null

    /** 每次以檔名查詢的檔名. */
    val nameQueries = mutableListOf<List<String>>()

    /** 讀取過 EXIF 的照片. */
    val exifReads = mutableListOf<Long>()
    var onQuery: () -> Unit = {}
    private val observers = mutableListOf<() -> Unit>()
    val observerCount: Int get() = observers.size

    override val jiudgeFolder = "Documents/Jiudge/"

    fun put(
        id: Long,
        name: String = "$id.jpg",
        owner: String? = "camera",
        folder: String = "DCIM/Camera/",
        dateTaken: Long? = 5_000,
        addedAt: Long = 6_000,
        modifiedAt: Long = 7,
    ) = MediaPhoto(id, name, owner, folder, dateTaken, addedAt, modifiedAt).also { photos += it }

    /** 放入路線上的 [key] 所指的照片. */
    fun put(
        key: PhotoKey,
        id: Long = photos.size + 1L,
    ) = put(id, name = key.file, dateTaken = key.takenAt)

    fun notifyChanged() = observers.toList().forEach { it() }

    private fun <T> query(block: () -> T): T {
        onQuery()
        failure?.let { throw JiudgeException(it) }
        return block()
    }

    override fun latestId(): Long = query { photos.maxOfOrNull { it.id } ?: 0 }

    override fun newerThan(id: Long): List<MediaPhoto> = query { photos.filter { it.id > id } }

    override fun named(names: List<String>): List<MediaPhoto> {
        nameQueries += names
        return query { photos.filter { it.name in names }.map { it.copy(owner = null) } }
    }

    override fun takenIn(period: LongRange): List<MediaPhoto> = query { photos.filter { it.dateTaken == null || it.dateTaken in period } }

    override fun cameraApps() = setOf("camera")

    override fun exif(id: Long): PhotoExif {
        exifReads += id
        return exifs.getOrDefault(id, CAMERA_EXIF) ?: throw JiudgeException(ErrorCode.SOURCE_UNREADABLE)
    }

    override fun observe(onChange: () -> Unit): AutoCloseable {
        observers += onChange
        return AutoCloseable { observers -= onChange }
    }
}

/** 照片的內容為它的檔名. 不能解碼, 因為單元測試沒有圖片的實作. */
internal class FakeReader(
    private val unreadable: Set<String> = emptySet(),
) : PhotoReader({ true }, { it.key.file.byteInputStream() }) {
    override fun load(
        photo: AlbumPhoto,
        maxSide: Int,
    ): Bitmap = error("單元測試不能解碼")

    override fun isReadable(photo: AlbumPhoto): Boolean = photo.key.file !in unreadable
}

/** 相簿中的照片. */
internal fun albumPhoto(
    key: PhotoKey,
    id: Long = key.hashCode().toLong(),
) = AlbumPhoto(key, id, modifiedAt = 1)

/** 在相簿中找到, 位於 [at] 的照片. */
internal fun photoMark(
    file: String,
    takenAt: Long,
    at: LatLong,
    id: Long = PhotoKey(file, takenAt).hashCode().toLong(),
): PhotoMark = PhotoKey(file, takenAt).let { PhotoMark(PathPhoto(it), albumPhoto(it, id), at) }
