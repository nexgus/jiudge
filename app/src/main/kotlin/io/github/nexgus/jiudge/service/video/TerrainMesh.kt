package io.github.nexgus.jiudge.service.video

import java.nio.ByteBuffer
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 由高程的網格建成的 3D 網面 (PIS §5.12.3). 網格的點數不多時, 以雙三次內插加密為一半的間距.
 *
 * 頂點只含高度與法向量, 水平位置由頂點的編號得出. 網面分為小塊繪製, 各塊共用同一組索引, 使長的軌跡不需要大量的記憶體.
 */
internal class TerrainMesh(
    private val grid: TerrainGrid,
) {
    private val density = if (grid.columns.toLong() * grid.rows > MAX_REFINED_POINTS) 1 else 2
    val columns = (grid.columns - 1) * density + 1
    val rows = (grid.rows - 1) * density + 1
    val originX = grid.originX
    val originZ = grid.originZ
    val stepX = grid.stepX / density
    val stepZ = grid.stepZ / density

    /** 頂點的位元組數. */
    val vertexBytes: Int = columns * rows * VERTEX_BYTES

    /** 由西往東, 由北往南的各塊. [writeVertices] 之後才有高度的範圍. */
    val blocks: List<Block> =
        (0 until rows - 1 step BLOCK_SIDE).flatMap { row ->
            (0 until columns - 1 step BLOCK_SIDE).map { column ->
                Block(column, row, minOf(BLOCK_SIDE, columns - 1 - column), minOf(BLOCK_SIDE, rows - 1 - row))
            }
        }

    /** 自第 [column] 行, 第 [row] 列起, 寬 [width] 格, 高 [height] 格的一塊. */
    inner class Block(
        val column: Int,
        val row: Int,
        val width: Int,
        val height: Int,
    ) {
        internal var low = Float.POSITIVE_INFINITY
        internal var high = Float.NEGATIVE_INFINITY

        /** 第一個頂點在頂點資料中的位元組位置. */
        val vertexOffset: Int get() = (row * columns + column) * VERTEX_BYTES
        val originX: Double get() = this@TerrainMesh.originX + column * stepX
        val originZ: Double get() = this@TerrainMesh.originZ + row * stepZ

        /** 是否可能出現在以 [matrix] 投影的畫面內. 八個角落皆在畫面同一側的外面時為 false. */
        fun isVisible(matrix: FloatArray): Boolean {
            val outside = IntArray(5)
            for (corner in 0 until 8) {
                val x = (originX + if (corner and 1 == 0) 0.0 else width * stepX).toFloat()
                val y = if (corner and 2 == 0) low else high
                val z = (originZ + if (corner and 4 == 0) 0.0 else height * stepZ).toFloat()
                val sx = matrix[0] * x + matrix[4] * y + matrix[8] * z + matrix[12]
                val sy = matrix[1] * x + matrix[5] * y + matrix[9] * z + matrix[13]
                val w = matrix[3] * x + matrix[7] * y + matrix[11] * z + matrix[15]
                if (sx < -w) outside[0]++
                if (sx > w) outside[1]++
                if (sy < -w) outside[2]++
                if (sy > w) outside[3]++
                if (w <= 0) outside[4]++
            }
            return outside.none { it == 8 }
        }
    }

    /**
     * 依序寫入全部頂點. 每個頂點為放大後的高度 (Float) 與單位法向量的 x, z 分量 (正規化的 Short).
     *
     * 高程以整數公尺儲存, 直接計算法向量時平緩的坡面出現條紋, 因此法向量以平滑後的高程計算. 高度不平滑.
     */
    fun writeVertices(out: ByteBuffer) {
        val wide = RowSource(grid.rows, columns, HEIGHT_ROWS, ::widenRow)
        val heights = RowSource(rows, columns, HEIGHT_ROWS) { row, out -> refineRow(wide, row, out) }
        val smooth = blurred(blurred(heights, 2), 1)
        val line = ByteArray(columns * VERTEX_BYTES)
        val packed = ByteBuffer.wrap(line).order(out.order())
        for (row in 0 until rows) {
            val height = heights[row]
            val north = smooth[maxOf(0, row - 1)]
            val here = smooth[row]
            val south = smooth[minOf(rows - 1, row + 1)]
            packed.clear()
            for (column in 0 until columns) {
                val nx = -(here[minOf(columns - 1, column + 1)] - here[maxOf(0, column - 1)]) * HEIGHT_SCALE / (2 * stepX)
                val nz = -(south[column] - north[column]) * HEIGHT_SCALE / (2 * stepZ)
                val scale = Short.MAX_VALUE / sqrt(nx * nx + 1 + nz * nz)
                packed.putFloat((height[column] * HEIGHT_SCALE).toFloat())
                packed.putShort((nx * scale).roundToInt().toShort())
                packed.putShort((nz * scale).roundToInt().toShort())
            }
            out.put(line)
            widen(row, height)
        }
    }

    /** 把第 [row] 列的高度計入包含它的各塊. */
    private fun widen(
        row: Int,
        height: FloatArray,
    ) {
        val across = (columns - 2) / BLOCK_SIDE + 1
        val last = blocks.size / across - 1
        // 相鄰兩塊共用邊緣的一列.
        for (band in setOf(((row - 1) / BLOCK_SIDE).coerceIn(0, last), (row / BLOCK_SIDE).coerceIn(0, last))) {
            for (i in band * across until (band + 1) * across) {
                val block = blocks[i]
                for (column in block.column..block.column + block.width) {
                    val y = (height[column] * HEIGHT_SCALE).toFloat()
                    if (y < block.low) block.low = y
                    if (y > block.high) block.high = y
                }
            }
        }
    }

    /** 網格的第 [row] 列, 東西向已加密. */
    private fun widenRow(
        row: Int,
        out: FloatArray,
    ) {
        val start = row * grid.columns
        val last = grid.columns - 1
        for (i in out.indices) {
            val column = i / density
            out[i] =
                if (i % density == 0) {
                    grid.meters[start + column]
                } else {
                    CUBIC_INNER * (grid.meters[start + column] + grid.meters[start + column + 1]) -
                        CUBIC_OUTER * (grid.meters[start + maxOf(0, column - 1)] + grid.meters[start + minOf(last, column + 2)])
                }
        }
    }

    /** 加密後第 [row] 列的高程, 不低於 0. */
    private fun refineRow(
        wide: RowSource,
        row: Int,
        out: FloatArray,
    ) {
        val upper = row / density
        val from = wide[upper]
        if (row % density == 0) {
            for (i in out.indices) out[i] = maxOf(0f, from[i])
            return
        }
        val before = wide[maxOf(0, upper - 1)]
        val next = wide[upper + 1]
        val after = wide[minOf(grid.rows - 1, upper + 2)]
        for (i in out.indices) out[i] = maxOf(0f, CUBIC_INNER * (from[i] + next[i]) - CUBIC_OUTER * (before[i] + after[i]))
    }

    /** 每點取前後左右各 [radius] 點的平均. 範圍外取最近的邊緣. */
    private fun blurred(
        source: RowSource,
        radius: Int,
    ): RowSource {
        val share = 1f / (2 * radius + 1)
        val across =
            RowSource(rows, columns, 2 * radius + 1) { row, out ->
                val from = source[row]
                for (i in out.indices) {
                    var sum = 0f
                    for (k in i - radius..i + radius) sum += from[k.coerceIn(0, columns - 1)]
                    out[i] = sum * share
                }
            }
        return RowSource(rows, columns, HEIGHT_ROWS) { row, out ->
            out.fill(0f)
            for (k in row - radius..row + radius) {
                val from = across[k.coerceIn(0, rows - 1)]
                for (i in out.indices) out[i] += from[i]
            }
            for (i in out.indices) out[i] *= share
        }
    }

    /** 依需要計算各列, 只保留最近的 [kept] 列. 列須大致由北往南取用. */
    private class RowSource(
        rows: Int,
        columns: Int,
        private val kept: Int,
        private val compute: (row: Int, out: FloatArray) -> Unit,
    ) {
        private val stored = Array(minOf(kept, rows)) { FloatArray(columns) }
        private val numbers = IntArray(stored.size) { -1 }

        operator fun get(row: Int): FloatArray {
            val slot = row % stored.size
            if (numbers[slot] != row) {
                compute(row, stored[slot])
                numbers[slot] = row
            }
            return stored[slot]
        }
    }

    companion object {
        const val VERTEX_BYTES = 8

        /** 每塊每邊的格數. */
        const val BLOCK_SIDE = 128

        /** 網格的點數超過此值時不加密. */
        private const val MAX_REFINED_POINTS = 900_000L

        // 兩點正中央的三次內插的係數.
        private const val CUBIC_INNER = 0.5625f
        private const val CUBIC_OUTER = 0.0625f

        // 平滑前後各兩點, 且法向量取前後各一點, 兩者皆須仍保留.
        private const val HEIGHT_ROWS = 8

        /** 一塊寬 [width] 格, 高 [height] 格的索引. 各列的頂點數為 [columns]. 每格為兩個三角形. */
        fun indices(
            columns: Int,
            width: Int,
            height: Int,
        ): IntArray {
            val out = IntArray(indexCount(width, height))
            var i = 0
            for (row in 0 until height) {
                for (column in 0 until width) {
                    val a = row * columns + column
                    out[i++] = a
                    out[i++] = a + columns
                    out[i++] = a + 1
                    out[i++] = a + 1
                    out[i++] = a + columns
                    out[i++] = a + columns + 1
                }
            }
            return out
        }

        fun indexCount(
            width: Int,
            height: Int,
        ): Int = width * height * INDICES_PER_CELL

        private const val INDICES_PER_CELL = 6
    }
}
