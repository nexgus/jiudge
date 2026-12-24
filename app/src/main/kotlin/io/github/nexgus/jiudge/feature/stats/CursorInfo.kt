package io.github.nexgus.jiudge.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.core.places.ProfileMark
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.tabular

private val BOX_MAX_WIDTH = 240.dp
private val MIN_PLACE_WIDTH = 96.dp

/** 剖面圖內的游標資訊. 高度儘量小, 使它放得進不遮住曲線之處. */
@Composable
internal fun CursorBox(
    ui: StatsUi,
    actions: StatsActions,
) {
    val sample = ui.cursorSample ?: return
    val mark = ui.cursorMark
    InfoSurface {
        Column(Modifier.widthIn(max = BOX_MAX_WIDTH).width(IntrinsicSize.Max).padding(top = 8.dp)) {
            val rows = cursorItems(sample).chunked(2)
            // 沒有地點時, 關閉鍵放在最後一列的空位, 不另佔一列.
            val closesInLastRow = mark == null && rows.last().size == 1
            for (pair in if (closesInLastRow) rows.dropLast(1) else rows) {
                Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (item in pair) BoxItem(item, Modifier.weight(1f))
                }
            }
            if (mark != null) Column(Modifier.padding(horizontal = 12.dp)) { PlaceText(mark) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (closesInLastRow) BoxItem(rows.last().single(), Modifier.padding(start = 12.dp))
                RemovePlace(ui, actions)
                Spacer(Modifier.weight(1f))
                CloseCursor(actions)
            }
        }
    }
}

@Composable
private fun BoxItem(
    item: StatItem,
    modifier: Modifier,
) {
    Row(
        modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(item.label, style = Jiudge.textStyles.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(item.value, style = Jiudge.textStyles.secondary.tabular(), softWrap = false)
    }
}

/**
 * 剖面圖外的游標資訊, 疊在統計數據之上.
 *
 * @param isScrollable 高度有限制時為 true, 內容放不下時捲動.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CursorPanel(
    ui: StatsUi,
    actions: StatsActions,
    modifier: Modifier,
    isScrollable: Boolean,
) {
    val sample = ui.cursorSample ?: return
    val mark = ui.cursorMark
    InfoSurface(modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Column((if (isScrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(top = 8.dp)) {
            Row {
                FlowRow(
                    Modifier.weight(1f).padding(start = 16.dp, end = 16.dp, bottom = if (mark == null) 8.dp else 0.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (item in cursorItems(sample)) Figure(item, Jiudge.textStyles.numberCompact)
                }
                if (mark == null) CloseCursor(actions)
            }
            if (mark == null) return@Column
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Column(
                    Modifier
                        .align(Alignment.CenterVertically)
                        .widthIn(min = MIN_PLACE_WIDTH.scaled())
                        .weight(1f)
                        .padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
                ) { PlaceText(mark) }
                Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically) {
                    RemovePlace(ui, actions)
                    CloseCursor(actions)
                }
            }
        }
    }
}

/** 攔截點選, 使它不移動其下的剖面圖的游標. */
@Composable
private fun InfoSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) = Surface(
    modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shadowElevation = 2.dp,
    content = content,
)

/** 地點的完整名稱與類別. */
@Composable
private fun PlaceText(mark: ProfileMark) {
    Text(mark.name, style = Jiudge.textStyles.secondary)
    Text(mark.kindName, style = Jiudge.textStyles.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** 游標不在地點上時不顯示. */
@Composable
private fun RemovePlace(
    ui: StatsUi,
    actions: StatsActions,
) {
    if (ui.cursorMark == null) return
    TextButton(onClick = actions.onRemove, enabled = ui.canRemovePlaces) {
        Text(Messages.Stats.REMOVE_PLACE, style = Jiudge.textStyles.button)
    }
}

@Composable
private fun CloseCursor(actions: StatsActions) =
    IconButton(onClick = { actions.onCursor(null) }) {
        JiudgeIcon(JiudgeIcons.CLOSE, contentDescription = Messages.Accessibility.CLOSE_CURSOR)
    }
