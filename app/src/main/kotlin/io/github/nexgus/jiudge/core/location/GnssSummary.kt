package io.github.nexgus.jiudge.core.location

/** 衛星狀態: 可見數, 使用中的數目, 以及使用中衛星的平均載波雜訊比 (dB-Hz). */
data class GnssSummary(
    val visible: Int,
    val used: Int,
    val averageCn0: Float?,
)

/** 定位訊號的評等 (PES §4.2). */
enum class SignalRating { GOOD, FAIR, WEAK }

private const val GOOD_CN0 = 35f
private const val FAIR_CN0 = 25f

/** 沒有使用中的衛星, 即沒有平均訊號強度時, 不評等. */
val GnssSummary.rating: SignalRating?
    get() {
        val cn0 = averageCn0 ?: return null
        return when {
            cn0 >= GOOD_CN0 -> SignalRating.GOOD
            cn0 >= FAIR_CN0 -> SignalRating.FAIR
            else -> SignalRating.WEAK
        }
    }

/** 由 [count] 顆可見衛星的狀態彙整. */
internal fun summarizeGnss(
    count: Int,
    usedInFix: (Int) -> Boolean,
    cn0: (Int) -> Float,
): GnssSummary {
    val used = (0 until count).filter(usedInFix)
    val average = if (used.isEmpty()) null else used.map(cn0).average().toFloat()
    return GnssSummary(visible = count, used = used.size, averageCn0 = average)
}
