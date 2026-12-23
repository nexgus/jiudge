package io.github.nexgus.jiudge.feature.preflight

import io.github.nexgus.jiudge.app.AskedPermissions
import io.github.nexgus.jiudge.app.PermissionCoordinator
import io.github.nexgus.jiudge.app.PermissionDialog
import io.github.nexgus.jiudge.app.PermissionPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreflightStateTest {
    private val platform =
        object : PermissionPlatform {
            var settingsOpened = 0

            override val sdkInt = 35

            override fun isGranted(permission: String) = false

            override fun shouldShowRationale(permission: String) = false

            override fun isAllFilesGranted() = false

            override fun areNotificationsEnabled() = false

            override fun isBatteryUnrestricted() = false

            override suspend fun requestPermissions(permissions: List<String>) = Unit

            override suspend fun openAllFilesSettings() {
                settingsOpened++
            }

            override suspend fun openAppSettings() = Unit

            override suspend fun openBatteryDialog() = Unit
        }
    private val asked =
        object : AskedPermissions {
            override fun contains(permission: String) = false

            override fun add(permission: String) = Unit
        }
    private val coordinator = PermissionCoordinator(platform, asked) {}
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private var label = "v2026.12.01"
    private val generation = MutableStateFlow(0)
    private val state =
        PreflightState(coordinator, scope, MutableStateFlow(true), { label }, Dispatchers.Unconfined, generation)

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `repeated taps while requesting do not queue another dialog`() {
        state.allow(PreflightItemId.FILES)
        state.allow(PreflightItemId.FILES)
        state.allow(PreflightItemId.BATTERY)
        assertEquals(PermissionDialog.AllFiles, coordinator.dialog.value)

        coordinator.answer(true)
        assertNull(coordinator.dialog.value)
        assertEquals(1, platform.settingsOpened)

        state.allow(PreflightItemId.BATTERY)
        assertEquals(PermissionDialog.Battery, coordinator.dialog.value)
    }

    @Test
    fun `map version follows manifest changes`() {
        assertEquals("v2026.12.01", state.mapLabel.value)
        label = "v2027.01.01"
        generation.value = 1
        assertEquals("v2027.01.01", state.mapLabel.value)
    }
}
