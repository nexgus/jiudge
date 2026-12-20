package io.github.nexgus.jiudge.mockup.screens.map

import io.github.nexgus.jiudge.mockup.data.FakeMap
import io.github.nexgus.jiudge.mockup.data.ImportedRange
import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.PathKind
import io.github.nexgus.jiudge.mockup.data.PathPoint
import io.github.nexgus.jiudge.mockup.data.PathRecord
import io.github.nexgus.jiudge.mockup.data.PlanWaypoint
import io.github.nexgus.jiudge.mockup.state.RouteFailure
import java.io.Serializable

/** 使用者放下的點. [fixed] 為匯入的路段兩端的點, 不能移動或移除 (PES §5.1). */
internal data class Wp(
    val at: MapPoint,
    val fixed: Boolean = false,
) : Serializable

/** 相鄰兩點之間的一段路線, 含兩端. [imported] 為匯入的路段. */
internal data class Leg(
    val pts: List<MapPoint>,
    val imported: Boolean = false,
) : Serializable

/** 一個不相連的部分: 點與點之間的路段, legs.size 為 wps.size - 1 (只有一點時為 0). */
internal data class DocPart(
    val wps: List<Wp>,
    val legs: List<Leg>,
) : Serializable

/** 準心所在之處 (PES 表 5-1). */
internal sealed interface CrossTarget {
    data object None : CrossTarget

    data class OnPoint(
        val part: Int,
        val idx: Int,
    ) : CrossTarget

    data class OnLeg(
        val part: Int,
        val leg: Int,
        val at: MapPoint,
    ) : CrossTarget
}

/** 編輯操作的結果: 成功時為新的內容, 失敗時為原因. */
internal sealed interface EditResult {
    data class Ok(
        val doc: PlanDoc,
    ) : EditResult

    data class Fail(
        val reason: RouteFailure,
    ) : EditResult
}

/**
 * 規劃路線的編輯中或量測中的內容 (PES 第 5 章). 新的點一律接在最後一個部分的最後一點之後.
 */
