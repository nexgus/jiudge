package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.routing.RouteCalculator
import io.github.nexgus.jiudge.core.routing.RouteResult
import io.github.nexgus.jiudge.core.storage.MapDataHealth
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mapsforge.core.model.LatLong

/** 規劃與量測使用的路線計算. */
internal interface PlanRouting {
    /** 路網資料沒有被記錄為無法讀取. */
    suspend fun isReadable(): Boolean

    /** 把 [p] 移入路網, 超過 [maxSnapM] 時為 NO_ROAD_NEARBY. */
    suspend fun snap(
        p: LatLong,
        maxSnapM: Double,
    ): RouteResult

    /** [from] 到 [to] 的路線. 任一端移入路網超過 [maxSnapM] 時為 NO_ROAD_NEARBY. */
    suspend fun route(
        from: LatLong,
        to: LatLong,
        maxSnapM: Double,
    ): RouteResult
}

internal class InstalledPlanRouting(
    private val calculator: RouteCalculator = RouteCalculator(),
) : PlanRouting {
    override suspend fun isReadable(): Boolean = withContext(Dispatchers.IO) { MapDataManifest.ROUTING !in MapDataHealth.unreadableItems() }

    override suspend fun snap(
        p: LatLong,
        maxSnapM: Double,
    ): RouteResult = calculator.snap(p, maxSnapM)

    override suspend fun route(
        from: LatLong,
        to: LatLong,
        maxSnapM: Double,
    ): RouteResult = calculator.route(from, to, maxSnapM)
}

/** 資訊列的數值, 計算方式與統計畫面相同 (PES §5.2). [dem] 不可由其他模組使用. */
internal fun planTotals(
    parts: List<List<LatLong>>,
    dem: DemElevation,
): PlanTotals {
    val stats = TraceStatsCalculator.compute(parts, null, null, dem)
    return PlanTotals(stats.distanceM, stats.ascentM, stats.descentM)
}
