package io.github.nexgus.jiudge.mockup.screens.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nexgus.jiudge.mockup.data.ProfileMark
import io.github.nexgus.jiudge.mockup.data.ProfileSample
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym
import kotlin.math.roundToLong

/**
 * 游標資訊的按鍵 (PES §8.4). [enabled] 為 false 時三個按鍵皆停用 (統計的對象為本次錄製,
 * 編輯中的規劃路線或接續錄製中的錄製軌跡).
 */
internal class PlaceActions(
    val enabled: Boolean,
    val onAdd: () -> Unit,
    val onRename: () -> Unit,
    val onRemove: () -> Unit,
)

/**
 * 游標所在取樣點的資訊項目 (名稱與值, PES §8.2): 距離, 海拔, 坡度; 錄製軌跡另列錄製時刻與經過時間.
 * [elapsed] 為各取樣點的經過時間 (秒).
 */
internal fun cursorFields(
    pts: List<ProfileSample>,
    cursor: Int,
    isTrack: Boolean,
    elapsed: DoubleArray,
): List<Pair<String, String>> {
    val c = pts.getOrNull(cursor) ?: return emptyList()
    val out = ArrayList<Pair<String, String>>()
    out += StatsText.CURSOR_DISTANCE to Format.distance(c.dist)
    out += StatsText.CURSOR_ELEVATION to Format.meters(c.ele)
    out += StatsText.CURSOR_GRADE to Format.grade(c.gradeDeg ?: pts.getOrNull(cursor - 1)?.gradeDeg)
    if (isTrack && c.time != null) {
        out += StatsText.CURSOR_CLOCK to Format.clock(c.time)
        out += StatsText.CURSOR_ELAPSED to Format.duration(elapsed.getOrElse(cursor) { 0.0 }.roundToLong())
    }
    return out
}

/** 浮動資訊方塊中的一列: 項目名稱與值, 值過長時換行. */
@Composable
internal fun InfoLine(
    label: String,
    value: String,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            label,
            style = Jiudge.type.label.copy(lineHeight = 20.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(INFO_LABEL_WIDTH),
        )
        Text(
            value,
            style = Jiudge.type.secondary.copy(lineHeight = 20.sp, fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 浮動資訊方塊中項目名稱的寬度. */
internal val INFO_LABEL_WIDTH = 52.dp

/**
 * 游標資訊的按鍵列 (PES §8.4): 游標不在地點上為 "加入地點"; 在自動標示的地點上為 "移除";
 * 在自行加入的地點上為 "改名" 與 "移除". 文字按鍵, 不加圖示 (UX 表 4-1).
 */
@Composable
internal fun PlaceActionRow(
    place: ProfileMark?,
    actions: PlaceActions,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (place == null) {
            TextButton(onClick = actions.onAdd, enabled = actions.enabled) { Text(Labels.Stats.ADD_PLACE, style = Jiudge.type.button) }
        } else {
            if (place.custom) {
                TextButton(onClick = actions.onRename, enabled = actions.enabled) { Text(Labels.Stats.RENAME_PLACE, style = Jiudge.type.button) }
            }
            TextButton(onClick = actions.onRemove, enabled = actions.enabled) { Text(Labels.Stats.REMOVE_PLACE, style = Jiudge.type.button) }
        }
    }
}

/**
 * 游標資訊的外置版本: 繪圖區內沒有不遮住曲線的位置時, 由統計畫面疊在標題與摘要上 (直式) 或統計數據上方 (橫式),
 * 剖面圖不改變大小. 第一列為各項目, 第二列為地點的名稱與類別 (游標在地點上時), 按鍵與關閉游標的按鍵.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CursorInfoPanel(
    fields: List<Pair<String, String>>,
    place: ProfileMark?,
    actions: PlaceActions,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surface,
    shape: Shape = androidx.compose.ui.graphics.RectangleShape,
    elevation: androidx.compose.ui.unit.Dp = 0.dp,
) {
    Surface(modifier, color = container, shape = shape, shadowElevation = elevation) {
        Column(Modifier.padding(vertical = 4.dp)) {
            // 各欄依內容寬度排列, 數值取標題小的等寬數字; 寬度不足時換行.
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for ((label, value) in fields) {
                    Column {
                        Text(label, style = Jiudge.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, style = Jiudge.type.numberCompact, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (place != null) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            place.name,
                            style = Jiudge.type.secondary,
                            color = if (place.custom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(place.category, style = Jiudge.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                PlaceActionRow(place, actions)
                IconButton(onClick = onClose, Modifier.size(48.dp)) { JIcon(Sym.CLOSE, Labels.A11y.CLOSE_CURSOR) }
            }
        }
    }
}
