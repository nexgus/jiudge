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
     * @param times 各點的時刻, 沒有時刻的點為 null. 全部的點皆沒有時刻時, 結果與傳入 null 相同.
     * @param sectionEnds 各錄製區段暫停或結束的時刻, 沒有紀錄者為 null.
     * @throws JiudgeException `STATS_FAILED`, 路線的內容無法計算.
     */
    fun compute(
        parts: List<List<LatLong>>,
        times: List<List<Long?>>?,
        sectionEnds: List<Long?>?,
        dem: DemElevation,
    ): TraceStats = compute(parts, times, sectionEnds, dem::elevationAt)

    internal fun compute(
        parts: List<List<LatLong>>,
        times: List<List<Long?>>?,
        sectionEnds: List<Long?>?,
        elevationAt: ElevationLookup,
    ): TraceStats =
        try {
            val used = parts.indices.filter { parts[it].isNotEmpty() }
            val sampled = used.map { SampledPart(parts[it], null, elevationAt) }
            val clocks =
                times?.let { all ->
                    used.mapIndexed { i, part -> clockOf(sampled[i], all[part], sectionEnds?.get(part)) }
                }
            val periods = times?.let { all -> recordedPeriods(used.map(all::get), used.map { sectionEnds?.get(it) }) }.orEmpty()
            summarize(sampled, clocks?.takeIf { periods.isNotEmpty() }, periods.sumOf { it.last - it.first })
        } catch (e: RuntimeException) {
            throw JiudgeException(ErrorCode.STATS_FAILED, e)
        }

    /**
     * 各部分的時間, 自第一個時刻至該部分結束的時刻 (PIS §5.2). 沒有任何時刻的部分不列入.
     *
     * [times] 為各部分各點的時刻, [sectionEnds] 與它平行. 總時間亦由它計算, 使製作影片前搜尋照片的期間與統計一致.
     */
    fun recordedPeriods(
        times: List<List<Long?>>,
        sectionEnds: List<Long?>,
    ): List<LongRange> = times.mapIndexedNotNull { i, part -> timedRange(part, sectionEnds.getOrNull(i)) }

    private fun clockOf(
        part: SampledPart,
        times: List<Long?>,
        endedAt: Long?,
    ): SectionClock? {
        require(times.size == part.points.size) { "點數與時刻數不同" }
        return timedRange(times, endedAt)?.let { SectionClock(part, times, it) }
    }

    /**
     * @param clocks 各部分的時間, 沒有任何時刻的部分為 null.
     * @param totalMs 總時間.
     */
    private fun summarize(
        parts: List<SampledPart>,
        clocks: List<SectionClock?>?,
        totalMs: Long,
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
            time = clocks?.let { timeStats(it.filterNotNull(), totalMs) },
        )
    }

    private fun profile(
        parts: List<SampledPart>,
        clocks: List<SectionClock?>?,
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
            // 各部分以索引對應, 因此沒有時刻的部分列為空.
            if (clocks != null) {
                recorded += clock?.points?.map { k -> RecordedPoint(startM + part.cumulative[k], startMs + clock.elapsedAt(k)) }.orEmpty()
            }
            if (clock != null) startMs += clock.durationMs
            startM += part.totalM
        }
        return Profile(samples, breaks, recorded)
    }

    private fun timeStats(
        clocks: List<SectionClock>,
        totalMs: Long,
    ): TimeStats {
        var movingMs = 0L
        var maxMps: Double? = null
        for (clock in clocks) {
            clock.forEachStep { ms, meters ->
                if (ms > 0) {
                    val mps = meters * MS_PER_S / ms
                    if (mps >= MOVING_MPS) movingMs += ms
                    maxMps = maxOf(maxMps ?: mps, mps)
                }
            }
        }
        val distanceM = clocks.sumOf { it.distanceM }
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

    /**
     * 一個部分的時間. 只涵蓋第一個到最後一個有時刻的點, 其間沒有時刻的點依距離內插.
     *
     * @param range [times] 的 [timedRange].
     */
    private class SectionClock(
        private val part: SampledPart,
        private val times: List<Long?>,
        range: LongRange,
    ) {
        /** 涵蓋的點的索引. */
        val points: IntRange = times.indexOfFirst { it != null }..times.indexOfLast { it != null }

        // 時刻倒退的點取先前最晚的時刻, 使經過時間沿路線遞增. 不在 [points] 內者為 0.
        private val increasing = LongArray(times.size)

        val startedAt: Long = range.first
        val endedAt: Long = range.last
        val durationMs: Long get() = endedAt - startedAt

        /** 涵蓋的範圍的長度. */
        val distanceM: Double get() = part.cumulative[points.last] - part.cumulative[points.first]

        init {
            var latest = startedAt
            var previous = points.first
            for (i in points) {
                latest = maxOf(latest, times[i] ?: continue)
                increasing[i] = latest
                for (k in previous + 1 until i) increasing[k] = between(previous, i, part.cumulative[k])
                previous = i
            }
        }

        /** 依序以相鄰兩個有時刻的點的時間差與距離呼叫 [action]. */
        inline fun forEachStep(action: (ms: Long, meters: Double) -> Unit) {
            var previous = points.first
            for (i in points.first + 1..points.last) {
                val time = times[i] ?: continue
                action(time - times[previous]!!, part.cumulative[i] - part.cumulative[previous])
                previous = i
            }
        }

        /** 第 [point] 點的經過時間, 自本部分的第一個時刻開始起算. */
        fun elapsedAt(point: Int): Long = increasing[point] - startedAt

        /** 沿線 [distanceM] 處的時刻, 由前後兩點依距離內插. 停留時為抵達的時刻. 不在涵蓋的範圍內時為 null. */
        fun timeAt(distanceM: Double): Long? {
            if (points.first > 0 && distanceM < part.cumulative[points.first]) return null
            if (points.last < times.lastIndex && distanceM > part.cumulative[points.last]) return null
            var low = points.first
            var high = points.last
            while (low < high) {
                val middle = (low + high) / 2
                if (part.cumulative[middle] < distanceM) low = middle + 1 else high = middle
            }
            return if (low == points.first) increasing[low] else between(low - 1, low, distanceM)
        }

        private fun between(
            from: Int,
            to: Int,
            distanceM: Double,
        ): Long {
            val length = part.cumulative[to] - part.cumulative[from]
            if (length <= 0) return increasing[to]
            val fraction = ((distanceM - part.cumulative[from]) / length).coerceIn(0.0, 1.0)
            return increasing[from] + ((increasing[to] - increasing[from]) * fraction).toLong()
        }
    }
}

/**
 * 一個部分的第一個時刻與結束的時刻. [times] 皆為 null 時為 null.
 *
 * 結束的時刻不早於任何一點, 因為暫停的時刻 [endedAt] 取自手機的時鐘, 點的時刻取自定位. 最後一點沒有時刻時
 * 不採用 [endedAt], 因為它與最後一個時刻之間的路程不在範圍內.
 */
internal fun timedRange(
    times: List<Long?>,
    endedAt: Long?,
): LongRange? {
    val start = times.firstNotNullOfOrNull { it } ?: return null
    val latest = times.maxOf { it ?: start }
    return start..maxOf(latest, endedAt?.takeIf { times.last() != null } ?: latest)
}
