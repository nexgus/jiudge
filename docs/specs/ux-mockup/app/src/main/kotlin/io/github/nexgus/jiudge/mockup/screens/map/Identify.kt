package io.github.nexgus.jiudge.mockup.screens.map

import io.github.nexgus.jiudge.mockup.data.FakeMap
import io.github.nexgus.jiudge.mockup.data.LineKind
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
 * 以假地圖的地物模擬地圖符號的辨識. 符號的中文名稱為空殼的範例 (實際取自地圖樣式的對照).
 * 塔次基里溪支流模擬地圖樣式沒有對應中文名稱的地物, 名稱顯示為 "未知的符號".
 * 等高線的間隔依縮放而定, 與假地圖的畫法一致 (見 [contourInterval]); 計曲線為間隔的 5 倍.
 */
internal object Identify {
    private const val UNKNOWN_LINE_ID = "w2"

    /** 主曲線的海拔間隔, 與假地圖 (basemap/BaseMapDrawer.kt 的 contourIntervalM) 相同的規則. */
    fun contourInterval(metersPerDp: Double): Int =
        when {
            metersPerDp <= 4.5 -> 10
            metersPerDp <= 9.0 -> 20
            metersPerDp <= 22.0 -> 50
            else -> 100
        }

    /** 搜尋範圍: 畫面上 32 像素換算的地面距離, 限制在 4 m 至 25 m 之間 (PES §4.6). */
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
        for (peak in FakeMap.peaks) {
            if (peak.at.distanceTo(p) <= radiusM) out += SymbolHit("山頭", peak.name, null, peak.at)
        }
        for (s in FakeMap.stepSections) {
            val line = FakeMap.line(s.lineId)
            val pts = line.points.subList(s.from, s.to + 1)
            val (q, d) = nearestOnPolyline(p, pts) ?: continue
            if (d <= radiusM) out += SymbolHit("階梯", line.name, null, q)
        }
        for (line in FakeMap.trails + FakeMap.roads + FakeMap.rivers) {
            val (q, d) = nearestOnPolyline(p, line.points) ?: continue
            if (d > radiusM) continue
            out +=
                when {
                    line.id == UNKNOWN_LINE_ID -> SymbolHit(null, line.name, null, q)
                    line.kind == LineKind.TRAIL -> SymbolHit("步道", line.name, null, q)
                    line.kind == LineKind.TRAIL_FAINT -> SymbolHit("路跡不明顯的步道", line.name, null, q)
                    line.kind == LineKind.ROAD_MAJOR -> SymbolHit("省道", line.name, "柏油", q)
                    line.kind == LineKind.ROAD_MINOR -> SymbolHit("產業道路", line.name, "柏油", q)
                    else -> SymbolHit("河流", line.name, null, q)
                }
        }
        contour(p, radiusM, contourInterval(metersPerDp))?.let { out += it }
        return out
    }

    private fun contour(
        p: MapPoint,
        radiusM: Double,
        interval: Int,
    ): SymbolHit? {
        val e = FakeMap.elevation(p) ?: return null
        val ex = (FakeMap.elevation(p.x + 1, p.y) ?: return null) - e
        val ey = (FakeMap.elevation(p.x, p.y + 1) ?: return null) - e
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
