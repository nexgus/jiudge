package io.github.nexgus.jiudge.service.video

import kotlin.math.floor

/** 製作的步驟. [seconds] 為在 Pixel 10a 上實測的時間, 決定進度的分配. */
internal enum class VideoStep(
    val seconds: Double,
) {
    NEAR_TEXTURE(3.0),
    MIDDLE_TEXTURE(4.0),
    FAR_TEXTURE(8.0),

    /** 決定視角與繪製貼圖同時進行, 只計入其中未重疊的部分. */
    SCENE(1.5),
    TERRAIN(1.0),
    FRAMES(0.0),
    PUBLISH(1.0),
}

/**
 * 製作的進度 (PIS §4.1.3), 只增不減. 可以由不同的執行緒呼叫.
 *
 * @param videoS 影片的長度, 含照片. 逐格繪製的時間與它成正比.
 * @param report 百分比改變時呼叫.
 */
internal class VideoProgress(
    videoS: Double,
    private val report: (Int) -> Unit,
) {
    private val weights = VideoStep.entries.associateWith { if (it == VideoStep.FRAMES) videoS * FRAME_SECONDS else it.seconds }
    private val total = weights.values.sum()
    private val done = HashMap<VideoStep, Double>()
    private var percent = 0

    /** [step] 已完成 [fraction]. */
    @Synchronized
    fun advance(
        step: VideoStep,
        fraction: Double = 1.0,
    ) {
        done[step] = maxOf(done[step] ?: 0.0, fraction.coerceIn(0.0, 1.0))
        val finished = done.entries.sumOf { (key, value) -> weights.getValue(key) * value }
        val next = floor(finished / total * 100 + ROUNDING).toInt().coerceAtMost(100)
        if (next > percent) {
            percent = next
            report(next)
        }
    }

    private companion object {
        /** 影片每一秒的繪製與編碼所需的秒數. */
        const val FRAME_SECONDS = 0.7
        const val ROUNDING = 1e-6
    }
}