internal data class PlanDoc(
    val parts: List<DocPart> = emptyList(),
) : Serializable {
    val pointCount: Int get() = parts.sumOf { it.wps.size }
    val isEmpty: Boolean get() = pointCount == 0

    /** 各部分的點列, 供疊圖, 統計與儲存. 海拔取自高程資料. */
    fun pathParts(): List<List<PathPoint>> =
        parts.filter { it.wps.isNotEmpty() }.map { part -> partPoints(part).map { PathPoint(it.x, it.y, FakeMap.elevation(it)) } }

    private fun partPoints(part: DocPart): List<MapPoint> {
        if (part.legs.isEmpty()) return part.wps.map { it.at }
        val out = ArrayList<MapPoint>()
        for (leg in part.legs) for ((k, p) in leg.pts.withIndex()) if (!(k == 0 && out.isNotEmpty())) out += p
        return out
    }

    /** 全部的點, 依部分的順序. */
    val flatWps: List<Wp> get() = parts.flatMap { it.wps }

    fun flatIndex(
        part: Int,
        idx: Int,
    ): Int = parts.take(part).sumOf { it.wps.size } + idx

    /** 準心所在之處; [tolM] 為畫面上 2 mm 換算的地面距離. 同時落在點與路線上時以點為準. */
    fun target(
        c: MapPoint,
        tolM: Double,
    ): CrossTarget {
        var best: CrossTarget = CrossTarget.None
        var bestD = Double.MAX_VALUE
        parts.forEachIndexed { pi, part ->
            part.wps.forEachIndexed { i, w ->
                val d = w.at.distanceTo(c)
                if (d <= tolM && d < bestD) {
                    bestD = d
                    best = CrossTarget.OnPoint(pi, i)
                }
            }
        }
        if (best != CrossTarget.None) return best
        parts.forEachIndexed { pi, part ->
            part.legs.forEachIndexed { li, leg ->
                val (q, d) = nearestOnPolyline(c, leg.pts) ?: return@forEachIndexed
                if (d <= tolM && d < bestD) {
                    bestD = d
                    best = CrossTarget.OnLeg(pi, li, q)
                }
            }
        }
        return best
    }

    /** "−" 可用: 有點, 且最後一點不是固定的點, 最後一段不是匯入的路段 (PES §5.1). */
    val canRemoveLast: Boolean
        get() {
            val last = parts.lastOrNull { it.wps.isNotEmpty() } ?: return false
            if (last.wps.last().fixed) return false
            return last.legs.lastOrNull()?.imported != true
        }

    /** "+": 在 [c] 加入一點, 接在最後一點之後. [forced] 為狀態面板指定的失敗. */
    fun add(
        c: MapPoint,
        forced: RouteFailure?,
    ): EditResult {
        if (forced == RouteFailure.NO_ROAD_NEARBY) return EditResult.Fail(RouteFailure.NO_ROAD_NEARBY)
        val s = RouteNetwork.snap(c) ?: return EditResult.Fail(RouteFailure.NO_ROAD_NEARBY)
        val lastPart = parts.lastOrNull()
        if (lastPart == null || lastPart.wps.isEmpty()) {
            val head = if (lastPart == null) parts else parts.dropLast(1)
            return EditResult.Ok(PlanDoc(head + DocPart(listOf(Wp(s.at)), emptyList())))
        }
        if (forced == RouteFailure.NOT_FOUND || forced == RouteFailure.TIMEOUT) return EditResult.Fail(forced)
        val leg = routeBetween(lastPart.wps.last().at, s.at) ?: return EditResult.Fail(RouteFailure.NOT_FOUND)
        val np = DocPart(lastPart.wps + Wp(s.at), lastPart.legs + Leg(leg))
        return EditResult.Ok(PlanDoc(parts.dropLast(1) + np))
    }

    /** "−": 移除最後一點與通往該點的那段路線. */
    fun removeLast(): PlanDoc {
        val pi = parts.indexOfLast { it.wps.isNotEmpty() }
        if (pi < 0) return this
        val part = parts[pi]
        val np = DocPart(part.wps.dropLast(1), part.legs.dropLast(1))
        return PlanDoc(replacePart(pi, np))
    }

    /** "移除此點". 中間的點重新計算前後兩點之間的路線; 第一點或最後一點只移除與它相連的那段. */
    fun removePoint(
        pi: Int,
        idx: Int,
        forced: RouteFailure?,
    ): EditResult {
        val part = parts[pi]
        if (part.wps.size == 1) return EditResult.Ok(PlanDoc(replacePart(pi, DocPart(emptyList(), emptyList()))))
        val np =
            when (idx) {
                0 -> DocPart(part.wps.drop(1), part.legs.drop(1))
                part.wps.lastIndex -> DocPart(part.wps.dropLast(1), part.legs.dropLast(1))
                else -> {
                    if (forced == RouteFailure.NOT_FOUND || forced == RouteFailure.TIMEOUT) return EditResult.Fail(forced)
                    val leg = routeBetween(part.wps[idx - 1].at, part.wps[idx + 1].at) ?: return EditResult.Fail(RouteFailure.NOT_FOUND)
                    DocPart(
                        part.wps.take(idx) + part.wps.drop(idx + 1),
                        part.legs.take(idx - 1) + Leg(leg) + part.legs.drop(idx + 1),
                    )
                }
            }
        return EditResult.Ok(PlanDoc(replacePart(pi, np)))
    }

    /** "插入點": 在路段上 [at] 處加入一點, 路段在該處分成兩段 (形狀不變), 之後進入移動該點的步驟. */
    fun insert(
        pi: Int,
        li: Int,
        at: MapPoint,
    ): PlanDoc {
        val part = parts[pi]
        val leg = part.legs[li]
        var k = 0
        var bestD = Double.MAX_VALUE
        for (i in 1 until leg.pts.size) {
            val (q, _) = projectOnSegment(at, leg.pts[i - 1], leg.pts[i])
            val d = q.distanceTo(at)
            if (d < bestD) {
                bestD = d
                k = i - 1
            }
        }
        val first = leg.pts.take(k + 1) + at
        val second = listOf(at) + leg.pts.drop(k + 1)
        val np =
            DocPart(
                part.wps.take(li + 1) + Wp(at) + part.wps.drop(li + 1),
                part.legs.take(li) + Leg(first) + Leg(second) + part.legs.drop(li + 1),
            )
        return PlanDoc(replacePart(pi, np))
    }

    /** 移動一點的 "確定": 該點移到準心 [c] 處, 重新計算與它相連的路線 (PES §5.1). */
    fun move(
        pi: Int,
        idx: Int,
        c: MapPoint,
        forced: RouteFailure?,
    ): EditResult {
        if (forced == RouteFailure.NO_ROAD_NEARBY) return EditResult.Fail(RouteFailure.NO_ROAD_NEARBY)
        val s = RouteNetwork.snap(c) ?: return EditResult.Fail(RouteFailure.NO_ROAD_NEARBY)
        val part = parts[pi]
        val prev = part.wps.getOrNull(idx - 1)
        val next = part.wps.getOrNull(idx + 1)
        if (forced == RouteFailure.TOO_CLOSE) return EditResult.Fail(RouteFailure.TOO_CLOSE)
        if ((prev != null && prev.at.distanceTo(s.at) <= 5.0) || (next != null && next.at.distanceTo(s.at) <= 5.0)) {
            return EditResult.Fail(RouteFailure.TOO_CLOSE)
        }
        if ((prev != null || next != null) && (forced == RouteFailure.NOT_FOUND || forced == RouteFailure.TIMEOUT)) {
            return EditResult.Fail(forced)
        }
        val legs = part.legs.toMutableList()
        if (prev != null) legs[idx - 1] = Leg(routeBetween(prev.at, s.at) ?: return EditResult.Fail(RouteFailure.NOT_FOUND))
        if (next != null) legs[idx] = Leg(routeBetween(s.at, next.at) ?: return EditResult.Fail(RouteFailure.NOT_FOUND))
        val wps = part.wps.toMutableList()
        wps[idx] = Wp(s.at)
        return EditResult.Ok(PlanDoc(replacePart(pi, DocPart(wps.toList(), legs.toList()))))
    }

    private fun replacePart(
        pi: Int,
        np: DocPart,
    ): List<DocPart> {
        val list = parts.toMutableList()
        list[pi] = np
        return list.filter { it.wps.isNotEmpty() }
    }

    /** 存成規劃路線 (PES §5.2). */
    fun toRecord(
        id: String,
        name: String,
        imported: Boolean,
        addedAt: Long,
    ): PathRecord {
        val ps = parts.filter { it.wps.isNotEmpty() }
        val waypoints = ArrayList<PlanWaypoint>()
        val ranges = ArrayList<ImportedRange>()
        ps.forEachIndexed { pi, part ->
            var cum = 0
            part.wps.forEachIndexed { i, w ->
                waypoints += PlanWaypoint(pi, cum, w.fixed)
                val leg = part.legs.getOrNull(i)
                if (leg != null) {
                    if (leg.imported) ranges += ImportedRange(pi, cum, cum + leg.pts.size - 1)
                    cum += leg.pts.size - 1
                }
            }
        }
        return PathRecord(
            id = id,
            name = name,
            kind = PathKind.PLAN,
            imported = imported,
            addedAt = addedAt,
            activityAt = addedAt,
            parts = PlanDoc(ps).pathParts(),
            waypoints = waypoints.toList(),
            importedParts = ranges.toList(),
        )
    }

    companion object {
        /** 由規劃路線建立編輯的內容: 依使用者放下的點切成路段, 落在匯入範圍內的路段為匯入的路段. */
        fun from(rec: PathRecord): PlanDoc {
            val parts =
                rec.parts.mapIndexed { pi, pts ->
                    val idx = rec.waypoints.filter { it.part == pi }.sortedBy { it.index }
                    val marks = if (idx.isEmpty()) listOf(PlanWaypoint(pi, 0), PlanWaypoint(pi, pts.lastIndex)) else idx
                    val wps = marks.map { Wp(pts[it.index].p, it.fixed) }
                    val legs =
                        (1 until marks.size).map { k ->
                            val a = marks[k - 1].index
                            val b = marks[k].index
                            val imp = rec.importedParts.any { it.part == pi && it.from <= a && b <= it.to }
                            Leg(pts.subList(a, b + 1).map { it.p }, imp)
                        }
                    DocPart(wps, legs)
                }
            return PlanDoc(parts)
        }

        /** 依序以路線計算連接 [points] 的內容 (情境與規劃草稿的範例). */
        fun routed(points: List<MapPoint>): PlanDoc {
            var doc = PlanDoc()
            for (p in points) {
                val r = doc.add(p, null)
                if (r is EditResult.Ok) doc = r.doc
            }
            return doc
        }
    }
}

/** 沿路網連接兩點; 兩端不在路網上 (例如匯入的路段兩端) 時以直線接到路網. */
internal fun routeBetween(
    a: MapPoint,
    b: MapPoint,
): List<MapPoint>? {
    val sa = RouteNetwork.snap(a, Double.MAX_VALUE) ?: return null
    val sb = RouteNetwork.snap(b, Double.MAX_VALUE) ?: return null
    val mid = RouteNetwork.route(sa, sb) ?: return null
    val out = ArrayList<MapPoint>()
    if (sa.at.distanceTo(a) > 0.5) out += a
    out += mid
    if (sb.at.distanceTo(b) > 0.5) out += b
    return out.toList()
}
