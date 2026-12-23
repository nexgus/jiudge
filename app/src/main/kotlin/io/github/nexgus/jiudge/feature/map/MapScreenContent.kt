package io.github.nexgus.jiudge.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import io.github.nexgus.jiudge.core.storage.MapOrientation
import io.github.nexgus.jiudge.ui.Banner
import io.github.nexgus.jiudge.ui.BannerAction
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages
import org.mapsforge.core.model.Point
import kotlin.math.roundToInt

private val KEY_EDGE = 4.dp
private val KEY_COLUMN_WIDTH = 52.dp
private val BANNER_MAX_WIDTH = 480.dp
private val LANDSCAPE_CARD_MAX_WIDTH = 400.dp
private val MIN_CARD_HEIGHT = 120.dp

/** banner 佔畫面高度的上限, 超過時在其中捲動. 橫式而沒有卡片時, 改以按鍵列以上的高度為上限. */
private const val BANNERS_MAX_FRACTION = 0.4f

/** 地圖畫面顯示的內容. */
internal data class MapScreenModel(
    val ui: MapUi,
    val banners: List<MapBanner>,
    val orientation: MapOrientation,
    val locationIcon: LocationKeyIcon,
    val card: CardDetails = CardDetails(),
)

/**
 * 地圖與疊在其上的按鍵, banner 與卡片.
 *
 * 直式的卡片在按鍵列之上, 右下角的按鍵在卡片之上; 橫式的卡片在左側, 右下角的按鍵在按鍵列之上.
 *
 * @param rotation 地圖在畫面上順時針轉過的角度.
 * @param markerOnScreen 現在位置標記的位置, 沒有標記時為 null.
 * @param onLayout 各部分的位置改變時呼叫.
 * @param map 地圖檢視.
 */
@Composable
internal fun MapScreenContent(
    model: MapScreenModel,
    rotation: () -> Float,
    markerOnScreen: () -> Point?,
    actions: MapActions,
    onLayout: (MapLayout) -> Unit,
    map: @Composable () -> Unit,
) {
    val ui = model.ui
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val isLandscape = maxWidth > maxHeight
        val statusBottom = mapInsets.getTop(density)
        var bannersBottomPx by remember { mutableIntStateOf(0) }
        var leftKeysBottomPx by remember { mutableIntStateOf(0) }
        var rightKeysHeightPx by remember { mutableIntStateOf(0) }
        var barHeightPx by remember { mutableIntStateOf(0) }
        val shownCard: Any? = ui.card ?: ui.symbol
        // 卡片改變時重新量測, 不沿用前一張卡片的位置. 卡片的組合以相同的 key 重建, 大小相同時才會再次通知位置.
        var cardBounds by remember(shownCard) { mutableStateOf<MapLayout.CardBounds?>(null) }

        val height = constraints.maxHeight
        val bannersBottom = if (model.banners.isEmpty()) statusBottom else maxOf(statusBottom, bannersBottomPx)
        val barTop = if (ui.isHidden) height else height - barHeightPx
        val layout =
            MapLayout(
                width = constraints.maxWidth,
                height = height,
                bannersBottom = bannersBottom,
                barTop = barTop,
                card = cardBounds.takeIf { shownCard != null },
                isLandscape = isLandscape,
                density = density.density,
            )
        val currentOnLayout by rememberUpdatedState(onLayout)
        // 按鍵列量測之前的版面不完整.
        if (ui.isHidden || barHeightPx > 0) LaunchedEffect(layout) { currentOnLayout(layout) }

        map()
        if (ui.mode == MapMode.MAP && !ui.isHidden) LocationMarkerSemantics(markerOnScreen, layout, actions)
        TopArea(
            model,
            isLandscape,
            bannersMaxHeight =
                if (isLandscape && shownCard == null) {
                    with(density) { (barTop - statusBottom).toDp() } - KEY_EDGE * 2
                } else {
                    maxHeight * BANNERS_MAX_FRACTION
                },
            actions,
            onBannersBottom = { bannersBottomPx = it },
            onLeftKeysBottom = { leftKeysBottomPx = it },
        )

        val cardMaxHeight =
            with(density) {
                val aboveBar = barTop.toDp()
                if (isLandscape) {
                    aboveBar - bannersBottom.toDp() - 8.dp
                } else {
                    // 右下角的按鍵在卡片之上, 因此兩側的按鍵與 banner 皆不得碰到卡片.
                    val besideLeftKeys = aboveBar - leftKeysBottomPx.toDp() - 8.dp
                    val belowRightKeys = aboveBar - rightKeysHeightPx.toDp() - bannersBottom.toDp() - 12.dp
                    min(maxHeight / 2, min(besideLeftKeys, belowRightKeys))
                }.coerceAtLeast(MIN_CARD_HEIGHT)
            }
        val measuredCard =
            Modifier.onGloballyPositioned {
                val bounds = it.boundsInRoot()
                cardBounds = MapLayout.CardBounds(top = bounds.top.roundToInt(), right = bounds.right.roundToInt())
            }
        val rightKeys: @Composable (Modifier) -> Unit = { modifier ->
            if (ui.mode == MapMode.MAP && !ui.isHidden) {
                RightKeys(
                    model.orientation,
                    rotation,
                    model.locationIcon,
                    actions,
                    modifier
                        .windowInsetsPadding(mapInsets.only(WindowInsetsSides.Horizontal))
                        .padding(end = KEY_EDGE, bottom = KEY_EDGE)
                        .onSizeChanged { rightKeysHeightPx = it.height },
                )
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            // 按鍵列先取得高度, 卡片只使用其餘的空間.
            if (isLandscape) {
                Box(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                    key(shownCard) {
                        CardSheet(
                            model,
                            actions,
                            cardMaxHeight,
                            Modifier
                                .align(Alignment.BottomStart)
                                .windowInsetsPadding(mapInsets.only(WindowInsetsSides.Horizontal))
                                .padding(start = KEY_COLUMN_WIDTH + KEY_EDGE, end = KEY_COLUMN_WIDTH + KEY_EDGE)
                                .widthIn(max = LANDSCAPE_CARD_MAX_WIDTH)
                                .fillMaxWidth()
                                .then(measuredCard),
                        )
                    }
                    rightKeys(Modifier.align(Alignment.BottomEnd))
                }
            } else {
                rightKeys(Modifier.align(Alignment.End))
                key(shownCard) {
                    CardSheet(model, actions, cardMaxHeight, Modifier.weight(1f, fill = false).fillMaxWidth().then(measuredCard))
                }
            }
            if (!ui.isHidden) MapBar(ui, actions, isLandscape, Modifier.onSizeChanged { barHeightPx = it.height })
        }
    }
}

