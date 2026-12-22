package io.github.nexgus.jiudge.mockup.screens.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.components.RecordingStatusIcon
import io.github.nexgus.jiudge.mockup.components.RecordingStatusInfo
import io.github.nexgus.jiudge.mockup.components.RouteKindLabel
import io.github.nexgus.jiudge.mockup.data.AreaMap
import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.PathRecord
import io.github.nexgus.jiudge.mockup.data.PathStats
import io.github.nexgus.jiudge.mockup.screens.map.basemap.BaseMapView
import io.github.nexgus.jiudge.mockup.state.GuidancePhase
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym

/**
 * 卡片中的按鍵: 圖示加文字 (UX §3.8 規則 4). [primary] 為該組的主要操作, 以填色按鍵呈現 (UX §4.2);
 * 其餘為文字按鍵. [tint] 為圖示的顏色 (例 "接續錄製" 與 "繼續錄製" 的錄製色).
 */
@Composable
internal fun CardButton(
    icon: Sym,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    primary: Boolean = false,
    tint: Color = Color.Unspecified,
    filledIcon: Boolean = false,
) {
    val content: @Composable () -> Unit = {
        JIcon(
            icon,
            null,
            Modifier.size(18.dp),
            filled = filledIcon,
            small = true,
            tint = if (tint != Color.Unspecified && enabled && !primary) tint else LocalContentColor.current,
        )
        Spacer(Modifier.width(6.dp))
        Text(label, style = Jiudge.type.button)
    }
    if (primary) {
        Button(onClick = onClick, enabled = enabled, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) { content() }
    } else {
        // 內距小於 M3 的預設, 使路線卡的四個按鍵在常見的寬度下排成一列.
        TextButton(onClick = onClick, enabled = enabled, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) { content() }
    }
}

/** 卡片底部固定的按鍵列; 一列放不下時換行. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CardButtons(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) { content() }
}

/** 卡片的內容 ([body], 可捲動) 與固定在卡片底部的按鍵 ([buttons]). */
internal class CardParts(
    val body: @Composable () -> Unit,
    val buttons: @Composable () -> Unit,
)

/** 路線卡 (PES 表 11-4): 名稱, 種類, 距離, 累計爬升, 照片的張數. */
@Composable
internal fun RouteCardContent(
    path: PathRecord,
    demAvailable: Boolean,
    guided: Boolean,
) {
    val st = PathStats.of(path, demAvailable)
    Text(path.name, style = Jiudge.type.cardTitle, color = MaterialTheme.colorScheme.onSurface)
    RouteKindLabel(path.kind, Modifier.padding(top = 4.dp), guided = guided)
    Metrics(path.photos.size) {
        Metric(MapStrings.DISTANCE, Format.distance(st.distanceM))
        Metric(MapStrings.ASCENT, Format.meters(st.ascentM))
    }
}

