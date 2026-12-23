package io.github.nexgus.jiudge.core.storage

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.concurrent.thread

class AppSettingsTest {
    private fun assertDefaults(settings: AppSettings) {
        assertNull(settings.mapLat)
        assertNull(settings.mapLon)
        assertNull(settings.mapZoom)
        assertEquals(MapOrientation.NORTH_UP, settings.mapOrientation)
        assertFalse(settings.showSlope)
        assertTrue(settings.showDistanceMarkers)
        assertFalse(settings.showPhotoMarkers)
        assertEquals(ScreenOrientation.AUTO, settings.screenOrientation)
        assertFalse(settings.keepScreenOn)
        assertEquals(PathKind.TRACK, settings.managerKind)
        assertEquals(ManagerSort.ADDED, settings.managerSort)
        assertEquals(StatsAxis.DISTANCE, settings.statsAxis)
        assertTrue(settings.deviationAlert)
        assertFalse(settings.hintSlopeShown)
        assertFalse(settings.hintHideButtonsShown)
        assertFalse(settings.preflightAutoShown)
        assertEquals(emptySet<String>(), settings.permAsked)
        assertEquals("", settings.videoActive)
        assertNull(settings.videoResult)
        assertEquals(0 to null, settings.takePhotoFailures())
    }

    private val booleanKeys =
        listOf(
            "show_slope",
            "show_distance_markers",
            "show_photo_markers",
            "keep_screen_on",
            "deviation_alert",
            "hint_slope_shown",
            "hint_hide_buttons_shown",
            "preflight_auto_shown",
        )

    private val stringKeys =
        listOf(
            "map_lat",
            "map_lon",
            "map_zoom",
            "map_orientation",
            "screen_orientation",
            "manager_kind",
            "manager_sort",
            "stats_axis",
            "photo_failed_reason",
            "video_result",
        )

    @Test
    fun `defaults`() = assertDefaults(AppSettings(FakePreferences()))

    @Test
    fun `values outside the range read as the default`() =
        assertDefaults(
            AppSettings(
                FakePreferences(
                    stringKeys.associateWith { "sideways" } + mapOf("map_lat" to "90.5", "map_lon" to "NaN", "photo_failed_count" to -3),
                ),
            ),
        )

    @Test
    fun `values of another type read as the default`() =
        assertDefaults(
            AppSettings(
                FakePreferences(
                    booleanKeys.associateWith { "x" } + stringKeys.associateWith { 1 } +
                        mapOf("perm_asked" to "x", "photo_failed_count" to "x", "video_active" to 1),
                ),
            ),
        )

    @Test
    fun `values are stored under the documented keys`() {
        val prefs = FakePreferences()
        AppSettings(prefs).apply {
            mapLat = 24.123456789
            mapLon = -121.5
            mapZoom = 14.25
            mapOrientation = MapOrientation.HEADING_UP
            showSlope = true
            showDistanceMarkers = false
            showPhotoMarkers = true
            screenOrientation = ScreenOrientation.LANDSCAPE
            keepScreenOn = true
            managerKind = PathKind.PLAN
            managerSort = ManagerSort.ACTIVITY
            statsAxis = StatsAxis.TIME
            deviationAlert = false
            hintSlopeShown = true
            hintHideButtonsShown = true
            preflightAutoShown = true
            permAsked = setOf("a", "b")
        }
        val expected =
            mapOf(
                "map_lat" to "24.1234568",
                "map_lon" to "-121.5",
                "map_zoom" to "14.25",
                "map_orientation" to "heading_up",
                "show_slope" to true,
                "show_distance_markers" to false,
                "show_photo_markers" to true,
                "screen_orientation" to "landscape",
                "keep_screen_on" to true,
                "manager_kind" to "PLAN",
                "manager_sort" to "activity",
                "stats_axis" to "time",
                "deviation_alert" to false,
                "hint_slope_shown" to true,
                "hint_hide_buttons_shown" to true,
                "preflight_auto_shown" to true,
                "perm_asked" to setOf("a", "b"),
            )
        assertEquals(expected, prefs.all)
        val reread = AppSettings(prefs)
        assertEquals(24.1234568, reread.mapLat!!, 0.0)
        assertEquals(14.25, reread.mapZoom!!, 0.0)
        assertEquals(PathKind.PLAN, reread.managerKind)
        assertEquals(ScreenOrientation.LANDSCAPE, reread.screenOrientation)
        assertEquals(setOf("a", "b"), reread.permAsked)
    }

