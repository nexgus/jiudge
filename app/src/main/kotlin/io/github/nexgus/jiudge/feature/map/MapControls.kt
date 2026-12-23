package io.github.nexgus.jiudge.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.core.storage.MapOrientation
import io.github.nexgus.jiudge.feature.transfer.MapMode
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages

/** 停用的按鍵的不透明度 (M3). */
internal const val DISABLED_ALPHA = 0.38f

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

/** 左上角的主選單鍵, 符號說明鍵與搜尋鍵. 符號說明模式中只有符號說明鍵, 編輯與量測中只有搜尋鍵, 移動一點時皆沒有. */
@Composable
internal fun LeftKeys(
    model: MapScreenModel,
    actions: MapActions,
    modifier: Modifier = Modifier,
) {
    val isMap = model.mode == MapMode.MAP
    val isIdentifying = model.mode == MapMode.SYMBOL
    Column(modifier) {
        if (isMap) {
            Box {
                MapKey(JiudgeIcons.MENU, Messages.Accessibility.MAIN_MENU, actions::openMenu)
                MainMenu(model.ui.isMenuOpen, actions)
            }
        }
        if (isMap || isIdentifying) SwitchKey(JiudgeIcons.HELP, Messages.Accessibility.IDENTIFY, isIdentifying, actions::onIdentifyKey)
        if (!isIdentifying && model.plan?.isMoving != true) {
            MapKey(JiudgeIcons.SEARCH, Messages.Accessibility.SEARCH, actions::openSearch)
        }
    }
}

/** 朗讀時一併說明開啟或關閉的按鍵. */
@Composable
private fun SwitchKey(
    icon: JiudgeIcons,
    description: String,
    isOn: Boolean,
    onClick: () -> Unit,
) {
    val state = if (isOn) Messages.Accessibility.ON else Messages.Accessibility.OFF
    MapKey(icon, description, onClick, Modifier.semantics { stateDescription = state }, isOn)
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

/** 右下角的里程與坡度開關, 方向鍵與定位鍵. */
@Composable
internal fun RightKeys(
    model: MapScreenModel,
    rotation: () -> Float,
    actions: MapActions,
    modifier: Modifier = Modifier,
) {
    val isHeadingUp = model.orientation == MapOrientation.HEADING_UP
    Column(modifier) {
        model.switches?.let {
            SwitchKey(JiudgeIcons.LINEAR_SCALE, Messages.Accessibility.MILEAGE, it.isMileageOn, actions::onMileageKey)
            SwitchKey(JiudgeIcons.SLOPE, Messages.Accessibility.SLOPE, it.isSlopeOn, actions::onSlopeKey)
        }
        MapKey(
            JiudgeIcons.NAVIGATION,
            if (isHeadingUp) Messages.Accessibility.HEADING_UP else Messages.Accessibility.NORTH_UP,
            actions::onDirectionKey,
            isOn = isHeadingUp,
            rotation = rotation,
        )
        MapKey(model.locationIcon.icon, Messages.Accessibility.MY_LOCATION, actions::onLocationKey)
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
    isRecord: Boolean = false,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, enabled = isEnabled, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
        JiudgeIcon(
            icon,
            contentDescription = null,
            filled = isRecord,
            size = IconSize.SMALL,
            tint = if (isRecord && isEnabled) Jiudge.extendedColors.record else LocalContentColor.current,
        )
        Spacer(Modifier.width(6.dp))
        Text(label, style = Jiudge.textStyles.button)
    }
}

/** 右下角的按鍵是否顯示 (PES §11.4). */
internal fun hasRightKeys(
    mode: MapMode,
    ui: MapUi,
): Boolean = mode != MapMode.SYMBOL && !ui.isHidden

/** 限時訊息的最小寬度. 橫式的卡片右側不足此寬度時, 限時訊息暫時蓋住卡片. */
private val MIN_SNACKBAR_WIDTH = 240.dp

/** 使限時訊息位於按鍵列與卡片之外, 並避開右下角的按鍵. */
@Composable
internal fun Modifier.outsideMapControls(
    layout: MapLayout,
    ui: MapUi,
    mode: MapMode,
): Modifier {
    val density = LocalDensity.current
    val card = layout.card
    return with(density) {
        val end = if (hasRightKeys(mode, ui)) 52.dp else 0.dp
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
