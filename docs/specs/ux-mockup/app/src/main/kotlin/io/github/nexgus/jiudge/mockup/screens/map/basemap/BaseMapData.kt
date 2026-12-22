package io.github.nexgus.jiudge.mockup.screens.map.basemap

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import io.github.nexgus.jiudge.mockup.data.AreaMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 一組等高線: 以 [GRID_M] 公尺的格網算出, 依海拔與空間分桶存放線段 (地圖公尺, 每段 4 個數).
 * [segments] 的索引為 [levelIndex] 與 [bucket].
 */
internal class ContourSet(
    val gridM: Double,
    val minLevel: Int,
    val levelCount: Int,
    private val segments: Array<Array<FloatArray?>>,
) {
    fun levelIndex(level: Int): Int = (level - minLevel) / CONTOUR_STEP_M

    fun segmentsOf(
        levelIdx: Int,
        bucket: Int,
    ): FloatArray? = segments[levelIdx][bucket]

    companion object {
        /** 空間分桶的邊長 (公尺). */
        const val BUCKET_M = 500.0
        val BUCKETS_PER_SIDE = ceil((AreaMap.COVER_MAX_M - AreaMap.COVER_MIN_M) / BUCKET_M).toInt()

        /** 地圖座標的單一軸 [v] 所在的分桶行 (或列), 超出涵蓋範圍者歸入最近的一行. */
        fun bucketAxis(v: Double): Int = floor((v - AreaMap.COVER_MIN_M) / BUCKET_M).toInt().coerceIn(0, BUCKETS_PER_SIDE - 1)

        fun bucketOf(
            x: Double,
            y: Double,
        ): Int = bucketAxis(y) * BUCKETS_PER_SIDE + bucketAxis(x)
    }
}

/** 計曲線海拔標註的位置: 沿山頭的放射線與計曲線的交點, [angleDeg] 為等高線在地圖上的走向 (由東起逆時針). */
internal class ContourLabel(
    val x: Double,
    val y: Double,
    val level: Int,
    val angleDeg: Float,
)

/** 等高線的海拔間隔 (公尺); 主曲線依縮放取其倍數. */
internal const val CONTOUR_STEP_M = 10

/**
 * 底圖資料: 分層底色加地形陰影的點陣圖, 兩組等高線與計曲線標註的位置.
 * 以行程層級的快取保存, 只計算一次; 畫面重建 (轉向, 切換情境) 時不重算.
 */
