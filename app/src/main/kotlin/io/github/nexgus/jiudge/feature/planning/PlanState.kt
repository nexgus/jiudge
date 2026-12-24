package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.overlay.PaintedPath
import io.github.nexgus.jiudge.core.overlay.PathStyleKind
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages

/** @property keys 按鍵列的按鍵, 由左至右 (PES 表 11-3). */
enum class PlanMode(
    internal val keys: List<PlanKey>,
) {
    EDITING(listOf(PlanKey.ADD, PlanKey.REMOVE_LAST, PlanKey.STATS, PlanKey.SAVE, PlanKey.CANCEL)),
    MEASURE(listOf(PlanKey.ADD, PlanKey.REMOVE_LAST, PlanKey.END_MEASURE)),
}

/** 資訊列的數值. 沒有高程資料, 或尚未計算完成時, 爬升與下降為 null. */
internal data class PlanTotals(
    val distanceM: Double,
    val ascentM: Double?,
    val descentM: Double?,
)

/** 進行中的路線計算, 由 "加入一點" 發起. 以物件辨識, 使已停止的計算結束時不影響之後的計算. */
internal class PlanOperation

/**
 * 規劃路線的編輯或量測的內容.
 *
 * @property editedFile 被編輯的路線檔案. 編輯期間它仍在已開啟路線的清單中, 地圖不顯示 (PIS §2.8).
 * @property isChanged 有未儲存的變更. 量測一律為 false.
 */
internal data class PlanState(
    val mode: PlanMode,
    val doc: PlanDoc,
    val editedFile: String? = null,
    val isChanged: Boolean = false,
    val operation: PlanOperation? = null,
    val totals: PlanTotals = PlanTotals(doc.lengthM, null, null),
) {
    val isComputing: Boolean get() = operation != null

    /** 供疊圖繪製. 沒有任何點時各清單為空, 其他路線仍依它變淡. */
    val painted: PaintedPath
        get() =
            PaintedPath(
                kind = if (mode == PlanMode.EDITING) PathStyleKind.EDITING else PathStyleKind.MEASURE,
                parts = doc.parts,
                points = doc.pathPoints,
            )

    /** 按鍵列的項目, 由左至右. */
    val keys: List<PlanKeyItem> get() = mode.keys.map { PlanKeyItem(it, isEnabled(it), isBusy = isComputing && it == PlanKey.ADD) }

    private fun isEnabled(key: PlanKey): Boolean =
        !isComputing &&
            when (key) {
                PlanKey.REMOVE_LAST -> doc.canRemoveLast
                PlanKey.STATS, PlanKey.SAVE -> doc.hasRoute
                PlanKey.ADD, PlanKey.CANCEL, PlanKey.END_MEASURE -> true
            }
}

internal enum class PlanKey(
    val icon: JiudgeIcons,
    val label: String,
) {
    ADD(JiudgeIcons.ADD_LOCATION, Messages.Planning.ADD_POINT),
    REMOVE_LAST(JiudgeIcons.UNDO, Messages.Planning.REMOVE_LAST),
    STATS(JiudgeIcons.ELEVATION, Messages.Planning.STATS),
    SAVE(JiudgeIcons.SAVE, Messages.Planning.SAVE),
    CANCEL(JiudgeIcons.CLOSE, Messages.Planning.CANCEL),
    END_MEASURE(JiudgeIcons.CLOSE, Messages.Planning.END_MEASURE),
}

/**
 * 按鍵列的一個項目.
 *
 * @property isBusy 路線計算進行中, 圖示改為進度指示器 (UX §4.6).
 */
internal data class PlanKeyItem(
    val key: PlanKey,
    val isEnabled: Boolean,
    val isBusy: Boolean,
)

/** 規劃與量測的對話框. */
internal sealed interface PlanDialog {
    /** 未儲存的規劃. */
    data object Draft : PlanDialog

    data object Discard : PlanDialog

    /**
     * 儲存既有的規劃路線時, 選擇存檔或另存新檔.
     *
     * @property name 既有的規劃路線的名稱.
     * @property isSaving 寫入中, 對話框的按鍵不起作用.
     */
    data class Choose(
        val name: String,
        val isSaving: Boolean = false,
    ) : PlanDialog

    /**
     * 輸入名稱並存成新的規劃路線.
     *
     * @property name 名稱欄的內容.
     * @property isCopy 由另存新檔開啟.
     * @property isNameTaken 名稱重複而重新顯示.
     * @property isSaving 寫入中, 對話框的按鍵不起作用.
     */
    data class Save(
        val name: String,
        val isCopy: Boolean = false,
        val isNameTaken: Boolean = false,
        val isSaving: Boolean = false,
    ) : PlanDialog

    data class Failure(
        val title: String,
        val message: String,
    ) : PlanDialog
}
