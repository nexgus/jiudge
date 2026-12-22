package io.github.nexgus.jiudge.mockup.screens.photo

import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.data.AreaMap
import io.github.nexgus.jiudge.mockup.data.SamplePhoto
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sin

/*
 * 空殼的示意圖, 不屬於 UX 規格書.
 * 真實的照片直接顯示. 沒有真實照片的範例 (本次錄製), 以 SamplePhoto 的 subject 與 hue 畫出一張示意圖: 漸層的天空與三層山稜剪影,
 * 中央標示 subject 與 "示意照片". 本檔的顏色皆由 hue 計算, 只供空殼使用, 正式產品顯示的是使用者拍攝的照片.
 */

/** 示意圖中央的固定文字. 真正的照片沒有這行字. */
internal const val SKETCH_LABEL = "示意照片"

/** 示意圖的長寬比; 一般手機相機照片為 4:3. */
internal const val SKETCH_ASPECT = 4f / 3f

/** 一張照片, 在可用空間內完整顯示, 不裁切. [thumbnail] 為縮圖, 裁切成填滿可用空間, 示意圖不標示文字. */
@Composable
internal fun PhotoSketch(
    photo: SamplePhoto,
    modifier: Modifier = Modifier,
    thumbnail: Boolean = false,
) {
    if (photo.image != null) {
        RealPhoto(photo.image, modifier, thumbnail)
        return
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.aspectRatio(SKETCH_ASPECT), contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize()) { sketch(photo.hue) }
            if (thumbnail) return@Box
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f),
                contentColor = Jiudge.overlay.stroke,
                modifier = Modifier.padding(24.dp),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(photo.subject, style = Jiudge.type.cardTitle, color = Jiudge.overlay.stroke, textAlign = TextAlign.Center)
                    Text(SKETCH_LABEL, style = Jiudge.type.label, color = Jiudge.overlay.stroke)
                }
            }
        }
    }
}

/** 在背景讀取並顯示照片檔. 縮圖的寬與高各取一半的解析度. */
@Composable
private fun RealPhoto(
    name: String,
    modifier: Modifier,
    thumbnail: Boolean,
) {
    val bitmap by produceState<ImageBitmap?>(null, name, thumbnail) {
        value =
            withContext(Dispatchers.IO) {
                val options = BitmapFactory.Options().apply { inSampleSize = if (thumbnail) 2 else 1 }
                AreaMap.openPhoto(name).use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
            }
    }
    Box(modifier) {
        bitmap?.let {
            Image(it, null, Modifier.fillMaxSize(), contentScale = if (thumbnail) ContentScale.Crop else ContentScale.Fit)
        }
    }
}

/** 地圖上照片標記的縮圖的邊長 (像素). */
private const val MARKER_PX = 128

/** [photos] 的正方形縮圖, 依照片的 id; 在背景讀取, 讀取完成前沒有該項. */
@Composable
internal fun rememberPhotoThumbnails(photos: List<SamplePhoto>): Map<String, ImageBitmap> {
    val loaded = remember { mutableStateMapOf<String, ImageBitmap>() }
    LaunchedEffect(photos) {
        for (photo in photos) {
            if (photo.id !in loaded) withContext(Dispatchers.IO) { squareThumbnail(photo) }?.let { loaded[photo.id] = it }
        }
    }
    return loaded
}

/** 取照片中央的正方形, 縮小為 [MARKER_PX]. */
private fun squareThumbnail(photo: SamplePhoto): ImageBitmap? {
    if (photo.image == null) {
        return ImageBitmap(MARKER_PX, MARKER_PX).also { bitmap ->
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(MARKER_PX.toFloat(), MARKER_PX.toFloat())) { sketch(photo.hue) }
        }
    }
    val options = BitmapFactory.Options().apply { inSampleSize = 4 }
    val source = AreaMap.openPhoto(photo.image).use { BitmapFactory.decodeStream(it, null, options) } ?: return null
    return ThumbnailUtils.extractThumbnail(source, MARKER_PX, MARKER_PX).asImageBitmap()
}

/** 漸層的天空與三層山稜剪影. */
private fun DrawScope.sketch(hue: Float) {
    val w = size.width
    val h = size.height
    drawRect(
        brush =
            Brush.verticalGradient(
                0f to Color.hsv(hue, 0.55f, 0.85f),
                0.7f to Color.hsv(hue, 0.18f, 1f),
            ),
    )
    ridge(w, h, baseline = 0.62f, amplitude = 0.07f, frequency = 2.3f, phase = hue / 57f, color = Color.hsv(hue, 0.30f, 0.66f))
    ridge(w, h, baseline = 0.74f, amplitude = 0.08f, frequency = 3.1f, phase = hue / 31f, color = Color.hsv(hue, 0.45f, 0.46f))
    ridge(w, h, baseline = 0.88f, amplitude = 0.06f, frequency = 4.3f, phase = hue / 17f, color = Color.hsv(hue, 0.55f, 0.28f))
}

private fun DrawScope.ridge(
    w: Float,
    h: Float,
    baseline: Float,
    amplitude: Float,
    frequency: Float,
    phase: Float,
    color: Color,
) {
    val path = Path()
    val steps = 48
    path.moveTo(0f, h)
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val y = h * (baseline - amplitude * (0.6f * sin(t * frequency * 6.2832f + phase) + 0.4f * sin(t * frequency * 2.3f * 6.2832f + phase * 1.7f)))
        path.lineTo(w * t, y)
    }
    path.lineTo(w, h)
    path.close()
    drawPath(path, color)
}
