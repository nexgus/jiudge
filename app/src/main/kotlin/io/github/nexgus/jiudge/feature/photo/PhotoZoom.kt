package io.github.nexgus.jiudge.feature.photo

/** 照片放大倍率的上限, 以完整顯示為 1. */
internal const val MAX_ZOOM = 5f

/**
 * 照片的縮放與拖曳. [x], [y] 為照片中心相對於顯示區域中心的位移, 像素.
 */
internal data class PhotoZoom(
    val scale: Float = 1f,
    val x: Float = 0f,
    val y: Float = 0f,
) {
    val isZoomed: Boolean get() = scale > 1f

    /**
     * 以 ([focusX], [focusY]) 為中心縮放 [factor] 倍並平移. 座標相對於顯示區域的中心.
     * 結果限制在 [fitted] 的範圍內.
     */
    fun transformed(
        factor: Float,
        panX: Float,
        panY: Float,
        focusX: Float,
        focusY: Float,
        area: PhotoArea,
    ): PhotoZoom {
        val next = (scale * factor).coerceIn(1f, MAX_ZOOM)
        val ratio = next / scale
        return PhotoZoom(next, focusX - (focusX - x) * ratio + panX, focusY - (focusY - y) * ratio + panY).fitted(area)
    }

    /** 限制位移, 使放大的照片不被拖出顯示區域而露出多餘的黑邊. */
    fun fitted(area: PhotoArea): PhotoZoom {
        val limitX = ((area.photoWidth * scale - area.width) / 2).coerceAtLeast(0f)
        val limitY = ((area.photoHeight * scale - area.height) / 2).coerceAtLeast(0f)
        return PhotoZoom(scale, x.coerceIn(-limitX, limitX), y.coerceIn(-limitY, limitY))
    }
}

/**
 * 顯示區域與完整顯示的照片, 像素.
 */
internal data class PhotoArea(
    val width: Float,
    val height: Float,
    val photoWidth: Float,
    val photoHeight: Float,
) {
    companion object {
        /** 寬 [imageWidth] 高 [imageHeight] 的圖等比例完整放進顯示區域. */
        fun fit(
            width: Float,
            height: Float,
            imageWidth: Int,
            imageHeight: Int,
        ): PhotoArea {
            if (imageWidth <= 0 || imageHeight <= 0) return PhotoArea(width, height, 0f, 0f)
            val scale = minOf(width / imageWidth, height / imageHeight)
            return PhotoArea(width, height, imageWidth * scale, imageHeight * scale)
        }
    }
}
