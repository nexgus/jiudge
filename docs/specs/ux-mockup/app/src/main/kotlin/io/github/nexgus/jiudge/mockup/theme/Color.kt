package io.github.nexgus.jiudge.mockup.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/*
 * 空殼 App 的全部產品色值皆在本檔, 取自 UX 規格書表 3-1 至表 3-4.
 * 其他檔案只以角色名稱取色 (MaterialTheme.colorScheme, Jiudge.ext, Jiudge.overlay, Jiudge.slope),
 * 不寫色值. 狀態面板的色值不屬於 UX 規格書, 另寫於 panel/PanelColors.kt.
 */

/** UX 規格書表 3-1 的淺色值, 36 個角色全部填入. */
val LightScheme: ColorScheme =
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

/** UX 規格書表 3-1 的深色值, 36 個角色全部填入. */
val DarkScheme: ColorScheme =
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

/** UX 規格書表 3-2 的延伸色彩角色 (錄製, 警示). 錄製容器色依 §3.5 規則 3 不使用, 仍列出以與表一致. */
@Immutable
data class ExtendedColors(
    val record: Color,
    val onRecord: Color,
    val recordContainer: Color,
    val onRecordContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

val LightExtended =
    ExtendedColors(
        record = Color(0xFFB90C55),
        onRecord = Color(0xFFFFFFFF),
        recordContainer = Color(0xFFFFD9DF),
        onRecordContainer = Color(0xFF3F0018),
        warning = Color(0xFF835400),
        onWarning = Color(0xFFFFFFFF),
        warningContainer = Color(0xFFFFDDB5),
        onWarningContainer = Color(0xFF2A1800),
    )

val DarkExtended =
    ExtendedColors(
        record = Color(0xFFFFB1C2),
        onRecord = Color(0xFF66002B),
        recordContainer = Color(0xFF8F003F),
        onRecordContainer = Color(0xFFFFD9DF),
        warning = Color(0xFFFFB957),
        onWarning = Color(0xFF462B00),
        warningContainer = Color(0xFF643F00),
        onWarningContainer = Color(0xFFFFDDB5),
    )

/**
 * UX 規格書表 3-3 的疊圖色. 地圖不隨深淺色改變, 因此只有一套.
 * [planPurpleLight] 與 [measureGray] 為規劃路線與量測的深淺相間色帶中較淺的一色.
 * [guideBand] 已含 45% 不透明度.
 */
@Immutable
data class OverlayColors(
    val stroke: Color,
    val recordingTrack: Color,
    val trackBlue: Color,
    val planPurple: Color,
    val planPurpleLight: Color,
    val overlayBlack: Color,
    val measureGray: Color,
    val guideBand: Color,
    val locationBlue: Color,
    val staleGray: Color,
    val pickedPlace: Color,
    val routeStart: Color,
)

val Overlay =
    OverlayColors(
        stroke = Color(0xFFFFFFFF),
        recordingTrack = Color(0xFFB90C55),
        trackBlue = Color(0xFF1565C0),
        planPurple = Color(0xFF6A1B9A),
        planPurpleLight = Color(0xFFD9C3E6),
        overlayBlack = Color(0xFF212121),
        measureGray = Color(0xFFD0D0D0),
        guideBand = Color(0xFF00B8D4).copy(alpha = 0.45f),
        locationBlue = Color(0xFF1A73E8),
        staleGray = Color(0xFF757575),
        pickedPlace = Color(0xFF326941),
        routeStart = Color(0xFF2E7D32),
    )

/** UX 規格書表 3-4 的坡度色, 依 PES 表 7-2 的五級. */
@Immutable
data class SlopeColors(
    val steepUp: Color,
    val up: Color,
    val flat: Color,
    val down: Color,
    val steepDown: Color,
) {
    fun of(grade: SlopeGrade): Color =
        when (grade) {
            SlopeGrade.STEEP_UP -> steepUp
            SlopeGrade.UP -> up
            SlopeGrade.FLAT -> flat
            SlopeGrade.DOWN -> down
            SlopeGrade.STEEP_DOWN -> steepDown
        }
}

/** 地圖與淺色畫面的坡度色. 地圖上的路線一律用這一組. */
val SlopeMapAndLight =
    SlopeColors(
        steepUp = Color(0xFF8D2A0E),
        up = Color(0xFFE65100),
        flat = Color(0xFF8A8F94),
        down = Color(0xFF2F6FDB),
        steepDown = Color(0xFF1A237E),
    )

/** 深色畫面的坡度色 (剖面圖與統計數據). */
val SlopeDark =
    SlopeColors(
        steepUp = Color(0xFFFF7043),
        up = Color(0xFFFFCA28),
        flat = Color(0xFF9E9E9E),
        down = Color(0xFF81D4FA),
        steepDown = Color(0xFF5C6BC0),
    )

/** PES 表 7-2 的坡度分級. */
enum class SlopeGrade(
    val label: String,
) {
    STEEP_UP("陡上坡"),
    UP("上坡"),
    FLAT("平緩"),
    DOWN("下坡"),
    STEEP_DOWN("陡下坡"),
    ;

    companion object {
        /** 依坡度 (度, 上坡為正) 分級. */
        fun of(degrees: Double): SlopeGrade =
            when {
                degrees >= 16.0 -> STEEP_UP
                degrees >= 4.0 -> UP
                degrees > -4.0 -> FLAT
                degrees > -16.0 -> DOWN
                else -> STEEP_DOWN
            }
    }
}
