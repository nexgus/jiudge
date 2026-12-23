package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.geo.LineProjection
import io.github.nexgus.jiudge.core.overlay.CrosshairTarget
import io.github.nexgus.jiudge.core.overlay.PathPoint
import io.github.nexgus.jiudge.core.overlay.crosshairTarget
import io.github.nexgus.jiudge.core.paths.PlanSegment
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.storage.PathKind
import org.mapsforge.core.model.LatLong

/** 與點相距此距離以內的路線起點與終點, 視為同一處. */
private const val SAME_PLACE_M = 0.5

/**
 * 編輯中或量測中的點與路段 (PES §5.1, PIS §5.3). 各函數回傳操作之後的內容, 路線由呼叫者先行計算.
 *
 * 第 i 段的起點為第 i+g 點, g 為第 0 段至第 i 段之中帶 `gap` 的段數 (PIS §2.1.2). 路線檔案無法表示只有一點而
 * 沒有路段的部分, 因此只有一點的內容必定沒有任何路段.
 */
internal data class PlanDoc(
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

    private val cumulative: List<DoubleArray> by lazy { segments.map { GeoMath.cumulativeDistances(it.points) } }

    val isEmpty: Boolean get() = waypoints.isEmpty()

    /** 可以統計與儲存, 即至少兩點. */
    val hasRoute: Boolean get() = segments.isNotEmpty()

    val lengthM: Double get() = cumulative.sumOf { it.last() }

    /** 最後一點與通往它的路段可以移除. */
    val canRemoveLast: Boolean get() = !isEmpty && !isFixed(waypoints.lastIndex)

    /** 各不相連的部分的折線. */
    val parts: List<List<LatLong>> by lazy {
        if (hasRoute) {
            SavedPath("", PathKind.PLAN, 0, SavedPath.ORIGIN_JIUDGE, waypoints = waypoints, segments = segments).parts()
        } else {
            waypoints.map(::listOf)
        }
    }

    /** 終點為第 [point] 點的路段, 沒有時為 -1. */
    private fun segmentTo(point: Int): Int = starts.indexOf(point - 1)

    /** 起點為第 [point] 點的路段, 沒有時為 -1. */
    private fun segmentFrom(point: Int): Int = starts.indexOf(point)

    /** 以路段與第 [point] 點相連的前一點. */
    fun previous(point: Int): LatLong? = if (segmentTo(point) >= 0) waypoints[point - 1] else null

    fun next(point: Int): LatLong? = if (segmentFrom(point) >= 0) waypoints[point + 1] else null

    /** 匯入的路段兩端的點, 不能移動或移除. */
    fun isFixed(point: Int): Boolean = listOf(segmentTo(point), segmentFrom(point)).any { it >= 0 && segments[it].imported }

    fun target(crosshair: Crosshair): CrosshairTarget? {
        // 判定須計算整段的精確距離, 因此只交付以平面距離判定為夠近的路段.
        val near =
            segments.mapIndexed { i, segment ->
                val found = GeoMath.nearestOnLine(segment.points, crosshair.at, cumulative[i])
                if (found != null && found.distanceM <= crosshair.toleranceM) segment.points else emptyList()
            }
        return crosshairTarget(crosshair.at, crosshair.toleranceM, waypoints, near)
    }

    /** 在最後一點之後加入 [at]. [route] 為最後一點到 [at] 的路線, 沒有任何點時不使用. */
    fun appended(
        at: LatLong,
        route: List<LatLong>,
    ): PlanDoc = PlanDoc(waypoints + at, if (isEmpty) emptyList() else segments + PlanSegment(route))

    /** 移除第 [point] 點之前, 須計算其前後兩點之間的路線. */
    fun needsRouteToRemove(point: Int): Boolean = previous(point) != null && next(point) != null

    /**
     * 移除第 [point] 點. [route] 為其前後兩點之間的路線, 只在 [needsRouteToRemove] 時使用.
     *
     * 另有其他部分, 而該部分只剩一點時, 該點一併移除.
     */
    fun removed(
        point: Int,
        route: List<LatLong> = emptyList(),
    ): PlanDoc {
        val before = segmentTo(point)
        val after = segmentFrom(point)
        if (before >= 0 && after >= 0) {
            return PlanDoc(
                waypoints.without(point),
                segments.replacing(before, after, PlanSegment(route, gap = segments[before].gap)),
            )
        }
        val dropped = maxOf(before, after)
        if (segments.size <= 1) return PlanDoc(waypoints.without(point), emptyList())
        val other = if (before >= 0) point - 1 else point + 1
        val isAlone = isFirstOfPart(dropped) && isLastOfPart(dropped)
        val kept = if (isAlone) waypoints.filterIndexed { i, _ -> i != point && i != other } else waypoints.without(point)
        // 移除一個部分的第一段時, 下一段成為該部分的第一段.
        val next = segments.getOrNull(dropped + 1)
        val startsPart = next != null && (next.gap || segments[dropped].gap) && dropped > 0
        return PlanDoc(
            kept,
            segments.take(dropped) + listOfNotNull(next?.copy(gap = startsPart)) + segments.drop(dropped + 2),
        )
    }

    private fun isFirstOfPart(segment: Int) = segment == 0 || segments[segment].gap

    private fun isLastOfPart(segment: Int) = segment == segments.lastIndex || segments[segment + 1].gap

    /** 在第 [segment] 段的 [at] 處加入一點, 其索引為 [insertedPoint]. 路線的形狀不變. */
    fun split(
        segment: Int,
        at: LineProjection,
    ): PlanDoc {
        val whole = segments[segment]
        val head = whole.copy(points = whole.points.take(at.segment + 1) + at.point)
        val tail = PlanSegment(listOf(at.point) + whole.points.drop(at.segment + 1))
        val point = insertedPoint(segment)
        return PlanDoc(
            waypoints.take(point) + at.point + waypoints.drop(point),
            segments.take(segment) + head + tail + segments.drop(segment + 1),
        )
    }

    fun insertedPoint(segment: Int): Int = starts[segment] + 1

    /** 把第 [point] 點移到 [to]. [before] 與 [after] 為前一點到 [to], 以及 [to] 到下一點的路線, 沒有相鄰的點時為 null. */
    fun moved(
        point: Int,
        to: LatLong,
        before: List<LatLong>?,
        after: List<LatLong>?,
    ): PlanDoc {
        val changed = segments.toMutableList()
        if (before != null) segmentTo(point).let { changed[it] = changed[it].copy(points = before) }
        if (after != null) segmentFrom(point).let { changed[it] = changed[it].copy(points = after) }
        return PlanDoc(waypoints.mapIndexed { i, at -> if (i == point) to else at }, changed)
    }

    /** 與第 [point] 點相連的路段, 以沿整條路線的距離表示. 沒有相連的路段時為 null. */
    fun rangeAround(point: Int): ClosedFloatingPointRange<Double>? {
        val joined = listOf(segmentTo(point), segmentFrom(point)).filter { it >= 0 }
        if (joined.isEmpty()) return null
        val start = cumulative.take(joined.first()).sumOf { it.last() }
        return start..start + joined.sumOf { cumulative[it].last() }
    }

    /** 供疊圖繪製的各點. [moving] 為移動中的點. */
    fun pathPoints(
        target: CrosshairTarget?,
        moving: Int?,
    ): List<PathPoint> =
        waypoints.mapIndexed { i, at ->
            PathPoint(
                at = at,
                isImported = isFixed(i),
                isAtCrosshair = (target as? CrosshairTarget.OnPoint)?.index == i,
                isMoving = moving == i,
            )
        }

    companion object {
        val EMPTY = PlanDoc(emptyList(), emptyList())

        /**
         * 由路線檔案或規劃草稿的內容產生.
         *
         * 先前版本儲存的檔案, 相鄰兩段在接點的座標相差可達數十公分, 因此使各段的兩端與點相同.
         */
        fun of(
            waypoints: List<LatLong>,
            segments: List<PlanSegment>,
        ): PlanDoc {
            val starts = PlanDoc(waypoints, segments).starts
            return PlanDoc(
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

private fun <T> List<T>.without(index: Int): List<T> = filterIndexed { i, _ -> i != index }

private fun List<PlanSegment>.replacing(
    first: Int,
    last: Int,
    with: PlanSegment,
): List<PlanSegment> = take(first) + with + drop(last + 1)

/**
 * [route] 的兩端改為 [from] 與 [to], 使路段的端點與點完全相同 (PIS §2.1.2).
 *
 * 匯入的路段的端點可能不在路網上, 這時以直線連接.
 */
internal fun joined(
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
