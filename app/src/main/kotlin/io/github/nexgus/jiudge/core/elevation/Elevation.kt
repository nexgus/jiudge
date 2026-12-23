package io.github.nexgus.jiudge.core.elevation

/** 海拔的查詢結果 (PIS §4.2.5). */
sealed interface Elevation {
    data class Value(
        val meters: Float,
    ) : Elevation

    /** 高程資料的涵蓋範圍外, 不參與爬升的比較 (PES §8.1). */
    data object OutOfCoverage : Elevation

    /** 高程資料無法讀取. */
    data object Unreadable : Elevation
}
