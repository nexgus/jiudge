package io.github.nexgus.jiudge.mockup.screens.map

import io.github.nexgus.jiudge.mockup.data.AreaMap
import io.github.nexgus.jiudge.mockup.data.LineKind
import io.github.nexgus.jiudge.mockup.data.MapLine
import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.text.Msg
import java.io.Serializable
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 符號說明模式辨識到的一個符號 (PES §4.6).
 *
 * @param symbolName 符號的中文名稱; 沒有對應的中文名稱時為 null, 畫面顯示 "未知的符號".
 * @param featureName 該地物的名稱或編號.
 * @param surface 路面的種類 (有路面資料時).
 * @param at 符號的位置 (點選處或準心最近之處).
 */
internal data class SymbolHit(
    val symbolName: String?,
    val featureName: String?,
    val surface: String?,
    val at: MapPoint,
) : Serializable {
    val displayName: String get() = symbolName ?: Msg.Identify.UNKNOWN_SYMBOL
}

/**
 * 以地圖的地物模擬地圖符號的辨識. 符號的中文名稱為空殼的範例 (實際取自地圖樣式的對照).
 * [unknownLine] 模擬地圖樣式沒有對應中文名稱的地物, 名稱顯示為 "未知的符號".
 * 等高線的間隔依縮放而定, 與底圖的畫法一致 (見 [contourInterval]); 計曲線為間隔的 5 倍.
 */
internal object Identify {
    /** 最長的一條沒有名稱的溪溝. */
    val unknownLine: MapLine = AreaMap.rivers.filter { it.kind == LineKind.STREAM && it.name.isEmpty() }.maxBy { it.lengthM }

    /** 主曲線的海拔間隔, 與底圖 (basemap/BaseMapDrawer.kt 的 contourIntervalM) 相同的規則. */
    fun contourInterval(metersPerDp: Double): Int =
        when {
            metersPerDp <= 4.5 -> 10
            metersPerDp <= 9.0 -> 20
            metersPerDp <= 22.0 -> 50
            else -> 100
        }

    /** 搜尋範圍: 畫面上 32 像素換算的地面距離, 限制在 4 m 至 25 m 之間 (PIS §5.7). */
    fun radius(
        metersPerDp: Double,
        density: Float,
    ): Double = (32.0 / density * metersPerDp).coerceIn(4.0, 25.0)

    fun find(
        p: MapPoint,
        radiusM: Double,
        metersPerDp: Double,
    ): List<SymbolHit> {
        val out = ArrayList<SymbolHit>()
        for (place in AreaMap.places) {
            if (place.at.distanceTo(p) <= radiusM) out += SymbolHit(place.category.label, place.name, null, place.at)
        }
        for (line in AreaMap.allLines) {
            if (!line.near(p, radiusM)) continue
            val (q, d) = nearestOnPolyline(p, line.points) ?: continue
            if (d > radiusM) continue
            val symbol =
                when (line.kind) {
                    LineKind.TRAIL -> "步道"
                    LineKind.TRAIL_HARD -> "艱難路線"
                    LineKind.STEPS -> "階梯"
                    LineKind.CYCLEWAY -> "自行車道"
                    LineKind.TRACK, LineKind.TRACK_GRAVEL, LineKind.TRACK_PAVED -> "產業道路"
                    LineKind.ROAD_SERVICE -> "巷弄"
                    LineKind.ROAD_LOCAL -> "一般道路"
                    LineKind.ROAD_TERTIARY -> "鄉道"
                    LineKind.ROAD_SECONDARY -> "縣道"
                    LineKind.ROAD_PRIMARY -> "省道"
                    LineKind.ROAD_TRUNK -> "快速公路"
                    LineKind.RAILWAY -> "鐵路"
                    LineKind.RIVER -> "河流"
                    LineKind.STREAM -> if (line === unknownLine) null else "溪溝"
                }
            val hit = SymbolHit(symbol, line.name.ifEmpty { null }, if (line.kind == LineKind.ROAD_PRIMARY) "柏油" else null, q)
            // 一條路在路口分為數條線, 種類與名稱相同者只列一次.
            if (out.none { it.symbolName == hit.symbolName && it.featureName == hit.featureName }) out += hit
        }
        contour(p, radiusM, contourInterval(metersPerDp))?.let { out += it }
        return out
    }

    private fun contour(
        p: MapPoint,
        radiusM: Double,
        interval: Int,
    ): SymbolHit? {
        val e = AreaMap.elevation(p) ?: return null
        val ex = (AreaMap.elevation(p.x + 1, p.y) ?: return null) - e
        val ey = (AreaMap.elevation(p.x, p.y + 1) ?: return null) - e
        val g = hypot(ex, ey)
        if (g < 0.005) return null
        val level = (e / interval).roundToInt() * interval
        val diff = e - level
        val d = abs(diff) / g
        if (d > radiusM) return null
        val at = MapPoint(p.x - diff * ex / (g * g), p.y - diff * ey / (g * g))
        val name = if (level % (interval * 5) == 0) "計曲線" else "等高線"
        return SymbolHit(name, "$level m", null, at)
    }
}
