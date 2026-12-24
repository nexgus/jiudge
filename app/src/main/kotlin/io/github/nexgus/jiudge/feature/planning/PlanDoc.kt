package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.overlay.PathPoint
import io.github.nexgus.jiudge.core.paths.TrackPoint
import io.github.nexgus.jiudge.core.paths.TrackSection
import io.github.nexgus.jiudge.core.paths.WaypointMark
import io.github.nexgus.jiudge.core.paths.boundaries
import org.mapsforge.core.model.LatLong

/**
 * 編輯中或量測中的內容 (PES §5.1, PIS §5.3). 各函數回傳操作之後的內容, 路線由呼叫者先行計算.
 *
 * 只在最後一點之後增減路段, 其餘的點與各部分的結束時刻保持不變.
 */
internal data class PlanDoc(
    val sections: List<TrackSection>,
) {
    val isEmpty: Boolean get() = sections.isEmpty()

    /** 可以統計與儲存, 即至少兩點. */
    val hasRoute: Boolean get() = sections.sumOf { it.points.size } >= 2

    /** 最後一點. 沒有任何點時為 null. */
    val last: LatLong? get() = lastPoint?.at

    /** 供疊圖繪製的各點. 不能移除的路段的兩端與不能移除的第一點為方形. */
    val pathPoints: List<PathPoint> by lazy {
        sections.flatMap { section ->
            val ends = section.boundaries.map { section.points[it] }
            // 路段能否移除記於它的終點, 因此起點另看下一個分界.
            ends.mapIndexed { i, point -> PathPoint(point.at, isImported = !point.isPlanned || ends.getOrNull(i + 1)?.isPlanned == false) }
        }
    }

    /** 各不相連的部分的折線. */
    val parts: List<List<LatLong>> by lazy { sections.map { section -> section.points.map { it.at } } }

    val lengthM: Double by lazy { parts.sumOf(GeoMath::length) }

    /** 最後一點與通往它的路段可以移除. */
    val canRemoveLast: Boolean get() = lastPoint?.isPlanned == true

    private val lastPoint: TrackPoint? get() = sections.lastOrNull()?.points?.last()

    private val TrackPoint.isPlanned: Boolean get() = mark == WaypointMark.PLAN

    /** 在最後一點之後加入 [at]. [route] 為最後一點到 [at] 的路線, 沒有任何點時不使用. */
    fun appended(
        at: LatLong,
        route: List<LatLong>,
    ): PlanDoc {
        val added = TrackPoint(at.latitude, at.longitude, timeMs = null, mark = WaypointMark.PLAN)
        val section = sections.lastOrNull() ?: return PlanDoc(listOf(TrackSection(listOf(added))))
        val between = route.drop(1).dropLast(1).map { TrackPoint(it.latitude, it.longitude, timeMs = null) }
        return PlanDoc(sections.dropLast(1) + section.copy(points = section.points + between + added))
    }

    /**
     * 移除最後一點與通往它的路段. [canRemoveLast] 為 true 時才可呼叫.
     *
     * 另有其他部分, 而該部分只剩一個可以移除的點時, 該點一併移除.
     */
    fun withoutLast(): PlanDoc {
        val section = sections.last()
        val others = sections.dropLast(1)
        val end = section.boundaries.dropLast(1).lastOrNull() ?: return PlanDoc(others)
        if (end == 0 && others.isNotEmpty() && section.points.first().isPlanned) return PlanDoc(others)
        return PlanDoc(others + section.copy(points = section.points.take(end + 1)))
    }

    companion object {
        val EMPTY = PlanDoc(emptyList())

        /**
         * 由路線檔案或規劃草稿的內容產生.
         *
         * 沒有標記的最後一點標為不能移除的路段的終點, 因為在其後加點後它不再是最後一點. 只有一點的部分沒有路段,
         * 維持沒有標記.
         */
        fun of(sections: List<TrackSection>): PlanDoc =
            PlanDoc(
                sections.map { section ->
                    val last = section.points.last()
                    if (section.points.size == 1 || last.mark != null) {
                        section
                    } else {
                        section.copy(points = section.points.dropLast(1) + last.copy(mark = WaypointMark.FIXED))
                    }
                },
            )
    }
}
