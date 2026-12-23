package io.github.nexgus.jiudge.core.elevation

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import org.mapsforge.core.model.LatLong

/** 統計數據與剖面圖的取樣 (PES 表 8-1, PIS §5.2). 讀取高程資料, 不可在主執行緒呼叫. */
object TraceStatsCalculator {
    /** 相鄰兩點的平均速度達此值時為移動. */
    private const val MOVING_MPS = 0.3

    /**
     * @param parts 各不相連的部分. 沒有點的部分略過.
     * @param times 各點的時刻, 與 [sectionEnds] 只用於錄製軌跡.
     * @param sectionEnds 各錄製區段暫停或結束的時刻, 沒有紀錄者為 null.
     * @throws JiudgeException `STATS_FAILED`, 路線的內容無法計算.
     */
    fun compute(
        parts: List<List<LatLong>>,
        times: List<List<Long>>?,
        sectionEnds: List<Long?>?,
        dem: DemElevation,
    ): TraceStats = compute(parts, times, sectionEnds, dem::elevationAt)

    internal fun compute(
        parts: List<List<LatLong>>,
        times: List<List<Long>>?,
        sectionEnds: List<Long?>?,
        elevationAt: ElevationLookup,
    ): TraceStats =
        try {
            val used = parts.indices.filter { parts[it].isNotEmpty() }
            val sampled = used.map { SampledPart(parts[it], null, elevationAt) }
            val clocks =
                times?.let { all ->
                    used.mapIndexed { i, part -> SectionClock(sampled[i], all[part], sectionEnds?.get(part)) }
                }
            summarize(sampled, clocks)
        } catch (e: RuntimeException) {
            throw JiudgeException(ErrorCode.STATS_FAILED, e)
        }

    private fun summarize(
        parts: List<SampledPart>,
        clocks: List<SectionClock>?,
    ): TraceStats {
        val climb = ClimbCounter()
        for (part in parts) {
            climb.startPart()
            part.forEachIndexed { i, sample -> climb.offer(sample.distanceM, part.elevations[i]) }
        }
        val unreadable = parts.isNotEmpty() && parts.all { part -> part.elevations.all { it == Elevation.Unreadable } }
        val meters = parts.flatMap { part -> part.mapNotNull { it.elevationM } }
        val distanceM = parts.sumOf { it.totalM }
        return TraceStats(
            distanceM = distanceM,
            ascentM = climb.ascentM.takeUnless { unreadable },
            descentM = climb.descentM.takeUnless { unreadable },
            uphillM = climb.uphillM.takeUnless { unreadable },
            downhillM = climb.downhillM.takeUnless { unreadable },
            maxElevationM = meters.maxOrNull(),
            minElevationM = meters.minOrNull(),
            profile = profile(parts, clocks),
            time = clocks?.takeIf { it.isNotEmpty() }?.let { timeStats(parts, it, distanceM) },
        )
    }

    private fun profile(
        parts: List<SampledPart>,
        clocks: List<SectionClock>?,
    ): Profile {
        val samples = mutableListOf<ProfileSample>()
        val breaks = mutableListOf<Int>()
        val recorded = mutableListOf<List<RecordedPoint>>()
        var startM = 0.0
        var startMs = 0L
        parts.forEachIndexed { i, part ->
            if (i > 0) breaks += samples.size
            val clock = clocks?.get(i)
            for (sample in part) {
                val timeMs = clock?.timeAt(sample.distanceM)
                samples +=
                    ProfileSample(
                        distanceM = startM + sample.distanceM,
                        elapsedMs = if (clock != null && timeMs != null) startMs + timeMs - clock.startedAt else null,
                        timeMs = timeMs,
                        elevationM = sample.elevationM,
                        slopeDeg = sample.slopeDeg,
                        at = GeoMath.pointAlong(part.points, part.cumulative, sample.distanceM),
                    )
            }
            if (clock != null) {
                recorded += part.cumulative.mapIndexed { k, meters -> RecordedPoint(startM + meters, startMs + clock.elapsedAt(k)) }
                startMs += clock.durationMs
            }
            startM += part.totalM
        }
        return Profile(samples, breaks, recorded)
    }

    private fun timeStats(
        parts: List<SampledPart>,
        clocks: List<SectionClock>,
        distanceM: Double,
    ): TimeStats {
        var movingMs = 0L
        var maxMps: Double? = null
        parts.forEachIndexed { i, part ->
            for (k in 1 until part.points.size) {
                val ms = clocks[i].times[k] - clocks[i].times[k - 1]
                if (ms <= 0) continue
                val mps = (part.cumulative[k] - part.cumulative[k - 1]) * MS_PER_S / ms
                if (mps >= MOVING_MPS) movingMs += ms
                maxMps = maxOf(maxMps ?: mps, mps)
            }
        }
        val totalMs = clocks.sumOf { it.durationMs }
        // 時刻倒退的檔案, 移動時間的總和可能大於總時間.
        movingMs = movingMs.coerceAtMost(totalMs)
        return TimeStats(
            startedAt = clocks.first().startedAt,
            endedAt = clocks.last().endedAt,
            totalMs = totalMs,
            movingMs = movingMs,
            avgMps = speed(distanceM, totalMs),
            movingAvgMps = speed(distanceM, movingMs),
            maxMps = maxMps,
        )
    }

    private fun speed(
        distanceM: Double,
        ms: Long,
    ): Double? = if (ms > 0) distanceM * MS_PER_S / ms else null

    private const val MS_PER_S = 1000.0

    /** 一個錄製區段的時間. */
    private class SectionClock(
        private val part: SampledPart,
        val times: List<Long>,
        endedAt: Long?,
    ) {
        // 時刻倒退的點取先前最晚的時刻, 使經過時間沿路線遞增.
        private val increasing = LongArray(times.size)

        val startedAt: Long = times.first()

        /** 不早於最後一點, 因為暫停的時刻取自手機的時鐘, 點的時刻取自定位. */
        val endedAt: Long

        val durationMs: Long get() = endedAt - startedAt

        init {
            require(times.size == part.points.size) { "點數與時刻數不同" }
            var latest = startedAt
            times.forEachIndexed { i, time ->
                latest = maxOf(latest, time)
                increasing[i] = latest
            }
            this.endedAt = maxOf(endedAt ?: latest, latest)
        }

        /** 第 [point] 點的經過時間, 自本區段開始起算. */
        fun elapsedAt(point: Int): Long = increasing[point] - startedAt

        /** 沿線 [distanceM] 處的時刻, 由前後兩點依距離內插. 停留時為抵達的時刻. */
        fun timeAt(distanceM: Double): Long {
            var low = 0
            var high = increasing.lastIndex
            while (low < high) {
                val middle = (low + high) / 2
                if (part.cumulative[middle] < distanceM) low = middle + 1 else high = middle
            }
            val length = if (low == 0) 0.0 else part.cumulative[low] - part.cumulative[low - 1]
            if (length <= 0) return increasing[low]
            val fraction = ((distanceM - part.cumulative[low - 1]) / length).coerceIn(0.0, 1.0)
            return increasing[low - 1] + ((increasing[low] - increasing[low - 1]) * fraction).toLong()
        }
    }
}
