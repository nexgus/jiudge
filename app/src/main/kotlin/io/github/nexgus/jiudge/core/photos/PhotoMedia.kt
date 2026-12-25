package io.github.nexgus.jiudge.core.photos

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeDirs
import io.github.nexgus.jiudge.core.storage.JiudgeException
import java.io.FileNotFoundException
import java.io.IOException

/**
 * [PhotoAlbum] 使用的媒體資料庫. 各查詢不含存入的 App 尚在寫入者與位於垃圾桶者.
 *
 * 失敗時拋出 [JiudgeException].
 */
internal interface PhotoMedia {
    /** Jiudge 資料夾相對於儲存空間根目錄的位置, 以 `/` 結尾. */
    val jiudgeFolder: String

    fun latestId(): Long

    /** 識別碼大於 [id] 的照片. */
    fun newerThan(id: Long): List<MediaPhoto>

    /** 檔名為 [names] 之一的照片. */
    fun named(names: List<String>): List<MediaPhoto>

    /** 拍攝時刻在 [period] 之內, 以及沒有記錄拍攝時刻的照片. */
    fun takenIn(period: LongRange): List<MediaPhoto>

    /** 能夠拍照的 App 的套件名稱. */
    fun cameraApps(): Set<String>

    fun exif(id: Long): PhotoExif

    fun observe(onChange: () -> Unit): AutoCloseable
}

/** 照片的位址. */
internal fun photoUri(id: Long): Uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)

/** Android 的媒體資料庫 (PIS §4.3.4). */
internal class MediaStorePhotos(
    private val context: Context,
) : PhotoMedia {
    private val resolver = context.contentResolver

    override val jiudgeFolder: String get() = folderOf("${JiudgeDirs.root().path}/", storageRoot())

    override fun latestId(): Long =
        reading {
            resolver
                .query(IMAGES, arrayOf(MediaStore.Images.Media._ID), null, null, "${MediaStore.Images.Media._ID} DESC")
                .orUnreadable()
                .use { if (it.moveToFirst()) it.getLong(0) else 0 }
        }

    override fun newerThan(id: Long): List<MediaPhoto> = query("${MediaStore.Images.Media._ID} > ?", listOf(id.toString()), hasOwner = true)

    override fun named(names: List<String>): List<MediaPhoto> =
        query("${MediaStore.Images.Media.DISPLAY_NAME} IN (${names.joinToString { "?" }})", names, hasOwner = false)

    override fun takenIn(period: LongRange): List<MediaPhoto> {
        val taken = MediaStore.Images.Media.DATE_TAKEN
        return query(
            "($taken BETWEEN ? AND ? OR $taken IS NULL OR $taken <= 0)",
            listOf(period.first.toString(), period.last.toString()),
            hasOwner = true,
        )
    }

    override fun cameraApps(): Set<String> =
        CAMERA_ACTIONS
            .flatMap { context.packageManager.queryIntentActivities(Intent(it), 0) }
            .mapTo(mutableSetOf()) { it.activityInfo.packageName }

    override fun exif(id: Long): PhotoExif =
        reading {
            val exif = resolver.openInputStream(photoUri(id)).orUnreadable().use(::ExifInterface)
            PhotoExif(
                make = exif.getAttribute(ExifInterface.TAG_MAKE),
                model = exif.getAttribute(ExifInterface.TAG_MODEL),
                dateTimeOriginal = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                offsetTimeOriginal = exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL),
            )
        }

    override fun observe(onChange: () -> Unit): AutoCloseable {
        val observer =
            object : ContentObserver(null) {
                override fun onChange(selfChange: Boolean) = onChange()
            }
        resolver.registerContentObserver(IMAGES, true, observer)
        return AutoCloseable { resolver.unregisterContentObserver(observer) }
    }

    @Suppress("DEPRECATION") // DATA 只用於沒有 RELATIVE_PATH 的 Android 9 以下.
    private fun query(
        selection: String,
        args: List<String>,
        hasOwner: Boolean,
    ): List<MediaPhoto> =
        reading {
            val owners = if (hasOwner && HAS_RELATIVE_PATH) owners(selection, args) else emptyMap()
            val columns =
                arrayOf(
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.DISPLAY_NAME,
                    if (HAS_RELATIVE_PATH) MediaStore.Images.Media.RELATIVE_PATH else MediaStore.Images.Media.DATA,
                    MediaStore.Images.Media.DATE_TAKEN,
                    MediaStore.Images.Media.DATE_ADDED,
                    MediaStore.Images.Media.DATE_MODIFIED,
                )
            resolver
                .query(IMAGES, columns, selection + SETTLED, args.toTypedArray(), MediaStore.Images.Media._ID)
                .orUnreadable()
                .use { row ->
                    buildList {
                        while (row.moveToNext()) {
                            val path = row.getString(2).orEmpty()
                            add(
                                MediaPhoto(
                                    id = row.getLong(0),
                                    name = row.getString(1).orEmpty(),
                                    owner = owners[row.getLong(0)],
                                    folder = if (HAS_RELATIVE_PATH) path else folderOf(path, storageRoot()),
                                    dateTaken = row.getLong(3).takeIf { it > 0 },
                                    addedAt = row.getLong(4) * 1000,
                                    modifiedAt = row.getLong(5),
                                ),
                            )
                        }
                    }
                }
        }

    /** 各照片由哪個 App 存入. 與其他欄位分開查詢, 使它無法取得時, 照片仍依其他欄位判定. */
    private fun owners(
        selection: String,
        args: List<String>,
    ): Map<Long, String> {
        val owners = mutableMapOf<Long, String>()
        try {
            val columns = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.OWNER_PACKAGE_NAME)
            resolver.query(IMAGES, columns, selection, args.toTypedArray(), null)?.use { row ->
                while (row.moveToNext()) row.getString(1)?.let { owners[row.getLong(0)] = it }
            }
        } catch (_: RuntimeException) {
        }
        return owners
    }

    private fun storageRoot(): String = Environment.getExternalStorageDirectory().path

    private fun <T : Any> T?.orUnreadable(): T = this ?: throw FileNotFoundException()

    /**
     * 沒有檔案存取權時, 查詢只列出 Jiudge 自己存入的照片而不失敗, 因此須先檢查.
     * 媒體資料庫的錯誤多為 [RuntimeException], 單張照片的錯誤不得中斷錄製.
     */
    private fun <T> reading(block: () -> T): T {
        if (!JiudgeDirs.hasAccess(context)) throw JiudgeException(ErrorCode.NO_ACCESS)
        return try {
            block()
        } catch (e: IOException) {
            throw JiudgeException(ErrorCode.SOURCE_UNREADABLE, e)
        } catch (e: RuntimeException) {
            throw JiudgeException(ErrorCode.SOURCE_UNREADABLE, e)
        }
    }

    private companion object {
        val IMAGES: Uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val HAS_RELATIVE_PATH = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        /** 不列出尚在寫入與位於垃圾桶的照片. 前者寫完時相簿會再次通知. */
        val SETTLED =
            buildString {
                if (HAS_RELATIVE_PATH) append(" AND ${MediaStore.Images.Media.IS_PENDING} = 0")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) append(" AND ${MediaStore.Images.Media.IS_TRASHED} = 0")
            }
        val CAMERA_ACTIONS =
            listOf(
                MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA,
                MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE,
                MediaStore.ACTION_IMAGE_CAPTURE,
            )
    }
}
