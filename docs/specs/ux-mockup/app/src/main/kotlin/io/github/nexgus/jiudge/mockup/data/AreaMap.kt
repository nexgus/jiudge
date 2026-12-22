package io.github.nexgus.jiudge.mockup.data

import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.floor

/** 地圖上線狀地物的種類, 依魯地圖 (RudyMap) 樣式的分類. */
enum class LineKind {
    TRAIL,

    /** 艱難路線 (PES §5.1): 路跡不明顯, 沒有路跡, 或難度為高難度高山健行. 路線計算不經過. */
    TRAIL_HARD,
    STEPS,
    CYCLEWAY,

    /** 未鋪面的產業道路, 以及鋪面的和碎石的. */
    TRACK,
    TRACK_GRAVEL,
    TRACK_PAVED,

    /** 出入道路與巷弄. */
    ROAD_SERVICE,

    /** 一般道路與住宅區道路. */
    ROAD_LOCAL,

    /** 鄉道. */
    ROAD_TERTIARY,

    /** 縣道. */
    ROAD_SECONDARY,

    /** 省道. */
    ROAD_PRIMARY,

    /** 快速公路. */
    ROAD_TRUNK,
    RAILWAY,
    RIVER,
    STREAM,
    ;

    val isTrail: Boolean get() = this == TRAIL || this == TRAIL_HARD || this == STEPS
    val isWater: Boolean get() = this == RIVER || this == STREAM
    val isRoad: Boolean get() = !isTrail && !isWater && this != RAILWAY
}

/**
 * 地圖上的一條線狀地物. [name] 為空字串時沒有名稱.
 * [hikingRoute] 為登錄成健行路線的路段, [routeRef] 為該路線的編號或名稱, 沒有時為空字串.
 */
class MapLine(
    val name: String,
    val hikingRoute: Boolean,
    val routeRef: String,
    val kind: LineKind,
    val points: List<MapPoint>,
) {
    val minX = points.minOf { it.x }
    val maxX = points.maxOf { it.x }
    val minY = points.minOf { it.y }
    val maxY = points.maxOf { it.y }
    val lengthM: Double = (1 until points.size).sumOf { points[it - 1].distanceTo(points[it]) }

    /** 外接矩形與 [p] 四周 [r] 公尺的範圍是否相交. */
    fun near(
        p: MapPoint,
        r: Double,
    ): Boolean = p.x >= minX - r && p.x <= maxX + r && p.y >= minY - r && p.y <= maxY + r
}

/** 地圖上的具名山頭. */
data class Peak(
    val name: String,
    val at: MapPoint,
    val ele: Int,
)

/** 聚落. [major] 為村里或行政區的名稱, 其餘為小地名. */
data class Settlement(
    val name: String,
    val at: MapPoint,
    val major: Boolean,
)

/** 真實的錄製軌跡: 位置與各點的時刻 (epoch 毫秒). */
class RealTrack(
    val points: List<MapPoint>,
    val times: List<Long>,
)

/**
 * 空殼的地圖: 新北市瑞芳, 雙溪與貢寮交界 12 km 見方的真實地圖資料, 以公尺為單位的平面座標, x 向東, y 向北.
 * 座標為 TWD97 二度分帶減去 [ORIGIN_E] 與 [ORIGIN_N].
 *
 * 資料檔在 resources/realmap, 由 tools 目錄的程式自魯地圖的地圖檔與高程檔產生; 來源與授權見 map.txt 開頭.
 * 第一次使用時同步讀取, 不需要 Context.
 */
object AreaMap {
    const val ORIGIN_E = 334_800.0
    const val ORIGIN_N = 2_773_900.0

    /** 涵蓋範圍的下界 (公尺, x 與 y 共用). 範圍外模擬高程資料涵蓋範圍外 (PES §3.1), 地圖顯示空白. */
    const val COVER_MIN_M = -3000.0

    /** 涵蓋範圍的上界 (公尺, x 與 y 共用), 說明同 [COVER_MIN_M]. */
    const val COVER_MAX_M = 9000.0

    private const val DEM_CELL_M = 30.0
    private const val DEM_N = 401
    private const val DISTRICT_CELL_M = 60.0

    private fun open(name: String): InputStream =
        requireNotNull(AreaMap::class.java.classLoader?.getResourceAsStream("realmap/$name")) { "缺少資料檔 $name" }

    /** 海與水域的點陣圖 (PNG), 6 m 一個像素, 第 0 列為北緣, 亮度為水所佔的比例. */
    fun openWaterMask(): InputStream = open("water.png")

    /** 範例照片 (JPEG). */
    fun openPhoto(name: String): InputStream = open("photos/$name")

    /** 高程格網 (公尺), 由南而北, 由西而東. */
    private val dem: FloatArray =
        DataInputStream(open("dem.bin").buffered()).use { s -> FloatArray(DEM_N * DEM_N) { s.readShort() / 10f } }

    private val districtRows: List<String> = open("district.txt").bufferedReader().use { it.readLines() }

    private val lines = ArrayList<MapLine>()
    private val legs = HashMap<String, MutableList<List<MapPoint>>>()
    private val tracks = HashMap<String, RealTrack>()

    /** 地點搜尋的地點 (PES 表 4-6). */
    val places: List<Place>
    val settlements: List<Settlement>

