package io.github.nexgus.jiudge.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** UX 表 3-1 的淺色值. 各角色皆指定, 避免 M3 的預設紫色系混入. */
internal val LightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF326941),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFB4F1BD),
        onPrimaryContainer = Color(0xFF18512B),
        inversePrimary = Color(0xFF99D4A2),
        secondary = Color(0xFF506352),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD3E8D2),
        onSecondaryContainer = Color(0xFF394B3B),
        tertiary = Color(0xFF3A656E),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFBDEAF4),
        onTertiaryContainer = Color(0xFF204D55),
        background = Color(0xFFF6FBF2),
        onBackground = Color(0xFF181D18),
        surface = Color(0xFFF6FBF2),
        onSurface = Color(0xFF181D18),
        surfaceVariant = Color(0xFFDDE5DA),
        onSurfaceVariant = Color(0xFF414941),
        surfaceTint = Color(0xFF326941),
        inverseSurface = Color(0xFF2D322C),
        inverseOnSurface = Color(0xFFEEF2EA),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF93000A),
        outline = Color(0xFF717970),
        outlineVariant = Color(0xFFC1C9BE),
        scrim = Color(0xFF000000),
        surfaceDim = Color(0xFFD7DBD3),
        surfaceBright = Color(0xFFF6FBF2),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF1F5ED),
        surfaceContainer = Color(0xFFEBEFE7),
        surfaceContainerHigh = Color(0xFFE5EAE1),
        surfaceContainerHighest = Color(0xFFDFE4DC),
    )

/** UX 表 3-1 的深色值. */
internal val DarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFF99D4A2),
        onPrimary = Color(0xFF003918),
        primaryContainer = Color(0xFF18512B),
        onPrimaryContainer = Color(0xFFB4F1BD),
        inversePrimary = Color(0xFF326941),
        secondary = Color(0xFFB7CCB7),
        onSecondary = Color(0xFF233426),
        secondaryContainer = Color(0xFF394B3B),
        onSecondaryContainer = Color(0xFFD3E8D2),
        tertiary = Color(0xFFA2CED8),
        onTertiary = Color(0xFF01363E),
        tertiaryContainer = Color(0xFF204D55),
        onTertiaryContainer = Color(0xFFBDEAF4),
        background = Color(0xFF101510),
        onBackground = Color(0xFFDFE4DC),
        surface = Color(0xFF101510),
        onSurface = Color(0xFFDFE4DC),
        surfaceVariant = Color(0xFF414941),
        onSurfaceVariant = Color(0xFFC1C9BE),
        surfaceTint = Color(0xFF99D4A2),
        inverseSurface = Color(0xFFDFE4DC),
        inverseOnSurface = Color(0xFF2D322C),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF8B9389),
        outlineVariant = Color(0xFF414941),
        scrim = Color(0xFF000000),
        surfaceDim = Color(0xFF101510),
        surfaceBright = Color(0xFF353A35),
        surfaceContainerLowest = Color(0xFF0B0F0B),
        surfaceContainerLow = Color(0xFF181D18),
        surfaceContainer = Color(0xFF1C211C),
        surfaceContainerHigh = Color(0xFF262B26),
        surfaceContainerHighest = Color(0xFF313631),
    )

/** UX 表 3-2 中會使用的延伸角色. 錄製容器色依 UX §3.5 不使用, 因此不建立. */
@Immutable
data class ExtendedColors(
    val record: Color,
    val onRecord: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

internal val LightExtendedColors =
    ExtendedColors(
        record = Color(0xFFB90C55),
        onRecord = Color(0xFFFFFFFF),
        warning = Color(0xFF835400),
        onWarning = Color(0xFFFFFFFF),
        warningContainer = Color(0xFFFFDDB5),
        onWarningContainer = Color(0xFF2A1800),
    )

internal val DarkExtendedColors =
    ExtendedColors(
        record = Color(0xFFFFB1C2),
        onRecord = Color(0xFF66002B),
        warning = Color(0xFFFFB957),
        onWarning = Color(0xFF462B00),
        warningContainer = Color(0xFF643F00),
        onWarningContainer = Color(0xFFFFDDB5),
    )
