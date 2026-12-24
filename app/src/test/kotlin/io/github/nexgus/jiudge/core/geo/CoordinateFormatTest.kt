package io.github.nexgus.jiudge.core.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong

class CoordinateFormatTest {
    // PES 表 4-5 的範例點.
    private val sample = LatLong(24.094523, 121.256788)

    // 大致為底圖的範圍, 含本島, 澎湖, 金門與馬祖.
    private val coverage = BoundingBox(21.7, 118.0, 26.5, 122.3)

    private fun assertPoint(
        input: String,
        lat: Double = sample.latitude,
        lon: Double = sample.longitude,
        delta: Double = 2e-6,
    ) {
        val p = CoordinateFormat.parse(input, coverage).first().point
        assertEquals(input, lat, p.latitude, delta)
        assertEquals(input, lon, p.longitude, delta)
    }

    @Test
    fun `formats match the table in the external specification`() {
        val expected =
            listOf(
                "24.094523, 121.256788",
                "24°05.6714'N 121°15.4073'E",
                "24°05'40.28\"N 121°15'24.44\"E",
                "E 276,107  N 2,665,515",
                "E 275,278  N 2,665,721",
            )
        assertEquals(expected, CoordFormat.entries.map { CoordinateFormat.format(sample, it) })
    }

    @Test
    fun `rounding carries into minutes and degrees`() {
        val p = LatLong(23.9999999999, 120.9999999999)
        assertEquals("24°00.0000'N 121°00.0000'E", CoordinateFormat.format(p, CoordFormat.DEGREE_MINUTE))
        assertEquals("24°00'00.00\"N 121°00'00.00\"E", CoordinateFormat.format(p, CoordFormat.DEGREE_MINUTE_SECOND))
    }

    @Test
    fun `copy text of grid formats has no separators or letters`() {
        assertEquals("276107 2665515", CoordinateFormat.copyText(sample, CoordFormat.TWD97))
        assertEquals("275278 2665721", CoordinateFormat.copyText(sample, CoordFormat.TWD67))
        assertEquals("24.094523, 121.256788", CoordinateFormat.copyText(sample, CoordFormat.DECIMAL))
    }

    @Test
    fun `copied text of every format parses back`() {
        for (format in CoordFormat.entries) {
            val text = CoordinateFormat.copyText(sample, format)!!
            val readings = CoordinateFormat.parse(text, coverage)
            val reading = readings.single { it.format == format }
            assertTrue("$text ${reading.point}", GeoMath.distance(sample, reading.point) < 1.0)
        }
    }

    @Test
    fun `decimal degrees accept the listed variants`() {
        assertPoint("24.094523, 121.256788")
        assertPoint("24.094523,121.256788")
        assertPoint("  24.094523   121.256788  ")
        assertPoint("24.094523°N 121.256788°E")
        assertPoint("N24.094523 E121.256788")
        assertPoint("n 24.094523, e 121.256788")
        assertPoint("23, 121", 23.0, 121.0)
    }

    @Test
    fun `degrees and minutes accept the listed variants`() {
        assertPoint("24°05.6714'N 121°15.4073'E")
        assertPoint("24 05.6714 121 15.4073")
        assertPoint("24° 05.6714', 121° 15.4073'")
        assertPoint("N 24°05.6714' E 121°15.4073'")
    }

    @Test
    fun `degrees minutes seconds accept the listed variants`() {
        assertPoint("24°05'40.28\"N 121°15'24.44\"E")
        assertPoint("24 05 40.28 121 15 24.44")
        assertPoint("24 05 40.28, 121 15 24.44")
        assertPoint("24° 05' 40.28\" N, 121° 15' 24.44\" E")
    }

    @Test
    fun `full width characters and typographic marks are accepted`() {
        assertPoint("２４．０９４５２３，　１２１．２５６７８８")
        assertPoint("２４°０５＇４０．２８＂Ｎ　１２１°１５＇２４．４４＂Ｅ")
        assertPoint("24°05′40.28″N 121°15′24.44″E")
        assertPoint("24º05’40.28”N 121º15’24.44”E")
        assertPoint("２７６１０７　２６６５５１５", delta = 1e-5)
    }

