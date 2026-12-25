package io.github.nexgus.jiudge.feature.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.core.places.ProfileMark
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.tabular

/** 剖面圖內的游標資訊中地點名稱的最大寬度, 超過時換行, 使長名稱不加寬方塊. */
private val BOX_PLACE_MAX_WIDTH = 160.dp
private val BOX_PADDING = 8.dp
private val MIN_PLACE_WIDTH = 96.dp

/** 關閉游標鍵的觸控範圍. 位於它下方的內容須讓出此寬度. */
private val CLOSE_SIZE = 48.dp

/**
 * 剖面圖內的游標資訊. 高度儘量小, 使它放得進不遮住曲線之處. 寬度依內容, 不壓縮欄寬; 只在完整放得下時顯示,
 * 因此不捲動.
 *
 * 關閉鍵固定於右上角, 圖示與第一列的文字置中對齊. 它的觸控範圍向下延伸至第二列, 各數值列因此一律讓出它的寬度,
 * 使兩欄在各列對齊. 地點在第二列之下, 不受影響.
 */
@Composable
internal fun CursorBox(
    ui: StatsUi,
    actions: StatsActions,
) {
    val sample = ui.cursorSample ?: return
    val mark = ui.cursorMark
    val lineHeight = Jiudge.textStyles.secondary.lineHeight
    val rowHeight = with(LocalDensity.current) { lineHeight.toDp() }
    // 第一列之上的間距使關閉鍵的觸控範圍不超出方塊.
    val top = maxOf(BOX_PADDING, (CLOSE_SIZE - rowHeight) / 2)
    InfoSurface {
        Box(Modifier.width(IntrinsicSize.Max)) {
            Column(Modifier.fillMaxWidth().padding(top = top, bottom = if (mark == null) BOX_PADDING else 0.dp)) {
                for (pair in cursorItems(sample).chunked(2)) {
                    Row(Modifier.padding(start = 12.dp, end = CLOSE_SIZE), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // 單獨一項時不均分, 使它不加寬方塊.
                        for (item in pair) BoxItem(item, if (pair.size > 1) Modifier.weight(1f) else Modifier)
                    }
                }
                if (mark != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            Column(
                                Modifier.widthIn(max = BOX_PLACE_MAX_WIDTH).padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                            ) { PlaceText(mark) }
                        }
                        RemovePlace(ui, actions)
                    }
                }
            }
            CloseCursor(actions, Modifier.align(Alignment.TopEnd).padding(top = top + (rowHeight - CLOSE_SIZE) / 2))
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
 * 剖面圖外的游標資訊, 疊在統計數據之上. 高度受 [modifier] 限制, 內容放不下時在方塊內捲動, 下緣以分隔線表示內容
 * 未完全顯示. 關閉鍵固定於右上角.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CursorPanel(
    ui: StatsUi,
    actions: StatsActions,
    modifier: Modifier,
) {
    val sample = ui.cursorSample ?: return
    val mark = ui.cursorMark
    val scroll = rememberScrollState()
    var figuresHeight by remember { mutableIntStateOf(0) }
    // 數值只有一列時, "移除" 鍵位於關閉鍵的觸控範圍旁, 須讓出它的寬度.
    val isBesideClose = figuresHeight < with(LocalDensity.current) { CLOSE_SIZE.roundToPx() }
    InfoSurface(modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Box {
            // 上方的間距在捲動範圍之外, 使捲動的內容在方塊之內切齊, 不貼著邊緣.
            Column(Modifier.padding(top = BOX_PADDING).verticalScroll(scroll)) {
                FlowRow(
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { figuresHeight = it.height }
                        // 沒有地點時方塊至少與關閉鍵同高.
                        .heightIn(min = if (mark == null) CLOSE_SIZE else 0.dp)
                        .padding(start = 16.dp, end = 16.dp + CLOSE_SIZE, bottom = if (mark == null) 8.dp else 0.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (item in cursorItems(sample)) Figure(item, Jiudge.textStyles.numberCompact)
                }
                if (mark == null) return@Column
                FlowRow(
                    Modifier.fillMaxWidth().padding(end = if (isBesideClose) CLOSE_SIZE else 0.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Column(
                        Modifier
                            .align(Alignment.CenterVertically)
                            .widthIn(min = MIN_PLACE_WIDTH.scaled())
                            .weight(1f)
                            .padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
                    ) { PlaceText(mark) }
                    Box(Modifier.align(Alignment.CenterVertically)) { RemovePlace(ui, actions) }
                }
            }
            // 捲動後以底色蓋住移到圖示之下的內容.
            Surface(
                Modifier.align(Alignment.TopEnd).padding(top = BOX_PADDING),
                shape = CircleShape,
                color = if (scroll.value > 0) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
            ) { CloseCursor(actions) }
            if (scroll.canScrollForward) MoreBelow(Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** 表示下方還有內容的分隔線. 線抬高至圓角之上, 其下以底色蓋住內容, 使線與方塊的下緣分得開. */
@Composable
private fun MoreBelow(modifier: Modifier) =
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(bottom = 8.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }

/** 攔截點選, 使它不移動其下的剖面圖的游標. 位於圖面之外時同樣取淺色值. */
@Composable
private fun InfoSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) = ProfileTheme {
    Surface(
        modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 2.dp,
        content = content,
    )
}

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
private fun CloseCursor(
    actions: StatsActions,
    modifier: Modifier = Modifier,
) = IconButton(onClick = { actions.onCursor(null) }, modifier = modifier) {
    JiudgeIcon(JiudgeIcons.CLOSE, contentDescription = Messages.Accessibility.CLOSE_CURSOR)
}
