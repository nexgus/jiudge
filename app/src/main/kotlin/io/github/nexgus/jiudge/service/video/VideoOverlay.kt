package io.github.nexgus.jiudge.service.video

import android.graphics.Bitmap
import android.graphics.Canvas
import java.io.File
import kotlin.math.atan2

/** 疊在 3D 地形上的一張圖片. [isZoomed] 表示它以縮小的大小顯示, 例如放大途中的照片. */
internal class OverlayImage(
    val bitmap: Bitmap,
    val isZoomed: Boolean = false,
) {
    /** 內容改變的次數. 繪製者據以重新上傳紋理. */
    var version = 0
        private set
    private var key: Any? = null

    /** [next] 與前一次不同時, 清除並重新繪製. */
    fun redraw(
        next: Any,
        draw: (Canvas) -> Unit,
    ) {
        if (next == key) return
        key = next
        bitmap.eraseColor(0)
        draw(Canvas(bitmap))
        version++
    }

    companion object {
        fun of(
            width: Int,
            height: Int,
            draw: (Canvas) -> Unit = {},
        ) = OverlayImage(Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)).apply { draw(Canvas(bitmap)) }

        fun solid(color: Int) = of(1, 1) { it.drawColor(color) }
    }
}

/** 一張圖片在畫面上的位置, 大小與不透明度. */
internal class OverlayItem(
    val image: OverlayImage,
    val left: Double,
    val top: Double,
    val width: Double,
    val height: Double,
    val alpha: Double,
)

/** 一格畫面. */
internal class VideoShot(
    val moment: Moment,
    val camera: Camera,
    /** 推進的位置, 為推進全程的比例. */
    val fraction: Double,
    /** 推進的位置在畫面上的座標. */
    val position: ScreenPoint,
    /** 片頭的整條錄製軌跡的不透明度. 推進段與片尾只畫已走過的部分, 為 0. */
    val wholeRoute: Double,
)

/**
 * 影片中 3D 地形以外的內容, 包括文字, 旗幟, 指北針, 山頭與照片 (PIS §5.12.4). 須依格的順序呼叫.
 *
 * @param photos 照片與描述, 依時間軸的編號排列.
 * @param loadPhoto 讀取轉正的照片, 長邊不低於指定的像素. 失敗時拋出的例外使製作失敗.
 */
