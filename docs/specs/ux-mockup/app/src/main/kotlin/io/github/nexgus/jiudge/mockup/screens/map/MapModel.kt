package io.github.nexgus.jiudge.mockup.screens.map

import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.Place
import java.io.Serializable

/** 地圖畫面的四種狀態 (PES 圖 11-2). 地圖狀態依錄製與否另分兩種按鍵列 (PES 表 11-3). */
internal enum class MapMode { MAP, EDIT, MEASURE, IDENTIFY }

/** 地點卡的內容: 地點搜尋的結果, 或座標的結果 (PES 表 11-4). */
internal data class PlaceHit(
    val name: String?,
    val category: String?,
    val ele: Int?,
    val district: String?,
    val coord: CoordResult?,
    val point: MapPoint,
) : Serializable {
    /** 地圖上固定顯示的名稱; 座標的結果沒有名稱. */
    val label: String? get() = name

    companion object {
        fun of(p: Place) = PlaceHit(p.name, p.category.label, p.ele, p.district, null, p.at)

        fun of(c: CoordResult) = PlaceHit(null, null, null, Coordinates.district(c.at), c, c.at)
    }
}

/** 地圖狀態中的卡片與面板 (PES 表 11-4). 同一時間只有一個. */
internal sealed interface MapCard : Serializable {
    /** 路線卡. [fromList] 為由路線清單開啟, 返回鍵回到路線清單. */
    data class Route(
        val pathId: String,
        val fromList: Boolean,
    ) : MapCard

    data object RouteList : MapCard

    data object RecordingPanel : MapCard

    data class PlaceCard(
        val hit: PlaceHit,
    ) : MapCard

    data class CoordCard(
        val at: MapPoint,
    ) : MapCard
}

/** 地圖畫面自己的對話框. */
internal sealed interface MapDialog : Serializable {
    data object Settings : MapDialog

    data object About : MapDialog

    data object LocationInfo : MapDialog

    data object Guidance : MapDialog

    data class GuidanceDirection(
        val pathId: String,
    ) : MapDialog

    data object PauseConfirm : MapDialog

    /** "結束錄製". [error] 為名稱重複後重新顯示; [discardAsk] 為 "不儲存" 的確認疊在其上. */
    data class EndRecording(
        val error: Boolean = false,
        val discardAsk: Boolean = false,
        val name: String? = null,
    ) : MapDialog

    data object UnsavedRecording : MapDialog

    data object UnsavedPlan : MapDialog

    data class PlanSave(
        val error: Boolean = false,
        val name: String? = null,
    ) : MapDialog

    data object PlanDiscard : MapDialog

    /**
     * "匯入 GPX" 的名稱對話框; [sample] 為 SampleData.importableGpx 的索引.
     * 名稱欄對話框的 [name] 為名稱重複後重新顯示時保留的輸入.
     */
    data class ImportName(
        val sample: Int,
        val error: Boolean = false,
        val name: String? = null,
    ) : MapDialog

    data class ChooseRoute(
        val ids: List<String>,
    ) : MapDialog

    data class Candidates(
        val hits: List<SymbolHit>,
    ) : MapDialog
}

/** 規劃路線的編輯 (PES §5.2). [originalId] 為被編輯的既有規劃路線; 新規劃為 null. */
internal data class EditSession(
    val originalId: String?,
    val doc: PlanDoc,
    val changed: Boolean = false,
    /** 被編輯者原本在已開啟路線中的位置, 取消時放回. */
    val originalIndex: Int = -1,
) : Serializable

/** 移動一點的步驟. [before] 為進入前的內容; 取消移動即回到它 (由 "插入點" 進入時, 插入的點一併撤銷). */
internal data class Moving(
    val part: Int,
    val idx: Int,
    val before: PlanDoc,
) : Serializable

/**
 * 在視角 [camera] 下是否看得到現在位置. 視角與 [camera] 不同時, 表示地圖已被移動, 須重新判斷.
 *
 * @param seen 看得到現在位置, 或它在視角不變的期間走出了畫面.
 * @param placedNearEdge 地圖移動後現在位置即在邊緣附近, 走出畫面前不移回中央.
 */
internal data class LocationWatch(
    val camera: MapCamera,
    val seen: Boolean,
    val placedNearEdge: Boolean,
) : Serializable

/** 地圖畫面的局部狀態, 跨旋轉與畫面切換保留. */
internal data class MapLocal(
    val mode: MapMode = MapMode.MAP,
    val card: MapCard? = null,
    val dialog: MapDialog? = null,
    val menuOpen: Boolean = false,
    val searchOpen: Boolean = false,
    /** 本次執行期間上一次的關鍵字 (PES 表 4-7 步驟 1). */
    val searchQuery: String = "",
    /** 按鍵隱藏 (PES §11.4). */
    val hidden: Boolean = false,
    /** 按下定位鍵或開始錄製時尚未取得定位; 取得後把地圖移到現在位置一次. 使用者先移動地圖即取消. */
    val centerPending: Boolean = false,
    /** 錄製中自動移動地圖的依據. */
    val watch: LocationWatch? = null,
    val edit: EditSession? = null,
    val measure: PlanDoc? = null,
    val moving: Moving? = null,
    /** 使用者指定的地點 (搜尋結果, 座標結果, 長按之處) 與固定顯示的名稱. */
    val pin: MapPoint? = null,
    val pinLabel: String? = null,
    /** 符號卡顯示中的符號. */
    val symbol: SymbolHit? = null,
    /** 候選清單的各候選 (地圖以小點標示). */
    val candidates: List<SymbolHit> = emptyList(),
    /** 路線計算中 (情境指定時持續到按返回鍵). */
    val busy: Boolean = false,
    /** 讀取 GPX 檔中. */
    val reading: Boolean = false,
    /** 下一次匯入使用的範例檔案. */
    val importSample: Int = 0,
    /** 已為匯入要求過所有檔案存取權. */
    val askedFileForImport: Boolean = false,
    /** 進入地圖畫面時的處理 (未儲存的錄製與規劃, 情境的動作) 已完成. */
    val entryDone: Boolean = false,
    /** 未儲存的規劃的對話框待顯示 (接在未儲存的錄製之後). */
    val pendingUnsavedPlan: Boolean = false,
    val planDraftOriginalId: String? = null,
) : Serializable