    @Test
    fun `the map position can be cleared`() {
        val prefs = FakePreferences()
        AppSettings(prefs).apply {
            mapLat = 24.0
            mapLat = null
            mapZoom = Double.NaN
        }
        assertEquals(emptyMap<String, Any>(), prefs.all)
    }

    @Test
    fun `settings of the previous version stay in effect`() {
        assertEquals("display_prefs", AppSettings.FILE_NAME)
        val settings =
            AppSettings(FakePreferences(mapOf("show_slope" to true, "show_distance_markers" to false, "manager_kind" to "PLAN")))
        assertTrue(settings.showSlope)
        assertFalse(settings.showDistanceMarkers)
        assertEquals(PathKind.PLAN, settings.managerKind)
    }

    @Test
    fun `photo failures are counted until taken`() {
        val prefs = FakePreferences()
        AppSettings(prefs).addPhotoFailure(ErrorCode.IO_ERROR)
        AppSettings(prefs).addPhotoFailure(ErrorCode.NO_SPACE)
        assertEquals(2, prefs.disk["photo_failed_count"])
        assertEquals(2 to ErrorCode.NO_SPACE, AppSettings(prefs).takePhotoFailures())
        assertEquals(0 to null, AppSettings(prefs).takePhotoFailures())
        assertEquals(emptyMap<String, Any>(), prefs.disk)
    }

    @Test
    fun `photo failures are neither lost nor repeated across instances`() {
        val prefs = FakePreferences()
        val perThread = 2_000
        val adders = List(4) { thread { AppSettings(prefs).run { repeat(perThread) { addPhotoFailure(ErrorCode.IO_ERROR) } } } }
        var taken = 0
        val taker = AppSettings(prefs)
        while (adders.any { it.isAlive }) taken += taker.takePhotoFailures().first
        adders.forEach { it.join() }
        taken += taker.takePhotoFailures().first
        assertEquals(4 * perThread, taken)
    }

    @Test
    fun `a finished video is reported until cleared`() {
        val prefs = FakePreferences()
        val settings = AppSettings(prefs)
        settings.beginVideo("上山-1.jsonl")
        assertEquals("上山-1.jsonl", prefs.disk["video_active"])
        settings.endVideo(VideoResult.Done("上山.mp4"))
        assertFalse("video_active" in prefs.disk)
        val json = JSONObject(prefs.disk["video_result"] as String)
        assertEquals(1, json.getInt("v"))
        assertEquals("上山.mp4", json.getString("file"))
        assertEquals(VideoResult.Done("上山.mp4"), AppSettings(prefs).videoResult)
        settings.clearVideoResult()
        assertNull(settings.videoResult)
        assertEquals(emptyMap<String, Any>(), prefs.disk)
    }

    @Test
    fun `a failed video keeps the error code`() {
        val prefs = FakePreferences()
        AppSettings(prefs).endVideo(VideoResult.Failed(ErrorCode.ENCODER_FAILED))
        assertEquals("ENCODER_FAILED", JSONObject(prefs.disk["video_result"] as String).getString("error"))
        assertEquals(VideoResult.Failed(ErrorCode.ENCODER_FAILED), AppSettings(prefs).videoResult)
    }

    @Test
    fun `cancelling a video keeps the previous result`() {
        val settings = AppSettings(FakePreferences())
        settings.endVideo(VideoResult.Done("a.mp4"))
        settings.beginVideo("b.jsonl")
        settings.endVideo(null)
        assertEquals("", settings.videoActive)
        assertEquals(VideoResult.Done("a.mp4"), settings.videoResult)
    }

    @Test
    fun `unknown video results are ignored`() {
        for (text in listOf("""{"v":1,"error":"UNKNOWN"}""", """{"v":2,"file":"a.mp4"}""", """{"v":1}""", "{")) {
            assertNull(text, AppSettings(FakePreferences(mapOf("video_result" to text))).videoResult)
        }
    }

    @Test
    fun `a video interrupted by the end of the process is reported as failed`() {
        val prefs = FakePreferences()
        AppSettings(prefs).beginVideo("a.jsonl")
        AppSettings(prefs).failInterruptedVideo()
        assertEquals(VideoResult.Failed(ErrorCode.INTERRUPTED), AppSettings(prefs).videoResult)
        assertFalse("video_active" in prefs.disk)
    }

    @Test
    fun `without an interrupted video the pending result is kept`() {
        val settings = AppSettings(FakePreferences())
        settings.endVideo(VideoResult.Done("a.mp4"))
        settings.failInterruptedVideo()
        assertEquals(VideoResult.Done("a.mp4"), settings.videoResult)
    }
}
