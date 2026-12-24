package io.github.nexgus.jiudge.core.map

import org.mapsforge.map.layer.hills.DemFile
import org.mapsforge.map.layer.hills.HgtFileInfo
import org.mapsforge.map.layer.hills.SimpleShadingAlgorithm
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.stream.IntStream

/**
 * 以多個處理器核心計算地形陰影, 結果與 [SimpleShadingAlgorithm] 逐位元組相同 (PIS §5.10).
 * mapsforge 的實作以一個執行緒處理整個高程檔, 開啟地圖時全部的圖磚都在等待它.
 */
internal class ParallelShading : SimpleShadingAlgorithm() {
    /** 高度差減去 [REACH] 對應的明暗. 超出範圍者與兩端相同. */
    private val shades: ByteArray by lazy {
        if (lookup == null) fillLookup()
        ByteArray(2 * REACH + 1) { exaggerate(lookup, it - REACH) }
    }

    override fun convert(
        stream: InputStream,
        outLen: Int,
        rowLen: Int,
        padding: Int,
        zoom: Int,
        latPx: Double,
        lonPx: Double,
        info: HgtFileInfo,
    ): ByteArray =
        try {
            shade(info.file, outLen, rowLen, padding)
        } catch (_: IOException) {
            // 檔案不完整時, 能讀取的部分仍依 mapsforge 的方式處理.
            super.convert(stream, outLen, rowLen, padding, zoom, latPx, lonPx, info)
        }

    private fun shade(
        file: DemFile,
        outLen: Int,
        rowLen: Int,
        padding: Int,
    ): ByteArray {
        val width = outLen + 2 * padding
        val out = ByteArray(width * width)
        val tops = topRows(file, outLen, rowLen)
        inParallel { part ->
            var above = tops[part]
            var row = ShortArray(rowLen)
            file.forEachRow(rowsOf(part, outLen), row) { y ->
                row.fillVoidsFrom(above)
                shadeRow(above, row, out, (y + padding) * width + padding)
                above = row.also { row = above }
                row
            }
        }
        return out
    }

    private fun shadeRow(
        above: ShortArray,
        row: ShortArray,
        out: ByteArray,
        start: Int,
    ) {
        val shades = shades
        var northWest = above[0].toInt()
        var southWest = row[0].toInt()
        for (x in 1 until row.size) {
            val northEast = above[x].toInt()
            val southEast = row[x].toInt()
            val southward = northEast - southEast + northWest - southWest
            val eastward = northWest - northEast + southWest - southEast
            val sum = shades[southward.coerceIn(-REACH, REACH) + REACH] + shades[eastward.coerceIn(-REACH, REACH) + REACH]
            out[start + x - 1] = (if (sum > 0) 2 * sum else -sum).coerceAtMost(255).toByte()
            northWest = northEast
            southWest = southEast
        }
    }

    /** 每一段第一列之上的那一列. 缺值已補上, 因此各段不須等待前一段. */
    private fun topRows(
        file: DemFile,
        outLen: Int,
        rowLen: Int,
    ): List<ShortArray> {
        val tops = List(PARTS) { ShortArray(rowLen) { VOID } }
        file.forEachRow(-1..-1, tops[0]) { tops[0] }
        var west: Short = 0
        for (x in 0 until rowLen) if (tops[0][x] == VOID) tops[0][x] = west else west = tops[0][x]
        inParallel { part ->
            if (part == 0) return@inParallel
            val row = ShortArray(rowLen)
            val top = tops[part]
            file.forEachRow(rowsOf(part - 1, outLen), row) {
                for (x in 0 until rowLen) if (row[x] != VOID) top[x] = row[x]
                row
            }
        }
        for (part in 1 until PARTS) tops[part].fillVoidsFrom(tops[part - 1])
        return tops
    }

    private fun ShortArray.fillVoidsFrom(above: ShortArray) {
        for (x in indices) if (this[x] == VOID) this[x] = above[x]
    }

    private fun rowsOf(
        part: Int,
        outLen: Int,
    ): IntRange = outLen * part / PARTS until outLen * (part + 1) / PARTS

    /** 依序讀取 [rows], 檔案的第一列為 -1. 每讀完一列呼叫 [onRow], 其傳回值為下一列寫入的陣列. */
    private inline fun DemFile.forEachRow(
        rows: IntRange,
        first: ShortArray,
        onRow: (Int) -> ShortArray,
    ) {
        if (rows.isEmpty()) return
        val bytes = ByteArray(first.size * Short.SIZE_BYTES)
        var row = first
        asRawStream().use { input ->
            input.skipFully((rows.first + 1L) * bytes.size)
            for (y in rows) {
                input.readFully(bytes)
                ByteBuffer.wrap(bytes).asShortBuffer().get(row)
                row = onRow(y)
            }
        }
    }

    private fun InputStream.skipFully(count: Long) {
        var left = count
        while (left > 0) {
            val skipped = skip(left)
            if (skipped <= 0) throw EOFException()
            left -= skipped
        }
    }

    private fun InputStream.readFully(bytes: ByteArray) {
        var count = 0
        while (count < bytes.size) {
            val read = read(bytes, count, bytes.size - count)
            if (read < 0) throw EOFException()
            count += read
        }
    }

    private fun inParallel(block: (Int) -> Unit) = IntStream.range(0, PARTS).parallel().forEach(block)

    private companion object {
        const val PARTS = 16

        /** mapsforge 的對照表不超過此高度差, 單位為公尺. */
        const val REACH = 1024

        /** 高程資料中沒有海拔的點. */
        const val VOID = Short.MIN_VALUE
    }
}
