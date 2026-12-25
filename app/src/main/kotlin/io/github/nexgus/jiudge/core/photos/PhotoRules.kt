package io.github.nexgus.jiudge.core.photos

import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val CAMERA_FOLDER = "DCIM/"
private val EXIF_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss", Locale.ROOT)

/**
 * 媒體資料庫中的一張照片.
 *
 * @property name 檔名. 沒有值時為空字串.
 * @property owner 存入照片的 App 的套件名稱. 查不到, 或查詢時不需要它時為 null.
 * @property folder 相對於儲存空間根目錄的資料夾, 例如 `DCIM/Camera/`.
 * @property dateTaken 拍攝時刻. 沒有記錄時為 null.
 * @property addedAt 存入相簿的時刻.
 */
internal data class MediaPhoto(
    val id: Long,
    val name: String,
    val owner: String?,
    val folder: String,
    val dateTaken: Long?,
    val addedAt: Long,
    val modifiedAt: Long,
)

/** 照片檔的 EXIF 欄位的原文. 沒有該欄位時為 null. */
internal data class PhotoExif(
    val make: String?,
    val model: String?,
    val dateTimeOriginal: String?,
    val offsetTimeOriginal: String?,
) {
    val hasCamera: Boolean get() = !make.isNullOrBlank() && !model.isNullOrBlank()

    /** 拍攝時刻. 沒有時區, 或時區無法解析時, 視為 [zone]. */
    fun takenAt(zone: ZoneId): Long? {
        val local =
            try {
                LocalDateTime.parse(dateTimeOriginal?.trim().orEmpty(), EXIF_TIME)
            } catch (_: DateTimeException) {
                return null
            }
        val offset =
            try {
                offsetTimeOriginal?.let { ZoneOffset.of(it.trim()) }
            } catch (_: DateTimeException) {
                null
            }
        return local.atZone(offset ?: zone).toInstant().toEpochMilli()
    }
}

/** 照片是否可能由相機 App 存入 (PIS §5.4.1). 查不到存入的 App 時, 另須符合 [PhotoExif.hasCamera]. */
internal fun MediaPhoto.mayBeFromCamera(cameraApps: Set<String>): Boolean =
    if (owner != null) owner in cameraApps else folder.startsWith(CAMERA_FOLDER, ignoreCase = true)

/** 拍攝時刻, 依序取媒體資料庫的紀錄, EXIF 與存入相簿的時刻. 不需要時不讀取 [exif]. */
internal fun MediaPhoto.takenAt(
    zone: ZoneId,
    exif: () -> PhotoExif,
): Long = dateTaken ?: exif().takenAt(zone) ?: addedAt

/** 期間的開始時刻捨去不足一秒的部分, 因為部分相機記錄的拍攝時刻只到秒. */
internal val LongRange.wholeSecondStart: Long get() = first / 1000 * 1000

/** [timeMs] 是否在任一期間之內. */
internal fun List<LongRange>.covers(timeMs: Long): Boolean = any { timeMs in it.wholeSecondStart..it.last }

/**
 * 完整路徑 [path] 換算為相對於儲存空間根目錄的資料夾. Android 9 以下的媒體資料庫只有完整路徑.
 *
 * @param root 內部儲存空間的根目錄. 記憶卡的根目錄為 `/storage/{代號}`.
 */
internal fun folderOf(
    path: String,
    root: String,
): String {
    val folder = path.substringBeforeLast('/', "") + "/"
    return if (folder.startsWith("$root/")) folder.removePrefix("$root/") else folder.removePrefix("/storage/").substringAfter('/')
}
