package io.github.nexgus.jiudge.feature.stats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.nexgus.jiudge.ui.FailureDialog
import io.github.nexgus.jiudge.ui.Messages

/** 讀取或計算失敗. 對話框關閉後, 統計畫面隨之關閉. */
@Composable
internal fun StatsFailureDialog(
    ui: StatsUi,
    actions: StatsActions,
) {
    if (ui.failure != null) FailureDialog(Messages.Stats.FAILED_TITLE, ui.failure, onDismiss = actions.onClose)
}

/** 地點寫入失敗. 統計畫面關閉後按 "復原" 也可能失敗, 因此須顯示於任一個畫面之上. */
@Composable
internal fun PlaceFailureDialog(state: StatsScreenState) {
    val reason by state.placeFailure.collectAsState()
    reason?.let { FailureDialog(Messages.Stats.PLACE_FAILED_TITLE, it, onDismiss = state::dismissPlaceFailure) }
}
