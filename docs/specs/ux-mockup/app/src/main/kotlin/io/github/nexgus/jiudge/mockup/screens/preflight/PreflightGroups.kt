package io.github.nexgus.jiudge.mockup.screens.preflight

/**
 * 出發前檢查畫面的分組標題. PES 表 11-8 沒有規定分組標題; 前兩個沿用 PES §11.8 內文對項目的稱呼,
 * 地圖版本單獨一組, 以第 3 章的 "地圖資料" 稱之.
 */
internal object PreflightGroups {
    const val GROUP_REQUIRED = "必要項目"
    const val GROUP_RECOMMENDED = "建議項目"
    const val GROUP_MAP = "地圖資料"
}
