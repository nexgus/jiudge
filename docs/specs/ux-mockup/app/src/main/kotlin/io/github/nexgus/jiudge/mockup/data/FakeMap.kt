package io.github.nexgus.jiudge.mockup.data

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** 假地圖上線狀地物的種類. */
enum class LineKind {
    /** 步道, 實線 (路跡明顯). */
    TRAIL,

    /** 步道, 虛線 (路跡不明顯). */
    TRAIL_FAINT,

    /** 主要道路 (省道). */
    ROAD_MAJOR,

    /** 次要道路 (產業道路). */
    ROAD_MINOR,

    /** 河流. */
    RIVER,
}

/** 假地圖上的一條線狀地物. [points] 依 [name] 的方向排列 (步道由登山口往山頭). */
data class MapLine(
    val id: String,
    val name: String,
    val kind: LineKind,
    val points: List<MapPoint>,
)

/** 步道上有階梯的一段: [lineId] 的點 [from] 至 [to] (含). */
data class StepSection(
    val lineId: String,
    val from: Int,
    val to: Int,
)

/** 假地圖上的具名山頭. [ele] 取自 [FakeMap.elevation]. */
data class Peak(
    val name: String,
    val at: MapPoint,
    val ele: Int,
)

/**
 * 空殼的假地圖: 一塊 12 km x 12 km 的山區 (核心區域 6 km x 6 km, 其外為無名山丘), 以公尺為單位的平面座標, 原點在左下角, x 向東, y 向北.
 *
 * 地形為 [elevation] 的確定性函數, 範例路線, 地點與山頭的海拔皆由它取得, 因此地圖, 統計與搜尋的數值彼此一致.
 * 假地圖的繪製 (等高線, 地形陰影, 步道, 道路, 河流, 階梯, 山名) 以本檔的幾何為準.
 */
object FakeMap {
    /** 核心區域的寬度 (公尺): 具名的山頭, 步道, 地點與範例路線所在的 6 km x 6 km, 其外只有無名的山丘. */
    const val WIDTH_M = 6000.0

    /** 核心區域的高度 (公尺), 說明同 [WIDTH_M]. */
    const val HEIGHT_M = 6000.0

    /**
     * 涵蓋範圍的下界 (公尺, x 與 y 共用).
     * 涵蓋範圍是有地形的區域, 為 [COVER_MIN_M] 至 [COVER_MAX_M] 的 12 km 見方, 包含整個核心區域並向四周延伸;
     * 範圍外模擬高程資料涵蓋範圍外 (PES §3.1), 地圖顯示空白.
     */
    const val COVER_MIN_M = -3000.0

    /** 涵蓋範圍的上界 (公尺, x 與 y 共用), 說明同 [COVER_MIN_M]. */
    const val COVER_MAX_M = 9000.0

    private const val BASE_ELE = 2750.0

    /** 合併各山頭時的範數次方; 越大越接近取最大值. */
    private const val SMOOTH_P = 4.0

    private class Summit(
        val name: String,
        val x: Double,
        val y: Double,
        val height: Double,
        val sigma: Double,
    )

    /** 核心區域外的無名山丘, 不列入 [peaks] (不顯示名稱與海拔); 中心距核心區域的邊緣皆至少 2300 m, 使核心區域內的海拔幾乎不受影響. */
    private val hills =
        listOf(
            Summit("", -2300.0, 2500.0, 3200.0, 1000.0),
            Summit("", -2300.0, 7300.0, 3050.0, 1200.0),
            Summit("", 2800.0, 8300.0, 3250.0, 1000.0),
            Summit("", 8300.0, 6500.0, 3150.0, 1100.0),
            Summit("", 8200.0, -1700.0, 3000.0, 900.0),
            Summit("", 3000.0, -2300.0, 2950.0, 1100.0),
        )

    private val summits =
        listOf(
            Summit("合歡北峰", 1200.0, 4900.0, 3422.0, 1300.0),
            Summit("石門山", 3300.0, 3750.0, 3237.0, 900.0),
            Summit("合歡東峰", 4750.0, 2900.0, 3421.0, 1000.0),
            Summit("合歡主峰", 2500.0, 1500.0, 3417.0, 1100.0),
            Summit("小奇萊", 4900.0, 900.0, 3152.0, 900.0),
        )

    private val terrain = summits + hills

    /** 高程資料的海拔 (公尺). 涵蓋範圍外回傳 null, 模擬高程資料涵蓋範圍外. */
    fun elevation(
        x: Double,
        y: Double,
    ): Double? {
        if (x < COVER_MIN_M || y < COVER_MIN_M || x > COVER_MAX_M || y > COVER_MAX_M) return null
        // 各山頭與無名山丘高出基準面的部分以 p 次方範數合併: 山頂維持原高度, 兩山交界平滑而不出現銳利的谷線.
        var sum = 0.0
        for (s in terrain) {
            val d2 = (x - s.x) * (x - s.x) + (y - s.y) * (y - s.y)
            val v = (s.height - BASE_ELE) * exp(-d2 / (2 * s.sigma * s.sigma))
            sum += v.pow(SMOOTH_P)
        }
        val e = BASE_ELE + sum.pow(1.0 / SMOOTH_P)
        return e + 12.0 * sin(x / 170.0) * cos(y / 230.0)
    }

    fun elevation(p: MapPoint): Double? = elevation(p.x, p.y)

