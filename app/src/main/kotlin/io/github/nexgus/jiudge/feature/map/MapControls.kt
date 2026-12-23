package io.github.nexgus.jiudge.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.core.storage.MapOrientation
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages

private const val DISABLED_ALPHA = 0.38f

/** 卡片可用的高度低於此值時, 按鍵與內容一起捲動, 使字級放大時仍看得到內容. */
private val COMPACT_SHEET_HEIGHT = 220.dp

/** 地圖畫面避開的範圍. 不含輸入法, 使地圖的版面不隨搜尋檢視的鍵盤改變. */
internal val mapInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/** 定位鍵的圖示 (UX §4.3). */
internal enum class LocationKeyIcon(
    val icon: JiudgeIcons,
) {
    READY(JiudgeIcons.MY_LOCATION),
    SEARCHING(JiudgeIcons.LOCATION_SEARCHING),
    UNAVAILABLE(JiudgeIcons.LOCATION_DISABLED),
}

/** 地圖上的角落按鍵. 外觀 40 dp, 點選範圍 48 dp. [isOn] 為開啟樣式. */
@Composable
private fun MapKey(
    icon: JiudgeIcons,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isOn: Boolean = false,
    rotation: () -> Float = { 0f },
) {
    val scheme = MaterialTheme.colorScheme
    SmallFloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = if (isOn) scheme.primaryContainer else scheme.surfaceContainerHigh,
        contentColor = if (isOn) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
    ) {
        JiudgeIcon(icon, contentDescription = description, modifier = Modifier.graphicsLayer { rotationZ = rotation() }, filled = isOn)
    }
}

/** 左上角的主選單鍵, 符號說明鍵與搜尋鍵. 符號說明模式中只有符號說明鍵. */
@Composable
internal fun LeftKeys(
    ui: MapUi,
    actions: MapActions,
    modifier: Modifier = Modifier,
) {
    val isMap = ui.mode == MapMode.MAP
    Column(modifier) {
        if (isMap) {
            Box {
                MapKey(JiudgeIcons.MENU, Messages.Accessibility.MAIN_MENU, actions::openMenu)
                MainMenu(ui.isMenuOpen, actions)
            }
        }
        val state = if (isMap) Messages.Accessibility.OFF else Messages.Accessibility.ON
        MapKey(
            JiudgeIcons.HELP,
            Messages.Accessibility.IDENTIFY,
            actions::onIdentifyKey,
            modifier = Modifier.semantics { stateDescription = state },
            isOn = !isMap,
        )
        if (isMap) MapKey(JiudgeIcons.SEARCH, Messages.Accessibility.SEARCH, actions::openSearch)
    }
}

@Composable
private fun MainMenu(
    isOpen: Boolean,
    actions: MapActions,
) {
    DropdownMenu(expanded = isOpen, onDismissRequest = actions::closeMenu) {
        MenuItem(JiudgeIcons.PLAYLIST_ADD_CHECK, Messages.MainMenu.PREFLIGHT, actions::openPreflight)
        MenuItem(JiudgeIcons.SETTINGS, Messages.MainMenu.SETTINGS) { actions.openDialog(MapDialog.SETTINGS) }
        MenuItem(JiudgeIcons.UPDATE, Messages.MainMenu.MAP_UPDATE, actions::openMapUpdate)
        MenuItem(JiudgeIcons.INFO, Messages.MainMenu.ABOUT) { actions.openDialog(MapDialog.ABOUT) }
    }
}

@Composable
private fun MenuItem(
    icon: JiudgeIcons,
    label: String,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label, style = Jiudge.textStyles.body) },
        leadingIcon = { JiudgeIcon(icon, contentDescription = null) },
        onClick = onClick,
    )
}

/** 右下角的方向鍵與定位鍵. */
@Composable
internal fun RightKeys(
    orientation: MapOrientation,
    rotation: () -> Float,
    locationIcon: LocationKeyIcon,
    actions: MapActions,
    modifier: Modifier = Modifier,
) {
    val isHeadingUp = orientation == MapOrientation.HEADING_UP
    Column(modifier) {
        MapKey(
            JiudgeIcons.NAVIGATION,
            if (isHeadingUp) Messages.Accessibility.HEADING_UP else Messages.Accessibility.NORTH_UP,
            actions::onDirectionKey,
            isOn = isHeadingUp,
            rotation = rotation,
        )
        MapKey(locationIcon.icon, Messages.Accessibility.MY_LOCATION, actions::onLocationKey)
    }
}