/** 數據列; 有照片時最後一項為照片的張數. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Metrics(
    photoCount: Int,
    photoCountColor: Color = Color.Unspecified,
    metrics: @Composable () -> Unit,
) {
    FlowRow(
        Modifier.padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        metrics()
        if (photoCount > 0) Metric(MapStrings.PHOTOS, "$photoCount", valueColor = photoCountColor, unit = MapStrings.PHOTO_UNIT)
    }
}

/** 路線清單 (PES 表 11-4): 已開啟的路線, 最後開啟者在上, 每列註明種類與距離; 末尾為 "全部關閉". */
@Composable
internal fun RouteListContent(
    paths: List<PathRecord>,
    onRow: (String) -> Unit,
) {
    Text(Msg.MapRoutes.ROUTE_LIST_TITLE, style = Jiudge.type.cardTitle, color = MaterialTheme.colorScheme.onSurface)
    Spacer(Modifier.heightIn(min = 8.dp))
    paths.reversed().forEachIndexed { i, p ->
        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable { onRow(p.id) }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    p.name,
                    style = Jiudge.type.body,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                RouteKindLabel(p.kind, Modifier.padding(top = 2.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(Format.distance(PathStats.of(p).distanceM), style = Jiudge.type.number, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 錄製面板 (PES 表 11-4, §9.3, §9.6, §9.8). */
@Composable
internal fun RecordingPanelContent(
    info: RecordingStatusInfo,
    photoCount: Int,
) {
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        RecordingStatusIcon(info.phase, info.fault)
        Spacer(Modifier.width(8.dp))
        Text(info.statusText, style = Jiudge.type.cardTitle, color = if (info.paused) dim else MaterialTheme.colorScheme.onSurface)
    }
    val numberColor = if (info.paused) dim else Color.Unspecified
    Metrics(photoCount, numberColor) {
        Metric(MapStrings.DISTANCE, info.distance, valueColor = numberColor)
        Metric(MapStrings.ELAPSED, info.elapsed, valueColor = numberColor)
        Metric(MapStrings.ASCENT, info.ascent, valueColor = numberColor)
    }
    if (info.guidance != GuidancePhase.NONE) {
        Column(Modifier.padding(top = 8.dp)) {
            if (info.remaining != null) {
                GuideLine(Sym.ROUTE, Msg.Recording.remaining(info.remaining), if (info.paused) dim else MaterialTheme.colorScheme.primary)
            }
            if (info.guidance == GuidancePhase.ARRIVED) {
                GuideLine(Sym.SPORTS_SCORE, Msg.Recording.ARRIVED, MaterialTheme.colorScheme.primary)
            }
            if (info.offRoute != null) {
                GuideLine(Sym.WARNING, Msg.Recording.offRoute(info.offRoute), Jiudge.ext.warning)
            }
        }
    }
}

@Composable
private fun GuideLine(
    sym: Sym,
    text: String,
    color: Color,
) {
    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        JIcon(sym, null, small = true, tint = color)
        Spacer(Modifier.width(6.dp))
        Text(text, style = Jiudge.type.number, color = color)
    }
}

/** 五種格式的座標 (PES §4.4), 點選一列即複製. */
@Composable
internal fun CoordinateRows(
    p: MapPoint,
    onCopy: (String) -> Unit,
) {
    coordRows(p).forEach { r ->
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { onCopy(r.copy) }
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                if (r.zone != null) "${r.label}　${r.zone}" else r.label,
                style = Jiudge.type.label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(r.display, style = Jiudge.type.coordinate, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** 標籤與數值的一列. */
@Composable
internal fun LabeledValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth().heightIn(min = 32.dp).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Jiudge.type.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = Jiudge.type.coordinate, color = MaterialTheme.colorScheme.onSurface)
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            trailing()
        }
    }
}

/** 地點卡 (PES 表 11-4, §4.5). */
@Composable
internal fun PlaceCardContent(
    hit: PlaceHit,
    distanceText: String?,
) {
    val c = hit.coord
    if (c == null) {
        val title = if (hit.ele != null && hit.category == "山頭") "${hit.name}　${hit.ele} m" else hit.name.orEmpty()
        Text(title, style = Jiudge.type.cardTitle, color = MaterialTheme.colorScheme.onSurface)
        Text(hit.category.orEmpty(), style = Jiudge.type.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.heightIn(min = 8.dp))
        LabeledValue(MapStrings.ELEVATION, hit.ele?.let { "$it m" } ?: Format.NONE)
    } else {
        Text(c.text, style = Jiudge.type.cardTitle.copy(fontFamily = FontFamily.Monospace), color = MaterialTheme.colorScheme.onSurface)
        Text(c.basisText, style = Jiudge.type.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant)
        hit.district?.let { Text(it, style = Jiudge.type.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    if (distanceText != null) {
        Text(distanceText, style = Jiudge.type.body, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 8.dp))
    }
}

/** 座標卡 (PES 表 11-4, §4.4): 五種格式的座標與海拔. */
@Composable
internal fun CoordCardContent(
    p: MapPoint,
    demAvailable: Boolean,
    onCopy: (String) -> Unit,
) {
    CoordinateRows(p, onCopy)
    HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
    LabeledValue(MapStrings.ELEVATION, if (demAvailable) Format.meters(AreaMap.elevation(p)) else Format.NONE)
}

/** 符號卡 (PES §4.6): 符號的圖示, 中文名稱, 地物的名稱或編號, 路面的種類. */
@Composable
internal fun SymbolCardContent(
    hit: SymbolHit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SymbolThumb(hit, 56)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(hit.displayName, style = Jiudge.type.cardTitle, color = MaterialTheme.colorScheme.onSurface)
            hit.featureName?.let { Text(it, style = Jiudge.type.body, color = MaterialTheme.colorScheme.onSurface) }
        }
    }
    hit.surface?.let { LabeledValue(MapStrings.SURFACE, it, Modifier.padding(top = 8.dp)) }
}

/**
 * 符號的圖示: 以地圖在該處的放大畫面呈現地圖樣式所畫的符號 (空殼沒有地圖樣式的圖檔).
 * 上層另蓋一層不處理手勢的空白, 使點選交給外層的列.
 */
@Composable
internal fun SymbolThumb(
    hit: SymbolHit,
    sizeDp: Int,
) {
    Box(Modifier.size(sizeDp.dp).clip(RoundedCornerShape(8.dp))) {
        BaseMapView(
            camera = MapCamera(hit.at, 0.6),
            onCameraChange = {},
            gesturesEnabled = false,
        )
        Box(Modifier.matchParentSize().pointerInput(Unit) {})
    }
}
