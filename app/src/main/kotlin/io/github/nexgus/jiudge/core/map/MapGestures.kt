package io.github.nexgus.jiudge.core.map

import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import kotlin.math.ln

/**
 * 地圖的手勢 (PES §4.1). 單指拖曳移動, 放開後滑行, 雙指縮放, 單擊與長按. 雙指不旋轉地圖 (PES §4.3).
 *
 * mapsforge 內建的手勢含雙擊縮放, 且一律以畫面中央縮放, 因此不使用.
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

        fun onFling(
            velocityX: Float,
            velocityY: Float,
        )

        /** 手指全部離開. 在 [onFling] 之後, [onTap] 之前呼叫. */
        fun onTouchEnd()

        /** 單擊. 放開手指時立即呼叫. */
        fun onTap(
            x: Float,
            y: Float,
        )

        fun onLongPress(
            x: Float,
            y: Float,
        )
    }

    private val detector = GestureDetector(context, Listener())
    private val scaleDetector = ScaleGestureDetector(context, ScaleListener()).apply { isQuickScaleEnabled = false }

    private val tap = TapRecognizer()

    fun onTouchEvent(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                target.onTouchStart()
                tap.onDown()
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> tap.onOtherGesture()
        }
        scaleDetector.onTouchEvent(event)
        detector.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            target.onTouchEnd()
            if (tap.onUp()) target.onTap(event.x, event.y)
        }
    }

    // SimpleOnGestureListener 含雙擊的介面, 偵測器會因此辨識雙擊, 所以不繼承它.
    private inner class Listener : GestureDetector.OnGestureListener {
        override fun onDown(e: MotionEvent) = true

        override fun onShowPress(e: MotionEvent) = Unit

        override fun onSingleTapUp(e: MotionEvent) = false

        override fun onScroll(
            e1: MotionEvent?,
            e2: MotionEvent,
            distanceX: Float,
            distanceY: Float,
        ): Boolean {
            tap.onOtherGesture()
            target.onPan(-distanceX, -distanceY)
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

        override fun onLongPress(e: MotionEvent) {
            tap.onOtherGesture()
            target.onLongPress(e.x, e.y)
        }
    }

    private inner class ScaleListener : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val factor = detector.scaleFactor.toDouble()
            if (factor > 0) target.onZoom(ln(factor) / ln(2.0), detector.focusX, detector.focusY)
            return true
        }
    }
}

/** 判斷一次觸控是否為單擊. 按下至放開之間另有拖曳, 長按, 第二根手指或取消者不是單擊. */
internal class TapRecognizer {
    private var isTap = false

    fun onDown() {
        isTap = true
    }

    fun onOtherGesture() {
        isTap = false
    }

    /** 手指全部離開. 這次觸控為單擊時回傳 true. */
    fun onUp(): Boolean = isTap.also { isTap = false }
}
