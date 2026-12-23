package io.github.nexgus.jiudge.feature.map

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.map.SymbolIcon
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.monospace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mapsforge.core.model.LatLong
import java.io.File

/**
 * 卡片中須查詢才能得知的內容.
 *
 * @property elevationM 座標卡的海拔.
 * @property settlement 座標結果的地點卡中, 鄰近的行政區.
 * @property ascentM 路線卡的累計爬升.
 * @property distance 地點卡中與現在位置的距離與方位, 尚未取得定位時為 null.
 */
internal data class CardDetails(
    val elevationM: Float? = null,
    val settlement: String? = null,
    val distance: String? = null,
    val ascentM: Double? = null,
)

/** 地點卡 (PES 表 11-4). */
@Composable
internal fun ColumnScope.PlaceCardContent(
    picked: PickedPlace,
    details: CardDetails,
) {
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    when (picked) {
        is PickedPlace.Named -> {
            CardTitle(picked.place.name)
            Text(picked.place.kindName, style = Jiudge.textStyles.secondary, color = variant)
            LabeledValue(Messages.Coordinate.ELEVATION, metersText(picked.place.elevationM), Modifier.padding(top = 8.dp))
        }
        is PickedPlace.Typed -> {
            Text(picked.reading.text, style = Jiudge.textStyles.cardTitle.monospace(), color = MaterialTheme.colorScheme.onSurface)
            Text(picked.reading.basis, style = Jiudge.textStyles.secondary, color = variant)
            details.settlement?.let { Text(it, style = Jiudge.textStyles.secondary, color = variant) }
        }
    }
    details.distance?.let {
        Text(it, Modifier.padding(top = 8.dp), style = Jiudge.textStyles.body, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun PlaceCardButtons(
    model: MapScreenModel,
    actions: MapActions,
) {
    MeasureToButton(model, actions)
    CardButton(JiudgeIcons.SEARCH, Messages.Cards.BACK_TO_RESULTS, onClick = actions::backToResults)
    CardButton(JiudgeIcons.CLOSE, Messages.Cards.CLOSE, onClick = actions::closeCard)
}

/** 座標卡 (PES 表 11-4). */
@Composable
internal fun ColumnScope.CoordinateCardContent(
    at: LatLong,
    details: CardDetails,
    onCopy: (String) -> Unit,
) {
    CoordinateRows(at, onCopy)
    HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
    LabeledValue(Messages.Coordinate.ELEVATION, metersText(details.elevationM))
}

@Composable
internal fun CoordinateCardButtons(
    model: MapScreenModel,
    actions: MapActions,
) {
    MeasureToButton(model, actions)
    CardButton(JiudgeIcons.CLOSE, Messages.Cards.CLOSE, onClick = actions::closeCard)
}

@Composable
private fun MeasureToButton(
    model: MapScreenModel,
    actions: MapActions,
) = CardButton(JiudgeIcons.STRAIGHTEN, Messages.Cards.MEASURE_TO, model.isLocated && !model.isStarting, onClick = actions::measureToCard)

/** 符號卡 (PES §4.6). */
@Composable
internal fun ColumnScope.SymbolCardContent(symbol: SymbolCandidate) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        symbol.icon?.let { SymbolImage(it, 56.dp) }
        Column(Modifier.weight(1f)) {
            CardTitle(symbol.displayName)
            symbol.featureName?.let { Text(it, style = Jiudge.textStyles.body, color = MaterialTheme.colorScheme.onSurface) }
        }
    }
    symbol.surface?.let { LabeledValue(Messages.Identify.SURFACE, it, Modifier.padding(top = 8.dp)) }
}

@Composable
internal fun SymbolCardButtons(actions: MapActions) {
    CardButton(JiudgeIcons.CLOSE, Messages.Identify.CLOSE, onClick = actions::closeSymbol)
}

internal val SymbolCandidate.displayName: String get() = symbol ?: Messages.Identify.UNKNOWN_SYMBOL

/** 地物的名稱, 沒有名稱時為編號. */
internal val SymbolCandidate.featureName: String? get() = name ?: ref

@Composable
internal fun CardTitle(
    text: String,
    maxLines: Int = 2,
) = Text(
    text,
    style = Jiudge.textStyles.cardTitle,
    color = MaterialTheme.colorScheme.onSurface,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

/** 符號的圖檔依淺色的地圖設計, 因此底色一律為白色. 讀取完成前與無法讀取時只有底色. */
@Composable
internal fun SymbolImage(
    svg: File,
    size: Dp,
) {
    val padding = 6.dp
    val pixels = with(LocalDensity.current) { (size - padding * 2).roundToPx() }
    val bitmap by produceState<Bitmap?>(null, svg, pixels) { value = withContext(Dispatchers.IO) { SymbolIcon.render(svg, pixels) } }
    Box(
        Modifier
            .size(size)
            .clip(MaterialTheme.shapes.small)
            .background(Color.White)
            .padding(padding),
    ) {
        bitmap?.let { Image(it.asImageBitmap(), contentDescription = null) }
    }
}

/** 五種格式的座標, 點選一列即複製 (PES §4.4). */
@Composable
internal fun CoordinateRows(
    at: LatLong,
    onCopy: (String) -> Unit,
) {
    for (row in coordinateRows(at)) {
        val click = row.copyText?.let { text -> Modifier.clickable { onCopy(text) } } ?: Modifier
        Column(
            Modifier
                .fillMaxWidth()
                .then(click)
                .heightIn(min = 48.dp)
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(row.label, style = Jiudge.textStyles.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(row.text, style = Jiudge.textStyles.coordinate, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** 名稱在前, 數值在後的一列. 放不下時數值移到下一行. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LabeledValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    FlowRow(
        modifier.fillMaxWidth().heightIn(min = 32.dp).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            Modifier.padding(end = 16.dp),
            style = Jiudge.textStyles.secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(value, style = Jiudge.textStyles.coordinate, color = MaterialTheme.colorScheme.onSurface)
            trailing?.invoke()
        }
    }
}
