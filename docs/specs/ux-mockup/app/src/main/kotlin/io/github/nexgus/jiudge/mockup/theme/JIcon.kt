package io.github.nexgus.jiudge.mockup.theme

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/**
 * UX 規格書 §3.8 的圖示.
 *
 * @param sym 表 3-6 的圖示.
 * @param contentDescription 無障礙名稱; 與文字並列的圖示傳 null.
 * @param filled 實心 (填充 1), 表示開啟或選定; 預設空心.
 * @param small 光學尺寸 20, 用於小於 24 dp 的圖示; 預設 24.
 * @param dark 是否取等級 -25 的檔案. 預設依 [Jiudge.isDark]; 畫在地圖疊圖上 (不隨深淺色改變) 的圖示傳 false.
 * @param tint 顏色; 預設為目前的內容色.
 */
@Composable
fun JIcon(
    sym: Sym,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    small: Boolean = false,
    dark: Boolean = Jiudge.isDark,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        painter = painterResource(sym.resId(filled = filled, small = small, dark = dark)),
        contentDescription = contentDescription,
        modifier = modifier.size(if (small) 20.dp else 24.dp),
        tint = tint,
    )
}