internal class BaseMapData(
    /** 點陣圖涵蓋整個涵蓋範圍, 第 0 列為北緣 (y = [AreaMap.COVER_MAX_M]), 第 0 行為西緣 (x = [AreaMap.COVER_MIN_M]), 每像素 [SHADE_CELL_M] 公尺, 像素中心對齊格點. */
    val shade: Bitmap,
    /** 放大時使用的細等高線. */
    val fineContours: ContourSet,
    /** 縮小時使用的粗等高線. */
    val coarseContours: ContourSet,
    val contourLabels: List<ContourLabel>,
) {
    companion object {
        /** 格點間距: 涵蓋範圍 12 km 見方共 2001 x 2001 格, 點陣圖約 16 MB; 與水域點陣圖的像素相同. */
        const val SHADE_CELL_M = 6.0
        private const val FINE_GRID_STRIDE = 2
        private const val COARSE_GRID_STRIDE = 5

        /** 地形陰影的垂直誇張倍數. */
        private const val Z_FACTOR = 1.2

        @Volatile
        private var cached: BaseMapData? = null
        private val mutex = Mutex()

        fun cachedOrNull(): BaseMapData? = cached

        /** 在背景執行緒計算 (第一次) 或直接取得快取. */
        suspend fun load(): BaseMapData =
            cached ?: mutex.withLock {
                cached ?: withContext(Dispatchers.Default) { compute() }.also { cached = it }
            }

        private suspend fun compute(): BaseMapData {
            val n = ((AreaMap.COVER_MAX_M - AreaMap.COVER_MIN_M) / SHADE_CELL_M).roundToInt() + 1
            // 格網的海拔, 列索引 0 為南緣 (y = 涵蓋範圍下界), 行索引 0 為西緣.
            val ele = FloatArray(n * n)
            coroutineScope {
                val chunk = 64
                (0 until n step chunk)
                    .map { start ->
                        async {
                            for (j in start until minOf(n, start + chunk)) {
                                val y = AreaMap.COVER_MIN_M + j * SHADE_CELL_M
                                for (i in 0 until n) {
                                    ele[j * n + i] = (AreaMap.elevation(AreaMap.COVER_MIN_M + i * SHADE_CELL_M, y) ?: 0.0).toFloat()
                                }
                            }
                        }
                    }.awaitAll()
            }
            val shade = shadeBitmap(ele, n, waterPixels(n))
            val fine = contours(ele, n, FINE_GRID_STRIDE)
            val coarse = contours(ele, n, COARSE_GRID_STRIDE)
            return BaseMapData(shade, fine, coarse, contourLabels())
        }

        /** 水域點陣圖的像素, 第 0 列為北緣; 亮度為水所佔的比例. */
        private fun waterPixels(n: Int): IntArray {
            val mask = AreaMap.openWaterMask().use { BitmapFactory.decodeStream(it) }
            check(mask.width == n && mask.height == n) { "水域點陣圖的大小與格網不同" }
            return IntArray(n * n).also { mask.getPixels(it, 0, n, 0, 0, n, n) }
        }

        /** 分層底色乘上地形陰影; 水域為單一底色. 光源在西北 (方位角 315 度, 仰角 45 度). */
        private fun shadeBitmap(
            ele: FloatArray,
            n: Int,
            water: IntArray,
        ): Bitmap {
            val pixels = IntArray(n * n)
            val lx = -0.5
            val ly = 0.5
            val lz = sqrt(0.5)
            val tints = BaseMapPalette.tints.map { it.toArgbInt() }
            val waterColor = BaseMapPalette.water.toArgbInt()
            for (j in 0 until n) {
                val jm = (j - 1).coerceAtLeast(0)
                val jp = (j + 1).coerceAtMost(n - 1)
                for (i in 0 until n) {
                    val at = (n - 1 - j) * n + i
                    val wet = (water[at] and 0xFF) / 255.0
                    if (wet == 1.0) {
                        pixels[at] = waterColor
                        continue
                    }
                    val im = (i - 1).coerceAtLeast(0)
                    val ip = (i + 1).coerceAtMost(n - 1)
                    val dzdx = (ele[j * n + ip] - ele[j * n + im]) / ((ip - im) * SHADE_CELL_M) * Z_FACTOR
                    val dzdy = (ele[jp * n + i] - ele[jm * n + i]) / ((jp - jm) * SHADE_CELL_M) * Z_FACTOR
                    val len = sqrt(dzdx * dzdx + dzdy * dzdy + 1.0)
                    val s = (-dzdx * lx - dzdy * ly + lz) / len
                    val f = (1.0 + 0.5 * (s / lz - 1.0)).coerceIn(0.76, 1.06)
                    val e = ele[j * n + i]
                    val band =
                        floor((e - BaseMapPalette.TINT_BASE_M) / BaseMapPalette.TINT_STEP_M)
                            .toInt()
                            .coerceIn(0, tints.size - 1)
                    val c = tints[band]

                    // 岸線上的像素依水所佔的比例混合陸地與水的顏色.
                    fun channel(shift: Int): Int {
                        val land = ((c shr shift) and 0xFF) * f
                        return (land + (((waterColor shr shift) and 0xFF) - land) * wet).roundToInt().coerceIn(0, 255)
                    }
                    val r = channel(16)
                    val g = channel(8)
                    val b = channel(0)
                    // 點陣圖的第 0 列為北緣, 因此列索引翻轉.
                    pixels[at] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            return Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888)
        }

        /** 以 marching squares 在每 [stride] 個格點的格網上算出各海拔的等高線線段. */
        private fun contours(
            ele: FloatArray,
            n: Int,
            stride: Int,
        ): ContourSet {
            val m = (n - 1) / stride + 1
            val step = SHADE_CELL_M * stride
            val z = FloatArray(m * m)
            for (j in 0 until m) for (i in 0 until m) z[j * m + i] = ele[(j * stride) * n + i * stride]
            var lo = Float.MAX_VALUE
            var hi = -Float.MAX_VALUE
            for (v in z) {
                if (v < lo) lo = v
                if (v > hi) hi = v
            }
            val minLevel = (ceil(lo / CONTOUR_STEP_M) * CONTOUR_STEP_M).toInt()
            val maxLevel = (floor(hi / CONTOUR_STEP_M) * CONTOUR_STEP_M).toInt()
            val levelCount = (maxLevel - minLevel) / CONTOUR_STEP_M + 1
            val buckets = ContourSet.BUCKETS_PER_SIDE * ContourSet.BUCKETS_PER_SIDE
            val acc = Array(levelCount) { arrayOfNulls<FloatList>(buckets) }

            fun add(
                li: Int,
                x1: Double,
                y1: Double,
                x2: Double,
                y2: Double,
            ) {
                val b = ContourSet.bucketOf((x1 + x2) / 2, (y1 + y2) / 2)
                val list = acc[li][b] ?: FloatList().also { acc[li][b] = it }
                list.add(x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat())
            }

            val scratch = DoubleArray(8)
            for (j in 0 until m - 1) {
                for (i in 0 until m - 1) {
                    val z00 = z[j * m + i]
                    val z10 = z[j * m + i + 1]
                    val z11 = z[(j + 1) * m + i + 1]
                    val z01 = z[(j + 1) * m + i]
                    val cMin = minOf(minOf(z00, z10), minOf(z11, z01))
                    val cMax = maxOf(maxOf(z00, z10), maxOf(z11, z01))
                    var level = (ceil(cMin / CONTOUR_STEP_M) * CONTOUR_STEP_M).toInt()
                    val x0 = AreaMap.COVER_MIN_M + i * step
                    val y0 = AreaMap.COVER_MIN_M + j * step
                    while (level <= cMax) {
                        if (level >= minLevel && level <= maxLevel) {
                            val count = cellSegments(z00, z10, z11, z01, level.toFloat(), x0, y0, step, scratch)
                            val li = (level - minLevel) / CONTOUR_STEP_M
                            for (k in 0 until count) {
                                add(li, scratch[k * 4], scratch[k * 4 + 1], scratch[k * 4 + 2], scratch[k * 4 + 3])
                            }
                        }
                        level += CONTOUR_STEP_M
                    }
                }
            }
            val segments = Array(levelCount) { li -> Array(buckets) { b -> acc[li][b]?.toArray() } }
            return ContourSet(step, minLevel, levelCount, segments)
        }

        private fun frac(
            a: Float,
            b: Float,
            level: Float,
        ): Double = if (a == b) 0.5 else ((level - a) / (b - a)).toDouble()

        /**
         * 一個格子內 [level] 的線段, 寫入 [out] (每段 4 個數), 回傳段數.
         * 角點依 (左下, 右下, 右上, 左上) 排列; 鞍點以格子中心的平均值判斷連接方式.
         */
        private fun cellSegments(
            z00: Float,
            z10: Float,
            z11: Float,
            z01: Float,
            level: Float,
            x0: Double,
            y0: Double,
            step: Double,
            out: DoubleArray,
        ): Int {
            val code =
                (if (z00 >= level) 1 else 0) or (if (z10 >= level) 2 else 0) or
                    (if (z11 >= level) 4 else 0) or (if (z01 >= level) 8 else 0)
            if (code == 0 || code == 15) return 0
            // 四條邊上的交點: 下 (00-10), 右 (10-11), 上 (01-11), 左 (00-01).
            val bx = x0 + frac(z00, z10, level) * step
            val by = y0
            val rx = x0 + step
            val ry = y0 + frac(z10, z11, level) * step
            val tx = x0 + frac(z01, z11, level) * step
            val ty = y0 + step
            val lx = x0
            val ly = y0 + frac(z00, z01, level) * step
            var count = 0

            fun emit(
                ax: Double,
                ay: Double,
                cx: Double,
                cy: Double,
            ) {
                out[count * 4] = ax
                out[count * 4 + 1] = ay
                out[count * 4 + 2] = cx
                out[count * 4 + 3] = cy
                count++
            }
            when (code) {
                1, 14 -> emit(lx, ly, bx, by)
                2, 13 -> emit(bx, by, rx, ry)
                3, 12 -> emit(lx, ly, rx, ry)
                4, 11 -> emit(rx, ry, tx, ty)
                6, 9 -> emit(bx, by, tx, ty)
                7, 8 -> emit(lx, ly, tx, ty)
                5, 10 -> {
                    val center = (z00 + z10 + z11 + z01) / 4f >= level
                    val diagonalHigh = (code == 5) == center
                    if (diagonalHigh) {
                        emit(lx, ly, tx, ty)
                        emit(bx, by, rx, ry)
                    } else {
                        emit(lx, ly, bx, by)
                        emit(rx, ry, tx, ty)
                    }
                }
            }
            return count
        }

        /** 沿各山頭往東南與西北的放射線, 找出每 50 m 計曲線的交點作為標註位置. */
        private fun contourLabels(): List<ContourLabel> {
            val out = ArrayList<ContourLabel>()
            val rays = listOf(140.0, 320.0)
            for (peak in AreaMap.peaks) {
                for (bearing in rays) {
                    val rad = Math.toRadians(bearing)
                    val dx = sin(rad)
                    val dy = cos(rad)
                    var prev = AreaMap.elevation(peak.at) ?: continue
                    var r = 20.0
                    while (r < 1500.0) {
                        val x = peak.at.x + dx * r
                        val y = peak.at.y + dy * r
                        val e = AreaMap.elevation(x, y) ?: break
                        val crossed = floor(prev / 50.0) != floor(e / 50.0)
                        if (crossed) {
                            val level = (maxOf(floor(prev / 50.0), floor(e / 50.0)) * 50).toInt()
                            val g = gradient(x, y)
                            // 等高線的走向垂直於梯度.
                            val angle = Math.toDegrees(atan2(g.second, g.first)) + 90.0
                            out += ContourLabel(x, y, level, angle.toFloat())
                        }
                        prev = e
                        r += 10.0
                    }
                }
            }
            return out
        }

        private fun gradient(
            x: Double,
            y: Double,
        ): Pair<Double, Double> {
            val h = 5.0
            val ex = (AreaMap.elevation(x + h, y) ?: 0.0) - (AreaMap.elevation(x - h, y) ?: 0.0)
            val ey = (AreaMap.elevation(x, y + h) ?: 0.0) - (AreaMap.elevation(x, y - h) ?: 0.0)
            val len = hypot(ex, ey).coerceAtLeast(1e-9)
            return ex / len to ey / len
        }
    }
}

/** 可增長的 float 陣列, 避免以 List<Float> 裝箱. */
internal class FloatList(
    initial: Int = 64,
) {
    private var data = FloatArray(initial)
    var size = 0
        private set

    fun add(
        a: Float,
        b: Float,
        c: Float,
        d: Float,
    ) {
        ensure(size + 4)
        data[size] = a
        data[size + 1] = b
        data[size + 2] = c
        data[size + 3] = d
        size += 4
    }

    fun clear() {
        size = 0
    }

    /** 把 [src] 的前 [count] 個數接在尾端. */
    fun addAll(
        src: FloatArray,
        count: Int = src.size,
    ) {
        ensure(size + count)
        System.arraycopy(src, 0, data, size, count)
        size += count
    }

    val array: FloatArray get() = data

    fun toArray(): FloatArray = data.copyOf(size)

    private fun ensure(cap: Int) {
        if (cap > data.size) data = data.copyOf(maxOf(cap, data.size * 2))
    }
}

private fun androidx.compose.ui.graphics.Color.toArgbInt(): Int {
    val r = (red * 255).roundToInt()
    val g = (green * 255).roundToInt()
    val b = (blue * 255).roundToInt()
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}
