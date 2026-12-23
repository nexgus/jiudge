package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.location.GnssSummary
import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.location.SignalRating
import io.github.nexgus.jiudge.ui.Messages.Location
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocationInfoRowTest {
    private val fix = LocationFix(24.0, 121.0, 0, true, 5.4f, 1f, null, 1095.0, 9f)
    private val gnss = GnssSummary(visible = 27, used = 14, averageCn0 = 23.6f)

    private fun rows(
        fix: LocationFix = this.fix,
        isStale: Boolean = false,
        isServiceEnabled: Boolean = true,
        gnss: GnssSummary? = this.gnss,
        dem: Float? = 1088f,
    ) = locationInfoRows(fix, isStale, isServiceEnabled, gnss, dem).associate { it.label to it.value }

    @Test
    fun allValues() {
        assertEquals(
            mapOf(
                Location.ELEVATION_DEM to "1088 m",
                Location.ELEVATION_GNSS to "1095 m",
                Location.STATUS to "衛星定位",
                Location.SATELLITES to "14／27",
                Location.SIGNAL to "24 dB-Hz",
                Location.HORIZONTAL_ACCURACY to "5 m",
                Location.VERTICAL_ACCURACY to "9 m",
                Location.SPEED to "3.6 km/h",
            ),
            rows(),
        )
    }

    @Test
    fun ratingFollowsSignal() {
        val signal = { summary: GnssSummary? -> locationInfoRows(fix, false, true, summary, null).single { it.label == Location.SIGNAL } }
        assertEquals(SignalRating.WEAK, signal(gnss).rating)
        assertNull(signal(null).rating)
        assertEquals("--", signal(null).value)
    }

    @Test
    fun missingElevationShowsOnlyTheOther() {
        assertNull(rows(dem = null)[Location.ELEVATION_DEM])
        assertNull(rows(fix = fix.copy(altitudeM = null))[Location.ELEVATION_GNSS])
        val none = rows(fix = fix.copy(altitudeM = null), dem = null)
        assertEquals("--", none["海拔"])
    }

    @Test
    fun status() {
        assertEquals("網路定位", rows(fix = fix.copy(fromGps = false))[Location.STATUS])
        assertEquals("位置過舊", rows(isStale = true)[Location.STATUS])
        assertEquals("定位功能已關閉", rows(isStale = true, isServiceEnabled = false)[Location.STATUS])
    }

    @Test
    fun staleFixHasNoAccuracyOrSpeed() {
        val stale = rows(isStale = true)
        assertEquals("--", stale[Location.HORIZONTAL_ACCURACY])
        assertEquals("--", stale[Location.SPEED])
    }
}
