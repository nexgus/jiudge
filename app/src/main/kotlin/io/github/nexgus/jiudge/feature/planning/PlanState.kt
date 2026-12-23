package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.overlay.CrosshairTarget
import io.github.nexgus.jiudge.core.overlay.PaintedPath
import io.github.nexgus.jiudge.core.overlay.PathStyleKind
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages

enum class PlanMode { EDITING, MEASURE }

/** 資訊列的數值. 沒有高程資料, 或尚未計算完成時, 爬升與下降為 null. */
internal data class PlanTotals(
    val distanceM: Double,
    val ascentM: Double?,
    val descentM: Double?,
)

/**
 * 移動一點的步驟.
 *
 * @property doc 步驟中顯示的內容. 由 "插入點" 進入時含插入的點, 取消時捨棄.
 * @property point 移動中的點在 [doc] 中的索引.
 */
internal data class MovingPoint(
    val doc: PlanDoc,
    val point: Int,
)

/**
 * 進行中的路線計算. 以物件辨識, 因此不是 data class.
 *
 * @property key 發起計算的按鍵. 由 "量測" 與 "量測到此" 發起時為 null.
 * @property target 按下時準心所在之處, 使按鍵列在計算中不隨準心改變.
 */
internal class PlanOperation(
    val key: PlanKey?,
    val target: CrosshairTarget?,
)

/**
 * 規劃路線的編輯或量測的內容.
 *
 * @property doc 已確定的內容, 不含進行中的移動.
 * @property editedFile 被編輯的路線檔案. 編輯期間它仍在已開啟路線的清單中, 地圖不顯示 (PIS §2.8).
 * @property isChanged 有未儲存的變更. 量測一律為 false.
 * @property target 準心所在之處. 移動一點的步驟中為 null.
 */
internal data class PlanState(
    val mode: PlanMode,
    val doc: PlanDoc,
    val editedFile: String? = null,
    val isChanged: Boolean = false,
    val moving: MovingPoint? = null,
    val target: CrosshairTarget? = null,
    val operation: PlanOperation? = null,
    val totals: PlanTotals = PlanTotals(doc.lengthM, null, null),
) {
    val isComputing: Boolean get() = operation != null

    /** 供疊圖繪製. 沒有任何點時各清單為空, 其他路線仍依它變淡. */
    val painted: PaintedPath
        get() {
            val shown = moving?.doc ?: doc
            return PaintedPath(
                kind = if (mode == PlanMode.EDITING) PathStyleKind.EDITING else PathStyleKind.MEASURE,
                parts = shown.parts,
                points = shown.pathPoints(target, moving?.point),
                pendingM = moving?.let { it.doc.rangeAround(it.point) },
            )
        }

    /** 按鍵列的項目, 由左至右 (PES 表 5-1, 表 11-3). */
    val keys: List<PlanKeyItem>
        get() =
            if (moving != null) {
                listOf(item(PlanKey.CONFIRM_MOVE), item(PlanKey.CANCEL_MOVE))
            } else {
                crosshairKeys() + item(PlanKey.REMOVE_LAST, doc.canRemoveLast) +
                    if (mode == PlanMode.EDITING) {
                        listOf(item(PlanKey.STATS, doc.hasRoute), item(PlanKey.SAVE, doc.hasRoute), item(PlanKey.CANCEL))
                    } else {
                        listOf(item(PlanKey.END_MEASURE))
                    }
            }

    private fun crosshairKeys(): List<PlanKeyItem> =
        when (val at = if (operation != null) operation.target else target) {
            null -> listOf(item(PlanKey.ADD))
            is CrosshairTarget.OnPoint -> {
                val isFree = !doc.isFixed(at.index)
                listOf(item(PlanKey.MOVE_POINT, isFree), item(PlanKey.REMOVE_POINT, isFree))
            }
            is CrosshairTarget.OnSegment -> listOf(item(PlanKey.INSERT_POINT, !doc.segments[at.index].imported))
        }

    private fun item(
        key: PlanKey,
        isAvailable: Boolean = true,
    ) = PlanKeyItem(key, isEnabled = isAvailable && !isComputing, isBusy = operation?.key == key)
}

internal enum class PlanKey(
    val icon: JiudgeIcons,
    val label: String,
) {
    ADD(JiudgeIcons.ADD, Messages.Planning.ADD_POINT),
    MOVE_POINT(JiudgeIcons.OPEN_WITH, Messages.Planning.MOVE_POINT),
    REMOVE_POINT(JiudgeIcons.REMOVE_CIRCLE, Messages.Planning.REMOVE_POINT),
    INSERT_POINT(JiudgeIcons.ADD_CIRCLE, Messages.Planning.INSERT_POINT),
    CONFIRM_MOVE(JiudgeIcons.CHECK, Messages.Planning.CONFIRM_MOVE),
    CANCEL_MOVE(JiudgeIcons.UNDO, Messages.Planning.CANCEL_MOVE),
    REMOVE_LAST(JiudgeIcons.REMOVE, Messages.Planning.REMOVE_LAST),
    STATS(JiudgeIcons.ELEVATION, Messages.Planning.STATS),
    SAVE(JiudgeIcons.SAVE, Messages.Planning.SAVE),
    CANCEL(JiudgeIcons.CLOSE, Messages.Planning.CANCEL),
    END_MEASURE(JiudgeIcons.CLOSE, Messages.Planning.END_MEASURE),
}

/**
 * 按鍵列的一個項目.
 *
 * @property isBusy 由這個按鍵發起的路線計算進行中, 圖示改為進度指示器 (UX §4.6).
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
     * @property name 名稱欄的內容.
     * @property isNameTaken 名稱重複而重新顯示.
     * @property isSaving 寫入中, 對話框的按鍵不起作用.
     */
    data class Save(
        val name: String,
        val isNameTaken: Boolean = false,
        val isSaving: Boolean = false,
    ) : PlanDialog

    data class Failure(
        val title: String,
        val message: String,
    ) : PlanDialog
}
