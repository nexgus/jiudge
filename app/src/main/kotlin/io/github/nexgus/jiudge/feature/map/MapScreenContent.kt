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
import androidx.compose.foundation.layout.width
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
import io.github.nexgus.jiudge.feature.planning.PlanCrosshairProgress
import io.github.nexgus.jiudge.feature.planning.PlanInfoBar
import io.github.nexgus.jiudge.feature.transfer.MapMode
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

/** 準心的中央與其上方的資訊列至少留下的距離. */
private val CROSSHAIR_CLEARANCE = 32.dp

/** 編輯與量測中至少留給 banner 的高度, 字級 200% 時可容納一行文字. 其餘的內容捲動顯示. */
private val MIN_BANNERS_HEIGHT = 72.dp

/** 資訊列與 banner 並排時, 至少留給 banner 的寬度. */
private val MIN_BANNERS_WIDTH = 200.dp

/** banner 佔畫面高度的上限, 超過時在其中捲動. 橫式而沒有卡片時, 改以按鍵列以上的高度為上限. */
private const val BANNERS_MAX_FRACTION = 0.4f

/** 里程與坡度開關的狀態. */
internal data class MapSwitches(
    val isMileageOn: Boolean,
    val isSlopeOn: Boolean,
)

/**
 * 地圖畫面顯示的內容.
 *
 * @property switches 地圖上沒有路線時為 null.
 * @property routes 已開啟的路線, 由下層到上層.
 * @property plan 不在編輯或量測中時為 null.
 * @property isLocated 現在位置可以作為量測的起點.
 * @property isStarting 正在準備進入編輯或量測.
 */