/** 標記由地圖檢視繪製, 在此提供無障礙名稱 (UX 表 8-1). 不攔截觸控. */
@Composable
private fun LocationMarkerSemantics(
    position: () -> Point?,
    layout: MapLayout,
    actions: MapActions,
) {
    val at = position()?.takeIf(layout::shows) ?: return
    val half = with(LocalDensity.current) { 24.dp.roundToPx() }
    Box(
        Modifier
            .absoluteOffset { IntOffset(at.x.roundToInt() - half, at.y.roundToInt() - half) }
            .size(48.dp)
            .semantics {
                contentDescription = Messages.Accessibility.CURRENT_LOCATION
                onClick {
                    actions.openDialog(MapDialog.LOCATION_INFO)
                    true
                }
            },
    )
}

@Composable
private fun TopArea(
    model: MapScreenModel,
    isLandscape: Boolean,
    bannersMaxHeight: Dp,
    actions: MapActions,
    onBannersBottom: (Int) -> Unit,
    onLeftKeysBottom: (Int) -> Unit,
) {
    val insets = Modifier.windowInsetsPadding(mapInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
    val leftKeys: @Composable () -> Unit = {
        if (!model.ui.isHidden) {
            LeftKeys(
                model.ui,
                actions,
                Modifier.padding(start = KEY_EDGE, top = KEY_EDGE).onGloballyPositioned {
                    onLeftKeysBottom(it.boundsInRoot().bottom.roundToInt())
                },
            )
        }
    }
    val banners: @Composable (Modifier) -> Unit = { modifier ->
        if (model.banners.isNotEmpty()) {
            Banners(
                model.banners,
                bannersMaxHeight,
                actions,
                modifier.onGloballyPositioned { onBannersBottom(it.boundsInRoot().bottom.roundToInt()) },
            )
        }
    }
    if (isLandscape) {
        Row(insets) {
            leftKeys()
            banners(Modifier.padding(horizontal = 8.dp).widthIn(max = BANNER_MAX_WIDTH))
        }
    } else {
        Column(insets) {
            banners(Modifier.padding(horizontal = 8.dp))
            leftKeys()
        }
    }
}

@Composable
private fun Banners(
    banners: List<MapBanner>,
    maxHeight: Dp,
    actions: MapActions,
    modifier: Modifier,
) {
    Column(
        // 陰影在捲動的範圍內繪製, 因此留白放在內側.
        modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (banner in banners) {
            val isClickable = banner.kind == MapBannerKind.LOCATION_ACCESS || banner.kind == MapBannerKind.UPDATE_READY
            Banner(
                level = banner.level,
                text = banner.text,
                onClick = if (isClickable) ({ actions.onBanner(banner.kind) }) else null,
                action =
                    if (banner.kind == MapBannerKind.UPDATE_PROGRESS) {
                        BannerAction(Messages.MapUpdate.CANCEL, actions::cancelUpdate)
                    } else {
                        null
                    },
                progress = banner.percent?.let { it / 100f },
                icon = if (banner.kind == MapBannerKind.IDENTIFY_HINT) JiudgeIcons.HELP else banner.level.icon,
            )
        }
    }
}

@Composable
private fun CardSheet(
    model: MapScreenModel,
    actions: MapActions,
    maxHeight: Dp,
    modifier: Modifier,
) {
    val symbol = model.ui.symbol
    when (val card = model.ui.card) {
        is MapCard.PlaceCard ->
            MapSheet(maxHeight, modifier, buttons = { PlaceCardButtons(actions) }) { PlaceCardContent(card.picked, model.card) }
        is MapCard.CoordinateCard ->
            MapSheet(maxHeight, modifier, buttons = { CoordinateCardButtons(actions) }) {
                CoordinateCardContent(card.at, model.card, actions::copyCoordinate)
            }
        null -> if (symbol != null) MapSheet(maxHeight, modifier, buttons = { SymbolCardButtons(actions) }) { SymbolCardContent(symbol) }
    }
}
