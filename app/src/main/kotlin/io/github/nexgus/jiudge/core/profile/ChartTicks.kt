package io.github.nexgus.jiudge.core.profile

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToLong

internal data class Tick(
    val value: Double,
    val label: String,
)

/** 縱軸. [low] 與 [high] 皆為 [step] 的整數倍. */
internal data class ElevationAxis(
    val low: Double,
    val high: Double,
    val step: Double,
) {
    val ticks: List<Tick> get() = multiples(low, high, step).map { Tick(it, "${it.roundToLong()} m") }
}

/** 刻度的間距與縱軸的範圍 (PIS §5.11). */
internal object ChartTicks {
    private const val MINUTE_MS = 60_000.0
    private const val HOUR_MS = 60 * MINUTE_MS

    /** 1, 2, 5 乘以 10 的整數次方, 由 1 起. */
    private val decimalSteps: Sequence<Double> =
        generateSequence(1.0) { it * 10 }.flatMap { sequenceOf(it, it * 2, it * 5) }

    // 未滿半小時以分, 其餘以小時為單位取 1, 2, 5 的序列, 使刻度落在整齊的時刻.
    private val timeSteps: Sequence<Double> =
        sequenceOf(1.0, 2.0, 5.0, 10.0, 20.0).map { it * MINUTE_MS } + (sequenceOf(0.5) + decimalSteps).map { it * HOUR_MS }

    /**
     * 包含 [minM] 至 [maxM] 的最小範圍, 使相鄰刻度至少相距 [minStepPx].
     *
     * @param minRangeM 縱向的誇大達上限時的範圍. 海拔的差小於它時, 以海拔的中間為中心擴大.
     */
    fun elevation(
        minM: Double,
        maxM: Double,
        minRangeM: Double,
        heightPx: Float,
        minStepPx: Float,
    ): ElevationAxis {
        val extra = maxOf(minRangeM - (maxM - minM), 0.0) / 2
        val candidates =
            decimalSteps.map { step ->
                val low = floor((minM - extra) / step) * step
                val high = ceil((maxM + extra) / step) * step
                ElevationAxis(low, if (high > low) high else low + step, step)
            }
        // 高度容不下兩格時, 以只有一兩格的範圍為止, 不再加大間距.
        return candidates.first { heightPx * it.step / (it.high - it.low) >= minStepPx || it.step >= maxOf(maxM - minM + 2 * extra, 1.0) }
    }

    /**
     * 橫軸的刻度, 相鄰者至少相距 [minStepPx], 文字也不互相重疊.
     *
     * @param labelPx 文字的寬度, 含與相鄰文字的間隔.
     */
    fun horizontal(
        axis: Axis,
        viewport: Viewport,
        widthPx: Float,
        minStepPx: Float,
        labelPx: (String) -> Float,
    ): List<Tick> {
        if (viewport.span <= 0) return emptyList()
        val steps = if (axis == Axis.DISTANCE) decimalSteps else timeSteps
        for (step in steps) {
            val stepPx = widthPx * step / viewport.span
            if (stepPx < minStepPx) continue
            val ticks =
                multiples(viewport.start, viewport.end, step).map {
                    Tick(it, if (axis == Axis.DISTANCE) distanceLabel(it, step, viewport.end) else timeLabel(it))
                }
            if (ticks.size < 2 || ticks.all { labelPx(it.label) <= stepPx }) return ticks
        }
        error("間距沒有上限, 不會到達此處")
    }

    /** 同一個橫軸的刻度使用相同的單位與位數. */
    private fun distanceLabel(
        meters: Double,
        step: Double,
        end: Double,
    ): String {
        if (end < 1000) return "${meters.roundToLong()} m"
        val decimals =
            when {
                step >= 1000 -> 0
                step >= 100 -> 1
                step >= 10 -> 2
                else -> 3
            }
        return String.format(Locale.ROOT, "%.${decimals}f km", meters / 1000)
    }

    private fun timeLabel(ms: Double): String {
        val minutes = (ms / MINUTE_MS).roundToLong()
        return String.format(Locale.ROOT, "%d:%02d", minutes / 60, minutes % 60)
    }
}

/** [from] 至 [to] 之間 [step] 的整數倍, 容許換算的誤差. */
private fun multiples(
    from: Double,
    to: Double,
    step: Double,
): List<Double> {
    val first = ceil(from / step - TOLERANCE).toLong()
    val last = floor(to / step + TOLERANCE).toLong()
    return (first..last).map { it * step }
}

private const val TOLERANCE = 1e-6