    init {
        val places = ArrayList<Place>()
        val settlements = ArrayList<Settlement>()
        open("map.txt").bufferedReader().useLines { rows ->
            for (row in rows) {
                if (row.startsWith("#")) continue
                val f = row.split('\t')
                when (f[0]) {
                    "L" -> lines += MapLine(f[3], f[2] == "1", f[4], LineKind.valueOf(f[1]), polyline(f[5]))
                    "P" -> {
                        val at = polyline(f[4]).first()
                        val category = PlaceCategory.valueOf(f[1])
                        // 地圖沒有標示海拔的山頭, 以高程資料的海拔代替.
                        val ele = f[3].toDoubleOrNull()?.toInt() ?: if (category == PlaceCategory.PEAK) elevation(at)?.toInt() else null
                        places += Place(f[2], category, at, ele, district(at).orEmpty())
                    }
                    "S" -> settlements += Settlement(f[2], polyline(f[3]).first(), major = f[1] != "hamlet")
                    "R" -> legs.getOrPut(f[1]) { ArrayList() } += polyline(f[3])
                    "T" -> {
                        var t = f[2].toLong()
                        val times = arrayListOf(t)
                        for (d in f[4].split(' ')) {
                            t += d.toLong() * 1000
                            times += t
                        }
                        tracks[f[1]] = RealTrack(polyline(f[3]), times)
                    }
                }
            }
        }
        this.places = places
        this.settlements = settlements
    }

    /** 步道, 含階梯與艱難路線. */
    val trails: List<MapLine> = lines.filter { it.kind.isTrail }
    val roads: List<MapLine> = lines.filter { it.kind.isRoad }
    val railways: List<MapLine> = lines.filter { it.kind == LineKind.RAILWAY }
    val rivers: List<MapLine> = lines.filter { it.kind.isWater }

    /** 全部的線狀地物. */
    val allLines: List<MapLine> get() = lines

    /** 具名山頭, 由高而低. */
    val peaks: List<Peak> =
        places
            .filter { it.category == PlaceCategory.PEAK }
            .map { Peak(it.name, it.at, it.ele ?: 0) }
            .sortedByDescending { it.ele }

    /** 範例路線 [name] 的第 [index] 段, 沿真實的步道與道路 (溪流例外). */
    fun leg(
        name: String,
        index: Int = 0,
    ): List<MapPoint> = legs.getValue(name)[index]

    /** 範例路線 [name] 的全部路段依序相接. */
    fun legsJoined(name: String): List<MapPoint> {
        val out = ArrayList<MapPoint>()
        for (leg in legs.getValue(name)) for (p in leg) if (out.isEmpty() || out.last() != p) out += p
        return out
    }

    fun realTrack(name: String): RealTrack = tracks.getValue(name)

    /** 所在的行政區; 海上與涵蓋範圍外為 null. */
    fun district(p: MapPoint): String? {
        if (!covers(p.x, p.y)) return null
        val row = districtRows[((p.y - COVER_MIN_M) / DISTRICT_CELL_M + 0.5).toInt()]
        return when (row[((p.x - COVER_MIN_M) / DISTRICT_CELL_M + 0.5).toInt()]) {
            '1' -> "新北市瑞芳區"
            '2' -> "新北市雙溪區"
            '3' -> "新北市貢寮區"
            '4' -> "新北市平溪區"
            '5' -> "基隆市中正區"
            else -> null
        }
    }

    fun covers(
        x: Double,
        y: Double,
    ): Boolean = x in COVER_MIN_M..COVER_MAX_M && y in COVER_MIN_M..COVER_MAX_M

    /** 高程資料的海拔 (公尺), 以雙三次內插使等高線平滑; 海面為 0. 涵蓋範圍外回傳 null, 模擬高程資料涵蓋範圍外. */
    fun elevation(
        x: Double,
        y: Double,
    ): Double? {
        if (!covers(x, y)) return null
        val gx = (x - COVER_MIN_M) / DEM_CELL_M
        val gy = (y - COVER_MIN_M) / DEM_CELL_M
        val i = floor(gx).toInt()
        val j = floor(gy).toInt()
        val fx = gx - i
        val fy = gy - j
        val e = cubic(row(i, j - 1, fx), row(i, j, fx), row(i, j + 1, fx), row(i, j + 2, fx), fy)
        return if (e < 0.0) 0.0 else e
    }

    fun elevation(p: MapPoint): Double? = elevation(p.x, p.y)

    private fun row(
        i: Int,
        j: Int,
        t: Double,
    ): Double = cubic(cell(i - 1, j), cell(i, j), cell(i + 1, j), cell(i + 2, j), t)

    private fun cell(
        i: Int,
        j: Int,
    ): Double = dem[j.coerceIn(0, DEM_N - 1) * DEM_N + i.coerceIn(0, DEM_N - 1)].toDouble()

    private fun cubic(
        a: Double,
        b: Double,
        c: Double,
        d: Double,
        t: Double,
    ): Double = b + 0.5 * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)))

    /** 折線的文字: 第一點為座標, 其後為與前一點的差, 單位 0.1 m. */
    private fun polyline(s: String): List<MapPoint> {
        val out = ArrayList<MapPoint>()
        var x = 0
        var y = 0
        for (pair in s.split(' ')) {
            val k = pair.indexOf(',')
            x += pair.substring(0, k).toInt()
            y += pair.substring(k + 1).toInt()
            out += MapPoint(x / 10.0, y / 10.0)
        }
        return out
    }
}
