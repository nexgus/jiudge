package io.github.nexgus.jiudge.mockup.screens.map.basemap

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.data.FakeMap
import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.screens.map.MapCamera
import io.github.nexgus.jiudge.mockup.screens.map.MapProjection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.pow

/** 地圖手勢的回呼, 以 rememberUpdatedState 包裝, 手勢偵測不因回呼改變而重啟. */
internal class MapGestureCallbacks(
    val camera: State<MapCamera>,
    val onCameraChange: State<(MapCamera) -> Unit>,
    val onTap: State<(MapPoint, Offset) -> Unit>,
    val onLongPress: State<(MapPoint, Offset) -> Unit>,
    val onGestureEnd: State<() -> Unit>,
)

/** 雙擊後上下拖曳時, 每拖曳這段距離縮放一倍. */
private val QUICK_ZOOM_DP_PER_LEVEL = 120.dp

/** 雙擊的第二下與第一下的距離上限. */
private val DOUBLE_TAP_SLOP = 48.dp

/** 縮放一級的倍數. */
private const val ZOOM_STEP = 2.0

/** 地圖的置中與縮放動畫 (UX §3.9). */
private const val ANIMATION_MS = 300

/** 把中心限制在假地圖的涵蓋範圍之內, 比例限制在 [MapCamera] 的上下限之內. */
private fun MapCamera.clamped(): MapCamera =
    copy(
        center = MapPoint(center.x.coerceIn(FakeMap.COVER_MIN_M, FakeMap.COVER_MAX_M), center.y.coerceIn(FakeMap.COVER_MIN_M, FakeMap.COVER_MAX_M)),
        metersPerDp = metersPerDp.coerceIn(MapCamera.MIN_METERS_PER_DP, MapCamera.MAX_METERS_PER_DP),
    )

/** 以畫面上的 [focus] 為不動點, 放大 [factor] 倍 (小於 1 為縮小). */
private fun MapCamera.zoomAbout(
    focus: Offset,
    factor: Double,
    size: IntSize,
    density: Float,
): MapCamera {
    val f = MapProjection(this, size, density).toMap(focus)
    val mpd = (metersPerDp / factor).coerceIn(MapCamera.MIN_METERS_PER_DP, MapCamera.MAX_METERS_PER_DP)
    val k = mpd / metersPerDp
    return copy(center = MapPoint(f.x + (center.x - f.x) * k, f.y + (center.y - f.y) * k), metersPerDp = mpd).clamped()
}

/** 畫面上平移 [pan] 像素 (地圖隨手指移動). */
private fun MapCamera.panBy(
    pan: Offset,
    size: IntSize,
    density: Float,
): MapCamera {
    val c = MapProjection(this, size, density).toMap(Offset(size.width / 2f - pan.x, size.height / 2f - pan.y))
    return copy(center = c).clamped()
}

/**
 * PES §4.1 的地圖手勢: 單指拖曳, 雙指縮放 (以兩指中心為不動點, 不旋轉), 雙擊放大一級,
 * 雙擊後不放開上下拖曳連續縮放 (向下放大, 向上縮小), 雙指同時單擊縮小一級.
 * 單擊在確認不是雙擊之後才回報; 長按在手指未移動時回報.
 * [enabled] 為 false 時地圖不能移動, 單擊立即回報, 不回報長按.
 */
