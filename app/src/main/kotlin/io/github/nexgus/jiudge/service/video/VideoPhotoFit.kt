package io.github.nexgus.jiudge.service.video

import android.graphics.Bitmap
import kotlin.math.roundToInt

/** 寬 [width], 高 [height] 的照片在高 [areaHeight] 的範圍內, 不裁切而放到最大時的大小. */
internal fun fittedSize(
    width: Int,
    height: Int,
    areaHeight: Double,
): Pair<Int, Int> {
    val scale = minOf(VideoFrame.WIDTH.toDouble() / width, areaHeight / height)
    return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
}

/** 縮放為剛好在高 [areaHeight] 的範圍內完整顯示的大小. 與 [photo] 不同時釋放 [photo]. */
internal fun fitToArea(
    photo: Bitmap,
    areaHeight: Double,
): Bitmap {
    val (width, height) = fittedSize(photo.width, photo.height, areaHeight)
    return Bitmap.createScaledBitmap(photo, width, height, true).also { if (it !== photo) photo.recycle() }
}
