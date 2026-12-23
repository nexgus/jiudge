package io.github.nexgus.jiudge.ui

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** 等寬數字 (tabular figures), 數值每秒更新時不左右跳動. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** 系統的等寬字體, 用於座標與定位資訊的數值. */
fun TextStyle.monospace(): TextStyle = copy(fontFamily = FontFamily.Monospace)

/** UX 表 3-5 各用途的字級. 單位為 sp, 隨手機的字級設定縮放. */
@Immutable
class JiudgeTextStyles(
    typography: Typography,
) {
    val appBarTitle: TextStyle = typography.titleLarge
    val dialogTitle: TextStyle = typography.headlineSmall

    /** 卡片與面板的標題, 統計畫面的摘要數值. */
    val cardTitle: TextStyle = typography.titleMedium

    /** 錄製狀態列, 資訊列與統計數據的數值. */
    val number: TextStyle = typography.titleMedium.tabular()

    /** 錄製狀態列寬度不足時的數值 (UX §4.11). */
    val numberCompact: TextStyle = typography.titleSmall.tabular()

    /** 一般內文, 清單的主文字, 訊息. */
    val body: TextStyle = typography.bodyLarge

    /** 清單的次文字, 說明, banner 的文字. */
    val secondary: TextStyle = typography.bodyMedium

    val button: TextStyle = typography.labelLarge

    /** 按鍵列各鍵的文字, 標籤, 統計數據的項目名稱. */
    val label: TextStyle = typography.labelMedium

    /** 圖片底部的來源標示. */
    val attribution: TextStyle = typography.labelSmall

    /** 疊圖上的文字. 疊圖黑與白色描邊由繪製端處理. */
    val overlayLabel: TextStyle = typography.labelMedium.copy(fontWeight = FontWeight.Bold)

    /** 座標與定位資訊的數值. */
    val coordinate: TextStyle = typography.bodyMedium.monospace()
}