internal fun Modifier.mapGestures(
    enabled: Boolean,
    cb: MapGestureCallbacks,
    scope: CoroutineScope,
): Modifier =
    pointerInput(enabled) {
        val vc = viewConfiguration
        val slop = vc.touchSlop
        var pendingTap: Job? = null
        var animation: Job? = null
        var lastTapUp = 0L
        var lastTapPos = Offset.Zero

        fun mapPointAt(o: Offset): MapPoint = MapProjection(cb.camera.value, size, density).toMap(o)

        fun animateZoom(
            focus: Offset,
            factor: Double,
        ) {
            val start = cb.camera.value
            animation =
                scope.launch {
                    animate(0f, 1f, animationSpec = tween(ANIMATION_MS)) { v, _ ->
                        cb.onCameraChange.value(start.zoomAbout(focus, factor.pow(v.toDouble()), size, density))
                    }
                    cb.onGestureEnd.value()
                }
        }

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            animation?.cancel()
            val secondTap =
                enabled &&
                    pendingTap?.isActive == true &&
                    down.uptimeMillis - lastTapUp <= vc.doubleTapTimeoutMillis &&
                    (down.position - lastTapPos).getDistance() <= DOUBLE_TAP_SLOP.toPx()
            if (secondTap) pendingTap?.cancel()

            var working = cb.camera.value
            var moved = false
            var dragged = Offset.Zero
            var slopPassed = false
            var multi = false
            var multiStart = 0L
            var multiMovement = 0f
            var multiCentroid = down.position
            var quickZoom = false
            var longPressed = false
            var lastEvent: PointerEvent? = null

            fun apply(c: MapCamera) {
                working = c
                moved = true
                cb.onCameraChange.value(c)
            }

            while (true) {
                val waitLongPress = enabled && !secondTap && !slopPassed && !multi && !longPressed
                val event =
                    if (waitLongPress) {
                        val elapsed = (lastEvent?.changes?.firstOrNull()?.uptimeMillis ?: down.uptimeMillis) - down.uptimeMillis
                        withTimeoutOrNull((vc.longPressTimeoutMillis - elapsed).coerceAtLeast(0L)) { awaitPointerEvent() }
                    } else {
                        awaitPointerEvent()
                    }
                if (event == null) {
                    longPressed = true
                    cb.onLongPress.value(mapPointAt(down.position), down.position)
                    continue
                }
                lastEvent = event
                val pressed = event.changes.count { it.pressed }
                if (pressed == 0) break
                if (longPressed || !enabled) {
                    if (!enabled) {
                        dragged += event.changes.first().positionChange()
                        if (pressed >= 2) multi = true
                    }
                    continue
                }
                if (pressed >= 2 && !multi) {
                    multi = true
                    multiStart = event.changes.first().uptimeMillis
                }
                if (multi) {
                    val zoom = event.calculateZoom()
                    val pan = event.calculatePan()
                    val centroid = event.calculateCentroid(useCurrent = false)
                    if (centroid != Offset.Unspecified) multiCentroid = centroid
                    multiMovement += pan.getDistance() + abs(zoom - 1f) * 100f
                    if (multiMovement > slop) {
                        var c = working.panBy(pan, size, density)
                        if (zoom != 1f && centroid != Offset.Unspecified) c = c.zoomAbout(centroid + pan, zoom.toDouble(), size, density)
                        apply(c)
                    }
                } else if (secondTap) {
                    val change = event.changes.first { it.pressed }
                    if (!quickZoom && abs(change.position.y - down.position.y) > slop) quickZoom = true
                    if (quickZoom) {
                        val dy = change.position.y - change.previousPosition.y
                        val factor = 2.0.pow(dy / QUICK_ZOOM_DP_PER_LEVEL.toPx().toDouble())
                        apply(working.zoomAbout(down.position, factor, size, density))
                    }
                } else {
                    val pan = event.calculatePan()
                    dragged += pan
                    if (!slopPassed && dragged.getDistance() > slop) slopPassed = true
                    if (slopPassed) apply(working.panBy(pan, size, density))
                }
                event.changes.forEach { if (it.positionChange() != Offset.Zero) it.consume() }
            }

            val upTime = lastEvent.changes.firstOrNull()?.uptimeMillis ?: down.uptimeMillis
            when {
                longPressed -> Unit
                !enabled -> if (!multi && dragged.getDistance() <= slop) cb.onTap.value(mapPointAt(down.position), down.position)
                moved -> cb.onGestureEnd.value()
                secondTap -> animateZoom(down.position, ZOOM_STEP)
                multi -> if (upTime - multiStart <= vc.longPressTimeoutMillis) animateZoom(multiCentroid, 1.0 / ZOOM_STEP)
                slopPassed -> Unit
                else -> {
                    lastTapUp = upTime
                    lastTapPos = down.position
                    val pos = down.position
                    pendingTap =
                        scope.launch {
                            delay(vc.doubleTapTimeoutMillis)
                            cb.onTap.value(mapPointAt(pos), pos)
                        }
                }
            }
        }
    }
