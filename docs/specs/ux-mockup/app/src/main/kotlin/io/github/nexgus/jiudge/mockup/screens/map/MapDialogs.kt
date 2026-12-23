package io.github.nexgus.jiudge.mockup.screens.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.components.DISABLED_CONTENT_ALPHA
import io.github.nexgus.jiudge.mockup.components.RouteKindLabel
import io.github.nexgus.jiudge.mockup.data.AreaMap
import io.github.nexgus.jiudge.mockup.data.PathRecord
import io.github.nexgus.jiudge.mockup.flows.MapUpdateSample
import io.github.nexgus.jiudge.mockup.state.FixSource
import io.github.nexgus.jiudge.mockup.state.GuidancePhase
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.state.OrientationSetting
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym
import kotlin.math.roundToInt

@Composable
private fun DialogTitle(text: String) = Text(text, style = Jiudge.type.dialogTitle)

@Composable
private fun CloseButton(onClick: () -> Unit) =
    TextButton(onClick = onClick) { Text(MapStrings.CLOSE, style = Jiudge.type.button) }

/** "設定" 對話框 (PES §11.2). 變更立即生效. */
@Composable
internal fun SettingsDialog(
    s: MockState,
    onOrientation: (OrientationSetting) -> Unit,
    onKeepOn: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val m = Msg.MainMenu
    AlertDialog(
        onDismissRequest = onClose,
        title = { DialogTitle(m.SETTINGS_TITLE) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(m.ORIENTATION, style = Jiudge.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(
                    OrientationSetting.AUTO to m.ORIENTATION_AUTO,
                    OrientationSetting.PORTRAIT to m.ORIENTATION_PORTRAIT,
                    OrientationSetting.LANDSCAPE to m.ORIENTATION_LANDSCAPE,
                ).forEach { (v, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = s.orientation == v, role = Role.RadioButton) { onOrientation(v) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = s.orientation == v, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(label, style = Jiudge.type.body)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SettingSwitch(m.KEEP_SCREEN_ON, s.keepScreenOn, onKeepOn)
            }
        },
        confirmButton = { CloseButton(onClose) },
    )
}

@Composable
private fun SettingSwitch(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch) { onChange(it) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = Jiudge.type.body, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** "關於" 對話框 (PES §11.4): 版本, 地圖版本, 以及地圖, 地圖資料, 高程與地圖樣式的來源. */
@Composable
internal fun AboutDialog(
    s: MockState,
    onClose: () -> Unit,
) {
    val m = Msg.MainMenu
    AlertDialog(
        onDismissRequest = onClose,
        title = { DialogTitle(m.ABOUT_TITLE) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AboutRow(m.ABOUT_VERSION, MapStrings.APP_VERSION)
                AboutRow(m.ABOUT_MAP_VERSION, if (s.mapVersionReadable) MapUpdateSample.CURRENT_VERSION else Format.NONE)
                AboutRow(
                    m.ABOUT_SOURCES,
                    MapStrings.SOURCE_MAP,
                    MapStrings.SOURCE_MAP_DATA,
                    MapStrings.SOURCE_ROUTING,
                    MapStrings.SOURCE_ELEVATION,
                    MapStrings.SOURCE_STYLE,
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(m.ABOUT_CLOSE, style = Jiudge.type.button) } },
    )
}

@Composable
private fun AboutRow(
    label: String,
    vararg values: String,
) {
    Column {
        Text(label, style = Jiudge.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // 數項之間留間隔, 使換行的一項與下一項有所區別.
        values.forEachIndexed { i, value ->
            Text(
                value,
                style = Jiudge.type.body,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = if (i == 0) 0.dp else 4.dp),
            )
        }
    }
}

/** "定位資訊" 對話框 (PES §4.2). 沒有資料的項目顯示 "--"; 座標的各列點選即複製. */
@Composable
internal fun LocationInfoDialog(
    s: MockState,
    loc: SimFix?,
    onCopy: (String) -> Unit,
    onClose: () -> Unit,
) {
    val none = Format.NONE
    val serviceOff = !s.locationService
    val fix = loc?.fix
    val gps = !serviceOff && fix == FixSource.GPS
    val network = !serviceOff && fix == FixSource.NETWORK
    val status =
        when {
            serviceOff -> MapStrings.FIX_SERVICE_OFF
            fix == FixSource.GPS -> MapStrings.FIX_GPS
            fix == FixSource.NETWORK -> MapStrings.FIX_NETWORK
            else -> MapStrings.FIX_STALE
        }
    val dem = loc?.let { if (s.demAvailable) AreaMap.elevation(it.at) else null }
    // 衛星定位的海拔與高程資料略有差異; 沒有高程資料時仍有數值.
    val gnssAlt = if (gps) AreaMap.elevation(loc.at)?.plus(7) else null
    val (used, visible, cnr) =
        when {
            serviceOff -> Triple(null, null, null)
            gps -> Triple(14, 27, 38)
            network -> Triple(3, 11, 23)
            else -> Triple(0, 5, null)
        }
    AlertDialog(
        onDismissRequest = onClose,
        title = { DialogTitle(Msg.Location.info.title.orEmpty()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (loc != null) CoordinateRows(loc.at, onCopy)
                HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                when {
                    dem != null && gnssAlt != null -> {
                        LabeledValue(MapStrings.ELEVATION_DEM, Format.meters(dem))
                        LabeledValue(MapStrings.ELEVATION_GNSS, Format.meters(gnssAlt))
                    }
                    dem != null -> LabeledValue(MapStrings.ELEVATION_DEM, Format.meters(dem))
                    gnssAlt != null -> LabeledValue(MapStrings.ELEVATION_GNSS, Format.meters(gnssAlt))
                    else -> LabeledValue(MapStrings.ELEVATION, none)
                }
                LabeledValue(MapStrings.FIX_STATUS, status)
                LabeledValue(MapStrings.SATELLITES, if (used == null || visible == null) none else "$used／$visible")
                val rating =
                    when {
                        cnr == null -> null
                        cnr >= 35 -> Triple(Sym.SIGNAL_CELLULAR_ALT, MapStrings.SIGNAL_GOOD, MaterialTheme.colorScheme.onSurface)
                        cnr >= 25 -> Triple(Sym.SIGNAL_CELLULAR_ALT_2_BAR, MapStrings.SIGNAL_FAIR, MaterialTheme.colorScheme.onSurface)
                        else -> Triple(Sym.SIGNAL_CELLULAR_ALT_1_BAR, MapStrings.SIGNAL_WEAK, Jiudge.ext.warning)
                    }
                LabeledValue(MapStrings.SIGNAL, cnr?.let { "$it dB-Hz" } ?: none) {
                    if (rating != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            JIcon(rating.first, null, small = true, tint = rating.third)
                            Spacer(Modifier.width(2.dp))
                            Text(rating.second, style = Jiudge.type.secondary, color = rating.third)
                        }
                    }
                }
                val acc = loc?.accuracyM?.roundToInt()
                val speed = loc?.speedMps
                LabeledValue(MapStrings.H_ACCURACY, if ((gps || network) && acc != null) "$acc m" else none)
                LabeledValue(MapStrings.V_ACCURACY, if (gps) "9 m" else none)
                LabeledValue(MapStrings.SPEED, if ((gps || network) && speed != null) Format.speed(speed * 3.6) else none)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(Msg.Location.info.confirm.orEmpty(), style = Jiudge.type.button) } },
    )
}

/**
 * "導引" 對話框 (PES §9.8, PIS 表 6-3): 已開啟的路線 (最後開啟者在上, 每列註明種類) 與 "原路返回起點";
 * 導引中另列 "反向導引" 與 "結束導引", 目前的對象以主要色加註 "（導引中）". 選擇一項即生效.
 */
@Composable
internal fun GuidanceDialog(
    s: MockState,
    onRoute: (String) -> Unit,
    onReturn: () -> Unit,
    onReverse: () -> Unit,
    onEnd: () -> Unit,
    onAlert: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val g = Msg.Guidance
    val guiding = s.guidance != GuidancePhase.NONE
    AlertDialog(
        onDismissRequest = onClose,
        title = { DialogTitle(g.DIALOG_TITLE) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                s.openedPaths.reversed().forEach { p ->
                    val current = guiding && s.guidanceTarget == p.id
                    GuideRow(p.name + if (current) g.CURRENT_SUFFIX else "", current, true, { onRoute(p.id) }) {
                        RouteKindLabel(p.kind, guided = current)
                    }
                }
                val currentReturn = guiding && s.guidanceTarget == MockState.RETURN_TO_START
                GuideRow(
                    g.RETURN_TO_START + if (currentReturn) g.CURRENT_SUFFIX else "",
                    currentReturn,
                    s.livePointCount >= 2,
                    onReturn,
                    null,
                )
                if (guiding) {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    GuideRow(g.REVERSE, false, s.guidanceTarget != MockState.RETURN_TO_START, onReverse, null)
                    GuideRow(g.END, false, true, onEnd, null)
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .toggleable(value = s.offRouteAlert, role = Role.Switch) { onAlert(it) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(g.OFF_ROUTE_ALERT, style = Jiudge.type.body, modifier = Modifier.weight(1f))
                    Switch(checked = s.offRouteAlert, onCheckedChange = null)
                }
            }
        },
        confirmButton = { CloseButton(onClose) },
    )
}

@Composable
private fun GuideRow(
    text: String,
    current: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    sub: (@Composable () -> Unit)?,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else DISABLED_CONTENT_ALPHA)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text,
            style = Jiudge.type.body,
            color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        sub?.invoke()
    }
}

/** "選擇路線" 對話框 (PES 表 11-4): 點選處有數條路線時列出, 由使用者選擇. */
@Composable
internal fun ChooseRouteDialog(
    paths: List<PathRecord>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(Msg.MapRoutes.chooseRoute.title.orEmpty()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                paths.forEach { p -> GuideRow(p.name, false, true, { onPick(p.id) }) { RouteKindLabel(p.kind) } }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(Msg.MapRoutes.chooseRoute.dismiss.orEmpty(), style = Jiudge.type.button) } },
    )
}

/** 候選清單 (PES §4.6): 每列為符號的圖示, 中文名稱與地物的名稱. */
@Composable
internal fun CandidatesDialog(
    hits: List<SymbolHit>,
    onPick: (SymbolHit) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = Msg.Identify.candidates(hits.size)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(t.title.orEmpty()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                hits.forEach { h ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { onPick(h) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SymbolThumb(h, 40)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(h.displayName, style = Jiudge.type.body, color = MaterialTheme.colorScheme.onSurface)
                            h.featureName?.let { Text(it, style = Jiudge.type.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(t.dismiss.orEmpty(), style = Jiudge.type.button) } },
    )
}
