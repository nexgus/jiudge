package io.github.nexgus.jiudge.core.map

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.animation.PathInterpolator
import android.widget.OverScroller
import io.github.nexgus.jiudge.core.storage.MapDataHealth
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.MapPosition
import org.mapsforge.core.model.Rectangle
import org.mapsforge.core.model.Rotation
import org.mapsforge.core.util.Parameters
import org.mapsforge.map.android.view.MapView
import org.mapsforge.map.rendertheme.XmlRenderTheme
import java.util.concurrent.atomic.AtomicBoolean

/** 底圖或地圖樣式無法開啟或讀取. */
fun interface UnreadableListener {
    /** [item] 為 [MapDataManifest.BASEMAP] 或 [MapDataManifest.THEME]. 在主執行緒呼叫. */
    fun onUnreadable(item: String)
}

/** 地圖位置的改變. [byUser] 為使用者以手勢造成者, 含放開後的滑行. 皆在主執行緒呼叫. */
interface CameraListener {
    fun onCameraChanged(
        camera: MapCamera,
        byUser: Boolean,
    )

    /** 手勢或動畫結束, 地圖已停止. */
    fun onCameraIdle(byUser: Boolean)
}

/** 地圖上的單擊與長按. 座標為檢視的像素. */
interface MapTapListener {
    /** 單擊. 放開手指時立即呼叫 (PES §4.1). */
    fun onTap(
        x: Float,
        y: Float,
    )

    fun onLongPress(
        x: Float,
        y: Float,
    )
}

/**
 * 可旋轉的地形圖 (PIS §4.2.2).
 *
 * 依地圖資料清單自行開啟底圖, 地圖樣式與高程資料, 清單更換時改開新版, 位置與疊圖不變. 只在主執行緒使用.
 *
 * - 地圖的位置只以本類別的函數改變, 不直接改變 `model.mapViewPosition`. 手勢由本類別處理, mapsforge 圖層的
 *   `onTap` 與 `onLongPress` 不會被呼叫, 改用 [tapListener].
 * - 其他模組以 [overlays] 疊上自己的內容, 不加入 `layerManager`. 後者的內容隨圖磚放大, 旋轉時不保持正立.
 * - 使用完畢須呼叫 [destroyAll] 一次, 由 Compose 的 `AndroidView` 以 `onRelease` 負責, 其他位置不呼叫.
 *   暫停與恢復不須處理, 地圖沒有移動時不繪製.
 */