    /** 5 個具名山頭. */
    val peaks: List<Peak> =
        summits.map { Peak(it.name, MapPoint(it.x, it.y), elevation(it.x, it.y)!!.toInt()) }

    private fun line(
        id: String,
        name: String,
        kind: LineKind,
        vararg xy: Int,
    ) = MapLine(id, name, kind, xy.toList().chunked(2) { MapPoint(it[0].toDouble(), it[1].toDouble()) })

    /** 步道 (實線與虛線). */
    val trails: List<MapLine> =
        listOf(
            line("t1", "合歡北峰步道", LineKind.TRAIL, 1700, 3850, 1640, 4020, 1600, 4150, 1520, 4300, 1450, 4450, 1380, 4600, 1350, 4700, 1260, 4800, 1200, 4900),
            line("t2", "北峰西峰稜線", LineKind.TRAIL_FAINT, 1200, 4900, 1050, 5020, 900, 5150, 750, 5300, 600, 5450, 450, 5600, 300, 5750, 100, 5950),
            line("t3", "石門山步道", LineKind.TRAIL, 3800, 3300, 3720, 3380, 3650, 3450, 3550, 3520, 3450, 3600, 3380, 3680, 3300, 3750),
            line("t4", "合歡東峰步道", LineKind.TRAIL, 4000, 2250, 4120, 2340, 4250, 2450, 4350, 2550, 4450, 2650, 4600, 2780, 4750, 2900),
            line("t5", "合歡主峰步道", LineKind.TRAIL, 3400, 2550, 3280, 2400, 3150, 2250, 3020, 2100, 2900, 1950, 2800, 1820, 2700, 1700, 2600, 1600, 2500, 1500),
            line("t6", "小奇萊步道", LineKind.TRAIL_FAINT, 2900, 1950, 3150, 1830, 3400, 1700, 3650, 1550, 3900, 1400, 4150, 1250, 4400, 1100, 4650, 1000, 4900, 900),
            line("t7", "北峰石門山稜線", LineKind.TRAIL_FAINT, 1200, 4900, 1500, 4800, 1800, 4700, 2100, 4560, 2400, 4400, 2650, 4230, 2900, 4050, 3100, 3900, 3300, 3750),
        )

    /**
     * 道路: 一條主要道路與一條次要道路.
     * 原本終止於核心區域邊緣的一端延伸至涵蓋範圍的邊緣; 台14甲線西端新增 5 個點, 核心區域內原有各點的索引因此加 5.
     */
    val roads: List<MapLine> =
        listOf(
            line("r1", "台14甲線", LineKind.ROAD_MAJOR, -3000, 4600, -2400, 4520, -1800, 4430, -1100, 4390, -500, 4290, 0, 4200, 400, 4120, 800, 4000, 1250, 3920, 1700, 3850, 2050, 3600, 2400, 3300, 2650, 3100, 2900, 2900, 3150, 2720, 3400, 2550, 3700, 2400, 4000, 2250, 4350, 2080, 4700, 1900, 5050, 1800, 5400, 1700, 5700, 1600, 6000, 1500, 6500, 1450, 7200, 1350, 7900, 1300, 8500, 1150, 9000, 1100),
            line("r2", "昆陽產業道路", LineKind.ROAD_MINOR, 2900, 2900, 3150, 3000, 3400, 3100, 3600, 3200, 3800, 3300, 4050, 3500, 4300, 3700, 4650, 4000, 5000, 4300, 5500, 4450, 6000, 4600, 6600, 4800, 7300, 4950, 8000, 5250, 8600, 5300, 9000, 5500),
        )

    /**
     * 河流. 塔次基里溪, 合歡溪與東峰溪延伸至涵蓋範圍的邊緣, 新增的點在合歡溪與東峰溪皆位於原有各點之前, 各為 6 個.
     */
    val rivers: List<MapLine> =
        listOf(
            line("w1", "塔次基里溪", LineKind.RIVER, 2050, 3250, 1750, 3150, 1450, 3050, 1150, 2900, 850, 2700, 550, 2450, 300, 2250, 0, 2050, -400, 1800, -900, 1650, -1500, 1350, -2100, 1250, -2600, 900, -3000, 850),
            line("w2", "塔次基里溪支流", LineKind.RIVER, 900, 1300, 950, 1650, 1000, 2000, 1050, 2350, 1000, 2600, 850, 2700),
            line("w3", "合歡溪", LineKind.RIVER, 9000, 4100, 8700, 4200, 8100, 4450, 7400, 4500, 6800, 4650, 6300, 4750, 6000, 4900, 5700, 5050, 5400, 5200, 5100, 5400, 4800, 5600, 4500, 5800, 4300, 6000),
            line("w4", "東峰溪", LineKind.RIVER, 9000, 3950, 8600, 3800, 8100, 3900, 7500, 3700, 6900, 3800, 6400, 3750, 6000, 3600, 5800, 3450, 5650, 3250, 5600, 3000, 5650, 2700, 5800, 2400, 6000, 2250),
        )

    /** 有階梯的步道路段 (石門山步道的下段). */
    val stepSections: List<StepSection> = listOf(StepSection("t3", 0, 3))

    /** 依編號取得步道, 道路或河流. */
    fun line(id: String): MapLine = (trails + roads + rivers).first { it.id == id }
}
