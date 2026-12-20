package io.github.nexgus.jiudge.mockup.screens.stats

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** 繪圖區上的一點 (像素). */
internal class PlotPoint(
    val x: Float,
    val y: Float,
)

/** 繪圖區上的矩形 (像素). */
internal class PlotBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/**
 * 剖面圖游標資訊方塊的位置選擇 (PES §8.2: 游標的資訊不遮住曲線).
 * 只依幾何運算, 不依賴 Compose, 可在 JVM 上單獨驗證.
 */
internal object InfoPlacement {
    /**
     * 在繪圖區 [plot] 的上緣與下緣, 由左到右每隔 [step] 取一個候選位置, 回傳不遮住曲線的位置; 全部候選皆遮住時回傳 null.
     *
     * 判斷以實際繪製的曲線為準: 曲線 [curve] 的每一個取樣點與相鄰兩點的線段, 外加 [clearance] 的間隙
     * (線寬的一半加上留白) 後皆不得與方塊相交. 游標點 [cursor] 在曲線上, 其外圈半徑 [cursorRadius] 另外加上
     * 間隙後也不得落入方塊. 不遮住游標垂直線的候選優先, 其次取方塊中心離游標垂直線較遠者.
     */
    fun place(
        curve: List<PlotPoint>,
        plot: PlotBox,
        boxW: Float,
        boxH: Float,
        margin: Float,
        step: Float,
        clearance: Float,
        cursor: PlotPoint,
        cursorRadius: Float,
    ): PlotBox? {
        val xMin = plot.left + margin
        val xMax = plot.right - margin - boxW
        val yTop = plot.top + margin
        val yBottom = plot.bottom - margin - boxH
        if (xMax < xMin || yBottom < yTop) return null

        val xs = ArrayList<Float>()
        var x = xMin
        while (x < xMax) {
            xs += x
            x += step
        }
        xs += xMax

        val candidates = ArrayList<PlotBox>()
        for (cx in xs) {
            candidates += PlotBox(cx, yTop, cx + boxW, yTop + boxH)
            candidates += PlotBox(cx, yBottom, cx + boxW, yBottom + boxH)
        }
        val free = candidates.filter { !hitsCurve(curve, it, clearance) && !hitsCursor(cursor, cursorRadius + clearance, it) }
        if (free.isEmpty()) return null
        return free.sortedWith(
            compareBy<PlotBox> { if (coversLine(it, cursor.x, clearance)) 1 else 0 }
                .thenByDescending { abs((it.left + it.right) / 2f - cursor.x) },
        ).first()
    }

    /** 曲線 (含線段) 是否與 [box] 外加 [clearance] 後的範圍相交. */
    fun hitsCurve(
        curve: List<PlotPoint>,
        box: PlotBox,
        clearance: Float,
    ): Boolean {
        val l = box.left - clearance
        val t = box.top - clearance
        val r = box.right + clearance
        val b = box.bottom + clearance
        if (curve.size == 1) return curve[0].x in l..r && curve[0].y in t..b
        for (i in 1 until curve.size) {
            if (segmentHitsRect(curve[i - 1], curve[i], l, t, r, b)) return true
        }
        return false
    }

    private fun hitsCursor(
        cursor: PlotPoint,
        radius: Float,
        box: PlotBox,
    ): Boolean {
        val nx = cursor.x.coerceIn(box.left, box.right)
        val ny = cursor.y.coerceIn(box.top, box.bottom)
        val dx = cursor.x - nx
        val dy = cursor.y - ny
        return dx * dx + dy * dy <= radius * radius
    }

    private fun coversLine(
        box: PlotBox,
        x: Float,
        clearance: Float,
    ): Boolean = x >= box.left - clearance && x <= box.right + clearance

    private fun segmentHitsRect(
        a: PlotPoint,
        b: PlotPoint,
        l: Float,
        t: Float,
        r: Float,
        bt: Float,
    ): Boolean {
        if (max(a.x, b.x) < l || min(a.x, b.x) > r || max(a.y, b.y) < t || min(a.y, b.y) > bt) return false
        val dx = (b.x - a.x).toDouble()
        val dy = (b.y - a.y).toDouble()
        var t0 = 0.0
        var t1 = 1.0
        val p = doubleArrayOf(-dx, dx, -dy, dy)
        val q = doubleArrayOf((a.x - l).toDouble(), (r - a.x).toDouble(), (a.y - t).toDouble(), (bt - a.y).toDouble())
        for (k in 0 until 4) {
            if (p[k] == 0.0) {
                if (q[k] < 0) return false
            } else {
                val u = q[k] / p[k]
                if (p[k] < 0) {
                    if (u > t1) return false
                    if (u > t0) t0 = u
                } else {
                    if (u < t0) return false
                    if (u < t1) t1 = u
                }
            }
        }
        return true
    }
}
