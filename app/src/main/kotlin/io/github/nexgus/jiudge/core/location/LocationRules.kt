package io.github.nexgus.jiudge.core.location

import android.location.LocationManager

// 定位元件中不依賴 Android 執行環境的規則. 時刻皆為開機後的毫秒數, 不受系統時間調整影響.

/** 衛星定位之後, 網路定位不取代它的時間. */
internal const val GPS_HOLDOFF_MS = 30_000L

/** 超過此時間沒有收到定位即為位置過舊. */
internal const val STALE_AFTER_MS = 10_000L

private const val MIN_BEARING_SPEED_MPS = 0.5f
private const val SMOOTHING = 0.15f

/** 地圖的現在位置是否改用新的定位 (PIS §5.1). [current] 為目前採用者. */
internal fun replacesCurrent(
    current: TimedFix?,
    candidate: TimedFix,
): Boolean {
    if (current == null) return true
    val later = candidate.elapsedMs - current.elapsedMs
    return when {
        // 衛星定位一律取代網路定位, 即使它的時刻稍早.
        candidate.fix.fromGps && !current.fix.fromGps -> true
        later < 0 -> false
        !candidate.fix.fromGps && current.fix.fromGps -> later > GPS_HOLDOFF_MS
        else -> true
    }
}

/** 一個定位與它產生時的開機後毫秒數. */
internal data class TimedFix(
    val fix: LocationFix,
    val elapsedMs: Long,
)

/** 距離位置過舊還有多久. 已經過舊時為 0. */
internal fun freshForMs(
    lastElapsedMs: Long?,
    nowElapsedMs: Long,
): Long = if (lastElapsedMs == null) 0 else (STALE_AFTER_MS - (nowElapsedMs - lastElapsedMs)).coerceAtLeast(0)

/** 速度低於門檻視為靜止, 定位回報的方向不可信. */
internal fun movementBearing(
    bearingDeg: Float?,
    speedMps: Float?,
): Float? = bearingDeg.takeIf { speedMps != null && speedMps >= MIN_BEARING_SPEED_MPS }

/** 應向系統訂閱的內容. */
internal data class SubscriptionPlan(
    val providers: Set<String>,
    val gnss: Boolean,
)

/** 衛星定位與衛星狀態須有精確位置的權限. [existing] 為手機具有的定位來源. */
internal fun subscriptionPlan(
    requested: Boolean,
    fine: Boolean,
    coarse: Boolean,
    existing: Collection<String>,
): SubscriptionPlan {
    if (!requested || !(fine || coarse)) return SubscriptionPlan(emptySet(), gnss = false)
    val providers =
        buildSet {
            if (fine && LocationManager.GPS_PROVIDER in existing) add(LocationManager.GPS_PROVIDER)
            if (LocationManager.NETWORK_PROVIDER in existing) add(LocationManager.NETWORK_PROVIDER)
        }
    return SubscriptionPlan(providers, gnss = fine)
}

internal fun normalizeDegrees(degrees: Float): Float {
    val wrapped = degrees % 360f
    val positive = if (wrapped < 0) wrapped + 360f else wrapped
    // 極小的負數加上 360 後因浮點數的精度成為 360.
    return if (positive >= 360f) 0f else positive
}

/** 方位的指數平滑, 沿兩個方位之間較短的弧. */
internal fun smoothHeading(
    previous: Float?,
    next: Float,
): Float {
    if (previous == null) return normalizeDegrees(next)
    val delta = normalizeDegrees(next - previous + 180f) - 180f
    return normalizeDegrees(previous + SMOOTHING * delta)
}

/** 朝向誤差的指數平滑. */
internal fun smoothAccuracy(
    previous: Float?,
    next: Float,
): Float = if (previous == null) next else previous + SMOOTHING * (next - previous)
