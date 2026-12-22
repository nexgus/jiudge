package io.github.nexgus.jiudge.mockup.nav

import io.github.nexgus.jiudge.mockup.data.PathPoint
import java.io.Serializable

/** PES 表 11-1 的六個畫面. 參數皆可序列化, 隨畫面堆疊跨旋轉保留. */
sealed interface Screen : Serializable {
    /** 下載畫面. */
    data object Download : Screen

    /** 地圖畫面. */
    data object Map : Screen

    /** 檔案管理畫面. */
    data object Files : Screen

    /**
     * 統計畫面.
     *
     * @param target 統計的對象.
     * @param from 開啟它的畫面; 關閉鍵與返回鍵回到該畫面 (PES 表 11-1). 畫面堆疊已保證返回正確,
     *   本參數供畫面判斷 (例如本次錄製與編輯中的規劃路線停用 "存成圖片").
     */
    data class Stats(
        val target: StatsTarget,
        val from: StatsFrom,
    ) : Screen

    /**
     * 照片檢視畫面.
     *
     * @param pathId 照片所屬的錄製軌跡; 本次錄製為 [CURRENT_RECORDING].
     * @param photoIds 可檢視的照片, 即所點選的照片標記代表的照片, 依拍攝時間排列.
     * @param index 起始的照片在 [photoIds] 中的索引.
     */
    data class Photo(
        val pathId: String,
        val photoIds: List<String>,
        val index: Int = 0,
    ) : Screen

    /** 出發前檢查畫面. */
    data object Preflight : Screen

    companion object {
        /** [Photo.pathId] 指本次錄製. */
        const val CURRENT_RECORDING = "current-recording"
    }
}

/** 統計畫面的開啟來源 (PES 表 11-1). */
enum class StatsFrom {
    /** 檔案管理畫面的 "更多" 選單. */
    FILES,

    /** 地圖畫面的路線卡, 錄製面板或編輯中的 "統計". */
    MAP,
}

/** 統計畫面的對象 (PES 第 8 章). */
sealed interface StatsTarget : Serializable {
    /** 已儲存的規劃路線或錄製軌跡. */
    data class Saved(
        val pathId: String,
    ) : StatsTarget

    /** 本次錄製 (錄製面板的 "本次統計"), 內容取自 MockState.liveParts. 標題為 "本次錄製". */
    data object CurrentRecording : StatsTarget

    /**
     * 編輯中的規劃路線 (編輯中的 "統計"), 包含尚未儲存的變更.
     *
     * @param originalPathId 被編輯的既有規劃路線; 新規劃為 null, 標題為 "新規劃".
     * @param parts 開啟當下的點列 (統計畫面顯示開啟當下的內容, PES 第 8 章).
     */
    data class EditingPlan(
        val originalPathId: String?,
        val parts: List<List<PathPoint>>,
    ) : StatsTarget
}

/**
 * 畫面堆疊中的一層. [id] 每次推入時遞增, 作為該層局部狀態的保存鍵;
 * [args] 為情境指定的局部狀態參數, 由該畫面自行解讀, 一般為空.
 */
data class NavEntry(
    val id: Int,
    val screen: Screen,
    val args: Map<String, String> = emptyMap(),
) : Serializable
