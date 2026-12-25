package io.github.nexgus.jiudge.service.video

import kotlin.math.floor

/**
 * 高程的網格, 單位為公尺, 未放大. 第一列在北, 第一行在西. 範圍外取最近的邊緣.
 *
 * @param originX 第一行的平面座標.
 * @param originZ 第一列的平面座標.
 */
internal class TerrainGrid(
    val columns: Int,
    val rows: Int,
    val originX: Double,
    val originZ: Double,
    val stepX: Double,
    val stepZ: Double,
    val meters: FloatArray,
) {
    init {
        require(columns >= 2 && rows >= 2 && meters.size == columns * rows) { "grid size mismatch" }
    }

    private fun at(
        column: Int,
        row: Int,
    ): Double = meters[row.coerceIn(0, rows - 1) * columns + column.coerceIn(0, columns - 1)].toDouble()

    /** 第 [row] 列上, 第 [column] 行之後比例 [t] 處的三次內插. */
    fun alongRow(
        column: Int,
        row: Int,
        t: Double,
    ): Double = cubic(at(column - 1, row), at(column, row), at(column + 1, row), at(column + 2, row), t)

    /** 雙三次內插的海拔, 不低於 0. */
    fun height(
        x: Double,
        z: Double,
    ): Double {
        val fx = (x - originX) / stepX
        val fz = (z - originZ) / stepZ
        val column = floor(fx).toInt()
        val row = floor(fz).toInt()
        val t = fx - column
        val value =
            cubic(
                alongRow(column, row - 1, t),
                alongRow(column, row, t),
                alongRow(column, row + 1, t),
                alongRow(column, row + 2, t),
                fz - row,
            )
        return maxOf(0.0, value)
    }

    /** 雙線性內插的海拔, 計算較 [height] 快. */
    fun coarseHeight(
        x: Double,
        z: Double,
    ): Double {
        val fx = (x - originX) / stepX
        val fz = (z - originZ) / stepZ
        val column = floor(fx).toInt()
        val row = floor(fz).toInt()
        val u = fx - column
        val v = fz - row
        if (column < 0 || row < 0 || column >= columns - 1 || row >= rows - 1) {
            val north = at(column, row) * (1 - u) + at(column + 1, row) * u
            val south = at(column, row + 1) * (1 - u) + at(column + 1, row + 1) * u
            return north * (1 - v) + south * v
        }
        val i = row * columns + column
        return (meters[i] * (1 - u) + meters[i + 1] * u) * (1 - v) + (meters[i + columns] * (1 - u) + meters[i + columns + 1] * u) * v
    }

    /** 由 [eye] 看 [p] 上方 [lift] 公尺處, 視線是否被地形遮住. */
    fun hides(
        eye: Vec3,
        p: Vec3,
        lift: Double,
    ): Boolean {
        val from = p.copy(y = p.y + lift)
        return SIGHT_STEPS.any { t ->
            val q = lerp(from, eye, t)
            height(q.x, q.z) * HEIGHT_SCALE > q.y
        }
    }

    companion object {
        /** 視線的檢查點, 接近 p 的一端較密. */
        private val SIGHT_STEPS = List(47) { Math.pow((it + 1) / 48.0, 1.5) }

        /** 四個等距的值 [a], [b], [c], [d] 中, [b] 與 [c] 之間比例 [t] 處的三次內插. */
        fun cubic(
            a: Double,
            b: Double,
            c: Double,
            d: Double,
            t: Double,
        ): Double = b + 0.5 * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)))
    }
}
