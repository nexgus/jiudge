package io.github.nexgus.jiudge.mockup.screens.photo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.data.SamplePhoto
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import kotlin.math.sin

/*
 * 空殼的示意圖, 不屬於 UX 規格書.
 * 空殼沒有真正的照片, 以 SamplePhoto 的 subject 與 hue 畫出一張示意圖: 漸層的天空與三層山稜剪影,
 * 中央標示 subject 與 "示意照片". 本檔的顏色皆由 hue 計算, 只供空殼使用, 正式產品顯示的是使用者拍攝的照片.
 */

/** 示意圖中央的固定文字. 真正的照片沒有這行字. */
internal const val SKETCH_LABEL = "示意照片"

/** 示意圖的長寬比; 一般手機相機照片為 4:3. */
internal const val SKETCH_ASPECT = 4f / 3f

/** 一張照片的示意圖, 在可用空間內以 4:3 完整顯示, 不裁切. [thumbnail] 為縮圖, 不標示文字. */
@Composable
internal fun PhotoSketch(
    photo: SamplePhoto,
    modifier: Modifier = Modifier,
    thumbnail: Boolean = false,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.aspectRatio(SKETCH_ASPECT), contentAlignment = Alignment.Center) {
            val hue = photo.hue
            Canvas(Modifier.matchParentSize()) {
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

private fun androidx.compose.ui.graphics.drawscope.DrawScope.ridge(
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
