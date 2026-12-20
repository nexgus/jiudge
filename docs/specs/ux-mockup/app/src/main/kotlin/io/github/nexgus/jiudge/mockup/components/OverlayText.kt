package io.github.nexgus.jiudge.mockup.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.theme.Jiudge

/**
 * 疊圖上的文字 (UX 表 3-5 最後一列): 標籤中, 粗體, 疊圖黑, 加 1.5 dp 的白色描邊.
 * 用於里程標記, 終點的總距離與選擇的地點固定顯示的名稱.
 */
@Composable
fun OverlayText(
    text: String,
    modifier: Modifier = Modifier,
) {
    val style = Jiudge.type.overlayLabel
    val strokePx = with(LocalDensity.current) { 3.dp.toPx() }
    Box(modifier) {
        Text(text, style = style.copy(color = Jiudge.overlay.stroke, drawStyle = Stroke(width = strokePx)))
        Text(text, style = style.copy(color = Jiudge.overlay.overlayBlack))
    }
}
