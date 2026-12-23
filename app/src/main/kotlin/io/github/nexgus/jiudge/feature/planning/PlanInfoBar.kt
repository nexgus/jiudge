package io.github.nexgus.jiudge.feature.planning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.core.overlay.OverlayColors
import io.github.nexgus.jiudge.feature.map.distanceText
import io.github.nexgus.jiudge.feature.map.metersText
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.Messages

/** 編輯與量測中的資訊列 (UX 表 4-1). 寬度不足時分為數行, 高度不足時捲動. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlanInfoBar(
    mode: PlanMode,
    totals: PlanTotals,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 3.dp,
    ) {
        FlowRow(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Metric(Messages.Planning.TOTAL_DISTANCE, distanceText(totals.distanceM))
            if (mode == PlanMode.EDITING) {
                Metric(Messages.Planning.TOTAL_ASCENT, metersText(totals.ascentM))
            } else {
                Metric(Messages.Planning.ASCENT, metersText(totals.ascentM))
                Metric(Messages.Planning.DESCENT, metersText(totals.descentM))
            }
        }
    }
}

@Composable
private fun Metric(
    label: String,
    value: String,
) {
    Column(Modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = Jiudge.textStyles.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = Jiudge.textStyles.number, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

/** 路線計算中, 準心中央的進度指示器 (UX §4.6). 地圖不隨深色模式改變, 因此使用疊圖的顏色. */
@Composable
internal fun PlanCrosshairProgress(modifier: Modifier = Modifier) {
    CircularProgressIndicator(
        modifier.size(18.dp),
        color = Color(OverlayColors.BLACK),
        strokeWidth = 2.5.dp,
        trackColor = Color(OverlayColors.OUTLINE),
    )
}
