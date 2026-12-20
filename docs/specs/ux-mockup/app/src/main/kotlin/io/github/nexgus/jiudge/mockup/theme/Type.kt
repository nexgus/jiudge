package io.github.nexgus.jiudge.mockup.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** M3 的預設字級表, 字體為手機系統的預設字體 (UX §3.6). */
val JiudgeTypography = Typography()

/** 等寬數字 (tabular figures), 數值每秒更新時不左右跳動. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** 系統的等寬字體, 用於座標與定位資訊的數值. */
fun TextStyle.monospace(): TextStyle = copy(fontFamily = FontFamily.Monospace)

/**
 * UX 規格書表 3-5 的各用途字級, 以 [Jiudge.type] 取用.
 * 疊圖上的文字另需疊圖黑與 1.5 dp 白色描邊, 以 components/OverlayText.kt 的 OverlayText 繪製.
 */
class JiudgeTextStyles(
    t: Typography,
) {
    /** 全螢幕畫面的標題 (頂端應用程式列): 標題大. */
    val appBarTitle: TextStyle = t.titleLarge

    /** 對話框的標題: 標頭小. */
    val dialogTitle: TextStyle = t.headlineSmall

    /** 卡片與面板的標題, 統計畫面的摘要數值: 標題中. */
    val cardTitle: TextStyle = t.titleMedium

    /** 錄製狀態列, 資訊列與統計數據的數值: 標題中, 等寬數字. */
    val number: TextStyle = t.titleMedium.tabular()

    /** 錄製狀態列寬度不足時的數值 (UX §4.11): 標題小, 等寬數字. */
    val numberCompact: TextStyle = t.titleSmall.tabular()

    /** 一般內文, 清單的主文字, 訊息: 內文大. */
    val body: TextStyle = t.bodyLarge

    /** 清單的次文字, 說明, banner 的文字: 內文中. */
    val secondary: TextStyle = t.bodyMedium

    /** 按鍵的文字: 標籤大. */
    val button: TextStyle = t.labelLarge

    /** 按鍵列各鍵的文字, 標籤, 統計數據的項目名稱: 標籤中. */
    val label: TextStyle = t.labelMedium

    /** 疊圖上的文字 (里程標記, 總距離, 選擇的地點的名稱): 標籤中, 粗體. */
    val overlayLabel: TextStyle = t.labelMedium.copy(fontWeight = FontWeight.Bold)

    /** 座標與定位資訊的數值: 內文中, 等寬字體. */
    val coordinate: TextStyle = t.bodyMedium.monospace()
}
