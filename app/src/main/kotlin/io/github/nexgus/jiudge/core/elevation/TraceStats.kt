package io.github.nexgus.jiudge.core.elevation

import org.mapsforge.core.model.LatLong

/** 一個不相連的部分的取樣點 (PIS §5.2). */
data class SlopeProfile(
    val samples: List<SlopeSample>,
)

/** 沿該部分 [distanceM] 處的海拔與坡度. 坡度上坡為正. 高程資料沒有涵蓋或無法讀取時為 null. */
data class SlopeSample(
    val distanceM: Double,
    val elevationM: Float?,
    val slopeDeg: Float?,
)

/**
 * 剖面圖的取樣. [breaks] 為第二個起各不相連的部分的第一個取樣點.
 *
 * @property recorded 各不相連的部分中有時刻的範圍的點, 供以時間為橫軸的曲線使用. 沒有時刻的部分列為空,
 *   整條路線皆沒有時刻時沒有任何部分.
 */
data class Profile(
    val samples: List<ProfileSample>,
    val breaks: List<Int>,
    val recorded: List<List<RecordedPoint>> = emptyList(),
)

/** 有時刻的範圍內的一點. [distanceM] 與 [elapsedMs] 沿整條路線累計, 沿路線皆不減少. */
data class RecordedPoint(
    val distanceM: Double,
    val elapsedMs: Long,
)

/** [distanceM] 與 [elapsedMs] 沿整條路線累計. 不在有時刻的範圍內時, 兩種時間為 null. */
data class ProfileSample(
    val distanceM: Double,
    val elapsedMs: Long?,
    val timeMs: Long?,
    val elevationM: Float?,
    val slopeDeg: Float?,
    val at: LatLong,
)

/**
 * PES 表 8-1 的統計項目. 依海拔計算的各項, 在全部取樣點的高程皆無法讀取時為 null.
 *
 * @property time 沒有任何時刻時為 null.
 */
data class TraceStats(
    val distanceM: Double,
    val ascentM: Double?,
    val descentM: Double?,
    val uphillM: Double?,
    val downhillM: Double?,
    val maxElevationM: Float?,
    val minElevationM: Float?,
    val profile: Profile,
    val time: TimeStats?,
)

/** 只包含各部分的第一個到最後一個有時刻的點. 平均速度的除數為 0 時為 null. */
data class TimeStats(
    val startedAt: Long,
    val endedAt: Long,
    val totalMs: Long,
    val movingMs: Long,
    val avgMps: Double?,
    val movingAvgMps: Double?,
    val maxMps: Double?,
)
