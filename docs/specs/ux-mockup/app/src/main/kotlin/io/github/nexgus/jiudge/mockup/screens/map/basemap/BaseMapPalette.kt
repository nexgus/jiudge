package io.github.nexgus.jiudge.mockup.screens.map.basemap

import androidx.compose.ui.graphics.Color

/**
 * 假地圖 (底圖) 的配色, 以台灣常見登山地形圖的慣例自行選定, 不取自任何既有地圖的樣式.
 * 底圖的顏色由地圖樣式決定, 不屬於 UX 規格書的色彩角色, 也不隨深淺色改變.
 * 產品畫面的元件與疊圖不得使用本檔的顏色.
 */
object BaseMapPalette {
    /** 涵蓋範圍以外的空白 (PES §3.1). */
    val outside = Color(0xFFF7F7F5)

    /** 地形資料尚未算好時的陸地底色. */
    val land = Color(0xFFF1EEDD)

    /** 依海拔分層的底色, 由低而高, 每層 [TINT_STEP_M] 公尺, 第一層起於 [TINT_BASE_M]. */
    val tints =
        listOf(
            Color(0xFFE6EFD6),
            Color(0xFFEDF1D6),
            Color(0xFFF2F0D6),
            Color(0xFFF4ECD2),
            Color(0xFFF2E5CC),
            Color(0xFFEFDFC8),
            Color(0xFFEBD9C6),
            Color(0xFFE8D4C4),
        )
    const val TINT_BASE_M = 2700.0
    const val TINT_STEP_M = 100.0

    /** 主曲線與計曲線. */
    val contour = Color(0xFFC9A47E)
    val contourIndex = Color(0xFFA77A4E)

    /** 計曲線的海拔標註與其光暈. */
    val contourLabel = Color(0xFF8C5E34)
    val labelHalo = Color(0xE6FBF8EE)

    val river = Color(0xFF4F9FDE)
    val riverLabel = Color(0xFF2F78B8)

    /** 主要道路: 橙色填色加深色外框. */
    val roadMajor = Color(0xFFF2A541)
    val roadMajorCasing = Color(0xFF9A5A12)

    /** 次要道路: 淡黃填色加灰色外框. */
    val roadMinor = Color(0xFFFFF4B8)
    val roadMinorCasing = Color(0xFF8F8A80)
    val roadLabel = Color(0xFF5A3A12)

    /** 步道 (實線與虛線同色, 以線型區分). */
    val trail = Color(0xFFB2342A)
    val trailLabel = Color(0xFF8A2A22)

    /** 階梯符號的短橫線. */
    val steps = Color(0xFF3E2A1E)

    /** 山頭的三角形, 山名與海拔. */
    val peak = Color(0xFF2E2420)
    val peakLabel = Color(0xFF2E2420)
}
