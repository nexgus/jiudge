package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.paths.PathName

/** 影片的三段 (PIS §5.12.1). */
internal enum class VideoPhase { INTRO, ADVANCE, OUTRO }

/** 影片的一個時刻. */
internal class Moment(
    val phase: VideoPhase,
    /** 推進的秒數, 不含照片的時間. 片頭為 0, 片尾為推進段的長度. */
    val advanced: Double,
    /** 片頭與片尾開始後的秒數. 推進段為 0. */
    val elapsed: Double,
    /** 顯示中的照片. */
    val photos: PhotoMoment? = null,
) {
    /** 資訊方塊的不透明度. 照片放大時淡出, 縮回時淡入, 使描述的後方沒有其他文字. 照片接連顯示時維持隱藏. */
    val readoutAlpha: Double
        get() =
            when (phase) {
                VideoPhase.INTRO -> 0.0
                VideoPhase.ADVANCE -> smoothStep((advanced - 0.3) / 0.4) * (1 - (photos?.zoom ?: 0.0))
                VideoPhase.OUTRO -> 1 - smoothStep(elapsed / 0.3)
            }
}

/** 接連顯示的一組照片的一個時刻. */
internal class PhotoMoment(
    /** 該組照片的編號, 依顯示的順序. */
    group: List<Int>,
    /** 該組各張照片的秒數. */
    seconds: List<Double>,
    /** 該組開始顯示後的秒數. */
    elapsed: Double,
) {
    /** [textAlpha] 為照片的描述的不透明度. */
    class Layer(
        val photo: Int,
        val alpha: Double,
        val textAlpha: Double,
    )

    private val total = seconds.sum()

    /** 照片放大的程度, 0 為位於拍攝位置的一點, 1 為全畫面. */
    val zoom: Double =
        minOf(
            smoothStep(elapsed / PHOTO_ZOOM_S),
            smoothStep((total - elapsed) / PHOTO_ZOOM_S),
        )

    /** 由下而上的照片. 銜接時為前後兩張, 其餘時間為一張. */
    val layers: List<Layer>

    init {
        var current = 0
        var since = elapsed
        while (current < group.lastIndex && since >= seconds[current]) since -= seconds[current++]
        val shown = smoothStep(since / PHOTO_FADE_S)
        // 描述在放大的最後淡入, 縮回的最初淡出. 銜接時隨照片淡入淡出.
        val text =
            minOf(
                smoothStep((elapsed - (PHOTO_ZOOM_S - TEXT_FADE_S)) / TEXT_FADE_S),
                smoothStep((total - (PHOTO_ZOOM_S - TEXT_FADE_S) - elapsed) / TEXT_FADE_S),
            )
        layers =
            if (current > 0 && since < PHOTO_FADE_S) {
                listOf(Layer(group[current - 1], 1 - shown, (1 - shown) * text), Layer(group[current], shown, shown * text))
            } else {
                listOf(Layer(group[current], 1.0, text))
            }
    }

    private companion object {
        const val PHOTO_ZOOM_S = 0.4
        const val PHOTO_FADE_S = 0.3
        const val TEXT_FADE_S = 0.2
    }
}

/**
 * 影片的分段與照片出現的時刻 (PIS §5.12.1). 時刻一律由格數換算.
 *
 * @param lengthSec 使用者設定的長度, 超出範圍時取範圍內最接近的值.
 * @param photoFractions 各張照片在推進中的位置, 為 0 至 1 之間的比例, 由小到大排列.
 * @param photoSeconds 各張照片的秒數, 見 [photoSeconds]. 與 [photoFractions] 平行.
 */
internal class VideoTimeline(
    lengthSec: Int,
    photoFractions: List<Double>,
    photoSeconds: List<Double> = photoFractions.map { PHOTO_S },
) {
    private class Stop(
        val at: Double,
        val group: List<Int>,
        val seconds: List<Double>,
    ) {
        val duration: Double = seconds.sum()
    }

    /** 推進段的秒數, 不計照片. */
    val advanceS: Double = lengthSec.coerceIn(MIN_LENGTH_S, MAX_LENGTH_S) - INTRO_S - OUTRO_S

    private val stops: List<Stop>

    val frames: Int = roundUp((INTRO_S + advanceS + OUTRO_S + photoSeconds.sum()) * VideoFrame.FPS).toInt()

    init {
        val groups = mutableListOf<MutableList<Int>>()
        photoFractions.forEachIndexed { i, fraction ->
            val previous = photoFractions.getOrNull(i - 1)
            if (previous != null && (fraction - previous) * advanceS < CHAIN_S) groups.last() += i else groups += mutableListOf(i)
        }
        stops = groups.map { Stop(photoFractions[it.first()] * advanceS, it, it.map(photoSeconds::get)) }
    }

    /** 第 [frame] 格的時刻. */
    fun moment(frame: Int): Moment {
        var t = frame.toDouble() / VideoFrame.FPS - INTRO_S
        if (t < 0) return Moment(VideoPhase.INTRO, 0.0, t + INTRO_S)
        for (stop in stops) {
            if (t < stop.at) break
            if (t <
                stop.at + stop.duration
            ) {
                return Moment(VideoPhase.ADVANCE, stop.at, 0.0, PhotoMoment(stop.group, stop.seconds, t - stop.at))
            }
            t -= stop.duration
        }
        return if (t < advanceS) Moment(VideoPhase.ADVANCE, t, 0.0) else Moment(VideoPhase.OUTRO, advanceS, t - advanceS)
    }

    companion object {
        const val MIN_LENGTH_S = 30
        const val MAX_LENGTH_S = 60
        const val INTRO_S = 2.0
        const val OUTRO_S = 3.0

        /** 沒有描述的照片的秒數, 包含放大與縮回. */
        const val PHOTO_S = 2.0

        /** 閱讀描述的速度, 為每秒的字數. */
        private const val READ_PER_S = 9

        /** 相鄰兩張照片在推進中相隔不到此秒數時接連顯示. */
        private const val CHAIN_S = 1.0

        /** 片頭結束前, 軌跡淡出而推進的位置淡入的秒數. */
        const val CLEAR_S = 0.5

        /** 照片的時間, 單位為 0.1 秒. 以整數計算, 使多張照片相加時沒有捨入的誤差. */
        private fun photoTenths(description: String?): Int {
            val count = description?.let(PathName::length) ?: 0
            return (PHOTO_S * 10).toInt() + (count * 10 + READ_PER_S - 1) / READ_PER_S
        }

        /** 描述為 [description] 的照片的秒數, 即 [PHOTO_S] 加上閱讀的時間. 閱讀的時間進位至 0.1 秒. */
        fun photoSeconds(description: String?): Double = photoTenths(description) / 10.0

        /** 長度設定為 [lengthSec], 照片的描述為 [descriptions] 的影片全長, 進位至整秒. */
        fun totalSeconds(
            lengthSec: Int,
            descriptions: List<String?>,
        ): Int = lengthSec + (descriptions.sumOf(::photoTenths) + 9) / 10
    }
}
