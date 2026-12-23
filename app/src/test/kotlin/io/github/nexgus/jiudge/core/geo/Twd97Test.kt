package io.github.nexgus.jiudge.core.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import kotlin.math.hypot

class Twd97Test {
    private fun convert(
        lat: Double,
        lon: Double,
    ) = Twd97.fromWgs84(LatLong(lat, lon))

    @Test
    fun `on the central meridian easting equals the false easting`() {
        val c = convert(24.0, 121.0)
        assertEquals(121, c.centralMeridianDeg)
        assertEquals(250_000.0, c.easting, 0.001)
        // 北緯 24 度的子午線弧長乘以尺度 0.9999, 約 2,655,000 m.
        assertEquals(2_655_000.0, c.northing, 500.0)
    }

    @Test
    fun `the equator on the central meridian is the projection origin`() {
        val c = convert(0.0, 121.0)
        assertEquals(250_000.0, c.easting, 0.001)
        assertEquals(0.0, c.northing, 0.001)
    }

    @Test
    fun `outlying islands select the 119 zone`() {
        assertEquals(119, convert(24.43, 118.32).centralMeridianDeg) // 金門金城
        assertEquals(119, convert(24.99, 119.45).centralMeridianDeg) // 烏坵
        assertEquals(119, convert(23.57, 119.57).centralMeridianDeg) // 澎湖馬公
        assertEquals(119, convert(26.16, 119.92).centralMeridianDeg) // 馬祖南竿
    }

    @Test
    fun `Matsu Dongyin selects 119 despite being east of the western mainland`() {
        assertEquals(119, convert(26.37, 120.50).centralMeridianDeg)
    }

    @Test
    fun `mainland west coast selects 121 even when longitude is below 120 point 5`() {
        assertEquals(121, convert(22.62, 120.27).centralMeridianDeg) // 高雄壽山
        assertEquals(121, convert(23.48, 120.45).centralMeridianDeg) // 嘉義市
        assertEquals(121, convert(23.00, 120.21).centralMeridianDeg) // 台南市
    }

    @Test
    fun `nearshore islands of mainland counties select 121`() {
        assertEquals(121, convert(22.65, 121.49).centralMeridianDeg) // 綠島
        assertEquals(121, convert(22.05, 121.55).centralMeridianDeg) // 蘭嶼
        assertEquals(121, convert(22.35, 120.37).centralMeridianDeg) // 小琉球
        assertEquals(121, convert(24.84, 121.95).centralMeridianDeg) // 龜山島
    }

    @Test
    fun `a known Taipei point lands in the expected grid neighbourhood`() {
        val c = convert(25.033611, 121.564444)
        assertTrue("easting=${c.easting}", c.easting in 304_000.0..307_000.0)
        assertTrue("northing=${c.northing}", c.northing in 2_768_000.0..2_771_000.0)
    }

    @Test
    fun `control points match the published TWD97 coordinates`() {
        // 控制點的 TWD97 成果與本投影公式的差, 實測最大 0.005 m.
        for (p in CONTROL_POINTS) {
            val c = convert(p.latitude, p.longitude)
            assertEquals(p.id, 0.0, hypot(c.easting - p.x97, c.northing - p.y97), 0.01)
        }
    }

    @Test
    fun `forward then inverse returns the original position`() {
        for (p in CONTROL_POINTS) {
            val back = Twd97.toWgs84(convert(p.latitude, p.longitude))
            assertNotNull(p.id, back)
            assertEquals(p.id, p.latitude, back!!.latitude, 1e-7)
            assertEquals(p.id, p.longitude, back.longitude, 1e-7)
        }
    }

    @Test
    fun `values outside the projection are rejected`() {
        assertNull(Twd97.toWgs84(GridCoordinate(99_999_999.0, 99_999_999.0, 121)))
        assertNull(Twd97.toWgs84(GridCoordinate(250_000.0, 99_999_999.0, 121)))
        assertNull(Twd97.toWgs84(GridCoordinate(99_999_999.0, 2_665_515.0, 121)))
    }
}
