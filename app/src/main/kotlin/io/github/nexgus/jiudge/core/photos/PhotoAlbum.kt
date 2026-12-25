package io.github.nexgus.jiudge.core.photos

import android.content.Context
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.storage.JiudgeException
import java.time.ZoneId

/** 每次以檔名查詢的上限. SQLite 限制一個查詢的參數數目, 舊版為 999. */
private const val NAMES_PER_QUERY = 200

/**
 * 相簿中的一張照片.
 *
 * @property id 媒體資料庫的識別碼. 由各手機指派, 不寫入路線檔案.
 * @property modifiedAt 檔案的修改時刻, 用於判定記憶體中的縮圖是否過期.
 */
data class AlbumPhoto(
    val key: PhotoKey,
    val id: Long,
    val modifiedAt: Long,
)

/** [rejectedIds] 為判定不須加入的照片. EXIF 無法讀取而尚未判定的照片不在兩者之中. */
data class NewPhotos(
    val photos: List<AlbumPhoto>,
    val rejectedIds: Set<Long>,
)

/**
 * 手機的相簿, 行程內只由它查詢媒體資料庫中的照片 (PIS §4.2.12, §5.4). [observe] 以外不可在主執行緒呼叫.
 *
 * 查詢失敗時拋出 SOURCE_UNREADABLE, 沒有檔案存取權時拋出 NO_ACCESS. 每次皆重新查詢, 不保存結果.
 */
class PhotoAlbum internal constructor(
    private val media: PhotoMedia,
) {
    constructor(context: Context) : this(MediaStorePhotos(context))

    /**
     * 依檔名與拍攝時刻尋找照片, 不限資料夾. 找不到的照片不在結果中.
     *
     * 數張相符時取最早存入相簿的一張.
     */
    fun find(photos: Collection<PhotoKey>): Map<PhotoKey, AlbumPhoto> {
        val wanted = photos.toSet()
        val zone = ZoneId.systemDefault()
        return wanted
            .map { it.file }
            .distinct()
            .chunked(NAMES_PER_QUERY)
            .flatMap(media::named)
            .sortedWith(compareBy({ it.addedAt }, { it.id }))
            .filterNot(::isOwn)
            .mapNotNull { photo -> examine { photo.toAlbumPhoto(photo.takenAt(zone) { media.exif(photo.id) }) } }
            .filter { it.key in wanted }
            // associateBy 保留最後一張, 因此由較晚存入者開始.
            .asReversed()
            .associateBy { it.key }
    }

    /** 識別碼大於 [sinceId] 且不在 [handled] 中的相機照片. */
    fun newCameraPhotos(
        sinceId: Long,
        handled: Set<Long>,
    ): NewPhotos {
        val found = media.newerThan(sinceId).filter { it.id !in handled }
        if (found.isEmpty()) return NewPhotos(emptyList(), emptySet())
        val cameraApps = media.cameraApps()
        val zone = ZoneId.systemDefault()
        val photos = mutableListOf<AlbumPhoto>()
        val rejected = mutableSetOf<Long>()
        for (photo in found) {
            if (!mayBeAdded(photo, cameraApps)) {
                rejected += photo.id
                continue
            }
            examine {
                val exif by lazy { media.exif(photo.id) }
                if (photo.owner != null ||
                    exif.hasCamera
                ) {
                    photos += photo.toAlbumPhoto(photo.takenAt(zone) { exif })
                } else {
                    rejected += photo.id
                }
            }
        }
        return NewPhotos(photos, rejected)
    }

    /** 拍攝時刻在 [periods] 任一期間之內的相機照片. EXIF 無法讀取而不能判定者略過. */
    fun cameraPhotosIn(periods: List<LongRange>): List<AlbumPhoto> {
        if (periods.isEmpty()) return emptyList()
        val whole = periods.minOf { it.wholeSecondStart }..periods.maxOf { it.last }
        val found = media.takenIn(whole).filter { photo -> photo.dateTaken?.let(periods::covers) != false }
        if (found.isEmpty()) return emptyList()
        val cameraApps = media.cameraApps()
        val zone = ZoneId.systemDefault()
        return found.filter { mayBeAdded(it, cameraApps) }.mapNotNull { photo ->
            examine {
                val exif by lazy { media.exif(photo.id) }
                val takenAt = photo.takenAt(zone) { exif }
                photo.toAlbumPhoto(takenAt).takeIf { periods.covers(takenAt) && (photo.owner != null || exif.hasCamera) }
            }
        }
    }

    /** 最大的照片識別碼. 沒有照片時為 0. */
    fun latestId(): Long = media.latestId()

    /** 相簿改變時呼叫 [onChange], 執行緒不定. */
    fun observe(onChange: () -> Unit): AutoCloseable = media.observe(onChange)

    private fun mayBeAdded(
        photo: MediaPhoto,
        cameraApps: Set<String>,
    ): Boolean = !isOwn(photo) && photo.name.isNotEmpty() && photo.mayBeFromCamera(cameraApps)

    /** 位於 Jiudge 資料夾之內. 先前版本的複本與原始照片的檔名及拍攝時刻相同, 不得視為相簿的照片. */
    private fun isOwn(photo: MediaPhoto): Boolean = photo.folder.startsWith(media.jiudgeFolder, ignoreCase = true)

    /** 判定一張照片. EXIF 無法讀取時為 null, 不以其他時刻代替, 因為之後可以讀取時會得到不同的結果. */
    private fun <T> examine(block: () -> T): T? =
        try {
            block()
        } catch (_: JiudgeException) {
            null
        }

    private fun MediaPhoto.toAlbumPhoto(takenAt: Long) = AlbumPhoto(PhotoKey(name, takenAt), id, modifiedAt)
}
