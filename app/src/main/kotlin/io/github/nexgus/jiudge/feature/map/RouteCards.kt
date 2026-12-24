package io.github.nexgus.jiudge.feature.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import io.github.nexgus.jiudge.core.overlay.OverlayColors
import io.github.nexgus.jiudge.core.overlay.PathStyleKind
import io.github.nexgus.jiudge.core.overlay.banding
import io.github.nexgus.jiudge.core.overlay.color
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.ui.DialogTextButton
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeDialog
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.distanceText
import io.github.nexgus.jiudge.ui.metersText

/** 路線卡 (PES 表 11-4). [ascentM] 計算完成之前與沒有高程資料時為 null. [isGuided] 為導引的對象. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.RouteCardContent(
    route: OpenedPath,
    ascentM: Double?,
    isGuided: Boolean = false,
) {
    // 名稱可能為區分路線的唯一依據, 因此完整顯示, 過長時卡片的內容可捲動.
    CardTitle(route.path.name, maxLines = Int.MAX_VALUE)
    KindLabel(route.path.kind, Modifier.padding(top = 4.dp), isGuided)
    FlowRow(
        Modifier.padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Metric(Messages.MapRoutes.DISTANCE, AnnotatedString(distanceText(route.distanceM)))
        Metric(Messages.MapRoutes.ASCENT, AnnotatedString(metersText(ascentM)))
        val photos = route.path.photos.size
        if (photos > 0) Metric(Messages.MapRoutes.PHOTOS, photoCountText(Messages.MapRoutes.photoCount(photos)))
    }
}

/** [text] 為照片的張數. 單位的字級小於數字, 使基線與其他項對齊 (PIS §6.7). */
internal fun photoCountText(text: String): AnnotatedString =
    buildAnnotatedString {
        val digits = text.takeWhile { it.isDigit() }
        append(digits)
        withStyle(SpanStyle(fontSize = 0.8.em)) { append(text.removePrefix(digits)) }
    }

@Composable
internal fun Metric(
    label: String,
    value: AnnotatedString,
) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = Jiudge.textStyles.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = Jiudge.textStyles.number, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** [isRecording] 為錄製期間, 包括已暫停. 這時可以導引, 而不能接續錄製. */
@Composable
internal fun RouteCardButtons(
    route: OpenedPath,
    canEdit: Boolean,
    isRecording: Boolean,
    actions: MapActions,
) {
    CardButton(JiudgeIcons.ELEVATION, Messages.MapRoutes.STATS, onClick = actions::openRouteStats)
    if (route.passCount > 1) CardButton(JiudgeIcons.SWAP_VERT, Messages.MapRoutes.SWITCH_PASS, onClick = actions::nextPass)
    if (isRecording) CardButton(JiudgeIcons.ROUTE, Messages.Recording.GUIDANCE, onClick = actions::guideRoute)
    when (route.path.kind) {
        PathKind.PLAN -> CardButton(JiudgeIcons.EDIT_ROAD, Messages.MapRoutes.EDIT, canEdit, onClick = actions::editRoute)
        PathKind.TRACK ->
            if (!isRecording) {
                CardButton(
                    JiudgeIcons.FIBER_MANUAL_RECORD,
                    Messages.MapRoutes.CONTINUE_RECORDING,
                    isRecord = true,
                    onClick = actions::continueRoute,
                )
            }
    }
    CardButton(JiudgeIcons.CLOSE, Messages.MapRoutes.CLOSE, onClick = actions::closeRoute)
}

/** 路線清單 (PES 表 11-4). [routes] 由下層到上層, 最後開啟者列在最上. */
@Composable
internal fun ColumnScope.RouteListContent(
    routes: List<OpenedPath>,
    onSelect: (Long) -> Unit,
) {
    CardTitle(Messages.MapRoutes.LIST_TITLE)
    Spacer(Modifier.size(4.dp))
    routes.asReversed().forEachIndexed { index, route ->
        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        RouteRow(route, onSelect) {
            Text(
                distanceText(route.distanceM),
                Modifier.padding(start = 12.dp),
                style = Jiudge.textStyles.number,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun RouteListButtons(actions: MapActions) {
    CardButton(JiudgeIcons.CLOSE, Messages.MapRoutes.CLOSE_ALL, onClick = actions::closeAllRoutes)
}

/** 點選處有數條路線時, 由使用者選擇 (PES 表 11-4). [routes] 由上層到下層. */
@Composable
internal fun ChooseRouteDialog(
    routes: List<OpenedPath>,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    JiudgeDialog(
        onDismissRequest = onDismiss,
        title = Messages.MapRoutes.CHOOSE_TITLE,
        confirmButton = { DialogTextButton(Messages.MapRoutes.CANCEL, onDismiss) },
    ) {
        for (route in routes) RouteRow(route, onSelect)
    }
}

@Composable
private fun RouteRow(
    route: OpenedPath,
    onSelect: (Long) -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onSelect(route.id) }
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                route.path.name,
                style = Jiudge.textStyles.body,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            KindLabel(route.path.kind, Modifier.padding(top = 2.dp))
        }
        trailing()
    }
}

/** 種類的文字與線段圖例 (UX §4.9). [isGuided] 為導引的對象, 圖例加上導引光帶. */
@Composable
internal fun KindLabel(
    kind: PathKind,
    modifier: Modifier = Modifier,
    isGuided: Boolean = false,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        LineLegend(if (kind == PathKind.PLAN) PathStyleKind.PLAN else PathStyleKind.TRACK, isGuided)
        Spacer(Modifier.width(8.dp))
        Text(
            if (kind == PathKind.PLAN) Messages.MapRoutes.PLAN else Messages.MapRoutes.TRACK,
            style = Jiudge.textStyles.secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 以 [kind] 在地圖上的顏色與線型畫出的一小段. */
@Composable
private fun LineLegend(
    kind: PathStyleKind,
    isGuided: Boolean,
) {
    Canvas(Modifier.size(width = 24.dp, height = 14.dp)) {
        val start = Offset(0f, center.y)
        val end = Offset(size.width, center.y)
        if (isGuided) drawLine(Color(OverlayColors.GUIDANCE_BAND), start, end, strokeWidth = 12.dp.toPx())
        drawLine(Color(OverlayColors.OUTLINE), start, end, strokeWidth = 6.dp.toPx())
        val banding = kind.banding
        if (banding != null) drawLine(Color(banding.lightColor), start, end, strokeWidth = 4.dp.toPx())
        // 地圖上的一段長於圖例, 因此縮短, 使圖例仍看得出深淺相間.
        val dash = if (banding == null) null else PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 4.dp.toPx()))
        drawLine(Color(kind.color), start, end, strokeWidth = 4.dp.toPx(), pathEffect = dash)
    }
}
