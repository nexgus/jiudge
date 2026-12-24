package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.overlay.PathPoint
import io.github.nexgus.jiudge.core.paths.PlanSegment
import org.mapsforge.core.model.LatLong

/** 與點相距此距離以內的路線起點與終點, 視為同一處. */
private const val SAME_PLACE_M = 0.5

/** 格式版本 3 以前的編輯內容, 即放下的點與其間的路段. 供比對轉換後的行為是否相同. */
internal data class OldPlanDoc(
    val waypoints: List<LatLong>,
    val segments: List<PlanSegment>,
) {
    /** 各段的起點. */
    private val starts: List<Int> by lazy {
        var gaps = 0
        segments.mapIndexed { i, segment ->
            if (segment.gap) gaps++
            i + gaps
        }
    }

    val isEmpty: Boolean get() = waypoints.isEmpty()

    /** 可以統計與儲存, 即至少兩點. */
    val hasRoute: Boolean get() = segments.isNotEmpty()

    val lengthM: Double by lazy { segments.sumOf { GeoMath.length(it.points) } }

    /** 最後一點與通往它的路段可以移除. */
    val canRemoveLast: Boolean get() = !isEmpty && !isFixed(waypoints.lastIndex)

    /** 各不相連的部分的折線. */
    val parts: List<List<LatLong>> by lazy {
        if (hasRoute) {
            oldParts(segments)
        } else {
            waypoints.map(::listOf)
        }
    }

    /** 終點為第 [point] 點的路段, 沒有時為 -1. */
    private fun segmentTo(point: Int): Int = starts.indexOf(point - 1)

    /** 起點為第 [point] 點的路段, 沒有時為 -1. */
    private fun segmentFrom(point: Int): Int = starts.indexOf(point)

    /** 匯入的路段兩端的點, 不能移除. */
    private fun isFixed(point: Int): Boolean = listOf(segmentTo(point), segmentFrom(point)).any { it >= 0 && segments[it].imported }

    /** 在最後一點之後加入 [at]. [route] 為最後一點到 [at] 的路線, 沒有任何點時不使用. */
    fun appended(
        at: LatLong,
        route: List<LatLong>,
    ): OldPlanDoc = OldPlanDoc(waypoints + at, if (isEmpty) emptyList() else segments + PlanSegment(route))

    /**
     * 移除最後一點與通往它的路段.
     *
     * 另有其他部分, 而該部分只剩一點時, 該點一併移除.
     */
    fun withoutLast(): OldPlanDoc {
        if (segments.size <= 1) return OldPlanDoc(waypoints.dropLast(1), emptyList())
        return OldPlanDoc(waypoints.dropLast(if (segments.last().gap) 2 else 1), segments.dropLast(1))
    }

    /** 供疊圖繪製的各點. */
    fun pathPoints(): List<PathPoint> = waypoints.mapIndexed { i, at -> PathPoint(at, isImported = isFixed(i)) }

    companion object {
        val EMPTY = OldPlanDoc(emptyList(), emptyList())

        /**
         * 由路線檔案或規劃草稿的內容產生.
         *
         * 先前版本儲存的檔案, 相鄰兩段在接點的座標相差可達數十公分, 因此使各段的兩端與點相同.
         */
        fun of(
            waypoints: List<LatLong>,
            segments: List<PlanSegment>,
        ): OldPlanDoc {
            val starts = OldPlanDoc(waypoints, segments).starts
            return OldPlanDoc(
                waypoints,
                segments.mapIndexed { i, segment ->
                    val from = waypoints[starts[i]]
                    val to = waypoints[starts[i] + 1]
                    if (segment.points.first() == from && segment.points.last() == to) {
                        segment
                    } else {
                        segment.copy(points = joined(from, segment.points, to))
                    }
                },
            )
        }
    }
}

/**
 * [route] 的兩端改為 [from] 與 [to], 使路段的端點與點完全相同 (PIS §2.1.2).
 *
 * 匯入的路段的端點可能不在路網上, 這時以直線連接.
 */
private fun joined(
    from: LatLong,
    route: List<LatLong>,
    to: LatLong,
): List<LatLong> {
    val inner =
        route
            .dropWhile { GeoMath.distance(it, from) <= SAME_PLACE_M }
            .dropLastWhile { GeoMath.distance(it, to) <= SAME_PLACE_M }
    return listOf(from) + inner + to
}

/** 格式版本 3 以前, 規劃路線各不相連的部分的折線. */
internal fun oldParts(segments: List<PlanSegment>): List<List<LatLong>> {
    val parts = mutableListOf<MutableList<LatLong>>()
    for (segment in segments) {
        if (parts.isEmpty() || segment.gap) parts += mutableListOf<LatLong>()
        val part = parts.last()
        part += if (part.lastOrNull() == segment.points.first()) segment.points.drop(1) else segment.points
    }
    return parts
}
