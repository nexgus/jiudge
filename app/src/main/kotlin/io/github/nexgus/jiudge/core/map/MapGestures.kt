package io.github.nexgus.jiudge.core.map

import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln

/**
 * 地圖的手勢 (PES §4.1). 單指拖曳移動, 雙指縮放, 雙擊放大一級, 雙擊後不放開並上下拖曳連續縮放, 雙指單擊縮小一級.
 * 雙指不旋轉地圖 (PES §4.3).
 *
 * mapsforge 內建的手勢一律以畫面中央縮放, 且沒有雙指單擊, 因此不使用.
 */
internal class MapGestures(
    context: Context,
    private val target: Target,
) {
    /** 座標與距離皆為畫面的像素, 縮放的單位為級. */
    interface Target {
        fun onTouchStart()

        fun onPan(
            dx: Float,
            dy: Float,
        )

        fun onZoom(
            levels: Double,
            x: Float,
            y: Float,
        )

        /** 以動畫縮放 [levels] 級. */
        fun onZoomStep(
            levels: Int,
            x: Float,
            y: Float,
        )

        fun onFling(
            velocityX: Float,
            velocityY: Float,
        )

        /** 手指全部離開. 在 [onZoomStep] 與 [onFling] 之後呼叫. */
        fun onTouchEnd()

        /** 已確認不是雙擊的單擊. */
        fun onTap(
            x: Float,
            y: Float,
        )

        fun onLongPress(
            x: Float,
            y: Float,
        )
    }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val zoomDragPerLevel = ZOOM_DRAG_DP * context.resources.displayMetrics.density

    private val detector = GestureDetector(context, Listener())
    private val scaleDetector = ScaleGestureDetector(context, ScaleListener()).apply { isQuickScaleEnabled = false }

    // 雙擊的第二次按下之後, 上一個拖曳位置. 不在雙擊中時為 null.
    private var dragY: Float? = null
    private var isDragZooming = false
    private var secondDownX = 0f
    private var secondDownY = 0f

    // 可能成為雙指單擊時, 兩指按下的位置. 移動過遠或超過時間後為 null.
    private var twoFingers: List<Pair<Float, Float>>? = null

    fun onTouchEvent(event: MotionEvent) {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) target.onTouchStart()
        trackTwoFingerTap(event)
        scaleDetector.onTouchEvent(event)
        detector.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            dragY = null
            isDragZooming = false
            detector.setIsLongpressEnabled(true)
            target.onTouchEnd()
        }
    }

    private fun trackTwoFingerTap(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> twoFingers = null
            MotionEvent.ACTION_POINTER_DOWN ->
                twoFingers = if (event.pointerCount == 2) List(2) { event.getX(it) to event.getY(it) } else null
            MotionEvent.ACTION_MOVE ->
                twoFingers?.let { start ->
                    val moved =
                        event.pointerCount != 2 ||
                            start.withIndex().any { (i, at) -> hypot(event.getX(i) - at.first, event.getY(i) - at.second) > touchSlop }
                    if (moved) twoFingers = null
                }
            MotionEvent.ACTION_POINTER_UP -> {
                val start = twoFingers ?: return
                twoFingers = null
                if (event.eventTime - event.downTime > TWO_FINGER_TAP_MS) return
                target.onZoomStep(-1, (start[0].first + start[1].first) / 2, (start[0].second + start[1].second) / 2)
            }
        }
    }

    private inner class Listener : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onScroll(
            e1: MotionEvent?,
            e2: MotionEvent,
            distanceX: Float,
            distanceY: Float,
        ): Boolean {
            // 尚可能為雙指單擊時不移動, 避免縮小的同時地圖略微偏移.
            if (twoFingers == null) target.onPan(-distanceX, -distanceY)
            return true
        }

        override fun onFling(
            e1: MotionEvent?,
            e2: MotionEvent,
            velocityX: Float,
            velocityY: Float,
        ): Boolean {
            target.onFling(velocityX, velocityY)
            return true
        }

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            target.onTap(e.x, e.y)
            return true
        }

        override fun onLongPress(e: MotionEvent) = target.onLongPress(e.x, e.y)

        override fun onDoubleTap(e: MotionEvent): Boolean {
            // 第二次按下後停留時也會觸發長按, 之後的拖曳即不再送來.
            detector.setIsLongpressEnabled(false)
            return true
        }

        override fun onDoubleTapEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragY = e.y
                    secondDownX = e.x
                    secondDownY = e.y
                }
                MotionEvent.ACTION_MOVE -> dragZoom(e.y)
                MotionEvent.ACTION_UP -> if (dragY != null && !isDragZooming) target.onZoomStep(1, secondDownX, secondDownY)
            }
            return true
        }

        private fun dragZoom(y: Float) {
            val from = dragY ?: return
            if (!isDragZooming) {
                if (abs(y - from) <= touchSlop) return
                isDragZooming = true
            } else {
                target.onZoom(((y - from) / zoomDragPerLevel).toDouble(), secondDownX, secondDownY)
            }
            dragY = y
        }
    }

    private inner class ScaleListener : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val factor = detector.scaleFactor.toDouble()
            if (factor > 0) target.onZoom(ln(factor) / ln(2.0), detector.focusX, detector.focusY)
            return true
        }
    }

    private companion object {
        const val ZOOM_DRAG_DP = 100
        const val TWO_FINGER_TAP_MS = 300L
    }
}
