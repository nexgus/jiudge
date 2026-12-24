package io.github.nexgus.jiudge.core.paths

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MediaScan
import io.github.nexgus.jiudge.core.storage.SafeWrite
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 照片子資料夾中的照片複本 (PIS §4.2.7, §5.4). 皆會讀寫檔案, 不可在主執行緒呼叫. */
class PhotoStore(
    context: Context,
) {
    private val resolver = context.contentResolver

    /**
     * 寫入 [source] 的複本, 回傳檔名. 查不到原始照片的檔名時, 以拍攝時刻 [takenAt] 命名.
     *
     * 失敗時拋出 SOURCE_UNREADABLE 或寫入的錯誤, 不留下不完整的檔案.
     */
    @Synchronized
    fun add(
        recId: String,
        source: Uri,
        takenAt: Long,
    ): String {
        // 原始照片沒有可以解析的 EXIF 時, 複本只寫入方向.
        val exif = runCatching { open(source).use(::ExifInterface) }.getOrNull()
        val jpeg = readingSource { shrink(source, exif) }
        val dir = PhotoFiles.dir(recId)
        val name =
            photoCopyName(displayName(source) ?: FALLBACK_NAME.format(Instant.ofEpochMilli(takenAt).atZone(ZoneId.systemDefault()))) {
                File(dir, it).exists()
            }
        val target = File(dir, name)
        val temp = SafeWrite.writeTemp(target) { it.write(jpeg) }
        try {
            writeExif(temp, exif)
        } catch (e: IOException) {
            temp.delete()
            throw SafeWrite.toJiudgeException(e)
        }
        SafeWrite.publish(temp, target)
        MediaScan.notify(target)
        return name
    }

    fun list(recId: String): List<String> = PhotoFiles.list(recId)

    /** 照片中央的正方形, 邊長 [px]. 無法讀取時為 null. */
    fun thumbnail(
        recId: String,
        file: String,
        px: Int,
    ): Bitmap? =
        try {
            val path = File(PhotoFiles.dir(recId), file).path
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val options =
                BitmapFactory.Options().apply { inSampleSize = sampleSize(minOf(bounds.outWidth, bounds.outHeight), px) }
            BitmapFactory.decodeFile(path, options)?.let { centerSquare(it, px) }
        } catch (_: OutOfMemoryError) {
            null
        }

    fun remove(
        recId: String,
        file: String,
    ) = PhotoFiles.remove(recId, file)

    fun removeAll(recId: String) = PhotoFiles.removeAll(recId)

    /** 依 EXIF 的方向轉正並縮小後的 JPEG. */
    private fun shrink(
        source: Uri,
        exif: ExifInterface?,
    ): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(source).use { BitmapFactory.decodeStream(it, null, bounds) }
        val options =
            BitmapFactory.Options().apply { inSampleSize = sampleSize(maxOf(bounds.outWidth, bounds.outHeight), MAX_SIDE) }
        val decoded =
            open(source).use { BitmapFactory.decodeStream(it, null, options) } ?: throw JiudgeException(ErrorCode.SOURCE_UNREADABLE)
        val upright = Upright.of(exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, 0) ?: 0)
        val scale = shrinkScale(decoded.width, decoded.height, MAX_SIDE)
        val matrix =
            Matrix().apply {
                setScale(scale, scale)
                postRotate(upright.degrees.toFloat())
                if (upright.mirrored) postScale(-1f, 1f)
            }
        val result = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        // 先壓縮到記憶體, 因為 compress 不回報寫入檔案時的錯誤.
        val out = ByteArrayOutputStream()
        val compressed = result.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
        if (result !== decoded) decoded.recycle()
        result.recycle()
        if (!compressed) throw JiudgeException(ErrorCode.SOURCE_UNREADABLE)
        return out.toByteArray()
    }

    private fun writeExif(
        file: File,
        source: ExifInterface?,
    ) {
        val exif = ExifInterface(file.path)
        for (tag in KEPT_TAGS) source?.getAttribute(tag)?.let { exif.setAttribute(tag, it) }
        exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
        exif.saveAttributes()
        RandomAccessFile(file, "rw").use { it.fd.sync() }
    }

    private fun centerSquare(
        bitmap: Bitmap,
        px: Int,
    ): Bitmap {
        val side = minOf(bitmap.width, bitmap.height)
        val scale = px.toFloat() / side
        val matrix = Matrix().apply { setScale(scale, scale) }
        return Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side, matrix, true)
    }

    private fun displayName(source: Uri): String? =
        readingSource {
            resolver.query(source, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }?.takeIf { it.isNotBlank() }

    private fun open(source: Uri): InputStream = resolver.openInputStream(source) ?: throw JiudgeException(ErrorCode.SOURCE_UNREADABLE)

    /** 記憶體不足同樣視為無法讀取, 使一張過大的照片不會中斷錄製. */
    private fun <T> readingSource(block: () -> T): T =
        try {
            block()
        } catch (e: IOException) {
            throw JiudgeException(ErrorCode.SOURCE_UNREADABLE, e)
        } catch (e: SecurityException) {
            throw JiudgeException(ErrorCode.SOURCE_UNREADABLE, e)
        } catch (e: OutOfMemoryError) {
            throw JiudgeException(ErrorCode.SOURCE_UNREADABLE, e)
        }

    private companion object {
        const val MAX_SIDE = 2048
        const val QUALITY = 90
        val FALLBACK_NAME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.ROOT)

        /** 複本保留的 EXIF 欄位. 手機的 Android 版本不認得的欄位沒有作用. */
        val KEPT_TAGS =
            listOf(
                ExifInterface.TAG_DATETIME_ORIGINAL,
                ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
                ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
                ExifInterface.TAG_MAKE,
                ExifInterface.TAG_MODEL,
                ExifInterface.TAG_GPS_ALTITUDE,
                ExifInterface.TAG_GPS_ALTITUDE_REF,
                ExifInterface.TAG_GPS_AREA_INFORMATION,
                ExifInterface.TAG_GPS_DATESTAMP,
                ExifInterface.TAG_GPS_DEST_BEARING,
                ExifInterface.TAG_GPS_DEST_BEARING_REF,
                ExifInterface.TAG_GPS_DEST_DISTANCE,
                ExifInterface.TAG_GPS_DEST_DISTANCE_REF,
                ExifInterface.TAG_GPS_DEST_LATITUDE,
                ExifInterface.TAG_GPS_DEST_LATITUDE_REF,
                ExifInterface.TAG_GPS_DEST_LONGITUDE,
                ExifInterface.TAG_GPS_DEST_LONGITUDE_REF,
                ExifInterface.TAG_GPS_DIFFERENTIAL,
                ExifInterface.TAG_GPS_DOP,
                ExifInterface.TAG_GPS_IMG_DIRECTION,
                ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
                ExifInterface.TAG_GPS_LATITUDE,
                ExifInterface.TAG_GPS_LATITUDE_REF,
                ExifInterface.TAG_GPS_LONGITUDE,
                ExifInterface.TAG_GPS_LONGITUDE_REF,
                ExifInterface.TAG_GPS_MAP_DATUM,
                ExifInterface.TAG_GPS_MEASURE_MODE,
                ExifInterface.TAG_GPS_PROCESSING_METHOD,
                ExifInterface.TAG_GPS_SATELLITES,
                ExifInterface.TAG_GPS_SPEED,
                ExifInterface.TAG_GPS_SPEED_REF,
                ExifInterface.TAG_GPS_STATUS,
                ExifInterface.TAG_GPS_TIMESTAMP,
                ExifInterface.TAG_GPS_TRACK,
                ExifInterface.TAG_GPS_TRACK_REF,
                ExifInterface.TAG_GPS_VERSION_ID,
            )
    }
}
