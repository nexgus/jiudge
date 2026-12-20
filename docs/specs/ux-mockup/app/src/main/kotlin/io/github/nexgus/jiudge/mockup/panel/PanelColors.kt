package io.github.nexgus.jiudge.mockup.panel

import androidx.compose.ui.graphics.Color

/**
 * 狀態面板與模擬的系統畫面的色值. 這些顏色不屬於 UX 規格書, 刻意與產品的 M3 配色明顯不同,
 * 使客戶一眼可知面板不是產品的一部分. 產品畫面不得使用本檔的顏色.
 */
object PanelColors {
    /** 面板底色: 淡黃. */
    val background = Color(0xFFFFF4C2)

    /** 面板文字: 近黑. */
    val text = Color(0xFF1A1A1A)

    /** 次要文字. */
    val textDim = Color(0xFF5A5040)

    /** 警示斜紋的兩色: 黑與黃. */
    val stripeDark = Color(0xFF1A1A1A)
    val stripeLight = Color(0xFFFFC400)

    /** 選定的選項: 洋紅. */
    val accent = Color(0xFFD500F9)

    /** 選定選項上的文字. */
    val onAccent = Color(0xFFFFFFFF)

    /** 未選定選項的底色與框. */
    val chip = Color(0xFFFFFFFF)
    val chipBorder = Color(0xFF8A7A50)

    /** 分組標題列的底色. */
    val header = Color(0xFFFFE27A)

    /** 動作按鍵 (觸發事件) 的底色. */
    val action = Color(0xFF00897B)
    val onAction = Color(0xFFFFFFFF)

    /** 把手後方的遮罩. */
    val scrim = Color(0x66000000)
}
