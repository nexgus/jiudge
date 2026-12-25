package io.github.nexgus.jiudge.core.elevation

import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

/**
 * 依已安裝的高程資料查詢海拔 (PIS §5.2). 地圖資料清單改變後的第一次查詢改用新的檔案.
 *
 * 不可由多個執行緒同時使用, 各使用者各自建立一個 (PIS §7.4). 查詢會讀取檔案, 不可在主執行緒呼叫.
 */
class DemElevation {
    private sealed interface Cell

    private class Grid(
        val side: Int,
        private val data: ByteBuffer,
    ) : Cell {
        /** 由北往南第 [row] 列, 由西往東第 [column] 行的格點, 沒有資料時為 null. */
        fun at(
            row: Int,
            column: Int,
        ): Float? = data.getShort((row * side + column) * Short.SIZE_BYTES).takeIf { it != VOID }?.toFloat()

        /** 把由北往南第 [row] 列讀入 [into], 沒有資料的格點為 [VOID]. */
        fun read(
            row: Int,
            into: ShortArray,
        ) {
            val shorts = data.asShortBuffer()
            shorts.position(row * side)
            shorts.get(into, 0, side)
        }
    }

    /** 批次查詢時, [grid] 中上下相鄰的兩列. */
    private class RowPair(
        private val grid: Grid,
    ) {
        private var loaded = NOT_LOADED
        private var upper = ShortArray(grid.side)
        private var lower = ShortArray(grid.side)

        fun load(row: Int) {
            if (row == loaded) return
            if (loaded != NOT_LOADED && row == loaded + 1) {
                upper = lower.also { lower = upper }
            } else {
                grid.read(row, upper)
            }
            grid.read(row + 1, lower)
            loaded = row
        }

        /** 第 [column] 行與下一行之間比例 [dx], 兩列之間比例 [dy] 處的海拔. 四個格點皆沒有資料時為 0. */
        fun interpolate(
            column: Int,
            dx: Double,
            dy: Double,
        ): Float {
            var a = upper[column]
            var b = upper[column + 1]
            var c = lower[column]
            var d = lower[column + 1]
            if (a == VOID || b == VOID || c == VOID || d == VOID) {
                val substitute = nearestValid(a, b, c, d, dx, dy) ?: return 0f
                if (a == VOID) a = substitute
                if (b == VOID) b = substitute
                if (c == VOID) c = substitute
                if (d == VOID) d = substitute
            }
            return ((a * (1 - dx) + b * dx) * (1 - dy) + (c * (1 - dx) + d * dx) * dy).toFloat()
        }

        private fun nearestValid(
            a: Short,
            b: Short,
            c: Short,
            d: Short,
            dx: Double,
            dy: Double,
        ): Short? {
            val east = 1 - dx
            val south = 1 - dy
            return listOf(
                a to dx * dx + dy * dy,
                b to east * east + dy * dy,
                c to dx * dx + south * south,
                d to east * east + south * south,
            ).filter { it.first != VOID }.minByOrNull { it.second }?.first
        }
    }

    private data object Missing : Cell

    private data object Broken : Cell

