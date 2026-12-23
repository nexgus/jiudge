package io.github.nexgus.jiudge.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalDarkTheme = staticCompositionLocalOf { false }
private val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

/**
 * 全 App 的佈景, 不使用動態配色.
 *
 * @param darkTheme 依手機的深色模式; 存成圖片一律傳 false (UX §7.1).
 */
@Composable
fun JiudgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalExtendedColors provides if (darkTheme) DarkExtendedColors else LightExtendedColors,
    ) {
        MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
    }
}

/** M3 以外的設計值. */
object Jiudge {
    val isDarkTheme: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalDarkTheme.current

    val extendedColors: ExtendedColors
        @Composable @ReadOnlyComposable
        get() = LocalExtendedColors.current

    val textStyles: JiudgeTextStyles
        @Composable @ReadOnlyComposable
        get() = JiudgeTextStyles(MaterialTheme.typography)
}
