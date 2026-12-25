package io.github.nexgus.jiudge.feature.photo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.photos.AlbumPhoto
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightDarkPreview

private const val TAKEN_AT = 1_791_501_560_000L
private const val WIDTH = 1024
private const val HEIGHT = 768

/** 以天空與山稜的點陣圖代替照片. */
private fun sample(): Bitmap {
    val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val sky =
        Paint().apply {
            shader =
                LinearGradient(0f, 0f, 0f, HEIGHT.toFloat(), 0xFF5B8FD0.toInt(), 0xFFDCEBFA.toInt(), Shader.TileMode.CLAMP)
        }
    canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), sky)
    val ridge =
        Path().apply {
            moveTo(0f, HEIGHT * 0.75f)
            lineTo(WIDTH * 0.3f, HEIGHT * 0.4f)
            lineTo(WIDTH * 0.5f, HEIGHT * 0.6f)
            lineTo(WIDTH * 0.75f, HEIGHT * 0.3f)
            lineTo(WIDTH.toFloat(), HEIGHT * 0.65f)
            lineTo(WIDTH.toFloat(), HEIGHT.toFloat())
            lineTo(0f, HEIGHT.toFloat())
            close()
        }
    canvas.drawPath(ridge, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2F5D3A.toInt() })
    return bitmap
}

@Composable
private fun Shown(
    count: Int = 3,
    index: Int = 1,
    isEditable: Boolean = true,
    isReadable: Boolean = true,
    description: String? = "大屯主峰前的草坡，遠處是淡水河口。",
) {
    val photos =
        List(count) {
            ViewedPhoto(AlbumPhoto(PhotoKey("$it.jpg", TAKEN_AT + it * 60_000L), id = it.toLong(), modifiedAt = 0), description, isEditable)
        }
    val actions = PhotoViewerActions({}, {}, {}, {}, {}, {}, {})
    JiudgeTheme {
        PhotoViewerContent(PhotoViewerUi(photos, index), actions) { _, _ ->
            if (isReadable) sample() else throw JiudgeException(ErrorCode.SOURCE_UNREADABLE)
        }
    }
}

@LightDarkPreview
@Composable
private fun PhotoViewerPreview() {
    Shown()
}

@Preview(name = "只有一張, 停用", widthDp = 412, heightDp = 860)
@Composable
private fun PhotoViewerDisabledPreview() {
    Shown(count = 1, index = 0, isEditable = false)
}

@Preview(name = "無法讀取", widthDp = 412, heightDp = 860)
@Composable
private fun PhotoViewerUnreadablePreview() {
    Shown(isReadable = false)
}

@Preview(name = "橫式", widthDp = 800, heightDp = 360)
@Preview(name = "橫式, 字級最大", widthDp = 800, heightDp = 360, fontScale = 2f)
@Preview(name = "字級最大", widthDp = 412, heightDp = 860, fontScale = 2f)
@Preview(name = "字級最大, 窄", widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun PhotoViewerLargePreview() {
    Shown(count = 12, index = 11)
}
