package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.paths.TrackPoint
import org.mapsforge.core.model.LatLong

private const val OFF_ROUTE_M = 50.0
private const val SEARCH_BEHIND_M = 100.0
private const val SEARCH_AHEAD_M = 500.0
private const val ARRIVED_M = 30.0

// 定位的飄移使位置沿路線倒退的距離在此以內時, 不視為折返.
private const val DRIFT_M = 30.0

/** 導引的位置判定, 剩餘距離與抵達 (PIS §5.4). 只在錄製服務的執行緒呼叫. */
class Guidance {
    private var target: GuidanceTarget? = null
    private var route = GuidanceRoute(emptyList())

    /** 目前位置的沿線距離. 開始後尚未取得定位時為 null. */
    private var positionM: Double? = null

    /** 到達過的最遠的沿線距離. 位置重新由整條路線判定時, 自該位置重新計算. */
    private var furthestM = 0.0
    private var isOffRoute = false
    private var arrived = false

    /**
     * 開始導引, 或以 [target] 取代目前的對象. 尚未取得定位 ([now] 為 null) 時, 剩餘距離為路線的全長.
     *
     * 路線少於 2 點時回傳 null, 目前的導引維持不變.
     */
    fun start(
        target: GuidanceTarget,
        recorded: List<List<TrackPoint>>,
        now: LocationFix?,
    ): GuidanceState? {
        val parts =
            when (target) {
                is GuidanceTarget.Path -> target.parts
                GuidanceTarget.Backtrack -> listOf(backtrackRoute(recorded))
            }.filter { it.isNotEmpty() }
        if (parts.sumOf { it.size } < 2) return null
        end()
        this.target = target
        route = GuidanceRoute(parts).let { if (target is GuidanceTarget.Path && target.reversed) it.reversed() else it }
        now?.let { place(LatLong(it.lat, it.lon)) }
        return state()
    }

    /** 反轉導引的方向, 位置不變. 對象為原路返回起點, 或沒有導引時沒有作用. 回傳反轉後的狀態. */
    fun reverse(): GuidanceState? {
        val path = target as? GuidanceTarget.Path ?: return state()
        target = path.copy(reversed = !path.reversed)
        route = route.reversed()
        positionM?.let { moveTo((route.lengthM - it).coerceIn(0.0, route.lengthM)) }
        arrived = isNearEnd() && !isOffRoute
        return state()
    }

    /** 沒有導引時為 null. */
    fun onFix(fix: LocationFix): GuidanceState? {
        if (target == null) return null
        place(LatLong(fix.lat, fix.lon))
        return state()
    }

    fun end() {
        target = null
        route = GuidanceRoute(emptyList())
        positionM = null
        furthestM = 0.0
        isOffRoute = false
        arrived = false
    }

    private fun place(at: LatLong) {
        val last = positionM
        val distance = if (last == null) placeFirst(at) else placeNext(at, last)
        isOffRoute = distance > OFF_ROUTE_M
        // 由遠處開始導引時, 路線上最近的點可能即為終點, 這時尚未抵達. 抵達後走過終點則仍為已抵達.
        arrived = isNearEnd() && (!isOffRoute || arrived)
    }

    /** 回傳與路線的最短距離. */
    private fun placeFirst(at: LatLong): Double {
        val passes = route.nearestPasses(at)
        moveTo(route.firstWithin(at, OFF_ROUTE_M) ?: passes.first().alongM)
        return passes.minOf { it.distanceM }
    }

    /** 回傳與路線的最短距離. 該距離在 [OFF_ROUTE_M] 以內時, 只為前後的路線的最短距離. */
    private fun placeNext(
        at: LatLong,
        last: Double,
    ): Double {
        val around = route.nearestPasses(at, last - SEARCH_BEHIND_M, last + SEARCH_AHEAD_M)
        val distance = around.minOf { it.distanceM }
        if (distance <= OFF_ROUTE_M) {
            // 原路來回的路線在折返點附近, 去程與回程同樣接近, 取尚未走過的一側, 使位置在折返後不退回去程.
            val along = around.firstUnwalked(furthestM - DRIFT_M).alongM
            positionM = along
            furthestM = maxOf(furthestM, along)
            return distance
        }
        val passes = route.nearestPasses(at)
        moveTo(passes.closestTo(last).alongM)
        return passes.minOf { it.distanceM }
    }

    private fun moveTo(alongM: Double) {
        positionM = alongM
        furthestM = alongM
    }

    private fun isNearEnd(): Boolean = positionM?.let { route.lengthM - it <= ARRIVED_M } ?: false

    private fun state(): GuidanceState? = target?.let { GuidanceState(it, route.parts, route.lengthM - (positionM ?: 0.0), arrived) }
}
