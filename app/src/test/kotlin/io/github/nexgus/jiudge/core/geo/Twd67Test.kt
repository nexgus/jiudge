package io.github.nexgus.jiudge.core.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import kotlin.math.hypot

/**
 * 以基本控制點核對 TWD67. 換算實驗以各點的高度計算, 本島 26 點最大誤差 1.59 m, 澎湖 13 點最大
 * 4.93 m; 本實作依規格把高度取 0 m, 高山點因此略有不同, 實測正算本島最大 1.52 m, 澎湖
 * 最大 4.94 m, 反算分別為 1.51 m 與 4.96 m. 容許值取實測值上方的小餘裕, 皆遠小於 PES 的 10 m.
 */
class Twd67Test {
    private val toleranceByRegion = mapOf("main" to MAIN_TOLERANCE_M, "penghu" to PENGHU_TOLERANCE_M)
    private val points = CONTROL_POINTS.filter { it.region in toleranceByRegion }

    @Test
    fun `control points match the published TWD67 coordinates`() {
        assertEquals(39, points.size)
        val maxByRegion = mutableMapOf<String, Double>()
        for (p in points) {
            val c = Twd67.fromWgs84(LatLong(p.latitude, p.longitude))!!
            val error = hypot(c.easting - p.x67, c.northing - p.y67)
            maxByRegion.merge(p.region, error, ::maxOf)
        }
        println("TWD67 forward max error: $maxByRegion")
        for ((region, max) in maxByRegion) assertTrue("$region $max", max <= toleranceByRegion.getValue(region))
    }

    @Test
    fun `control points convert back from TWD67`() {
        val maxByRegion = mutableMapOf<String, Double>()
        for (p in points) {
            val zone = if (p.region == "main") 121 else 119
            val back = Twd67.toWgs84(GridCoordinate(p.x67, p.y67, zone))!!
            val error = GeoMath.distance(back, LatLong(p.latitude, p.longitude))
            maxByRegion.merge(p.region, error, ::maxOf)
        }
        println("TWD67 inverse max error: $maxByRegion")
        for ((region, max) in maxByRegion) assertTrue("$region $max", max <= toleranceByRegion.getValue(region))
    }

    @Test
    fun `forward then inverse returns the original position`() {
        // 兩個方向皆以高度 0 m 代入, 而轉換後的橢球高約 -200 m, 捨去它使來回的殘差約 3 cm.
        for (p in points) {
            val original = LatLong(p.latitude, p.longitude)
            val back = Twd67.toWgs84(Twd67.fromWgs84(original)!!)
            assertNotNull(p.id, back)
            assertTrue(p.id, GeoMath.distance(original, back!!) < 0.05)
        }
    }

    @Test
    fun `not provided in Kinmen, Wuqiu and Matsu`() {
        for (p in CONTROL_POINTS.filterNot { it.region in toleranceByRegion }) {
            assertNull(p.id, Twd67.fromWgs84(LatLong(p.latitude, p.longitude)))
        }
    }

    private companion object {
        const val MAIN_TOLERANCE_M = 1.6
        const val PENGHU_TOLERANCE_M = 5.0
    }
}
