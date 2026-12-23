package io.github.nexgus.jiudge.core.location

/** 一個定位. 經緯度為 WGS84 的度數, [timeMs] 為 epoch 毫秒. 定位沒有該值的欄位為 null. */
data class LocationFix(
    val lat: Double,
    val lon: Double,
    val timeMs: Long,
    /** true 為衛星定位, false 為網路定位 (PIS §5.1). */
    val fromGps: Boolean,
    /** 水平精度, m. */
    val accuracyM: Float?,
    val speedMps: Float?,
    /** 行進方向, 度. 只在移動時有值. */
    val bearingDeg: Float?,
    val altitudeM: Double?,
    val verticalAccuracyM: Float?,
)
