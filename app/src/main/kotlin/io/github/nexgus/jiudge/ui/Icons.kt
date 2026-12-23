package io.github.nexgus.jiudge.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.R

/** 圖示的尺寸, 同時決定光學尺寸 (UX §3.8). */
enum class IconSize(
    val dp: Dp,
) {
    SMALL(20.dp),
    STANDARD(24.dp),
}

/** 一個圖示檔的條件. [dark] 為深色畫面使用的等級 -25. */
data class IconVariant(
    val filled: Boolean,
    val size: IconSize,
    val dark: Boolean,
)

/**
 * UX 表 3-6 的圖示. 只登記畫面實際用到的變體; 新增時把檔案放入 res/drawable 後在此登記.
 */
enum class JiudgeIcons(
    private val files: Map<IconVariant, Int>,
) {
    ERROR(outlined(R.drawable.ms_error, R.drawable.ms_error_dark)),
    WARNING(outlined(R.drawable.ms_warning, R.drawable.ms_warning_dark)),
    INFO(outlined(R.drawable.ms_info, R.drawable.ms_info_dark)),
    CHEVRON_RIGHT(outlined(R.drawable.ms_chevron_right, R.drawable.ms_chevron_right_dark)),
    ;

    /** 未登記的變體直接失敗, 不以其他填充或等級代替. */
    @DrawableRes
    fun resId(variant: IconVariant): Int = requireNotNull(files[variant]) { "圖示 $name 未登記 $variant 的檔案" }
}

/** 空心, 24 dp 的淺色與深色兩個檔案. */
private fun outlined(
    @DrawableRes light: Int,
    @DrawableRes dark: Int,
): Map<IconVariant, Int> =
    mapOf(
        IconVariant(filled = false, size = IconSize.STANDARD, dark = false) to light,
        IconVariant(filled = false, size = IconSize.STANDARD, dark = true) to dark,
    )

/**
 * @param contentDescription 無障礙名稱. 只有圖示的按鍵必須提供; 與文字並列時傳 null.
 * @param filled 開啟或選定時為實心.
 * @param dark 畫在不隨深淺色改變的底色上時由呼叫端指定.
 */
@Composable
fun JiudgeIcon(
    icon: JiudgeIcons,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    size: IconSize = IconSize.STANDARD,
    dark: Boolean = Jiudge.isDarkTheme,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        painter = painterResource(icon.resId(IconVariant(filled, size, dark))),
        contentDescription = contentDescription,
        modifier = modifier.size(size.dp),
        tint = tint,
    )
}

@LightDarkPreview
@Composable
private fun JiudgeIconPreview() {
    JiudgeTheme {
        Surface {
            Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JiudgeIcons.entries.forEach { JiudgeIcon(it, contentDescription = null) }
            }
        }
    }
}
