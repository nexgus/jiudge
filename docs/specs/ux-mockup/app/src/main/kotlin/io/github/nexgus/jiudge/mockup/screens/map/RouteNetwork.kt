package io.github.nexgus.jiudge.mockup.screens.map

import io.github.nexgus.jiudge.mockup.data.AreaMap
import io.github.nexgus.jiudge.mockup.data.LineKind
import io.github.nexgus.jiudge.mockup.data.MapPoint
import java.util.PriorityQueue
import kotlin.math.hypot
import kotlin.math.roundToLong

/** 路網上的一個位置: 第 [edge] 條邊上, 由起點算起比例 [t] 之處. */
internal data class NetPos(
    val edge: Int,
    val t: Double,
    val at: MapPoint,
)

/**
 * 空殼的路網 (PES §5.1 的路線計算). 以地圖的步道與道路建立, 線與線在相同的頂點相接.
 * 路線取沿路網的最短路徑 (Dijkstra), 不經過艱難路線; 任一端落在艱難路線上時可以經過.
 */
internal object RouteNetwork {
    /** 準心附近可移入路網的距離 (公尺). 超過時為準心附近沒有步道或道路. */
    const val SNAP_RADIUS_M = 150.0

    private class Edge(
        val u: Int,
        val v: Int,
        val len: Double,
        val hard: Boolean,
    )

    private val nodes = ArrayList<MapPoint>()
    private val edges = ArrayList<Edge>()
    private val adj = ArrayList<MutableList<Int>>()

    init {
        val index = HashMap<Long, Int>()

        fun node(p: MapPoint): Int {
            val key = p.x.roundToLong() * 1_000_000L + p.y.roundToLong()
            return index.getOrPut(key) {
                nodes += p
                adj.add(ArrayList())
                nodes.lastIndex
            }
        }
        for (line in AreaMap.trails + AreaMap.roads) {
            for (i in 1 until line.points.size) {
                val a = node(line.points[i - 1])
                val b = node(line.points[i])
                if (a == b) continue
                edges += Edge(a, b, nodes[a].distanceTo(nodes[b]), line.kind == LineKind.TRAIL_HARD)
                adj[a] += edges.lastIndex
                adj[b] += edges.lastIndex
            }
        }
    }

    /** 路網上最接近 [p] 之處; 超過 [radius] 時為 null. */
    fun snap(
        p: MapPoint,
        radius: Double = SNAP_RADIUS_M,
    ): NetPos? {
        var best: NetPos? = null
        var bestD = Double.MAX_VALUE
        edges.forEachIndexed { i, e ->
            val a = nodes[e.u]
            val b = nodes[e.v]
            val (q, t) = projectOnSegment(p, a, b)
            val d = p.distanceTo(q)
            if (d < bestD) {
                bestD = d
                best = NetPos(i, t, q)
            }
        }
        return if (bestD <= radius) best else null
    }

    /** 沿路網由 [a] 到 [b] 的最短路線, 每 20 m 一點; 兩者不相連時為 null. */
    fun route(
        a: NetPos,
        b: NetPos,
    ): List<MapPoint>? {
        val n = nodes.size
        val src = n
        val dst = n + 1
        val extra = HashMap<Int, MutableList<Pair<Int, Double>>>()

        fun link(
            x: Int,
            y: Int,
            w: Double,
        ) {
            extra.getOrPut(x) { ArrayList() } += y to w
            extra.getOrPut(y) { ArrayList() } += x to w
        }
        val ea = edges[a.edge]
        val eb = edges[b.edge]
        val hardAllowed = ea.hard || eb.hard
        link(src, ea.u, ea.len * a.t)
        link(src, ea.v, ea.len * (1 - a.t))
        link(dst, eb.u, eb.len * b.t)
        link(dst, eb.v, eb.len * (1 - b.t))
        if (a.edge == b.edge) link(src, dst, ea.len * kotlin.math.abs(a.t - b.t))

        val dist = DoubleArray(n + 2) { Double.MAX_VALUE }
        val prev = IntArray(n + 2) { -1 }
        dist[src] = 0.0
        val pq = PriorityQueue<Pair<Int, Double>>(compareBy { it.second })
        pq += src to 0.0
        while (pq.isNotEmpty()) {
            val (u, d) = pq.poll()!!
            if (d > dist[u]) continue
            if (u == dst) break
            val nb = ArrayList<Pair<Int, Double>>()
            if (u < n) adj[u].forEach { ei -> if (hardAllowed || !edges[ei].hard) nb += (if (edges[ei].u == u) edges[ei].v else edges[ei].u) to edges[ei].len }
            extra[u]?.let { nb += it }
            for ((v, w) in nb) {
                val nd = d + w
                if (nd < dist[v]) {
                    dist[v] = nd
                    prev[v] = u
                    pq += v to nd
                }
            }
        }
        if (dist[dst] == Double.MAX_VALUE) return null
        val order = ArrayList<Int>()
        var c = dst
        while (c != -1) {
            order += c
            c = prev[c]
        }
        order.reverse()
        val pts =
            order.map {
                when (it) {
                    src -> a.at
                    dst -> b.at
                    else -> nodes[it]
                }
            }
        return densify(pts, 20.0)
    }

    private fun densify(
        pts: List<MapPoint>,
        step: Double,
    ): List<MapPoint> {
        if (pts.size < 2) return pts.toList()
        val out = ArrayList<MapPoint>()
        for (i in 1 until pts.size) {
            val a = pts[i - 1]
            val b = pts[i]
            val k = maxOf(1, (a.distanceTo(b) / step).toInt())
            for (j in 0 until k) out += MapPoint(a.x + (b.x - a.x) * j / k, a.y + (b.y - a.y) * j / k)
        }
        out += pts.last()
        return out
    }
}

/** [p] 投影到線段 [a]-[b] 上的點與比例. */
internal fun projectOnSegment(
    p: MapPoint,
    a: MapPoint,
    b: MapPoint,
): Pair<MapPoint, Double> {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val l2 = dx * dx + dy * dy
    val t = if (l2 == 0.0) 0.0 else (((p.x - a.x) * dx + (p.y - a.y) * dy) / l2).coerceIn(0.0, 1.0)
    return MapPoint(a.x + dx * t, a.y + dy * t) to t
}

/** [p] 到折線 [line] 的最近點與距離. */
internal fun nearestOnPolyline(
    p: MapPoint,
    line: List<MapPoint>,
): Pair<MapPoint, Double>? {
    if (line.isEmpty()) return null
    if (line.size == 1) return line[0] to p.distanceTo(line[0])
    var best = line[0]
    var bestD = Double.MAX_VALUE
    for (i in 1 until line.size) {
        val (q, _) = projectOnSegment(p, line[i - 1], line[i])
        val d = hypot(p.x - q.x, p.y - q.y)
        if (d < bestD) {
            bestD = d
            best = q
        }
    }
    return best to bestD
}
