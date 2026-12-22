package io.github.nexgus.jiudge.mockup.screens.map.basemap

import androidx.compose.ui.graphics.Color

/**
 * 底圖的配色, 道路與步道採用魯地圖 (RudyMap) 的顏色, 其餘自行選定.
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
    const val TINT_BASE_M = 0.0
    const val TINT_STEP_M = 100.0

    /** 海與水域. */
    val water = Color(0xFFBFDDF2)

    /** 主曲線與計曲線. */
    val contour = Color(0xFFC9A47E)
    val contourIndex = Color(0xFFA77A4E)

    /** 計曲線的海拔標註與其光暈. */
    val contourLabel = Color(0xFF8C5E34)
    val labelHalo = Color(0xE6FBF8EE)

    val river = Color(0xFF4F9FDE)
    val riverLabel = Color(0xFF2F78B8)

    /*
     * 道路, 步道與鐵路的顏色取自魯地圖 (RudyMap) 的樣式檔 MOI_OSM.xml. 該樣式以 Tobias Kühn 的 OpenAndroMaps Elevate 樣式為基礎,
     * 採用創用 CC 姓名標示-非商業性-相同方式分享 3.0 授權. BaseMapDrawer.kt 的線寬與虛線亦同.
     */

    /** 道路的外框與各等級的填色. */
    val roadCasing = Color(0xFF222222)
    val roadTrunk = Color(0xFFF9827F)
    val roadPrimary = Color(0xFFFEDD00)
    val roadSecondary = Color(0xFFFCD116)
    val roadTertiary = Color(0xFFFFD69B)
    val roadLocal = Color(0xFFE0E0E0)

    /** 產業道路. */
    val trackCasing = Color(0xFF664329)
    val track = Color(0xFFD9D0C7)
    val trackPaved = Color(0xFFFFFFFF)
    val cycleway = Color(0xFF0080FF)

    val railwayCasing = Color(0xFF333333)
    val railwayGap = Color(0xFFE6E6E6)
    val railway = Color(0xFF101820)

    /** 步道與階梯, 艱難路線, 健行路線的粉紅底. */
    val trail = Color(0xFFE10600)
    val trailHard = Color(0xFF700300)
    val hikingRoute = Color(0x80E1726F)

    /** 道路與步道的名稱, 健行路線的編號或名稱. */
    val pathLabel = Color(0xFF000000)
    val hikingRouteLabel = Color(0xFFCC0048)

    /** 山頭的三角形, 山名與海拔. */
    val peak = Color(0xFF2E2420)
    val peakLabel = Color(0xFF2E2420)

    /** 觀景點與景點的圓點和名稱, 以及聚落的名稱. */
    val spotLabel = Color(0xFF5B4B8A)
    val settlementLabel = Color(0xFF3A3A3A)
}
