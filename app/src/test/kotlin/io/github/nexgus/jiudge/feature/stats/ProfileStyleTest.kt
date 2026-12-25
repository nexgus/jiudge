package io.github.nexgus.jiudge.feature.stats

import androidx.compose.ui.graphics.toArgb
import io.github.nexgus.jiudge.R
import io.github.nexgus.jiudge.core.profile.ChartColors
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.IconVariant
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.LightColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ProfileStyleTest {
    @Test
    fun `figure takes the light values whatever the theme of the phone`() {
        assertFalse(IS_PROFILE_DARK)
        val expected =
            ChartColors(
                grid = LightColors.outlineVariant.toArgb(),
                label = LightColors.onSurfaceVariant.toArgb(),
                cursor = LightColors.onSurface.toArgb(),
                halo = LightColors.surface.toArgb(),
                junction = LightColors.outline.toArgb(),
            )
        assertEquals(expected, ProfileChartColors)
    }

    @Test
    fun `close cursor icon on the figure is the light file`() {
        val variant = IconVariant(filled = false, size = IconSize.STANDARD, dark = IS_PROFILE_DARK)
        assertEquals(R.drawable.ms_close, JiudgeIcons.CLOSE.resId(variant))
    }
}