internal class VideoOverlay(
    private val route: VideoRoute,
    private val terrain: TerrainGrid,
    private val cameras: VideoCameras,
    private val content: VideoContent,
    private val cards: VideoCards,
    private val text: VideoText,
    private val peaks: PeakLabels,
    private val photos: List<VideoSnapshot.Photo>,
    private val photoPositions: List<Double>,
    private val loadPhoto: (File, Int) -> Bitmap,
) {
    private val dot = OverlayImage.of(VideoMarks.DOT_SIZE, VideoMarks.DOT_SIZE, VideoMarks::drawDot)
    private val title = cardImage(cards.titleArea, cards::drawTitle)
    private val card = cardImage(cards.cardArea, cards::drawCard)
    private val readoutBox = cardImage(cards.readoutArea, cards::drawReadoutBox)
    private val readouts = content.readouts.map { OverlayImage.of(cards.readoutWidth.toInt(), READOUT_HEIGHT) }
    private val compass = OverlayImage.of(VideoMarks.COMPASS_SIZE, VideoMarks.COMPASS_SIZE)
    private val sides = FlagSides.choose(listOf(cameras.intro, cameras.outro).map { it.project(route.start) to it.project(route.end) })
    private val startFlag = flagImage(false, sides.start)
    private val endFlag = flagImage(true, sides.end)
    private val peakImages = HashMap<Pair<String, Int>, Pair<OverlayImage, VideoMarks.PeakBox>>()

    private val photoScrim = OverlayImage.solid(VideoColors.PHOTO_SCRIM)
    private val photoFrame = OverlayImage.solid(-1)

    /** 顯示中的照片與它的描述. 沒有描述時 [text] 為 null. */
    private class LoadedPhoto(
        val image: OverlayImage,
        val caption: PhotoCaption,
        val text: OverlayImage?,
    )

    private val loaded = HashMap<Int, LoadedPhoto>()

    private fun load(photo: VideoSnapshot.Photo): LoadedPhoto {
        val caption = PhotoCaption.of(photo.description) { line, size -> text.width(line, PhotoCaption.styleOf(size)) }
        val image = OverlayImage(fitToArea(loadPhoto(photo.file, VideoFrame.HEIGHT), caption.photoHeight), isZoomed = true)
        return LoadedPhoto(image, caption, if (caption.lines.isEmpty()) null else caption.image(text))
    }

    private fun cardImage(
        area: Area,
        draw: (Canvas) -> Unit,
    ) = OverlayImage.of(area.width.toInt(), area.height.toInt(), draw)

    private fun flagImage(
        isEnd: Boolean,
        side: Int,
    ) = OverlayImage.of(VideoMarks.FLAG_WIDTH, VideoMarks.FLAG_HEIGHT) { VideoMarks.drawFlag(it, isEnd, side) }

    /** 繪製第一格之前呼叫一次. */
    fun prepare(first: VideoShot) = peaks.settle(first.camera, avoided(first))

    /** 這一格的圖片, 由下而上排列. */
    fun items(shot: VideoShot): List<OverlayItem> =
        buildList {
            peaks.next(shot.camera, avoided(shot)).forEach { add(peakItem(it)) }
            addFlags(shot)
            addAt(dot, shot.position.x - DOT_CENTER, shot.position.y - DOT_CENTER, dotAlpha(shot))
            addCards(shot)
            compass.redraw(roundUp(compassTurn(shot.camera) * COMPASS_STEPS)) { VideoMarks.drawCompass(it, text, compassTurn(shot.camera)) }
            addAt(compass, VideoMarks.COMPASS_X - COMPASS_CENTER, VideoMarks.COMPASS_Y - COMPASS_CENTER, 1.0)
            addPhotos(shot)
        }

    private fun MutableList<OverlayItem>.addAt(
        image: OverlayImage,
        left: Double,
        top: Double,
        alpha: Double,
    ) {
        if (alpha > 0) add(OverlayItem(image, left, top, image.bitmap.width.toDouble(), image.bitmap.height.toDouble(), alpha))
    }

    private fun dotAlpha(shot: VideoShot): Double =
        when (shot.moment.phase) {
            VideoPhase.INTRO -> 1 - shot.wholeRoute
            VideoPhase.ADVANCE -> 1.0
            VideoPhase.OUTRO -> 1 - outroFade(shot.moment)
        }

    /** 片尾的統計卡片與終點旗淡入, 推進的位置淡出. */
    private fun outroFade(moment: Moment): Double = smoothStep((moment.elapsed - 0.5) / 0.5)

    /** 山頭的標示須避開的範圍. */
    private fun avoided(shot: VideoShot): List<Area> =
        buildList {
            shot.position.run { add(Area(x - 40, y - 40, x + 40, y + 40)) }
            add(Area(870.0, 140.0, 1030.0, 300.0))
            add(flagArea(shot.camera.project(route.start)))
            val moment = shot.moment
            if (moment.phase != VideoPhase.ADVANCE) add(flagArea(shot.camera.project(route.end)))
            // 名稱有數行時, 標題與卡片較高, 範圍隨之延伸.
            if (moment.phase == VideoPhase.INTRO || moment.phase == VideoPhase.ADVANCE && moment.advanced < TITLE_FADE_S) {
                add(Area(60.0, 130.0, 1020.0, cards.titleArea.bottom + 64))
            }
            if (moment.phase == VideoPhase.OUTRO) add(Area(60.0, cards.cardArea.top - 102, 1020.0, 1862.0))
        }

    private fun flagArea(at: ScreenPoint) = Area(at.x - 70, at.y - 105, at.x + 70, at.y + 16)

    private fun peakItem(shown: ShownPeak): OverlayItem {
        val (image, box) =
            peakImages.getOrPut(shown.peak.label to shown.textSize) {
                val box = VideoMarks.PeakBox(text.width(shown.peak.label, VideoMarks.peakStyle(shown.textSize)), shown.textSize)
                OverlayImage.of(box.width, box.height) { VideoMarks.drawPeak(it, text, shown.peak.label, shown.textSize, box) } to box
            }
        return OverlayItem(image, shown.at.x - box.x, shown.at.y - box.y, box.width.toDouble(), box.height.toDouble(), shown.alpha)
    }

    private fun MutableList<OverlayItem>.addFlags(shot: VideoShot) {
        val endAlpha =
            when (shot.moment.phase) {
                VideoPhase.INTRO -> 1.0
                VideoPhase.ADVANCE -> 0.0
                VideoPhase.OUTRO -> outroFade(shot.moment)
            }
        listOf(Triple(startFlag, route.start, 1.0), Triple(endFlag, route.end, endAlpha))
            .filter { (_, _, alpha) -> alpha > 0 }
            .map { (image, at, alpha) ->
                Triple(image, shot.camera.project(at), if (isFlagHidden(shot, at)) alpha * HIDDEN_FLAG_ALPHA else alpha)
            }.filter { (_, at, _) -> at.depth > 0 }
            .sortedBy { (_, at, _) -> at.y }
            .forEach { (image, at, alpha) -> addAt(image, at.x - VideoMarks.FLAG_X, at.y - VideoMarks.FLAG_Y, alpha) }
    }

    private fun isFlagHidden(
        shot: VideoShot,
        at: Vec3,
    ) = terrain.hides(shot.camera.eye, at, FLAG_LIFT_M)

    private fun MutableList<OverlayItem>.addCards(shot: VideoShot) {
        val moment = shot.moment
        when (moment.phase) {
            VideoPhase.INTRO -> addTitle(1.0)
            VideoPhase.ADVANCE -> {
                addTitle(1 - smoothStep(moment.advanced / TITLE_FADE_S))
                addReadouts(shot)
            }
            VideoPhase.OUTRO -> {
                addReadouts(shot)
                addAt(card, cards.cardArea.left, cards.cardArea.top, outroFade(moment))
            }
        }
    }

    private fun MutableList<OverlayItem>.addTitle(alpha: Double) = addAt(title, cards.titleArea.left, cards.titleArea.top, alpha)

    private fun MutableList<OverlayItem>.addReadouts(shot: VideoShot) {
        val alpha = shot.moment.readoutAlpha
        if (alpha <= 0) return
        addAt(readoutBox, cards.readoutArea.left, cards.readoutArea.top, alpha)
        val sample = route.nearestTo(shot.fraction)
        readouts.forEachIndexed { i, image ->
            val figure = content.readouts[i](sample)
            image.redraw(figure) { cards.drawReadout(it, figure) }
            addAt(image, cards.readoutArea.left + i * cards.readoutWidth, cards.readoutArea.top + cards.readoutValueTop, alpha)
        }
    }

    /** 照片由拍攝位置放大到最大, 結束時縮回. 縮小時的白邊使它與地圖分明. */
    private fun MutableList<OverlayItem>.addPhotos(shot: VideoShot) {
        val moment = shot.moment.photos
        val layers = moment?.layers.orEmpty()
        loaded.keys.retainAll(layers.map { it.photo }.toSet())
        if (moment == null) return
        val zoom = moment.zoom
        val scale = maxOf(MIN_PHOTO_SCALE, zoom)
        val border = PHOTO_BORDER * (1 - zoom)
        addFilling(photoScrim, zoom)
        for (layer in layers) {
            val shown = loaded.getOrPut(layer.photo) { load(photos[layer.photo]) }
            val image = shown.image
            val from = shot.camera.project(route.positionAt(photoPositions[layer.photo]))
            val x = lerp(from.x, VideoFrame.WIDTH / 2.0, zoom)
            val y = lerp(from.y, shown.caption.photoHeight / 2, zoom)
            val width = image.bitmap.width * scale
            val height = image.bitmap.height * scale
            val alpha = layer.alpha * minOf(1.0, zoom * PHOTO_APPEAR)
            if (alpha <= 0) continue
            add(OverlayItem(photoFrame, x - width / 2 - border, y - height / 2 - border, width + 2 * border, height + 2 * border, alpha))
            add(OverlayItem(image, x - width / 2, y - height / 2, width, height, alpha))
        }
        for (layer in layers) {
            val shown = loaded.getValue(layer.photo)
            shown.text?.let { addAt(it, PhotoCaption.LEFT, roundUp(shown.caption.top).toDouble(), layer.textAlpha) }
        }
    }

    private fun MutableList<OverlayItem>.addFilling(
        image: OverlayImage,
        alpha: Double,
    ) {
        if (alpha > 0) add(OverlayItem(image, 0.0, 0.0, VideoFrame.WIDTH.toDouble(), VideoFrame.HEIGHT.toDouble(), alpha))
    }

    private companion object {
        const val DOT_CENTER = VideoMarks.DOT_SIZE / 2
        const val COMPASS_CENTER = VideoMarks.COMPASS_SIZE / 2.0

        /** 指北針的角度每改變 0.1 度重繪一次. */
        const val COMPASS_STEPS = 1800 / Math.PI
        const val READOUT_HEIGHT = 100
        const val TITLE_FADE_S = 0.4
        const val HIDDEN_FLAG_ALPHA = 0.45

        /** 旗幟是否被遮住, 以高於位置圓圈的此處判定. */
        const val FLAG_LIFT_M = 25.0
        const val MIN_PHOTO_SCALE = 0.02
        const val PHOTO_BORDER = 8.0
        const val PHOTO_APPEAR = 6.0

        /** 指北端順時針轉動的角度, 即 360 度減鏡頭的方位. */
        fun compassTurn(camera: Camera): Double = -atan2(camera.forward.x, -camera.forward.z)
    }
}