    // 依使用的先後排列, 最久未使用者在前.
    private val cells =
        object : LinkedHashMap<String, Cell>(MAX_OPEN, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: Map.Entry<String, Cell>): Boolean = size > MAX_OPEN
        }

    private var generation: Int? = null
    private var files: Map<String, File> = emptyMap()

    fun elevationAt(
        lat: Double,
        lon: Double,
    ): Elevation {
        reopenIfChanged()
        val south = floor(lat).toInt()
        val west = floor(lon).toInt()
        val name = cellName(south, west)
        return when (val cell = cells.getOrPut(name) { open(name) }) {
            is Grid -> interpolate(cell, lat - south, lon - west)
            Missing -> Elevation.OutOfCoverage
            Broken -> Elevation.Unreadable
        }
    }

    /**
     * 查詢規則網格上的海拔, 寫入 [out], 結果與逐點呼叫 [elevationAt] 相同, 涵蓋範圍外為 0.
     *
     * [latitudes] 為各列的緯度, [longitudes] 為各行的經度. 網格上任何一點的高程資料無法讀取時為 false.
     */
    internal fun readGrid(
        latitudes: DoubleArray,
        longitudes: DoubleArray,
        out: FloatArray,
    ): Boolean {
        reopenIfChanged()
        val rows = HashMap<Grid, RowPair>()
        val wests = IntArray(longitudes.size) { floor(longitudes[it]).toInt() }
        for (i in latitudes.indices) {
            val south = floor(latitudes[i]).toInt()
            var from = 0
            while (from < longitudes.size) {
                val west = wests[from]
                var to = from + 1
                while (to < longitudes.size && wests[to] == west) to++
                val name = cellName(south, west)
                val start = i * longitudes.size
                when (val cell = cells.getOrPut(name) { open(name) }) {
                    is Grid -> {
                        val last = cell.side - 1
                        val y = (1 - (latitudes[i] - south)) * last
                        val row = floor(y).toInt().coerceAtMost(last - 1)
                        val pair = rows.getOrPut(cell) { RowPair(cell) }
                        pair.load(row)
                        for (k in from until to) {
                            val x = (longitudes[k] - west) * last
                            val column = floor(x).toInt().coerceAtMost(last - 1)
                            out[start + k] = pair.interpolate(column, x - column, y - row)
                        }
                    }
                    Missing -> out.fill(0f, start + from, start + to)
                    Broken -> return false
                }
                from = to
            }
        }
        return true
    }

    private fun reopenIfChanged() {
        val current = MapDataManifest.generation.value
        if (current == generation) return
        generation = current
        cells.clear()
        val item = MapDataManifest.current()?.item(MapDataManifest.DEM)
        files =
            item
                ?.files
                .orEmpty()
                .map { File(AppPaths.resolve(item!!.dir), it.path) }
                .associateBy { it.name.uppercase(Locale.ROOT) }
    }

    private fun open(name: String): Cell {
        // 清單列有而檔案不存在時, 大小為 0, 屬於無法讀取.
        val file = files[name] ?: return Missing
        val side = SIDES.firstOrNull { file.length() == it.toLong() * it * Short.SIZE_BYTES } ?: return Broken
        return try {
            // 映射在關閉檔案後仍有效, 並於不再使用時由系統釋放.
            RandomAccessFile(file, "r").use { Grid(side, it.channel.map(FileChannel.MapMode.READ_ONLY, 0, file.length())) }
        } catch (_: IOException) {
            Broken
        }
    }

    /** [north] 與 [east] 為查詢點在方格內距南緣與西緣的比例. */
    private fun interpolate(
        grid: Grid,
        north: Double,
        east: Double,
    ): Elevation {
        val y = (1 - north) * (grid.side - 1)
        val x = east * (grid.side - 1)
        // 查詢點在方格的南緣時, 其下已沒有格點.
        val row = floor(y).toInt().coerceAtMost(grid.side - 2)
        val column = floor(x).toInt().coerceAtMost(grid.side - 2)
        val dy = y - row
        val dx = x - column
        val corners =
            listOf(
                Corner(grid.at(row, column), dx, dy),
                Corner(grid.at(row, column + 1), 1 - dx, dy),
                Corner(grid.at(row + 1, column), dx, 1 - dy),
                Corner(grid.at(row + 1, column + 1), 1 - dx, 1 - dy),
            )
        val substitute = corners.filter { it.meters != null }.minByOrNull { it.dx * it.dx + it.dy * it.dy }?.meters
        substitute ?: return Elevation.OutOfCoverage
        return Elevation.Value(
            corners.sumOf { (it.meters ?: substitute) * (1 - it.dx) * (1 - it.dy) }.toFloat(),
        )
    }

    /** 一個格點的海拔, 與它距查詢點的格數. */
    private class Corner(
        val meters: Float?,
        val dx: Double,
        val dy: Double,
    )

    private companion object {
        const val MAX_OPEN = 8
        const val LOAD_FACTOR = 0.75f
        const val VOID: Short = -32768
        const val NOT_LOADED = -1
        val SIDES = listOf(3601, 1201)

        /** 以西南角命名的檔名, 例如 N24E121.HGT. */
        fun cellName(
            south: Int,
            west: Int,
        ): String =
            String.format(
                Locale.ROOT,
                "%s%02d%s%03d.HGT",
                if (south >= 0) "N" else "S",
                abs(south),
                if (west >= 0) "E" else "W",
                abs(west),
            )
    }
}
