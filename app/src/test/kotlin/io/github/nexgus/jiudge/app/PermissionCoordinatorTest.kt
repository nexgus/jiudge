package io.github.nexgus.jiudge.app

import android.Manifest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val FINE = Manifest.permission.ACCESS_FINE_LOCATION
private const val COARSE = Manifest.permission.ACCESS_COARSE_LOCATION
private const val BACKGROUND = Manifest.permission.ACCESS_BACKGROUND_LOCATION
private const val NOTIFICATIONS = Manifest.permission.POST_NOTIFICATIONS
private const val WRITE = Manifest.permission.WRITE_EXTERNAL_STORAGE

class PermissionCoordinatorTest {
    private class FakePlatform(
        override val sdkInt: Int,
    ) : PermissionPlatform {
        val granted = mutableSetOf<String>()
        val rationale = mutableSetOf<String>()
        val calls = mutableListOf<String>()
        var allFiles = false
        var battery = false

        /** 使用者在系統的對話框中允許的權限. */
        val willGrant = mutableSetOf<String>()
        var onAppSettings: () -> Unit = {}
        var onAllFilesSettings: () -> Unit = {}

        override fun isGranted(permission: String) = permission in granted

        override fun shouldShowRationale(permission: String) = permission in rationale

        override fun isAllFilesGranted() = allFiles

        override fun areNotificationsEnabled() = sdkInt < 33 || NOTIFICATIONS in granted

        override fun isBatteryUnrestricted() = battery

        override suspend fun requestPermissions(permissions: List<String>) {
            calls += "request:" + permissions.first().substringAfterLast('.')
            granted += permissions.filter { it in willGrant }
        }

        override suspend fun openAllFilesSettings() {
            calls += "allFiles"
            onAllFilesSettings()
        }

        override suspend fun openAppSettings() {
            calls += "appSettings"
            onAppSettings()
        }

        override suspend fun openBatteryDialog() {
            calls += "battery"
        }
    }

    private class MemoryAsked : AskedPermissions {
        val names = mutableSetOf<String>()

        override fun contains(permission: String) = permission in names

        override fun add(permission: String) {
            names += permission
        }
    }

    private val asked = MemoryAsked()
    private val missing = mutableListOf<MissingPermission>()
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    private fun coordinator(platform: FakePlatform) = PermissionCoordinator(platform, asked) { missing += it }

    @Suppress("OPT_IN_USAGE")
    private fun <T> start(block: suspend () -> T) = scope.async { block() }

    @Suppress("OPT_IN_USAGE")
    private fun run(block: suspend () -> Boolean): Boolean = start(block).getCompleted()

    @Test
    @Suppress("OPT_IN_USAGE")
    fun blockedBackgroundOpensTheAppSettingsAfterOneDialog() {
        val platform = FakePlatform(35)
        platform.granted += listOf(FINE, COARSE)
        asked.names += BACKGROUND
        platform.onAppSettings = { platform.granted += BACKGROUND }
        val coordinator = coordinator(platform)

        val result = start { coordinator.requestBackgroundLocation() }
        assertEquals(PermissionDialog.BackgroundLocation, coordinator.dialog.value)
        coordinator.answer(true)

        assertTrue(result.getCompleted())
        assertEquals(listOf("appSettings"), platform.calls)
    }

    @Test
    @Suppress("OPT_IN_USAGE")
    fun recordingAsksInOrder() {
        val platform = FakePlatform(35)
        platform.willGrant += listOf(FINE, COARSE, NOTIFICATIONS, BACKGROUND)
        platform.onAllFilesSettings = { platform.allFiles = true }
        val coordinator = coordinator(platform)

        val result = start { coordinator.requestForRecording() }
        assertEquals(PermissionDialog.AllFiles, coordinator.dialog.value)
        coordinator.answer(true)
        assertEquals(PermissionDialog.BackgroundLocation, coordinator.dialog.value)
        coordinator.answer(true)
        assertEquals(PermissionDialog.Battery, coordinator.dialog.value)
        coordinator.answer(false)

        assertTrue(result.getCompleted())
        assertNull(coordinator.dialog.value)
        assertEquals(
            listOf("allFiles", "request:ACCESS_FINE_LOCATION", "request:POST_NOTIFICATIONS", "request:ACCESS_BACKGROUND_LOCATION"),
            platform.calls,
        )
        assertTrue(missing.isEmpty())
    }

    @Test
    fun nothingIsAskedWhenEverythingIsGranted() {
        val platform = FakePlatform(35)
        platform.allFiles = true
        platform.battery = true
        platform.granted += listOf(FINE, COARSE, BACKGROUND, NOTIFICATIONS)
        val coordinator = coordinator(platform)
        assertTrue(run { coordinator.requestForRecording() })
        assertTrue(platform.calls.isEmpty())
    }

