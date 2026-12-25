package io.github.nexgus.jiudge.core.photos

import android.media.ExifInterface

/** 使像素成為正立所需的變換, 先順時針旋轉 [degrees], 再於 [mirrored] 時左右翻轉. */
internal data class Upright(
    val degrees: Int,
    val mirrored: Boolean,
) {
    companion object {
        /** [orientation] 為 EXIF 的方向. 未知的值視為正常. */
        fun of(orientation: Int): Upright =
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> Upright(0, true)
                ExifInterface.ORIENTATION_ROTATE_180 -> Upright(180, false)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> Upright(180, true)
                ExifInterface.ORIENTATION_TRANSPOSE -> Upright(90, true)
                ExifInterface.ORIENTATION_ROTATE_90 -> Upright(90, false)
                ExifInterface.ORIENTATION_TRANSVERSE -> Upright(270, true)
                ExifInterface.ORIENTATION_ROTATE_270 -> Upright(270, false)
                else -> Upright(0, false)
            }
    }
}

/** 解碼時略過像素的倍數, 為 2 的次方, 使長 [side] 的邊解碼後仍不短於 [target]. */
internal fun sampleSize(
    side: Int,
    target: Int,
): Int {
    var sample = 1
    while (side / (sample * 2) >= target) sample *= 2
    return sample
}
