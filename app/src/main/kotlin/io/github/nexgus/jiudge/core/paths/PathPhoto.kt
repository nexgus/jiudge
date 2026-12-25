package io.github.nexgus.jiudge.core.paths

/** 照片的識別. [file] 為照片在相簿中的檔名, [takenAt] 為拍攝時刻 (PIS §5.4.1). 兩者皆相同才是同一張照片. */
data class PhotoKey(
    val file: String,
    val takenAt: Long,
)

/**
 * 路線上的一筆照片紀錄. 照片可能已不在相簿中.
 *
 * @property description 沒有描述時為 null.
 * @property fromSource 接續錄製時來自原檔, 不能移除也不能編輯描述.
 */
data class PathPhoto(
    val key: PhotoKey,
    val description: String? = null,
    val fromSource: Boolean = false,
)

/** 寫入 [count] 張照片的結果. [file] 為寫入後的指稱. */
data class AddedPhotos(
    val file: String,
    val count: Int,
)

/** 描述的內容, 即換行與控制字元換為空白, 並去除前後的空白 (PIS §2.1.2). 沒有內容時為 null. */
internal fun descriptionOf(text: String?): String? =
    text
        ?.let { raw ->
            PathName.trim(
                raw
                    .map {
                        if (it.isISOControl() ||
                            it in LINE_SEPARATORS
                        ) {
                            ' '
                        } else {
                            it
                        }
                    }.joinToString(""),
            )
        }?.ifEmpty { null }

/** 不屬於控制字元的換行. */
private const val LINE_SEPARATORS = "\u2028\u2029"
