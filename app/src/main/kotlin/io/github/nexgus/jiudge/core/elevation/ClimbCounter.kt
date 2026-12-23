package io.github.nexgus.jiudge.core.elevation

import io.github.nexgus.jiudge.core.geo.GeoMath
import org.mapsforge.core.model.LatLong

/** 依爬升規則累計爬升, 下降與兩者的里程 (PES §8.1, PIS §5.2). 依序交付各取樣點. */
internal class ClimbCounter {
    var ascentM = 0.0
        private set
    var descentM = 0.0
        private set
    var uphillM = 0.0
        private set
    var downhillM = 0.0
        private set

    private var baseM: Double? = null
    private var baseAt = 0.0

    /** 開始一個新的不相連的部分, 之後的第一個有海拔的取樣點為基準點. */
    fun startPart() {
        baseM = null
    }

    fun offer(
        distanceM: Double,
        elevation: Elevation,
    ) {
        val meters = (elevation as? Elevation.Value)?.meters?.toDouble() ?: return
        val rise = meters - (baseM ?: meters)
        when {
            rise >= THRESHOLD_M -> {
                ascentM += rise
                uphillM += distanceM - baseAt
            }
            rise <= -THRESHOLD_M -> {
                descentM -= rise
                downhillM += distanceM - baseAt
            }
            baseM != null -> return
        }
        baseM = meters
        baseAt = distanceM
    }

    /** 下一個取樣點為 [elevation] 時將計入的爬升. */
    fun ascentTo(elevation: Elevation): Double {
        val rise = ((elevation as? Elevation.Value)?.meters ?: return 0.0) - (baseM ?: return 0.0)
        return if (rise >= THRESHOLD_M) rise else 0.0
    }

    private companion object {
        const val THRESHOLD_M = 10.0
    }
}

/**
 * 錄製中的距離與累計爬升 (PES §9.6). 每加入一點只計算新增的部分, 結果與 [TraceStatsCalculator] 對整條
 * 錄製軌跡計算者相同 (PIS §5.2). 接續錄製或恢復錄製時, 先依序加入既有的點.
 */
class RunningTotals internal constructor(
    private val elevationAt: ElevationLookup,
) {
    constructor(dem: DemElevation) : this(dem::elevationAt)

    private val climb = ClimbCounter()
    private var earlierPartsM = 0.0
    private var partM = 0.0
    private var last: LatLong? = null
    private var samples = 0
    private var hasPoint = false
    private var hasReadable = false

    // 目前部分的終點. 加入下一點後它不再是取樣點, 因此不計入 climb.
    private var end: Elevation? = null

    val distanceM: Double get() = earlierPartsM + partM

    /** 全部取樣點的高程皆無法讀取時為 null, 沒有任何一點時為 0. */
    val ascentM: Double?
        get() {
            val pending = end
            val readable = hasReadable || (pending != null && pending != Elevation.Unreadable)
            if (hasPoint && !readable) return null
            return climb.ascentM + (pending?.let(climb::ascentTo) ?: 0.0)
        }

    /** 開始一個新的錄製區段. 與前一點之間不計入距離與爬升. */
    fun startPart() {
        end?.let { climb.offer(partM, it) }
        hasReadable = hasReadable || (end != null && end != Elevation.Unreadable)
        end = null
        climb.startPart()
        earlierPartsM += partM
        partM = 0.0
        last = null
        samples = 0
    }

    fun add(p: LatLong) {
        val from = last
        val before = partM
        if (from != null) partM += GeoMath.distance(from, p)
        val count = SlopeSampler.gridCount(partM)
        while (samples < count) {
            val distance = samples * SlopeSampler.SPACING_M
            val at = if (from == null || distance == partM) p else GeoMath.interpolate(from, p, (distance - before) / (partM - before))
            val elevation = elevationAt(at.latitude, at.longitude)
            climb.offer(distance, elevation)
            hasReadable = hasReadable || elevation != Elevation.Unreadable
            samples++
        }
        end = if (SlopeSampler.hasEndSample(partM)) elevationAt(p.latitude, p.longitude) else null
        last = p
        hasPoint = true
    }
}
