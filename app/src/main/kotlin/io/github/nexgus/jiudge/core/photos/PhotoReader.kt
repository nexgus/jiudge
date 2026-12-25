package io.github.nexgus.jiudge.core.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeDirs
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.SafeWrite
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

/** 確認照片能否讀取時解碼的大小. */
private const val PROBE_SIDE = 64
private const val COPY_BYTES = 1 shl 16

/**
 * 讀取相簿中的照片檔, 依需要的大小解碼並轉正 (PIS §5.4.4). 不修改相簿中的照片. 不可在主執行緒呼叫.
 *
 * 失敗時拋出 [JiudgeException], 即 NOT_FOUND (照片已不存在), NO_ACCESS, OUT_OF_MEMORY 或 SOURCE_UNREADABLE.
 *
 * @param openPhoto 開啟相簿中的一張照片.
 * @param hasAccess 是否有檔案存取權.
 */
open class PhotoReader internal constructor(
    private val hasAccess: () -> Boolean,
    private val openPhoto: (AlbumPhoto) -> InputStream?,
) {
    constructor(context: Context) : this(
        { JiudgeDirs.hasAccess(context) },
        { context.contentResolver.openInputStream(photoUri(it.id)) },
    )

    /** 轉正的照片. 長邊取樣至不低於 [maxSide], 原本較小者不放大. */
    open fun load(
        photo: AlbumPhoto,
        maxSide: Int,
    ): Bitmap = reading { decode({ open(photo) }, maxSide, ::maxOf).upright() }

    /** 同上, 讀取影片快照中的照片檔. */
    open fun load(
        file: File,
        maxSide: Int,
    ): Bitmap = reading { decode(file::inputStream, maxSide, ::maxOf).upright() }

    /** 照片中央的正方形, 邊長 [px]. */
    open fun thumbnail(
        photo: AlbumPhoto,
        px: Int,
    ): Bitmap =
        reading {
            val decoded = decode({ open(photo) }, px, ::minOf)
            val image = decoded.image
            val side = minOf(image.width, image.height)
            image.transformed((image.width - side) / 2, (image.height - side) / 2, side, side, decoded.matrix(px.toFloat() / side))
        }

    /** 以縮小的解碼確認整個檔案能否讀取. */
    open fun isReadable(photo: AlbumPhoto): Boolean =
        try {
            reading { decode({ open(photo) }, PROBE_SIDE, ::maxOf).image.recycle() }
            true
        } catch (_: JiudgeException) {
            false
        }

    /** 照原樣複製到 [target], 不轉正. 另可能為寫入的錯誤, 失敗時不留下 [target]. */
    open fun copyTo(
        photo: AlbumPhoto,
        target: File,
    ) {
        try {
            reading { open(photo) }.use { from ->
                // 只有讀取的部分經過 reading, 因此寫入的錯誤不會被當作照片無法讀取.
                target.outputStream().use { out ->
                    val buffer = ByteArray(COPY_BYTES)
                    while (true) {
                        val count = reading { from.read(buffer) }
                        if (count < 0) break
                        out.write(buffer, 0, count)
                    }
                }
            }
        } catch (e: IOException) {
            target.delete()
            throw SafeWrite.toJiudgeException(e)
        }
    }

    private class Decoded(
        val image: Bitmap,
        private val upright: Upright,
    ) {
        /** 縮放並轉正. */
        fun matrix(scale: Float) =
            Matrix().apply {
                setScale(scale, scale)
                postRotate(upright.degrees.toFloat())
                if (upright.mirrored) postScale(-1f, 1f)
            }

        fun upright(): Bitmap =
            if (upright.degrees == 0 && !upright.mirrored) image else image.transformed(0, 0, image.width, image.height, matrix(1f))
    }

    /** [measured] 由寬與高決定不得低於 [target] 的邊. */
    private fun decode(
        open: () -> InputStream,
        target: Int,
        measured: (Int, Int) -> Int,
    ): Decoded {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw JiudgeException(ErrorCode.SOURCE_UNREADABLE)
        val options =
            BitmapFactory.Options().apply { inSampleSize = sampleSize(measured(bounds.outWidth, bounds.outHeight), target) }
        val image =
            open().use { BitmapFactory.decodeStream(it, null, options) } ?: throw JiudgeException(ErrorCode.SOURCE_UNREADABLE)
        return Decoded(image, Upright.of(orientation(open)))
    }

    /** EXIF 無法讀取時視為正立. */
    private fun orientation(open: () -> InputStream): Int =
        try {
            open().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        } catch (_: IOException) {
            ExifInterface.ORIENTATION_NORMAL
        }

    private fun open(photo: AlbumPhoto): InputStream = openPhoto(photo) ?: throw FileNotFoundException()

    private fun <T> reading(block: () -> T): T =
        try {
            block()
        } catch (e: JiudgeException) {
            throw e
        } catch (e: OutOfMemoryError) {
            throw JiudgeException(ErrorCode.OUT_OF_MEMORY, e)
        } catch (e: IOException) {
            throw JiudgeException(codeOf(if (e is FileNotFoundException) ErrorCode.NOT_FOUND else ErrorCode.SOURCE_UNREADABLE), e)
        } catch (e: RuntimeException) {
            // 媒體資料庫的錯誤多為 RuntimeException, 例如沒有權限時的 SecurityException.
            throw JiudgeException(codeOf(ErrorCode.SOURCE_UNREADABLE), e)
        }

    private fun codeOf(error: ErrorCode): ErrorCode = if (hasAccess()) error else ErrorCode.NO_ACCESS
}

/** 指定範圍經 [matrix] 變換後的圖片. 與原圖不同時釋放原圖. */
private fun Bitmap.transformed(
    x: Int,
    y: Int,
    width: Int,
    height: Int,
    matrix: Matrix,
): Bitmap = Bitmap.createBitmap(this, x, y, width, height, matrix, true).also { if (it !== this) recycle() }
