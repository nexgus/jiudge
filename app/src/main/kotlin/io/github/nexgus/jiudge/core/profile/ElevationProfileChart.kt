package io.github.nexgus.jiudge.core.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.places.ProfileMark

/**
 * 可操作的高程剖面圖 (PES §8.2). 單指點選或拖曳移動游標, 雙指縮放與平移橫軸. 改變 [stats] 或 [axis] 時,
 * 橫軸回到全程.
 *
 * @param cursor 游標所在的取樣點, 沒有游標時為 null. 由呼叫者依 [onCursor] 與 [onMark] 更新.
 * @param onCursor 游標移到另一個取樣點. 拖曳途中改為雙指操作時, 以拖曳前的 [cursor] 呼叫.
 * @param onMark 點選地點的標記, 或拖曳到它的附近, 游標應移到該地點.
 * @param markDescription 地點的標記的無障礙名稱.
 * @param info 游標的資訊, 沿繪圖區的上緣或下緣, 放在不遮住曲線之處. 須攔截自己範圍內的點選.
 * @param onInfoFits 是否有放得下 [info] 之處. 為 false 時 [info] 不顯示, 由呼叫者顯示於剖面圖之外.
 *   剖面圖的大小不得隨之改變, 否則兩種位置可能反覆交替.
 */
@Composable
fun ElevationProfileChart(
    stats: TraceStats,
    marks: List<ProfileMark>,
    axis: Axis,
    cursor: Int?,
    colors: ChartColors,
    onCursor: (Int?) -> Unit,
    onMark: (ProfileMark) -> Unit,
    markDescription: (ProfileMark) -> String,
    onInfoFits: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    info: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val textSize = MaterialTheme.typography.labelMedium.fontSize
    val scale = remember(density, textSize) { ChartScale(density.density, with(density) { textSize.toPx() }) }
    val pens = remember(colors, scale) { ChartPens(colors, scale) }
    val full = remember(stats, axis) { axis.fullViewport(stats) }
    val series = remember(stats, axis) { ChartSeries(stats.profile, axis, full.end) }
    var viewport by remember(stats, axis) { mutableStateOf(full) }

    BoxWithConstraints(modifier) {
        val size = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val layout =
            remember(size, series, marks, viewport, scale, pens) { ChartLayout(size, series, marks, viewport, scale, pens.text) }
        val gestures by rememberUpdatedState(
            object : ChartGestures {
                override val cursor = cursor

                override fun tap(position: Offset) {
                    layout.markAt(position)?.let(onMark) ?: moveCursor(layout.sampleAt(position.x))
                }

                override fun drag(x: Float) {
                    layout.markNear(x)?.let(onMark) ?: moveCursor(layout.sampleAt(x))
                }

                override fun moveCursor(sample: Int?) {
                    if (sample != cursor) onCursor(sample)
                }

                override fun transform(
                    zoom: Float,
                    fromX: Float,
                    toX: Float,
                ) {
                    viewport = viewport.moved(zoom, layout.fractionAt(fromX), layout.fractionAt(toX), full, axis.minSpan)
                }
            },
        )
        Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectChartGestures { gestures } }) {
            drawIntoCanvas { pens.draw(it.nativeCanvas, layout, cursor) }
        }
        MarkSemantics(layout, markDescription, onMark)
        if (cursor != null) CursorInfo(layout, cursor, onInfoFits, info)
    }
}

/** 剖面圖對手勢的反應. */
private interface ChartGestures {
    val cursor: Int?

    fun tap(position: Offset)

    fun drag(x: Float)

    fun moveCursor(sample: Int?)

    /** 兩指的中心由 [fromX] 移到 [toX], 同時放大 [zoom] 倍. */
    fun transform(
        zoom: Float,
        fromX: Float,
        toX: Float,
    )
}

private enum class Gesture { TAP, DRAG, TRANSFORM }

/** [target] 在每次使用時取得, 因為版面隨手勢改變. */
private suspend fun PointerInputScope.detectChartGestures(target: () -> ChartGestures) =
    awaitEachGesture {
        val down = awaitFirstDown()
        val cursorBefore = target().cursor
        var gesture = Gesture.TAP
        do {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.size > 1) {
                if (gesture == Gesture.DRAG) target().moveCursor(cursorBefore)
                gesture = Gesture.TRANSFORM
                val from = event.calculateCentroid(useCurrent = false)
                val to = event.calculateCentroid(useCurrent = true)
                // 剛放下第二指時, 沒有兩指皆在的前一個位置.
                if (from != Offset.Unspecified && to != Offset.Unspecified) target().transform(event.calculateZoom(), from.x, to.x)
            } else if (pressed.size == 1) {
                val x = pressed.single().position
                if (gesture == Gesture.TAP && (x - down.position).getDistance() > viewConfiguration.touchSlop) gesture = Gesture.DRAG
                if (gesture == Gesture.DRAG) target().drag(x.x)
            } else if (gesture == Gesture.TAP && event.changes.none { it.isConsumed }) {
                target().tap(down.position)
            }
            event.changes.forEach { it.consume() }
        } while (pressed.isNotEmpty())
    }

/** 供螢幕閱讀器使用的地點的標記. 不處理觸控, 點選由剖面圖判定. */
@Composable
private fun MarkSemantics(
    layout: ChartLayout,
    description: (ProfileMark) -> String,
    onTap: (ProfileMark) -> Unit,
) {
    val half = with(LocalDensity.current) { ChartDp.TOUCH_HALF.dp.toPx() }
    for (placed in layout.marks) {
        Box(
            Modifier
                .offset { (placed.center - Offset(half, half)).round() }
                .size((ChartDp.TOUCH_HALF * 2).dp)
                .semantics {
                    contentDescription = description(placed.mark)
                    role = Role.Button
                    onClick {
                        onTap(placed.mark)
                        true
                    }
                },
        )
    }
}

/** 游標的資訊目前的位置. 只在版面計算時讀寫, 改變時不須重新計算版面. */
private class ShownInfo {
    var at: Rect? = null
}

@Composable
private fun CursorInfo(
    layout: ChartLayout,
    cursor: Int,
    onFits: (Boolean) -> Unit,
    content: @Composable () -> Unit,
) {
    var fits by remember { mutableStateOf(true) }
    val shown = remember(layout.series, layout.plot) { ShownInfo() }
    val report by rememberUpdatedState(onFits)
    LaunchedEffect(fits) { report(fits) }
    DisposableEffect(Unit) { onDispose { report(true) } }
    Box(
        Modifier.layout { measurable, constraints ->
            val maxWidth = layout.infoArea.width.toInt()
            // 寬度超過可放置的範圍時不壓縮內容, 視為放不下.
            val isTooWide = measurable.maxIntrinsicWidth(Constraints.Infinity) > maxWidth
            val placeable = measurable.measure(Constraints(maxWidth = maxWidth))
            val size = Size(placeable.width.toFloat(), placeable.height.toFloat())
            val at = if (isTooWide) null else layout.infoPosition(size, cursor, shown.at)
            shown.at = at
            fits = at != null
            layout(constraints.maxWidth, constraints.maxHeight) {
                if (at != null) placeable.place(at.topLeft.round())
            }
        },
    ) { content() }
}