    @Test
    fun `grid numbers accept comma, space and letters`() {
        for (input in listOf("276107 2665515", "276107,2665515", "E276107 N2665515", "E 276107, N 2665515")) {
            assertPoint(input, delta = 1e-5)
        }
    }

    @Test
    fun `unrecognised input is rejected`() {
        val inputs =
            listOf(
                "",
                "   ",
                "玉山",
                "24.094523",
                "24.1, 121.2, 3",
                "E 276,107  N 2,665,515",
                "24°60.0000'N 121°15.4073'E",
                "24°05'60.00\"N 121°15'24.44\"E",
                "-24.1, 121.2",
                "24.1E 121.2N",
                "91.5, 181.5",
                "99999999 99999999",
                "999999999999 1",
            )
        for (input in inputs) {
            assertTrue(input, CoordinateFormat.parse(input, coverage).isEmpty())
        }
    }

    @Test
    fun `grid numbers outside the coverage have no reading`() {
        for (input in listOf("91, 181", "276,107", "121 24")) {
            assertTrue(input, CoordinateFormat.parse(input, coverage).isEmpty())
        }
    }

    @Test
    fun `WGS84 input outside the coverage has no reading`() {
        assertTrue(CoordinateFormat.parse("0 0", coverage).isEmpty())
        assertTrue(CoordinateFormat.parse("35.36, 138.73", coverage).isEmpty())
    }

    @Test
    fun `main island grid numbers read as TWD97 and TWD67`() {
        val readings = CoordinateFormat.parse("276107 2665515", coverage)
        assertEquals(
            listOf(CoordFormat.TWD97 to 121, CoordFormat.TWD67 to 121),
            readings.map { it.format to it.centralMeridianDeg },
        )
    }

    @Test
    fun `Penghu grid numbers can be read in the 119 zone`() {
        val point = CONTROL_POINTS.single { it.id == "S334" }
        val readings = CoordinateFormat.parse("310426 2616967", coverage)
        assertEquals(
            listOf(CoordFormat.TWD97 to 121, CoordFormat.TWD97 to 119, CoordFormat.TWD67 to 121, CoordFormat.TWD67 to 119),
            readings.map { it.format to it.centralMeridianDeg },
        )
        assertEquals(point.latitude, readings[1].point.latitude, 1e-4)
        assertEquals(point.longitude, readings[1].point.longitude, 1e-4)
    }

    @Test
    fun `coverage limits grid readings`() {
        val penghuOnly = BoundingBox(23.1, 119.2, 23.9, 119.8)
        val readings = CoordinateFormat.parse("310426 2616967", penghuOnly)
        assertEquals(listOf(119, 119), readings.map { it.centralMeridianDeg })
    }

    @Test
    fun `Kinmen grid numbers are not read as TWD67`() {
        val readings = CoordinateFormat.parse("188048 2706521", coverage)
        assertEquals(listOf(CoordFormat.TWD97), readings.filter { it.centralMeridianDeg == 119 }.map { it.format })
    }

    @Test
    fun `TWD67 is not formatted in Kinmen, Wuqiu and Matsu`() {
        val kinmen = LatLong(24.43, 118.32)
        val wuqiu = LatLong(24.99, 119.45)
        val matsu = LatLong(26.16, 119.92)
        for (p in listOf(kinmen, wuqiu, matsu)) {
            assertNull(CoordinateFormat.format(p, CoordFormat.TWD67))
            assertNull(CoordinateFormat.copyText(p, CoordFormat.TWD67))
            assertNotNull(CoordinateFormat.format(p, CoordFormat.TWD97))
        }
        assertNotNull(CoordinateFormat.format(LatLong(23.57, 119.57), CoordFormat.TWD67))
    }

    @Test
    fun `geographic input is reported with its format and no central meridian`() {
        val readings = CoordinateFormat.parse("24 05.6714 121 15.4073", coverage)
        assertEquals(listOf(CoordFormat.DEGREE_MINUTE), readings.map { it.format })
        assertNull(readings.single().centralMeridianDeg)
    }
}