/** 下方的按鍵列 (PES 表 11-3). [isCompact] 為橫式較矮的排列. */
@Composable
internal fun MapBar(
    ui: MapUi,
    actions: MapActions,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier
                .windowInsetsPadding(mapInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .heightIn(min = if (isCompact) 56.dp else 80.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (ui.mode) {
                // 錄製, 規劃, 量測與檔案管理尚未實作, 因此停用.
                MapMode.MAP -> {
                    BarKey(JiudgeIcons.FIBER_MANUAL_RECORD, Messages.Bar.RECORD, isCompact, isEnabled = false, isRecord = true) {}
                    BarKey(JiudgeIcons.EDIT_ROAD, Messages.Bar.PLAN, isCompact, isEnabled = false) {}
                    BarKey(JiudgeIcons.STRAIGHTEN, Messages.Bar.MEASURE, isCompact, isEnabled = false) {}
                    BarKey(JiudgeIcons.FOLDER, Messages.Bar.FILES, isCompact, isEnabled = false) {}
                }
                MapMode.IDENTIFY -> {
                    BarKey(JiudgeIcons.HELP, Messages.Bar.QUERY, isCompact, isEnabled = ui.symbol == null, onClick = actions::identify)
                    BarKey(JiudgeIcons.CLOSE, Messages.Bar.CANCEL, isCompact, onClick = actions::onIdentifyKey)
                }
            }
        }
    }
}

/** 文字放不下時分為兩行 (UX §4.11), 因此不使用高度固定的 M3 導覽列項目. */
@Composable
private fun RowScope.BarKey(
    icon: JiudgeIcons,
    label: String,
    isCompact: Boolean,
    isEnabled: Boolean = true,
    isRecord: Boolean = false,
    onClick: () -> Unit,
) {
    val content = MaterialTheme.colorScheme.onSurface
    val alpha = if (isEnabled) 1f else DISABLED_ALPHA
    Surface(
        onClick = onClick,
        enabled = isEnabled,
        modifier = Modifier.weight(1f).semantics { role = Role.Button },
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        contentColor = content.copy(alpha = alpha),
    ) {
        Column(
            Modifier.heightIn(min = if (isCompact) 48.dp else 64.dp).padding(vertical = if (isCompact) 2.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 0.dp else 4.dp, Alignment.CenterVertically),
        ) {
            JiudgeIcon(
                icon,
                contentDescription = null,
                filled = isRecord,
                tint = (if (isRecord) Jiudge.extendedColors.record else content).copy(alpha = alpha),
            )
            Text(label, style = Jiudge.textStyles.label, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

/**
 * 卡片的容器. 位於按鍵列之上, 使按鍵列維持可見, 因此不使用 M3 的底部表單.
 *
 * 內容過多時只有內容捲動, [buttons] 固定在下方.
 */
@Composable
internal fun MapSheet(
    maxHeight: Dp,
    modifier: Modifier = Modifier,
    buttons: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 1.dp,
    ) {
        val scroll = rememberScrollState()
        val isCompact = maxHeight < COMPACT_SHEET_HEIGHT
        Column(
            Modifier
                .heightIn(max = maxHeight)
                .then(if (isCompact) Modifier.verticalScroll(scroll) else Modifier)
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        ) {
            if (isCompact) {
                content()
            } else {
                Column(Modifier.weight(1f, fill = false).verticalScroll(scroll), content = content)
                if (scroll.canScrollForward || scroll.canScrollBackward) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            SheetButtons(buttons)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SheetButtons(buttons: @Composable () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
    ) { buttons() }
}

@Composable
internal fun CardButton(
    icon: JiudgeIcons,
    label: String,
    isEnabled: Boolean = true,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, enabled = isEnabled, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
        JiudgeIcon(icon, contentDescription = null, size = IconSize.SMALL)
        Spacer(Modifier.width(6.dp))
        Text(label, style = Jiudge.textStyles.button)
    }
}

/** 限時訊息的最小寬度. 橫式的卡片右側不足此寬度時, 限時訊息暫時蓋住卡片. */
private val MIN_SNACKBAR_WIDTH = 240.dp

/** 使限時訊息位於按鍵列與卡片之外, 並避開右下角的按鍵. */
@Composable
internal fun Modifier.outsideMapControls(
    layout: MapLayout,
    ui: MapUi,
): Modifier {
    val density = LocalDensity.current
    val card = layout.card
    return with(density) {
        val end = if (ui.mode == MapMode.MAP && !ui.isHidden) 52.dp else 0.dp
        val cardRight = card?.right?.toDp()?.takeIf { layout.isLandscape && layout.width.toDp() - it - end >= MIN_SNACKBAR_WIDTH }
        val top = if (!layout.isLandscape && card != null) card.top else layout.barTop
        val sides =
            when {
                ui.isHidden -> WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                cardRight != null -> WindowInsetsSides.End
                else -> WindowInsetsSides.Horizontal
            }
        padding(start = cardRight ?: 0.dp, end = end, bottom = (layout.height - top).toDp()).windowInsetsPadding(mapInsets.only(sides))
    }
}
