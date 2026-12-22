package io.github.nexgus.jiudge.mockup.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.data.PathKind
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym

/** 清單中的 "匯入" 標籤 (UX §4.9): 全圓角, 外框色 1 dp 框, 表面變體上的文字色, 標籤中. 不可點選. */
@Composable
fun ImportTag(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(
            Msg.Manage.TAG_IMPORTED,
            style = Jiudge.type.label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** 清單中的 "錄製中" 標籤 (UX §4.9): 錄製色的實心圓點加表面上的文字色, 沒有外框, 圓點不變化. */
@Composable
fun RecordingTag(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        JIcon(Sym.FIBER_MANUAL_RECORD, null, Modifier.size(16.dp), filled = true, small = true, tint = Jiudge.ext.record)
        Spacer(Modifier.width(2.dp))
        Text(Msg.Manage.TAG_RECORDING, style = Jiudge.type.label, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** 地圖上的路線種類 (UX 表 5-1), 用於線段圖例. */
enum class RouteLineKind {
    /** 錄製中的錄製軌跡: 錄製軌跡色, 實線. */
    RECORDING,

    /** 已開啟的錄製軌跡: 軌跡藍, 實線. */
    TRACK,

    /** 已開啟或編輯中的規劃路線: 規劃紫與規劃淡紫相間的長色帶. */
    PLAN,

    /** 量測的路線: 疊圖黑與量測淡灰相間的短色帶. */
    MEASURE,
    ;

    companion object {
        fun of(kind: PathKind): RouteLineKind = if (kind == PathKind.TRACK) TRACK else PLAN
    }
}

/**
 * 路線種類的線段圖例 (UX §4.9 最後一點): 長 24 dp, 以該種類在地圖上的顏色與線型畫出, 加疊圖描邊.
 * 規劃路線與量測為深淺相間的連續色帶, 描邊連續, 較淺的一色鋪滿整條, 較深的一色分段畫在其上 (UX §5.1 規則 4).
 *
 * @param guided 導引的路線, 下方另畫導引光帶.
 */
@Composable
fun RouteKindLegend(
    kind: RouteLineKind,
    modifier: Modifier = Modifier,
    guided: Boolean = false,
) {
    val ov = Jiudge.overlay
    val color =
        when (kind) {
            RouteLineKind.RECORDING -> ov.recordingTrack
            RouteLineKind.TRACK -> ov.trackBlue
            RouteLineKind.PLAN -> ov.planPurple
            RouteLineKind.MEASURE -> ov.overlayBlack
        }
    val light =
        when (kind) {
            RouteLineKind.PLAN -> ov.planPurpleLight
            RouteLineKind.MEASURE -> ov.measureGray
            else -> null
        }
    Canvas(modifier.size(width = 24.dp, height = 14.dp)) {
        val y = size.height / 2
        val dash =
            when (kind) {
                RouteLineKind.PLAN -> PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 4.dp.toPx()))
                RouteLineKind.MEASURE -> PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
                else -> null
            }
        if (guided) {
            drawLine(ov.guideBand, Offset(0f, y), Offset(size.width, y), strokeWidth = 12.dp.toPx())
        }
        drawLine(ov.stroke, Offset(0f, y), Offset(size.width, y), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Butt)
        if (light != null) drawLine(light, Offset(0f, y), Offset(size.width, y), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Butt)
        drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 4.dp.toPx(), pathEffect = dash, cap = StrokeCap.Butt)
    }
}

/** 種類文字前加線段圖例 (路線卡, 路線清單與 "導引" 對話框中的種類). */
@Composable
fun RouteKindLabel(
    kind: PathKind,
    modifier: Modifier = Modifier,
    style: TextStyle = Jiudge.type.secondary,
    guided: Boolean = false,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        RouteKindLegend(RouteLineKind.of(kind), guided = guided)
        Spacer(Modifier.width(8.dp))
        Text(kind.label, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
