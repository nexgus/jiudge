package io.github.nexgus.jiudge.service.recording

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.media.ExifInterface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import io.github.nexgus.jiudge.core.paths.PhotoStore
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import java.io.FileNotFoundException
import java.io.IOException

/** [PhotoWatcher] 使用的手機相簿與照片複本. 除 [observe] 以外皆會讀寫檔案, 失敗時拋出 [JiudgeException]. */
internal interface PhotoAlbum {
    /** 相簿中最大的照片識別碼. 沒有照片時為 0. */
    fun latestId(): Long

    /** 識別碼大於 [id] 的照片, 不含尚未完成寫入者. */
    fun photosAfter(id: Long): List<AlbumPhoto>

    /** 能夠拍照的 App 的套件名稱. */
    fun cameraApps(): Set<String>

    /** 照片檔的大小. */
    fun size(id: Long): Long

    fun exif(id: Long): PhotoExif

    /** 寫入照片 [id] 的複本, 回傳檔名. */
    fun copy(
        recId: String,
        id: Long,
        takenAt: Long,
    ): String

    /** 相簿變動時呼叫 [onChange], 執行緒不定. 回傳取消監看的函數. */
    fun observe(onChange: () -> Unit): () -> Unit
}

/** Android 的媒體資料庫 (PIS §4.3.4). */
internal class MediaStoreAlbum(
    private val context: Context,
) : PhotoAlbum {
    private val resolver = context.contentResolver
    private val copies = PhotoStore(context)

    override fun latestId(): Long =
        reading {
            resolver
                .query(IMAGES, arrayOf(MediaStore.Images.Media._ID), null, null, "${MediaStore.Images.Media._ID} DESC")
                .orUnreadable()
                .use { if (it.moveToFirst()) it.getLong(0) else 0 }
        }

    @Suppress("DEPRECATION") // DATA 只用於沒有 RELATIVE_PATH 的 Android 9 以下.
    override fun photosAfter(id: Long): List<AlbumPhoto> =
        reading {
            val hasFolder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
            val owners = if (hasFolder) owners(id) else emptyMap()
            val columns =
                arrayOf(
                    MediaStore.Images.Media._ID,
                    if (hasFolder) MediaStore.Images.Media.RELATIVE_PATH else MediaStore.Images.Media.DATA,
                    MediaStore.Images.Media.DATE_TAKEN,
                    MediaStore.Images.Media.DATE_ADDED,
                )
            // 存入的 App 尚在寫入的照片不列出, 寫完時相簿會再次通知.
            val finished = if (hasFolder) " AND ${MediaStore.Images.Media.IS_PENDING} = 0" else ""
            resolver
                .query(IMAGES, columns, NEWER_THAN + finished, arrayOf(id.toString()), MediaStore.Images.Media._ID)
                .orUnreadable()
                .use { row ->
                    buildList {
                        while (row.moveToNext()) {
                            val path = row.getString(1).orEmpty()
                            add(
                                AlbumPhoto(
                                    id = row.getLong(0),
                                    owner = owners[row.getLong(0)],
                                    folder = if (hasFolder) path else folderOf(path, Environment.getExternalStorageDirectory().path),
                                    dateTaken = row.getLong(2).takeIf { it > 0 },
                                    addedAt = row.getLong(3) * 1000,
                                ),
                            )
                        }
                    }
                }
        }

    override fun cameraApps(): Set<String> =
        CAMERA_ACTIONS
            .flatMap { context.packageManager.queryIntentActivities(Intent(it), 0) }
            .mapTo(mutableSetOf()) { it.activityInfo.packageName }

    override fun size(id: Long): Long = reading { resolver.openFileDescriptor(uri(id), "r").orUnreadable().use { it.statSize } }

    override fun exif(id: Long): PhotoExif =
        reading {
            val exif = resolver.openInputStream(uri(id)).orUnreadable().use(::ExifInterface)
            PhotoExif(
                make = exif.getAttribute(ExifInterface.TAG_MAKE),
                model = exif.getAttribute(ExifInterface.TAG_MODEL),
                dateTimeOriginal = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                offsetTimeOriginal = exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL),
            )
        }

    override fun copy(
        recId: String,
        id: Long,
        takenAt: Long,
    ): String = reading { copies.add(recId, uri(id), takenAt) }

    override fun observe(onChange: () -> Unit): () -> Unit {
        val observer =
            object : ContentObserver(null) {
                override fun onChange(selfChange: Boolean) = onChange()
            }
        resolver.registerContentObserver(IMAGES, true, observer)
        return { resolver.unregisterContentObserver(observer) }
    }

    /** 各照片由哪個 App 存入. 與其他欄位分開查詢, 使它無法取得時, 照片仍依其他欄位判定. */
    private fun owners(afterId: Long): Map<Long, String> {
        val owners = mutableMapOf<Long, String>()
        try {
            val columns = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.OWNER_PACKAGE_NAME)
            resolver.query(IMAGES, columns, NEWER_THAN, arrayOf(afterId.toString()), null)?.use { row ->
                while (row.moveToNext()) row.getString(1)?.let { owners[row.getLong(0)] = it }
            }
        } catch (_: RuntimeException) {
        }
        return owners
    }

    private fun uri(id: Long) = ContentUris.withAppendedId(IMAGES, id)

    private fun <T : Any> T?.orUnreadable(): T = this ?: throw FileNotFoundException()

    /** 媒體資料庫的錯誤多為 [RuntimeException], 例如沒有權限時的 SecurityException. 單張照片的錯誤不得中斷錄製. */
    private fun <T> reading(block: () -> T): T =
        try {
            block()
        } catch (e: JiudgeException) {
            throw e
        } catch (e: IOException) {
            throw JiudgeException(ErrorCode.SOURCE_UNREADABLE, e)
        } catch (e: RuntimeException) {
            throw JiudgeException(ErrorCode.SOURCE_UNREADABLE, e)
        }

    private companion object {
        val IMAGES = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        const val NEWER_THAN = "${MediaStore.Images.Media._ID} > ?"
        val CAMERA_ACTIONS =
            listOf(
                MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA,
                MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE,
                MediaStore.ACTION_IMAGE_CAPTURE,
            )
    }
}
