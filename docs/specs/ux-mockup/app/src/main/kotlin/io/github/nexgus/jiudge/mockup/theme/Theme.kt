package io.github.nexgus.jiudge.mockup.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalIsDark = staticCompositionLocalOf { false }
private val LocalExtendedColors = staticCompositionLocalOf { LightExtended }
private val LocalSlopeColors = staticCompositionLocalOf { SlopeMapAndLight }

/**
 * 空殼 App 的佈景. [dark] 由根畫面依狀態面板的深淺色覆蓋或系統設定決定,
 * 各畫面與元件一律以 [Jiudge.isDark] 判斷深淺色, 不呼叫 isSystemInDarkTheme().
 */
@Composable
fun JiudgeTheme(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalIsDark provides dark,
        LocalExtendedColors provides if (dark) DarkExtended else LightExtended,
        LocalSlopeColors provides if (dark) SlopeDark else SlopeMapAndLight,
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = JiudgeTypography,
            content = content,
        )
    }
}

/** 取用 M3 以外的色彩角色與字級. */
object Jiudge {
    /** 目前是否以深色顯示 (已含狀態面板的覆蓋). */
    val isDark: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalIsDark.current

    /** UX 表 3-2 的延伸角色 (錄製, 警示), 依深淺色. */
    val ext: ExtendedColors
        @Composable @ReadOnlyComposable
        get() = LocalExtendedColors.current

    /** UX 表 3-3 的疊圖色, 只有一套, 不隨深淺色改變. */
    val overlay: OverlayColors
        get() = Overlay

    /** 畫面上的坡度色 (剖面圖, 統計數據), 依深淺色. */
    val slope: SlopeColors
        @Composable @ReadOnlyComposable
        get() = LocalSlopeColors.current

    /** 地圖上的坡度色, 不隨深淺色改變. */
    val slopeOnMap: SlopeColors
        get() = SlopeMapAndLight

    /** UX 表 3-5 的各用途字級. */
    val type: JiudgeTextStyles
        @Composable @ReadOnlyComposable
        get() = JiudgeTextStyles(MaterialTheme.typography)
}