    @Test
    @Suppress("OPT_IN_USAGE")
    fun recordingStopsAtTheFirstMissingPermission() {
        val platform = FakePlatform(35)
        val coordinator = coordinator(platform)
        val result = start { coordinator.requestForRecording() }
        coordinator.answer(false)
        assertFalse(result.getCompleted())
        assertEquals(listOf(MissingPermission.FILES), missing)
        assertTrue(platform.calls.isEmpty())
    }

    @Test
    fun approximateLocationIsNotEnoughToRecord() {
        val platform = FakePlatform(35)
        platform.allFiles = true
        platform.willGrant += COARSE
        val coordinator = coordinator(platform)
        assertFalse(run { coordinator.requestForRecording() })
        assertEquals(LocationAccess.APPROXIMATE, coordinator.status.value.location)
        assertEquals(listOf(MissingPermission.PRECISE_LOCATION), missing)
    }

    @Test
    @Suppress("OPT_IN_USAGE")
    fun deniedNotificationsDoNotStopRecording() {
        val platform = FakePlatform(35)
        platform.allFiles = true
        platform.battery = true
        platform.granted += listOf(FINE, COARSE, BACKGROUND)
        val coordinator = coordinator(platform)
        assertTrue(run { coordinator.requestForRecording() })
        assertEquals(listOf("request:POST_NOTIFICATIONS"), platform.calls)
    }

    @Test
    @Suppress("OPT_IN_USAGE")
    fun blockedPermissionOpensTheSettingsInstead() {
        val platform = FakePlatform(35)
        val coordinator = coordinator(platform)
        assertFalse(run { coordinator.requestPreciseLocation() })

        // 系統仍願意顯示對話框時照常要求.
        platform.rationale += FINE
        assertFalse(run { coordinator.requestPreciseLocation() })
        assertEquals(2, platform.calls.size)

        platform.rationale.clear()
        platform.onAppSettings = { platform.granted += FINE }
        val result = start { coordinator.requestPreciseLocation() }
        assertEquals(PermissionDialog.Blocked(RuntimePermission.PRECISE_LOCATION), coordinator.dialog.value)
        coordinator.answer(true)
        assertTrue(result.getCompleted())
        assertEquals("appSettings", platform.calls.last())
    }

    @Test
    @Suppress("OPT_IN_USAGE")
    fun android10AsksForBackgroundWithTheSystemDialog() {
        val platform = FakePlatform(29)
        platform.granted += listOf(WRITE, FINE, COARSE)
        platform.willGrant += BACKGROUND
        val coordinator = coordinator(platform)
        val result = start { coordinator.requestForResuming() }
        assertEquals(PermissionDialog.BackgroundLocation, coordinator.dialog.value)
        coordinator.answer(true)
        assertTrue(result.getCompleted())
        assertEquals(listOf("request:ACCESS_BACKGROUND_LOCATION"), platform.calls)
    }

    @Test
    @Suppress("OPT_IN_USAGE")
    fun android10ShowsOnlyTheBlockedDialogWhenBackgroundIsBlocked() {
        val platform = FakePlatform(29)
        platform.granted += listOf(FINE, COARSE)
        asked.names += BACKGROUND
        val coordinator = coordinator(platform)
        val result = start { coordinator.requestBackgroundLocation() }
        assertEquals(PermissionDialog.Blocked(RuntimePermission.BACKGROUND_LOCATION), coordinator.dialog.value)
        coordinator.answer(false)
        assertFalse(result.getCompleted())
    }

    @Test
    fun android9GrantsBackgroundWithPreciseLocation() {
        val platform = FakePlatform(28)
        platform.granted += WRITE
        platform.willGrant += listOf(FINE, COARSE)
        platform.battery = true
        val coordinator = coordinator(platform)
        assertTrue(run { coordinator.requestForRecording() })
        assertTrue(coordinator.status.value.background)
        assertEquals(listOf("request:ACCESS_FINE_LOCATION"), platform.calls)
    }

    @Test
    fun android10UsesTheStoragePermission() {
        val platform = FakePlatform(29)
        platform.willGrant += WRITE
        val coordinator = coordinator(platform)
        assertTrue(run { coordinator.requireFiles() })
        assertEquals(listOf("request:WRITE_EXTERNAL_STORAGE"), platform.calls)
    }

    @Test
    fun cancelledBackgroundExplanationKeepsRecordingPaused() {
        val platform = FakePlatform(35)
        platform.granted += listOf(FINE, COARSE)
        val coordinator = coordinator(platform)
        val result = start { coordinator.requestForResuming() }
        coordinator.answer(false)
        assertTrue(result.isCompleted)
        assertEquals(listOf(MissingPermission.BACKGROUND_LOCATION), missing)
        assertTrue(platform.calls.isEmpty())
    }
}
