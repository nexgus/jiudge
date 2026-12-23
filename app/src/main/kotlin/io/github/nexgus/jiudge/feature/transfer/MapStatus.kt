package io.github.nexgus.jiudge.feature.transfer

/** 地圖畫面的狀態 (PES 表 11-3), 即地圖狀態, 編輯, 量測與符號說明. */
enum class MapMode { MAP, EDITING, MEASURE, SYMBOL }

/**
 * 決定可否立即匯入的地圖畫面的情形 (PIS §6.4).
 *
 * @property hasDialog 畫面上有任何對話框, 不含 [ImportCoordinator] 自己的對話框.
 * @property isCalculating 路線計算中.
 */
data class MapStatus(
    val mode: MapMode = MapMode.MAP,
    val hasDialog: Boolean = false,
    val isCalculating: Boolean = false,
)