internal data class MapScreenModel(
    val ui: MapUi,
    val mode: MapMode,
    val banners: List<MapBanner>,
    val orientation: MapOrientation,
    val locationIcon: LocationKeyIcon,
    val switches: MapSwitches? = null,
    val routes: List<OpenedPath> = emptyList(),
    val card: CardDetails = CardDetails(),
    val plan: PlanView? = null,
    val isLocated: Boolean = false,
    val isStarting: Boolean = false,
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
        var infoBottomPx by remember { mutableIntStateOf(0) }
        var infoHeightPx by remember { mutableIntStateOf(0) }
        var leftKeysBottomPx by remember { mutableIntStateOf(0) }
        var rightKeysHeightPx by remember { mutableIntStateOf(0) }
        var barHeightPx by remember { mutableIntStateOf(0) }
        val shownCard: Any? = ui.card ?: ui.symbol
        // 卡片改變時重新量測, 不沿用前一張卡片的位置. 卡片的組合以相同的 key 重建, 大小相同時才會再次通知位置.
        var cardBounds by remember(shownCard) { mutableStateOf<MapLayout.CardBounds?>(null) }

        val height = constraints.maxHeight
        val barTop = if (ui.isHidden) height else height - barHeightPx
        // 編輯與量測中, banner 與資訊列只使用準心以上的空間, 字級放大時才不會蓋住準心.
        val aboveCrosshair = with(density) { (height / 2 - statusBottom).toDp() } - KEY_EDGE - CROSSHAIR_CLEARANCE
        val besideInfo = aboveCrosshair - with(density) { infoHeightPx.toDp() }
        val isInfoBesideBanners = isLandscape && model.banners.isNotEmpty() && besideInfo < MIN_BANNERS_HEIGHT
        val bannersMaxHeight =
            when {
                model.plan != null && isInfoBesideBanners -> aboveCrosshair
                model.plan != null -> min(besideInfo.coerceAtLeast(MIN_BANNERS_HEIGHT), maxHeight * BANNERS_MAX_FRACTION)
                isLandscape && shownCard == null -> with(density) { (barTop - statusBottom).toDp() } - KEY_EDGE * 2
                else -> maxHeight * BANNERS_MAX_FRACTION
            }
        val infoMaxHeight = if (isLandscape || model.banners.isEmpty()) aboveCrosshair else aboveCrosshair - MIN_BANNERS_HEIGHT
        val bannersBottom =
            maxOf(
                statusBottom,
                if (model.banners.isEmpty()) 0 else bannersBottomPx,
                if (model.plan == null) 0 else infoBottomPx,
            )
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
        if (model.plan?.isComputing == true) PlanCrosshairProgress(Modifier.align(Alignment.Center))
        if (model.mode == MapMode.MAP && !ui.isHidden) LocationMarkerSemantics(markerOnScreen, layout, actions)
        TopArea(
            model,
            isLandscape,
            isInfoBesideBanners,
            bannersMaxHeight,
            infoMaxHeight,
            actions,
            onBannersBottom = { bannersBottomPx = it },
            onInfoBottom = { infoBottomPx = it },
            onInfoHeight = { infoHeightPx = it },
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
            if (hasRightKeys(model.mode, ui)) {
                RightKeys(
                    model,
                    rotation,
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
            if (!ui.isHidden) MapBar(model, actions, isLandscape, Modifier.onSizeChanged { barHeightPx = it.height })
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
    isInfoBesideBanners: Boolean,
    bannersMaxHeight: Dp,
    infoMaxHeight: Dp,
    actions: MapActions,
    onBannersBottom: (Int) -> Unit,
    onInfoBottom: (Int) -> Unit,
    onInfoHeight: (Int) -> Unit,
    onLeftKeysBottom: (Int) -> Unit,
) {
    val insets = Modifier.windowInsetsPadding(mapInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
    val leftKeys: @Composable () -> Unit = {
        if (!model.ui.isHidden) {
            LeftKeys(
                model,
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
    val info: @Composable (Modifier) -> Unit = { modifier ->
        model.plan?.let { plan ->
            PlanInfoBar(
                plan.mode,
                plan.totals,
                modifier
                    .heightIn(max = infoMaxHeight)
                    .onSizeChanged { onInfoHeight(it.height) }
                    .onGloballyPositioned { onInfoBottom(it.boundsInRoot().bottom.roundToInt()) },
            )
        }
    }
    if (isLandscape) {
        Row(insets) {
            // 移動一點時沒有按鍵, 仍保留寬度, 使資訊列不左右移動.
            Box(if (model.plan == null) Modifier else Modifier.width(KEY_COLUMN_WIDTH)) { leftKeys() }
            if (model.plan != null && isInfoBesideBanners) {
                BoxWithConstraints(Modifier.weight(1f)) {
                    val infoMaxWidth = maxWidth - KEY_COLUMN_WIDTH - MIN_BANNERS_WIDTH - 16.dp
                    Row {
                        banners(Modifier.weight(1f).padding(horizontal = 8.dp).widthIn(max = BANNER_MAX_WIDTH))
                        info(Modifier.padding(top = 8.dp, end = KEY_COLUMN_WIDTH).widthIn(max = infoMaxWidth))
                    }
                }
            } else {
                Column(Modifier.weight(1f)) {
                    banners(Modifier.padding(horizontal = 8.dp).widthIn(max = BANNER_MAX_WIDTH))
                    info(Modifier.align(Alignment.CenterHorizontally).padding(start = 8.dp, top = 8.dp, end = KEY_COLUMN_WIDTH))
                }
            }
        }
    } else {
        Column(insets) {
            banners(Modifier.padding(horizontal = 8.dp))
            Box(Modifier.fillMaxWidth()) {
                leftKeys()
                info(Modifier.align(Alignment.TopCenter).padding(start = KEY_COLUMN_WIDTH, top = KEY_EDGE, end = KEY_COLUMN_WIDTH))
            }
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
            MapSheet(maxHeight, modifier, buttons = { PlaceCardButtons(model, actions) }) { PlaceCardContent(card.picked, model.card) }
        is MapCard.CoordinateCard ->
            MapSheet(maxHeight, modifier, buttons = { CoordinateCardButtons(model, actions) }) {
                CoordinateCardContent(card.at, model.card, actions::copyCoordinate)
            }
        is MapCard.RouteCard ->
            model.routes.firstOrNull { it.id == card.id }?.let { route ->
                MapSheet(maxHeight, modifier, buttons = { RouteCardButtons(route, canEdit = !model.isStarting, actions) }) {
                    RouteCardContent(route, model.card.ascentM)
                }
            }
        MapCard.RouteList ->
            MapSheet(maxHeight, modifier, buttons = { RouteListButtons(actions) }) { RouteListContent(model.routes, actions::openRoute) }
        null -> if (symbol != null) MapSheet(maxHeight, modifier, buttons = { SymbolCardButtons(actions) }) { SymbolCardContent(symbol) }
    }
}
