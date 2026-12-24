package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.location.LocationFix
import org.mapsforge.core.model.LatLong

/** 判定每個定位是否寫入錄製軌跡 (PES 表 9-3, PIS 表 5-1). */
class FixGate {
    // 上一個寫入點. 為 null 時依第一點的規則判定.
    private var anchor: LocationFix? = null

    // 速度不合理而暫不寫入的定位, 等待下一個定位證實.
    private var pending: LocationFix? = null

    // 不隨 reset 清除, 使短暫的暫停之後, 網路定位不會搶在衛星定位之前寫入.
    private var lastGpsAt: Long? = null

    /** 寫入第一點之前的暫定起點. */
    var provisional: LocationFix? = null
        private set

    /** 最近一個符合來源規則的定位, 不論是否寫入. */
    internal var latest: LocationFix? = null
        private set

    /** [reset] 之後是否收到過精度足夠的定位. */
    internal var hasAccurateFix = false
        private set

    /** 開始, 接續或繼續錄製時呼叫. [anchor] 為上一個寫入點, 尚無任何點時為 null. */
    fun reset(anchor: LocationFix?) {
        this.anchor = anchor
        pending = null
        provisional = null
        latest = null
        hasAccurateFix = false
    }

    /** 收到 [fix] 後應依序寫入的點, 0 至 2 個. */
    fun offer(fix: LocationFix): List<LocationFix> {
        if (fix.fromGps) {
            lastGpsAt = fix.timeMs
        } else if (isGpsRecent(fix.timeMs)) {
            return emptyList()
        }
        latest = fix
        if (isAccurate(fix)) hasAccurateFix = true
        if (anchor == null) return offerFirst(fix)
        // 精度不足的定位不能證實暫緩的定位, 後者繼續等待.
        if (!isAccurate(fix)) return emptyList()
        val held = pending
        pending = null
        if (held == null || !isReachable(held, fix)) return evaluate(fix)
        return accept(held) + evaluate(fix)
    }

    private fun offerFirst(fix: LocationFix): List<LocationFix> {
        if (fix.fromGps && isAccurate(fix)) {
            provisional = null
            return accept(fix)
        }
        val start = provisional
        if (start != null && hasMoved(start, fix)) {
            provisional = null
            return accept(start) + if (isAccurate(fix)) evaluate(fix) else emptyList()
        }
        // 沒有精度值者排在有精度值者之後, 但仍可作為暫定起點, 否則只有這種定位的手機寫不進任何點.
        val accuracy = fix.accuracyM ?: NETWORK_ACCURACY_M
        if (accuracy <= NETWORK_ACCURACY_M && accuracy <= (start?.let { it.accuracyM ?: NETWORK_ACCURACY_M } ?: accuracy)) {
            provisional = fix
        }
        return emptyList()
    }

    private fun evaluate(fix: LocationFix): List<LocationFix> {
        val from = anchor ?: return accept(fix)
        if (distance(from, fix) < spacing(fix)) return emptyList()
        if (!isReachable(from, fix)) {
            pending = fix
            return emptyList()
        }
        return accept(fix)
    }

    private fun accept(fix: LocationFix): List<LocationFix> {
        anchor = fix
        return listOf(fix)
    }

    private fun isGpsRecent(timeMs: Long): Boolean = lastGpsAt.let { it != null && timeMs - it <= GPS_HOLDOFF_MS }

    private fun isAccurate(fix: LocationFix): Boolean = (fix.accuracyM ?: 0f) <= maxAccuracy(fix)

    private fun maxAccuracy(fix: LocationFix): Float = if (fix.fromGps) GPS_ACCURACY_M else NETWORK_ACCURACY_M

    /** 間距的上限與精度的上限相同, 因此通過精度規則的定位不會超過它. */
    private fun spacing(fix: LocationFix): Double = maxOf(fix.accuracyM?.toDouble() ?: 0.0, MIN_SPACING_M)

    private fun hasMoved(
        from: LocationFix,
        to: LocationFix,
    ): Boolean {
        val distance = distance(from, to)
        return distance >= MIN_SPACING_M && distance > maxOf(from.accuracyM ?: 0f, to.accuracyM ?: 0f)
    }

    /**
     * 由 [from] 移到 [to] 所需的速度是否合理.
     *
     * [to] 的時刻不晚於 [from] 時為 false. 上一個寫入點的時刻可能在未來, 例如接續匯入的錄製軌跡, 這時以
     * 下一個定位證實後即可繼續寫入.
     */
    private fun isReachable(
        from: LocationFix,
        to: LocationFix,
    ): Boolean {
        val seconds = (to.timeMs - from.timeMs) / 1000.0
        val limit = maxOf(MAX_SPEED_MPS, SPEED_RATIO * (to.speedMps ?: 0f))
        return seconds > 0 && distance(from, to) / seconds <= limit
    }

    private fun distance(
        a: LocationFix,
        b: LocationFix,
    ): Double = GeoMath.distance(LatLong(a.lat, a.lon), LatLong(b.lat, b.lon))

    private companion object {
        const val GPS_ACCURACY_M = 30f
        const val NETWORK_ACCURACY_M = 100f
        const val GPS_HOLDOFF_MS = 30_000L
        const val MIN_SPACING_M = 5.0
        const val MAX_SPEED_MPS = 10.0
        const val SPEED_RATIO = 3.0
    }
}
