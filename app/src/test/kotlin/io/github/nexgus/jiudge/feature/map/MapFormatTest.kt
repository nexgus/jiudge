package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.geo.CoordFormat
import io.github.nexgus.jiudge.core.geo.CoordinateReading
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.places.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong

class MapFormatTest {
    private val inland = LatLong(24.094523, 121.256788)

    @Test
    fun distanceSwitchesToKilometres() {
        assertEquals("999 m", distanceText(999.4))
        assertEquals("1.00 km", distanceText(999.6))
        assertEquals("12.35 km", distanceText(12_346.0))
    }

    @Test
    fun directionsCoverFortyFiveDegrees() {
        assertEquals("北", directionName(0.0))
        assertEquals("北", directionName(22.4))
        assertEquals("東北", directionName(22.6))
        assertEquals("南", directionName(180.0))
        assertEquals("西北", directionName(337.4))
        assertEquals("北", directionName(337.6))
        assertEquals("北", directionName(360.0))
    }

    @Test
    fun distanceFromHere() {
        val east = LatLong(inland.latitude, inland.longitude + 0.01)
        assertEquals("距離現在位置 1.02 km，在東方", distanceFrom(inland, east))
    }

    @Test
    fun speedAndMissingValues() {
        assertEquals("3.6 km/h", speedText(1f))
        assertEquals("--", speedText(null))
        assertEquals("--", metersText(null))
        assertEquals("13 m", metersText(12.6f))
    }

    @Test
    fun coordinateRowsShowZone() {
        val rows = coordinateRows(inland)
        assertEquals(5, rows.size)
        assertEquals("WGS84 十進位度", rows[0].label)
        assertEquals("24.094523, 121.256788", rows[0].text)
        assertEquals("TWD97 二度分帶　東經 121 度分帶", rows[3].label)
        assertTrue(rows.all { it.copyText != null })
    }

    /** 換行的控制只用於顯示, 複製的文字不含不換行的空格 (PIS §6.7). */
    @Test
    fun onlyShownTextHasNoBreakSpace() {
        val rows = coordinateRows(inland)
        assertEquals(listOf(3, 4), rows.indices.filter { '\u00A0' in rows[it].text })
        assertTrue(rows.none { '\u00A0' in it.copyText.orEmpty() })
    }

    /** 金門沒有 TWD67 的座標, 不能複製 (PES §4.4). */
    @Test
    fun kinmenHasNoTwd67() {
        val rows = coordinateRows(LatLong(24.4326, 118.3171))
        assertEquals("TWD97 二度分帶　東經 119 度分帶", rows[3].label)
        assertEquals("TWD67 二度分帶", rows[4].label)
        assertEquals("--", rows[4].text)
        assertNull(rows[4].copyText)
    }

    @Test
    fun readingBasis() {
        assertEquals("TWD67　東經 121 度分帶", CoordinateReading(inland, CoordFormat.TWD67, 121).basis)
        assertEquals("WGS84", CoordinateReading(inland, CoordFormat.DECIMAL, null).basis)
    }

    @Test
    fun onlySummitsShowElevationInTitle() {
        assertEquals("玉山主峰　3952 m", Place("玉山主峰", "summit", 3952, inland, null).title)
        assertEquals("玉山主峰", Place("玉山主峰", "summit", null, inland, null).title)
        assertEquals("白楊瀑布", Place("白楊瀑布", "waterfall", 500, inland, null).title)
    }

    /** 1:25,000 時, 地面 250 m 在螢幕上為 1 cm. */
    @Test
    fun zoomForScaleMatchesGroundDistance() {
        val xdpi = 420f
        val zoom = zoomForScale(inland, 25_000.0, xdpi, tileSize = 512)
        val metersPerPixel = MapProjection(MapCamera(inland, zoom), 1080, 2400, 512).metersPerPixel
        assertEquals(250.0, metersPerPixel * xdpi / 2.54, 0.01)
    }
}