class RudyMapView(
    context: Context,
) : MapView(context) {
    var unreadableListener: UnreadableListener? = null
    var cameraListener: CameraListener? = null
    var tapListener: MapTapListener? = null

    /** 畫面內的地圖第一次全部繪出時呼叫一次. 在主執行緒呼叫. */
    var drawnListener: (() -> Unit)? = null

    /** 使用者能否以手勢移動與縮放地圖. 為 false 時仍通知單擊與長按. */
    var gesturesEnabled = true

    /** 目前的位置. 動畫期間為當下的位置. 繪製圖磚的執行緒亦讀取它. */
    @Volatile
    var camera = MapCamera(LatLong(23.7, 121.0), INITIAL_ZOOM)
        private set

    /** 畫面座標的換算. 檢視的大小確定之前沒有意義. */
    val projection: MapProjection
        get() = projectionOf(camera)

    /** 手勢或動畫正在移動地圖. */
    val isMoving: Boolean
        get() = isUserMoving || animator != null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** 底圖的地名與圖示. */
    val labels = LabelOverlay(scope, ::invalidate)

    /**
     * 疊在底圖上的內容, 先列者在下. 預設只有 [labels].
     *
     * 須畫在地名之下與之上的內容分別列在 [labels] 的前後, 自行呼叫 [LabelOverlay.draw] 者則不列出 [labels] (UX §5.7).
     */
    var overlays: List<MapOverlay> = listOf(labels)
        set(value) {
            field = value
            invalidate()
        }

    private val markingsWanted = MutableStateFlow(false)

    /** 是否準備標示層的圖磚. 為 false 時不繪製, 也不佔用快取. */
    var markingsEnabled: Boolean
        get() = markingsWanted.value
        set(value) {
            markingsWanted.value = value
        }

    private val gestures = MapGestures(context, GestureTarget())
    private var isUserMoving = false
    private var fling: OverScroller? = null
    private var animator: ValueAnimator? = null

    // 動畫的目的位置. 沒有動畫時為目前的位置.
    private var destination = camera
    private var onSized: (() -> Unit)? = null
    private var isDestroyed = false
    private val isDrawn = AtomicBoolean()

    private val files = MapTileFiles(context, model, ::projection)
    private var opened: InstalledMap? = null

    // 開啟或讀取失敗時的清單版本. 清單再次寫入之前不重試.
    private var failedGeneration: Int? = null
    private var base: MapTileLayer? = null
    private var marking: MarkingLayer? = null
    private var markingTheme: XmlRenderTheme? = null
    private val reported = mutableSetOf<String>()

    init {
        SymbolIdentifier.init(context)
        mapScaleBar.isVisible = false
        setBuiltInZoomControls(false)
        model.mapViewPosition.zoomLevelMin = MIN_ZOOM.toInt().toByte()
        model.mapViewPosition.zoomLevelMax = MAX_ZOOM.toInt().toByte()
        applyToModel()
        scope.launch {
            ProcessStartup.await()
            combine(MapDataManifest.generation, markingsWanted, ::Pair).collect { (generation, wanted) -> openMaps(generation, wanted) }
        }
    }

    /** 立即移到 [camera]. 進行中的動畫與滑行停止. */
    fun jumpTo(camera: MapCamera) {
        stopMoving()
        onSized = null
        setCamera(camera.copy(zoom = limitZoom(camera.zoom)), byUser = false)
        cameraListener?.onCameraIdle(byUser = false)
    }

    /**
     * 以動畫使 [at] 位於畫面座標 ([x], [y]), 省略時為檢視的中央. [zoom] 與 [rotation] 省略時維持不變.
     * 手機設定要求移除動畫時直接移到 (PIS §5.14).
     */
    fun moveTo(
        at: LatLong,
        x: Double = width / 2.0,
        y: Double = height / 2.0,
        zoom: Double = destination.zoom,
        rotation: Float = destination.rotation,
    ) = animateTo(projectionOf(destination).cameraWith(at, x, y, limitZoom(zoom), normalizeDegrees(rotation)), at)

    /**
     * 以動畫把 [points] 的外接矩形放進畫面上的 [area], 四周各留 48 dp, 縮放不大於 17 (PIS §5.14).
     * [area] 為 null 時為整個檢視. [endRoom] 為最後一點的右側另須留出的像素. 角度不變. 檢視的大小確定之前呼叫時, 於確定後移動.
     */
    fun fitTo(
        points: List<LatLong>,
        area: Rectangle? = null,
        endRoom: Double = 0.0,
    ) {
        if (width == 0 || height == 0) {
            onSized = { fitTo(points, area, endRoom) }
            return
        }
        val fitted =
            projectionOf(destination).cameraFitting(
                points = points,
                area = area ?: Rectangle(0.0, 0.0, width.toDouble(), height.toDouble()),
                margin = FIT_MARGIN_DP * resources.displayMetrics.density.toDouble(),
                maxZoom = FIT_MAX_ZOOM,
                endRoom = endRoom,
            ) ?: return
        val limited = fitted.copy(zoom = limitZoom(fitted.zoom))
        animateTo(limited, limited.center)
    }

    /** 以動畫轉到 [rotation]. [pivot] 在畫面上的位置不變, 省略時為檢視的中央. */
    fun rotateTo(
        rotation: Float,
        pivot: LatLong? = null,
    ) {
        val from = projectionOf(destination)
        val at = pivot ?: destination.center
        val place = from.toScreen(at)
        animateTo(from.cameraWith(at, place.x, place.y, rotation = normalizeDegrees(rotation)), at)
    }

    /** 把標示層的圖磚畫到 [canvas], 供路線疊圖使用. [markingsEnabled] 為 false 或尚未備妥時不繪製. */
    fun drawMarkings(
        canvas: Canvas,
        projection: MapProjection,
    ) {
        marking?.drawTo(canvas, projection)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return
        val projection = projection
        for (overlay in overlays) overlay.draw(canvas, projection)
    }

    override fun onSizeChanged(
        width: Int,
        height: Int,
        oldWidth: Int,
        oldHeight: Int,
    ) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        // 旋轉的軸心為檢視的中央.
        applyToModel()
        if (width == 0 || height == 0) return
        onSized?.let {
            onSized = null
            it()
        }
    }

    // 單擊經 tapListener 告知, 沒有供 performClick 執行的動作.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestures.onTouchEvent(event)
        return true
    }

    override fun destroyAll() {
        if (isDestroyed) return
        isDestroyed = true
        stopMoving()
        scope.cancel()
        labels.attach(null)
        marking = null
        super.destroyAll()
    }

    private fun projectionOf(camera: MapCamera) = MapProjection(camera, width, height, model.displayModel.tileSize)

    private fun limitZoom(zoom: Double) = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)

    private fun animateTo(
        to: MapCamera,
        anchor: LatLong,
    ) {
        stopMoving()
        onSized = null
        if (width == 0 || height == 0 || !ValueAnimator.areAnimatorsEnabled()) {
            setCamera(to, byUser = false)
            cameraListener?.onCameraIdle(byUser = false)
            return
        }
        destination = to
        val from = projection
        val target = projectionOf(to)
        val started =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = MOVE_MS
                interpolator = STANDARD
                addUpdateListener { setCamera(interpolateCamera(from, target, anchor, it.animatedFraction.toDouble()), byUser = false) }
                addListener(
                    object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            // stopMoving 取消時已清除, 不視為抵達.
                            if (animator !== animation) return
                            animator = null
                            setCamera(to, byUser = false)
                            cameraListener?.onCameraIdle(byUser = false)
                        }
                    },
                )
            }
        // start 會立即更新一次, 須先記錄為進行中, 否則目的位置被當下的位置取代.
        animator = started
        started.start()
    }

    private fun stopMoving() {
        fling?.forceFinished(true)
        fling = null
        isUserMoving = false
        val running = animator
        animator = null
        running?.cancel()
        destination = camera
    }

    private fun setCamera(
        camera: MapCamera,
        byUser: Boolean,
    ) {
        this.camera = camera
        if (animator == null) destination = camera
        applyToModel()
        invalidate()
        cameraListener?.onCameraChanged(camera, byUser)
    }

    private fun applyToModel() {
        val rotation = Rotation(camera.rotation, width / 2f, height / 2f)
        model.mapViewPosition.setMapPosition(MapPosition(camera.center, camera.zoom, rotation), false)
    }

    private suspend fun openMaps(
        generation: Int,
        wantsMarkings: Boolean,
    ) {
        val installed = withContext(Dispatchers.IO) { InstalledMap(MapDataManifest.current()) }
        if (!installed.isInstalled) return
        val canRetry = failedGeneration.let { it != null && it != generation }
        if (canRetry || installed.items != opened?.items) {
            opened = installed
            failedGeneration = null
            reported.clear()
            val layer = open { report -> files.openBase(installed, report, ::onDrawn) }
            if (layer != null) {
                labels.attach(layer)
                layerManager.layers.add(0, layer)
                val old = base
                base = layer
                markingTheme = null
                releaseMarkings()
                old?.let { release(it) }
            }
        }
        if (!wantsMarkings) {
            releaseMarkings()
        } else if (marking == null && base != null) {
            val theme = markingTheme ?: open { files.markingTheme(installed) }
            markingTheme = theme
            marking = theme?.let { open { report -> files.openMarkings(installed, it, report) } }?.also { layerManager.layers.add(it) }
        }
    }

    /** 執行 [block] 並處理無法讀取的項目. 傳給 [block] 的函數用於告知之後才發生的底圖讀取失敗. */
    private suspend fun <T : Any> open(block: (onBasemapUnreadable: () -> Unit) -> T): T? {
        val version = opened
        var result: T? = null
        try {
            withContext(NonCancellable + Dispatchers.IO) {
                result = block { scope.launch { if (version === opened) stopAfterFailure() } }
            }
        } catch (e: UnreadableMapException) {
            report(e.item)
        } catch (e: CancellationException) {
            // 開啟期間地圖檢視已釋放, 剛建立的圖層不會加入地圖.
            (result as? MapTileLayer)?.discard()
            throw e
        }
        return result
    }

    private fun onDrawn() {
        // 更換地圖資料後的新圖層亦會呼叫.
        if (isDrawn.getAndSet(true)) return
        scope.launch { drawnListener?.invoke() }
    }

    /** 底圖在使用中無法讀取. 停止繪製新的圖磚, 已繪出的部分維持 (PES §3.1). */
    private suspend fun stopAfterFailure() {
        withContext(Dispatchers.IO) { listOfNotNull(base, marking).forEach { it.stopRendering() } }
        report(MapDataManifest.BASEMAP)
    }

    private suspend fun report(item: String) {
        failedGeneration = MapDataManifest.generation.value
        if (!reported.add(item)) return
        withContext(Dispatchers.IO) { MapDataHealth.markUnreadable(item) }
        unreadableListener?.onUnreadable(item)
    }

    private suspend fun releaseMarkings() {
        val layer = marking ?: return
        marking = null
        release(layer)
    }

    // 等待進行中的繪製結束可達數百毫秒, 不在主執行緒進行.
    private suspend fun release(layer: MapTileLayer) =
        withContext(NonCancellable + Dispatchers.IO) {
            layerManager.layers.remove(layer)
            layer.discard()
        }

    private inner class GestureTarget : MapGestures.Target {
        override fun onTouchStart() {
            if (fling != null) finishUserMove()
        }

        override fun onPan(
            dx: Float,
            dy: Float,
        ) = moveByUser { it.panned(dx, dy) }

        override fun onZoom(
            levels: Double,
            x: Float,
            y: Float,
        ) = moveByUser { it.zoomed(levels, x, y) }

        override fun onFling(
            velocityX: Float,
            velocityY: Float,
        ) {
            if (isUserMoving) startFling(velocityX, velocityY)
        }

        override fun onTouchEnd() {
            if (isUserMoving && fling == null) finishUserMove()
        }

        override fun onTap(
            x: Float,
            y: Float,
        ) {
            tapListener?.onTap(x, y)
        }

        override fun onLongPress(
            x: Float,
            y: Float,
        ) {
            tapListener?.onLongPress(x, y)
        }
    }

    private fun moveByUser(change: (MapProjection) -> MapCamera) {
        if (!gesturesEnabled) return
        if (!isUserMoving) {
            stopMoving()
            isUserMoving = true
        }
        setCamera(change(projection), byUser = true)
    }

    private fun startFling(
        velocityX: Float,
        velocityY: Float,
    ) {
        val scroller = OverScroller(context)
        fling = scroller
        scroller.fling(0, 0, velocityX.toInt(), velocityY.toInt(), Int.MIN_VALUE, Int.MAX_VALUE, Int.MIN_VALUE, Int.MAX_VALUE)
        var x = 0
        var y = 0
        postOnAnimation(
            object : Runnable {
                override fun run() {
                    if (fling !== scroller) return
                    if (!scroller.computeScrollOffset()) {
                        finishUserMove()
                        return
                    }
                    setCamera(projection.panned((scroller.currX - x).toFloat(), (scroller.currY - y).toFloat()), byUser = true)
                    x = scroller.currX
                    y = scroller.currY
                    postOnAnimation(this)
                }
            },
        )
    }

    private fun finishUserMove() {
        stopMoving()
        cameraListener?.onCameraIdle(byUser = true)
    }

    private fun MapProjection.panned(
        dx: Float,
        dy: Float,
    ): MapCamera = cameraWith(toLatLong(0.0, 0.0), dx.toDouble(), dy.toDouble())

    private fun MapProjection.zoomed(
        levels: Double,
        x: Float,
        y: Float,
    ): MapCamera = cameraWith(toLatLong(x.toDouble(), y.toDouble()), x.toDouble(), y.toDouble(), zoom = limitZoom(camera.zoom + levels))

    private companion object {
        const val INITIAL_ZOOM = 8.0
        const val MIN_ZOOM = 5.0
        const val MAX_ZOOM = 22.0
        const val MOVE_MS = 300L
        const val FIT_MARGIN_DP = 48
        const val FIT_MAX_ZOOM = 17.0

        /** M3 的標準曲線. */
        val STANDARD = PathInterpolator(0.2f, 0f, 0f, 1f)

        init {
            // mapsforge 預設只接受整數的縮放.
            Parameters.FRACTIONAL_ZOOM = true
        }
    }
}
