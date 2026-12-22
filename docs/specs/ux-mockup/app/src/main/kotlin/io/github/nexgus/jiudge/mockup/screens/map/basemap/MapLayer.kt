package io.github.nexgus.jiudge.mockup.screens.map.basemap

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import io.github.nexgus.jiudge.mockup.screens.map.MapCamera
import io.github.nexgus.jiudge.mockup.screens.map.MapProjection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** 圖片的寬與高為畫面的倍數, 使移動地圖時邊緣有預先畫好的內容. */
private const val LAYER_PAD = 1.3f

/**
 * 底圖的一層預先畫成的圖片. 地圖移動, 縮放與旋轉時, 以 [drawTo] 把圖片變換到目前的視角, 不需每幀重畫;
 * 背景重畫完成後以新的圖片取代. [proj] 為繪製圖片時的視角, 大小為圖片的大小.
 */
internal class MapLayer(
    private val bitmap: Bitmap,
    private val proj: MapProjection,
) {
    private val matrix = Matrix()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    fun drawTo(
        canvas: Canvas,
        now: MapProjection,
    ) {
        val w = proj.size.width.toFloat()
        val h = proj.size.height.toFloat()
        val src = floatArrayOf(0f, 0f, w, 0f, 0f, h)
        val dst = FloatArray(6)
        for (i in 0..2) {
            val p = now.toScreen(proj.toMap(Offset(src[2 * i], src[2 * i + 1])))
            dst[2 * i] = p.x
            dst[2 * i + 1] = p.y
        }
        matrix.setPolyToPoly(src, 0, dst, 0, 3)
        canvas.drawBitmap(bitmap, matrix, paint)
    }
}

/** 決定一層底圖內容的全部條件; 相同時不重畫. */
private data class LayerRequest(
    val camera: MapCamera,
    val size: IntSize,
    val density: Float,
    val key: Any?,
    val enabled: Boolean,
)

/**
 * 在背景執行緒以 [draw] 畫出一層底圖, 視角或 [key] 改變時重畫. 重畫期間發生的多次改變只取最後一次.
 * [enabled] 為 false 時不繪製. 第一張圖片完成之前為 null.
 */
@Composable
internal fun rememberMapLayer(
    proj: MapProjection,
    key: Any?,
    enabled: Boolean = true,
    draw: (Canvas, MapProjection) -> Unit,
): State<MapLayer?> {
    val layer = remember { mutableStateOf<MapLayer?>(null) }
    val current = rememberUpdatedState(LayerRequest(proj.camera, proj.size, proj.density, key, enabled))
    val drawNow = rememberUpdatedState(draw)
    LaunchedEffect(Unit) {
        // 兩張圖片輪流使用: 一張顯示時, 在另一張上繪製.
        val buffers = arrayOfNulls<Bitmap>(2)
        var next = 0
        snapshotFlow { current.value }.conflate().collect { p ->
            if (!p.enabled || p.size.width == 0 || p.size.height == 0) return@collect
            val size = IntSize((p.size.width * LAYER_PAD).roundToInt(), (p.size.height * LAYER_PAD).roundToInt())
            val padded = MapProjection(p.camera, size, p.density)
            val action = drawNow.value
            val bitmap =
                withContext(Dispatchers.Default) {
                    val b =
                        buffers[next]?.takeIf { it.width == size.width && it.height == size.height }
                            ?: Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
                    buffers[next] = b
                    b.eraseColor(Color.TRANSPARENT)
                    action(Canvas(b), padded)
                    b
                }
            layer.value = MapLayer(bitmap, padded)
            next = 1 - next
            // 換上新的圖片之後, 前一張可能仍在顯示, 等兩幀再重複使用.
            repeat(2) { withFrameNanos { } }
        }
    }
    return layer
}
