package io.github.nexgus.jiudge.mockup.data

import kotlin.math.atan2
import kotlin.math.hypot

/** 剖面圖與坡度用的取樣點, 沿路線每 30 m 一個 (PES §8.1). */
data class ProfileSample(
    /** 沿路線的距離 (公尺), 不計入不相連部分之間的距離. */
    val dist: Double,
    val at: MapPoint,
    /** 高程資料的海拔; 涵蓋範圍外為 null. */
    val ele: Double?,
    /** 依兩點之間的位置以時間比例內插的時間 (錄製軌跡); 規劃路線為 null. */
    val time: Long?,
    /** 本點至下一取樣點的坡度 (度, 上坡為正); 最後一點或沒有海拔時為 null. */
    val gradeDeg: Double?,
    /** 所屬的不相連部分. */
    val part: Int,
)

/**
 * PES 表 8-1 的統計數據. 依海拔計算的項目在高程資料無法讀取時為 null (畫面顯示 "--");
 * 時間與速度兩組只適用於錄製軌跡, 規劃路線為 null.
 */
data class PathStats(
    val distanceM: Double,
    val ascentM: Double?,
    val descentM: Double?,
    val uphillM: Double?,
    val downhillM: Double?,
    val maxEleM: Double?,
    val minEleM: Double?,
    val rangeM: Double?,
    val startTime: Long?,
    val endTime: Long?,
    val totalS: Long?,
    val movingS: Long?,
    val stillS: Long?,
    val avgKmh: Double?,
    val movingAvgKmh: Double?,
    val maxKmh: Double?,
) {
    companion object {
        const val SAMPLE_STEP_M = 30.0
        private const val HYSTERESIS_M = 10.0
        private const val MOVING_MPS = 0.3

        /** 依 PES §8.1 計算. [demAvailable] 為 false 時模擬高程資料無法讀取. */
        fun of(
            path: PathRecord,
            demAvailable: Boolean = true,
        ): PathStats = of(path.parts, path.kind == PathKind.TRACK, path.segmentEnds, demAvailable)

        fun of(
            parts: List<List<PathPoint>>,
            isTrack: Boolean,
            segmentEnds: List<Long?> = emptyList(),
            demAvailable: Boolean = true,
        ): PathStats {
            var dist = 0.0
            for (part in parts) for (i in 1 until part.size) dist += hypot(part[i].x - part[i - 1].x, part[i].y - part[i - 1].y)

            val samples = profile(parts)
            var ascent: Double? = null
            var descent: Double? = null
            var up: Double? = null
            var down: Double? = null
            var maxE: Double? = null
            var minE: Double? = null
            if (demAvailable) {
                val withEle = samples.filter { it.ele != null }
                if (withEle.isNotEmpty()) {
                    var a = 0.0
                    var d = 0.0
                    var u = 0.0
                    var dn = 0.0
                    var base = withEle.first()
                    for (s in withEle.drop(1)) {
                        val diff = s.ele!! - base.ele!!
                        if (diff >= HYSTERESIS_M) {
                            a += diff
                            u += s.dist - base.dist
                            base = s
                        } else if (diff <= -HYSTERESIS_M) {
                            d += -diff
                            dn += s.dist - base.dist
                            base = s
                        }
                    }
                    ascent = a
                    descent = d
                    up = u
                    down = dn
                    maxE = withEle.maxOf { it.ele!! }
                    minE = withEle.minOf { it.ele!! }
                }
            }

            if (!isTrack) {
                return PathStats(dist, ascent, descent, up, down, maxE, minE, rangeOf(maxE, minE), null, null, null, null, null, null, null, null)
            }

            var total = 0L
            var moving = 0L
            var maxMps = 0.0
            parts.forEachIndexed { idx, part ->
                val first = part.first().time ?: return@forEachIndexed
                val end = segmentEnds.getOrNull(idx) ?: part.last().time ?: first
                total += end - first
                for (i in 1 until part.size) {
                    val t0 = part[i - 1].time ?: continue
                    val t1 = part[i].time ?: continue
                    val dt = (t1 - t0) / 1000.0
                    if (dt <= 0) continue
                    val v = hypot(part[i].x - part[i - 1].x, part[i].y - part[i - 1].y) / dt
                    if (v >= MOVING_MPS) moving += t1 - t0
                    if (v > maxMps) maxMps = v
                }
            }
            val start = parts.first().first().time
            val endTime = segmentEnds.lastOrNull() ?: parts.last().last().time
            val totalS = total / 1000
            val movingS = moving / 1000
            return PathStats(
                distanceM = dist,
                ascentM = ascent,
                descentM = descent,
                uphillM = up,
                downhillM = down,
                maxEleM = maxE,
                minEleM = minE,
                rangeM = rangeOf(maxE, minE),
                startTime = start,
                endTime = endTime,
                totalS = totalS,
                movingS = movingS,
                stillS = totalS - movingS,
                avgKmh = if (totalS > 0) dist / totalS * 3.6 else null,
                movingAvgKmh = if (movingS > 0) dist / movingS * 3.6 else null,
                maxKmh = maxMps * 3.6,
            )
        }

        private fun rangeOf(
            max: Double?,
            min: Double?,
        ): Double? = if (max != null && min != null) max - min else null

        /**
         * 沿路線每 30 m 取樣一次海拔, 各部分依序相接 (PES §6.1, §8.1).
         * 海拔取自 [FakeMap.elevation], 不使用點上記錄的海拔.
         */
        fun profile(parts: List<List<PathPoint>>): List<ProfileSample> {
            val out = ArrayList<ProfileSample>()
            var base = 0.0
            parts.forEachIndexed { partIdx, part ->
                if (part.isEmpty()) return@forEachIndexed
                var along = 0.0
                var next = 0.0
                for (i in part.indices) {
                    if (i == 0) {
                        out += sample(part[0], part[0], 0.0, base, partIdx)
                        next = SAMPLE_STEP_M
                        continue
                    }
                    val a = part[i - 1]
                    val b = part[i]
                    val seg = hypot(b.x - a.x, b.y - a.y)
                    while (next <= along + seg && seg > 0) {
                        val f = (next - along) / seg
                        out += sample(a, b, f, base + next, partIdx)
                        next += SAMPLE_STEP_M
                    }
                    along += seg
                }
                val last = part.last()
                if (out.last().at != last.p) out += sample(last, last, 0.0, base + along, partIdx)
                base += along
            }
            return out.mapIndexed { i, s ->
                val n = out.getOrNull(i + 1)
                val grade =
                    if (n != null && n.part == s.part && s.ele != null && n.ele != null && n.dist > s.dist) {
                        Math.toDegrees(atan2(n.ele - s.ele, n.dist - s.dist))
                    } else {
                        null
                    }
                s.copy(gradeDeg = grade)
            }
        }

        private fun sample(
            a: PathPoint,
            b: PathPoint,
            f: Double,
            dist: Double,
            part: Int,
        ): ProfileSample {
            val x = a.x + (b.x - a.x) * f
            val y = a.y + (b.y - a.y) * f
            val t =
                if (a.time != null && b.time != null) a.time + ((b.time - a.time) * f).toLong() else a.time
            return ProfileSample(dist, MapPoint(x, y), FakeMap.elevation(x, y), t, null, part)
        }
    }
}
