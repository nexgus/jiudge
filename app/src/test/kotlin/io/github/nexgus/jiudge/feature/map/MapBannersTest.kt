package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.core.places.PlaceIndexState
import io.github.nexgus.jiudge.feature.transfer.MapMode
import io.github.nexgus.jiudge.service.download.JobState
import io.github.nexgus.jiudge.service.download.Phase
import io.github.nexgus.jiudge.service.recording.RecAlert
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.video.VideoState
import io.github.nexgus.jiudge.ui.Messages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapBannersTest {
    private fun banners(
        access: LocationAccess = LocationAccess.PRECISE,
        index: PlaceIndexState = PlaceIndexState.Ready,
        update: JobState = JobState.Idle,
        isReady: Boolean = false,
        mode: MapMode = MapMode.MAP,
    ) = mapBanners(access, index, update, isReady, mode)

    @Test
    fun nothingToShow() {
        assertTrue(banners().isEmpty())
        assertTrue(banners(index = PlaceIndexState.Idle).isEmpty())
    }

    @Test
    fun locationAccess() {
        assertEquals(Messages.Permission.NOT_ALLOWED_BANNER, banners(LocationAccess.DENIED).single().text)
        assertEquals(Messages.Permission.APPROXIMATE_ONLY_BANNER, banners(LocationAccess.APPROXIMATE).single().text)
    }

    @Test
    fun warningsComeFirst() {
        val kinds =
            banners(
                access = LocationAccess.DENIED,
                index = PlaceIndexState.Building(35),
                isReady = true,
                mode = MapMode.SYMBOL,
            ).map { it.kind }
        assertEquals(
            listOf(MapBannerKind.LOCATION_ACCESS, MapBannerKind.PLACE_INDEX, MapBannerKind.UPDATE_READY, MapBannerKind.IDENTIFY_HINT),
            kinds,
        )
        val failed = banners(index = PlaceIndexState.Failed, update = running(Phase.DOWNLOADING, 40)).map { it.kind }
        assertEquals(listOf(MapBannerKind.PLACE_INDEX, MapBannerKind.UPDATE_PROGRESS), failed)
    }

    @Test
    fun progress() {
        val building = banners(index = PlaceIndexState.Building(35)).single()
        assertEquals("正在準備地點搜尋…35%", building.text)
        assertEquals(35, building.percent)
        assertEquals("正在更新地圖：下載底圖（40%）", banners(update = running(Phase.DOWNLOADING, 40)).single().text)
        assertEquals("正在更新地圖：下載底圖（100%）", banners(update = running(Phase.INSTALLING, 10)).single().text)
    }

    @Test
    fun recordingAlerts() {
        fun kinds(state: RecState) =
            mapBanners(
                LocationAccess.APPROXIMATE,
                PlaceIndexState.Ready,
                JobState.Idle,
                false,
                MapMode.MAP,
                state,
                setOf(RecAlert.NoFix(5), RecAlert.LocationOff, RecAlert.WriteFailed),
                hasNotifications = false,
            ).map { it.kind }
        assertEquals(
            listOf(MapBannerKind.LOCATION_OFF, MapBannerKind.NO_FIX, MapBannerKind.NOTIFICATIONS, MapBannerKind.LOCATION_ACCESS),
            kinds(RecState.RECORDING),
        )
        assertEquals(listOf(MapBannerKind.NOTIFICATIONS, MapBannerKind.LOCATION_ACCESS), kinds(RecState.PAUSED))
        assertEquals(listOf(MapBannerKind.LOCATION_ACCESS), kinds(RecState.IDLE))
    }

    @Test
    fun videoProgressComesAfterTheMapUpdate() {
        val banners =
            mapBanners(
                LocationAccess.PRECISE,
                PlaceIndexState.Ready,
                JobState.Idle,
                true,
                MapMode.SYMBOL,
                video = VideoState.Running("tracks/a", 40),
            )
        assertEquals(
            listOf(MapBannerKind.UPDATE_READY, MapBannerKind.VIDEO_PROGRESS, MapBannerKind.IDENTIFY_HINT),
            banners.map { it.kind },
        )
        assertEquals("正在製作影片…40%", banners[1].text)
        assertEquals(40, banners[1].percent)
    }

    /** 前一次的新版尚未套用而再次更新時, 只顯示進度. */
    @Test
    fun progressReplacesReady() {
        assertEquals(MapBannerKind.UPDATE_PROGRESS, banners(update = running(Phase.DOWNLOADING, 1), isReady = true).single().kind)
    }

    private fun running(
        phase: Phase,
        percent: Int,
    ) = JobState.Running("basemap", phase, percent, 1, 1)
}
