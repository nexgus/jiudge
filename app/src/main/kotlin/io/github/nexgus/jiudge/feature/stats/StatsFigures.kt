package io.github.nexgus.jiudge.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.core.elevation.SlopeClass
import io.github.nexgus.jiudge.core.elevation.SlopeScale
import io.github.nexgus.jiudge.core.profile.Axis
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.tabular

/** 同一列的寬度不足下列各值時分為數列. 隨字級放大. */
private val MIN_TITLE_WIDTH = 160.dp
private val MIN_SUMMARY_WIDTH = 60.dp
private val MIN_FIGURE_WIDTH = 90.dp

/** Material Design 3 的停用元件的文字不透明度. */
private const val DISABLED_ALPHA = 0.38f

/** 橫軸的切換鍵中一個選項的勾號與左右間距, 以及兩個字的寬度. 只有後者隨字級放大. */
private val AXIS_PADDING = 50.dp
private val AXIS_TEXT_WIDTH = 30.dp

/** 箭頭的高度. 沒有箭頭的項目也佔用此高度, 使同一列的數值對齊. */
private val ARROW_HEIGHT = 20.dp

/** 名稱, 摘要與橫軸的切換鍵. 名稱完整顯示 (UX §4.11). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StatsHeader(
    ui: StatsUi,
    onAxis: (Axis) -> Unit,
    isWide: Boolean,
    modifier: Modifier = Modifier,
) {
    val summary = remember(ui.stats) { summaryItems(ui.stats) }
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints {
            // 最小寬度大於可用寬度時, FlowRow 給予名稱的高度不足.
            val minTitleWidth = minOf(MIN_TITLE_WIDTH.scaled(), maxWidth)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(if (isWide) 24.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    ui.title,
                    style = Jiudge.textStyles.appBarTitle,
                    modifier =
                        Modifier
                            .align(Alignment.CenterVertically)
                            .widthIn(min = minTitleWidth)
                            .weight(1f)
                            .semantics { heading() },
                )
                if (isWide) {
                    Row(Modifier.align(Alignment.CenterVertically), Arrangement.spacedBy(24.dp)) {
                        for (item in summary) Figure(item, Jiudge.textStyles.cardTitle.tabular())
                    }
                }
                if (ui.hasTime) AxisSwitch(ui, onAxis, Modifier.align(Alignment.CenterVertically))
            }
        }
        if (!isWide) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (item in summary) {
                    Figure(item, Jiudge.textStyles.cardTitle.tabular(), Modifier.widthIn(min = MIN_SUMMARY_WIDTH.scaled()).weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AxisSwitch(
    ui: StatsUi,
    onAxis: (Axis) -> Unit,
    modifier: Modifier,
) {
    val disabled = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
    SingleChoiceSegmentedButtonRow(modifier.semantics { contentDescription = Messages.Accessibility.PROFILE_AXIS }) {
        for (axis in Axis.entries) {
            SegmentedButton(
                selected = ui.axis == axis,
                onClick = { onAxis(axis) },
                shape = SegmentedButtonDefaults.itemShape(axis.ordinal, Axis.entries.size),
                // 元件自行決定的寬度不含勾號.
                modifier = Modifier.widthIn(min = AXIS_PADDING + AXIS_TEXT_WIDTH.scaled()),
                enabled = if (axis == Axis.TIME) ui.canSelectTime else ui.hasElevation,
                // 預設的停用顏色與可用時相同.
                colors = SegmentedButtonDefaults.colors(disabledInactiveContentColor = disabled),
            ) {
                Text(
                    if (axis == Axis.TIME) Messages.Stats.AXIS_TIME else Messages.Stats.AXIS_DISTANCE,
                    style = Jiudge.textStyles.button,
                    softWrap = false,
                )
            }
        }
    }
}

/** 統計數據的各組. 計算完成之前不顯示. 關於時間的說明位於時間與速度兩組之前, 即不顯示兩組時它們原本的位置. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StatsBody(
    ui: StatsUi,
    modifier: Modifier = Modifier,
) {
    val groups = remember(ui.stats) { ui.stats?.let { statGroups(it) }.orEmpty() }
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp)) {
        groups.forEachIndexed { i, group ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
                    Text(group.title, style = Jiudge.textStyles.cardTitle, modifier = Modifier.semantics { heading() })
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        maxItemsInEachRow = 2,
                    ) {
                        for (item in group.items) {
                            Figure(
                                item,
                                Jiudge.textStyles.number,
                                labelHeight = ARROW_HEIGHT,
                                modifier = Modifier.widthIn(min = MIN_FIGURE_WIDTH.scaled()).weight(1f),
                            )
                        }
                    }
                }
            }
            val notice = ui.timeNotice
            if (i == 0 && notice != null) {
                Text(notice, style = Jiudge.textStyles.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** 項目名稱在上, 數值在下. */
@Composable
internal fun Figure(
    item: StatItem,
    valueStyle: TextStyle,
    modifier: Modifier = Modifier,
    labelHeight: Dp = Dp.Unspecified,
) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Row(Modifier.heightIn(min = labelHeight), verticalAlignment = Alignment.CenterVertically) {
            if (item.slope != null) {
                JiudgeIcon(
                    if (item.slope == SlopeClass.UP) JiudgeIcons.ARROW_UPWARD else JiudgeIcons.ARROW_DOWNWARD,
                    contentDescription = null,
                    size = IconSize.SMALL,
                    tint = Color(if (Jiudge.isDarkTheme) SlopeScale.darkColor(item.slope) else SlopeScale.lightColor(item.slope)),
                )
                Spacer(Modifier.width(2.dp))
            }
            Text(item.label, style = Jiudge.textStyles.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(item.value, style = valueStyle, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun Dp.scaled(): Dp = this * LocalDensity.current.fontScale
