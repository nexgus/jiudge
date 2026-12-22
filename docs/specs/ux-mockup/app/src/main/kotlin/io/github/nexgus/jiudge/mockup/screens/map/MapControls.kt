package io.github.nexgus.jiudge.mockup.screens.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import io.github.nexgus.jiudge.mockup.components.BarButton
import io.github.nexgus.jiudge.mockup.components.ButtonBar
import io.github.nexgus.jiudge.mockup.components.DISABLED_CONTENT_ALPHA
import io.github.nexgus.jiudge.mockup.components.RecordingStatusBar
import io.github.nexgus.jiudge.mockup.components.RecordingStatusInfo
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym

/** 按鍵列的一格: 一般按鍵, 或錄製狀態列 (PES 表 11-3). */
internal sealed interface BarSlot {
    data class Button(
        val icon: Sym,
        val label: String,
        val onClick: () -> Unit,
        val enabled: Boolean = true,
        val record: Boolean = false,
    ) : BarSlot

    data class Status(
        val info: RecordingStatusInfo,
        val weight: Float,
        val onClick: () -> Unit,
    ) : BarSlot
}

/**
 * 地圖畫面下方的按鍵列. 直式使用共用的 ButtonBar; 橫式 ([compact]) 高度縮為約 56 dp,
 * 圖示與文字仍上下並列 (共用的 ButtonBar 與 BarButton 有 80 dp 與 64 dp 的最小高度, 因此橫式在本檔另行排列).
 */
@Composable
internal fun MapButtonBar(
    slots: List<BarSlot>,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!compact) {
        ButtonBar(modifier) {
            for (s in slots) {
                when (s) {
                    is BarSlot.Button ->
                        BarButton(
                            icon = s.icon,
                            label = s.label,
                            onClick = s.onClick,
                            modifier = Modifier.weight(1f),
                            enabled = s.enabled,
                            iconTint = if (s.record) Jiudge.ext.record else Color.Unspecified,
                            filledIcon = s.record,
                        )
                    is BarSlot.Status -> RecordingStatusBar(s.info, s.onClick, Modifier.weight(s.weight))
                }
            }
        }
        return
    }
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier =
                Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(56.dp)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (s in slots) {
                when (s) {
                    is BarSlot.Button -> CompactBarButton(s, Modifier.weight(1f))
                    is BarSlot.Status -> RecordingStatusBar(s.info, s.onClick, Modifier.weight(s.weight))
                }
            }
        }
    }
}

/** 橫式按鍵列的單鍵: 外觀同 BarButton, 上下的留白較小. */
@Composable
private fun CompactBarButton(
    s: BarSlot.Button,
    modifier: Modifier,
) {
    val text = MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = s.onClick,
        enabled = s.enabled,
        modifier = modifier.heightIn(min = 48.dp).semantics { role = Role.Button },
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        contentColor = text,
    ) {
        Column(
            modifier = Modifier.alpha(if (s.enabled) 1f else DISABLED_CONTENT_ALPHA).padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            JIcon(s.icon, contentDescription = null, filled = s.record, tint = if (s.record) Jiudge.ext.record else text)
            Spacer(Modifier.height(2.dp))
            Text(s.label, style = MaterialTheme.typography.labelMedium, color = text, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

/**
 * 卡片與面板的容器 (UX 表 4-1 的標準底部表單): 低表面容器色, 上方大圓角, 浮在地圖之上.
 * 依已決定的排列, 它出現在按鍵列之上, 按鍵列維持可見, 因此不使用 M3 的底部表單元件 (它會蓋住按鍵列).
 * 內容過多時只有內容捲動, [buttons] 固定在卡片底部, 永遠可見.
 */
@Composable
internal fun MapSheet(
    maxHeight: Dp,
    modifier: Modifier = Modifier,
    buttons: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 1.dp,
        tonalElevation = 1.dp,
    ) {
        Column(
            Modifier
                .heightIn(max = maxHeight)
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        ) {
            val scroll = rememberScrollState()
            Column(Modifier.weight(1f, fill = false).verticalScroll(scroll), content = content)
            // 內容可以捲動時, 以分隔線提示按鍵上方還有內容.
            if (scroll.canScrollForward || scroll.canScrollBackward) {
                HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
            CardButtons(buttons)
        }
    }
}

/** 一項數據: 上為項目名稱 (標籤中), 下為數值 (標題中, 等寬數字). */
@Composable
internal fun Metric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Color.Unspecified,
    alignCenter: Boolean = false,
    unit: String? = null,
) {
    Column(modifier, horizontalAlignment = if (alignCenter) Alignment.CenterHorizontally else Alignment.Start) {
        Text(label, style = Jiudge.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(
            // 中文的單位略小於數字, 否則該項的基線低於其他項.
            buildAnnotatedString {
                append(value)
                if (unit != null) withStyle(SpanStyle(fontSize = 0.8.em)) { append(" $unit") }
            },
            style = Jiudge.type.number,
            color = if (valueColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else valueColor,
            maxLines = 1,
        )
    }
}

/**
 * 規劃路線的編輯與量測中的資訊列 (UX 表 4-1): 表面容器色, 大圓角, 浮在地圖之上.
 * 各項為項目名稱在上, 數值在下, 使三項並列時仍不超出直式的寬度.
 */
@Composable
internal fun InfoBar(
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 3.dp,
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items.forEach { (label, value) -> Metric(label, value, alignCenter = true) }
        }
    }
}

/** 地圖按鍵之間與按鍵和其他元件之間的距離 (外觀 40 dp, 版面 48 dp, 外觀上相隔 8 dp). */
internal val FAB_LAYOUT_GAP = 0.dp

/** 外觀距畫面邊緣 8 dp (版面的 48 dp 內含 4 dp 的點選範圍). */
internal val FAB_EDGE = 4.dp

/** 卡片寬度的上限 (橫式). */
internal val CARD_MAX_WIDTH = 400.dp

/** banner 寬度的上限 (橫式). */
internal val BANNER_MAX_WIDTH = 480.dp
