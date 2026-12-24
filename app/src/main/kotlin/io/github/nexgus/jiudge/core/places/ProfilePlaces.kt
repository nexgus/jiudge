package io.github.nexgus.jiudge.core.places

import io.github.nexgus.jiudge.core.elevation.Profile
import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.geo.LineProjection
import io.github.nexgus.jiudge.core.paths.HiddenPlace
import org.mapsforge.core.model.LatLong
import kotlin.math.abs

/** 剖面圖上的地點 (PES §8.4, PIS §5.5). */
object ProfilePlaces {
    /** 路線與地點相距在此以內時為經過. */
    private const val PASS_M = 50.0

    /** 經過後須離開至此距離以外, 再回到 [PASS_M] 以內才是再次經過. */
    private const val LEAVE_M = 100.0

    /** 名稱與類別相同的兩個地點, 相距在此以內時為同一個. */
    private const val SAME_PLACE_M = 5.0

    /**
     * 路線經過的地點, 沿路線排列.
     *
     * @param parts 各不相連的部分, 與計算 [profile] 時相同.
     * @param places 地點索引的全部地點.
     * @param hidden 使用者已移除的地點, 不標示.
     */
    fun mark(
        parts: List<List<LatLong>>,
        profile: Profile,
        places: List<Place>,
        hidden: List<HiddenPlace>,
    ): List<ProfileMark> {
        val route = Route(parts.filter { it.isNotEmpty() }, profile)
        return places
            .filter { place -> route.isNear(place.at) && hidden.none { it.matches(place) } }
            .flatMap { place -> route.passes(place.at).map { ProfileMark(it, place) } }
            .sortedBy { it.sample }
    }

    private fun HiddenPlace.matches(place: Place): Boolean =
        name == place.name && kind == place.kind && GeoMath.distance(at, place.at) <= SAME_PLACE_M

    private class Part(
        val line: List<LatLong>,
        val samples: IntRange,
    ) {
        val cumulative = GeoMath.cumulativeDistances(line)
    }

    private class Route(
        lines: List<List<LatLong>>,
        private val profile: Profile,
    ) {
        private val parts: List<Part>
        private val latitudes: ClosedFloatingPointRange<Double>
        private val longitudes: ClosedFloatingPointRange<Double>

        init {
            val starts = listOf(0) + profile.breaks + profile.samples.size
            require(lines.isEmpty() || starts.size == lines.size + 1) { "剖面圖的取樣與路線不符" }
            parts = lines.mapIndexed { i, line -> Part(line, starts[i] until starts[i + 1]) }
            val points = lines.flatten()
            latitudes = around(points.map { it.latitude })
            longitudes = around(points.map { it.longitude })
        }

        /** 在路線的外接矩形附近. 用於先略去絕大多數的地點. */
        fun isNear(p: LatLong): Boolean = p.latitude in latitudes && p.longitude in longitudes

        /** 每次經過 [p] 時最接近之處的取樣點. */
        fun passes(p: LatLong): List<Int> {
            val result = mutableListOf<Int>()
            var part: Part? = null
            var best: LineProjection? = null

            fun finishPass() {
                val nearest = best ?: return
                if (nearest.distanceM <= PASS_M) result += sampleAt(part!!, nearest.alongM)
                best = null
            }
            for (next in parts) {
                // 前一部分結束時尚未離開, 而這一部分也由附近開始, 為同一次經過.
                if (GeoMath.distance(p, next.line.first()) > LEAVE_M) finishPass()
                for (range in GeoMath.rangesWithin(next.line, p, LEAVE_M, next.cumulative)) {
                    if (range.start > 0) finishPass()
                    val nearest = GeoMath.nearestOnLine(next.line, p, next.cumulative, range.start, range.endInclusive) ?: continue
                    if (nearest.distanceM < (best?.distanceM ?: Double.POSITIVE_INFINITY)) {
                        best = nearest
                        part = next
                    }
                }
                if (GeoMath.distance(p, next.line.last()) > LEAVE_M) finishPass()
            }
            finishPass()
            return result
        }

        /** 只在 [part] 之內尋找, 因為相鄰兩部分的端點有相同的沿線距離. */
        private fun sampleAt(
            part: Part,
            alongM: Double,
        ): Int {
            val startM = profile.samples[part.samples.first].distanceM
            return part.samples.minBy { abs(profile.samples[it].distanceM - startM - alongM) }
        }

        private fun around(degrees: List<Double>): ClosedFloatingPointRange<Double> =
            if (degrees.isEmpty()) 1.0..0.0 else degrees.min() - MARGIN_DEG..degrees.max() + MARGIN_DEG
    }

    /** 大於 [PASS_M] 的經緯度差. */
    private const val MARGIN_DEG = 0.001
}
