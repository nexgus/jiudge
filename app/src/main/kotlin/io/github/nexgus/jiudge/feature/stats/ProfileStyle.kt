package io.github.nexgus.jiudge.feature.stats

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import io.github.nexgus.jiudge.core.profile.ChartColors
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightColors

/*
 * 剖面圖的圖面不隨手機的深色模式改變 (UX 第 6 章, PIS §5.10), 使坡度色與地圖相同.
 */

/** 圖面是否使用深色畫面的值. 配色, 延伸色彩與圖示的檔案皆依此值. */
internal const val IS_PROFILE_DARK = false

/** 剖面圖的顏色, 供統計畫面與存成的圖片共用. */
internal val ProfileChartColors: ChartColors = LightColors.chartColors()

/** 包住圖面與游標的資訊方塊. 資訊方塊不論位於何處皆屬之. */
@Composable
internal fun ProfileTheme(content: @Composable () -> Unit) = JiudgeTheme(darkTheme = IS_PROFILE_DARK, content = content)

private fun ColorScheme.chartColors(): ChartColors =
    ChartColors(
        grid = outlineVariant.toArgb(),
        label = onSurfaceVariant.toArgb(),
        cursor = onSurface.toArgb(),
        halo = surface.toArgb(),
        junction = outline.toArgb(),
    )
