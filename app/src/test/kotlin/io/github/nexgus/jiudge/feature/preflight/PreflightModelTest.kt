package io.github.nexgus.jiudge.feature.preflight

import io.github.nexgus.jiudge.app.LocationAccess
import io.github.nexgus.jiudge.app.PermissionStatus
import io.github.nexgus.jiudge.service.download.JobState
import io.github.nexgus.jiudge.service.download.Phase
import io.github.nexgus.jiudge.ui.Messages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PreflightModelTest {
    private val allGranted =
        PermissionStatus(
            files = true,
            location = LocationAccess.PRECISE,
            background = true,
            notifications = true,
            batteryUnrestricted = true,
        )
    private val noneGranted =
        PermissionStatus(
            files = false,
            location = LocationAccess.DENIED,
            background = false,
            notifications = false,
            batteryUnrestricted = false,
        )

    private fun model(
        permissions: PermissionStatus = allGranted,
        service: Boolean = true,
        label: String? = "v2026.12.01",
        version: MapVersionStatus = MapVersionStatus.UNKNOWN,
        update: JobState = JobState.Idle,
        ready: Boolean = false,
        sdk: Int = 35,
    ) = preflightModel(permissions, service, label, version, update, ready, sdk)

    private fun PreflightModel.item(id: PreflightItemId) = (required + recommended + map).single { it.id == id }

    @Test
    fun `items follow the order of the specification`() {
        val model = model()
        assertEquals(PreflightItemId.entries, (model.required + model.recommended + model.map).map { it.id })
    }

    @Test
    fun `recommended items do not affect required done`() {
        val permissions = allGranted.copy(notifications = false, batteryUnrestricted = false)
        val model = model(permissions)
        assertTrue(model.requiredDone)
        assertEquals(PreflightMark.WARNING, model.item(PreflightItemId.NOTIFICATIONS).mark)
        assertEquals(PreflightMark.WARNING, model.item(PreflightItemId.BATTERY).mark)
    }

    @Test
    fun `each required item blocks required done`() {
        assertFalse(model(allGranted.copy(files = false)).requiredDone)
        assertFalse(model(allGranted.copy(location = LocationAccess.APPROXIMATE)).requiredDone)
        assertFalse(model(allGranted.copy(background = false)).requiredDone)
        assertFalse(model(service = false).requiredDone)
    }

    @Test
    fun `completed items have no button except map version`() {
        val model = model()
        (model.required + model.recommended).forEach { assertNull(it.button) }
        assertEquals(Messages.Preflight.CHECK_UPDATE, model.item(PreflightItemId.MAP_VERSION).button)
    }

    @Test
    fun `background allow is disabled until precise location`() {
        val approximate = model(noneGranted.copy(location = LocationAccess.APPROXIMATE))
        assertEquals(Messages.Preflight.APPROXIMATE_ONLY, approximate.item(PreflightItemId.PRECISE_LOCATION).status)
        assertEquals(Messages.Preflight.ALLOW, approximate.item(PreflightItemId.PRECISE_LOCATION).button)
        assertFalse(approximate.item(PreflightItemId.BACKGROUND_LOCATION).buttonEnabled)

        val precise = model(noneGranted.copy(location = LocationAccess.PRECISE))
        assertTrue(precise.item(PreflightItemId.BACKGROUND_LOCATION).buttonEnabled)
    }

    @Test
    fun `android 9 background location follows precise location without button`() {
        val approximate = model(noneGranted.copy(location = LocationAccess.APPROXIMATE), sdk = 28)
        val row = approximate.item(PreflightItemId.BACKGROUND_LOCATION)
        assertEquals(Messages.Preflight.APPROXIMATE_ONLY, row.status)
        assertEquals(PreflightMark.ERROR, row.mark)
        assertNull(row.button)
        assertEquals(Messages.Preflight.ALLOW, model(noneGranted, sdk = 29).item(PreflightItemId.BACKGROUND_LOCATION).button)
    }

    @Test
    fun `map version follows the update`() {
        val checked = model(version = MapVersionStatus.NEWER)
        assertEquals(MapVersionAction.CHECK, checked.mapAction)
        assertNull(checked.item(PreflightItemId.MAP_VERSION).percent)

        // 下載期間即使另有等待套用的新版, 仍顯示進度.
        val running =
            model(version = MapVersionStatus.NEWER, update = JobState.Running("basemap", Phase.DOWNLOADING, 42, 1, 2), ready = true)
        assertEquals(MapVersionAction.CANCEL, running.mapAction)
        assertEquals(
            PreflightItem(
                PreflightItemId.MAP_VERSION,
                Messages.Preflight.MAP_VERSION,
                "正在下載底圖（42%）",
                PreflightMark.NONE,
                Messages.MapUpdate.CANCEL,
                percent = 42,
            ),
            running.item(PreflightItemId.MAP_VERSION),
        )

        val ready = model(label = null, update = JobState.ReadyToApply, ready = true)
        assertEquals(MapVersionAction.APPLY, ready.mapAction)
        assertEquals(ready, model(label = null, update = JobState.ReadyToApply))
        assertEquals(
            PreflightItem(
                PreflightItemId.MAP_VERSION,
                Messages.Preflight.MAP_VERSION,
                Messages.MapUpdate.READY,
                PreflightMark.NEW_VERSION,
                Messages.MapUpdate.APPLY,
            ),
            ready.item(PreflightItemId.MAP_VERSION),
        )
    }

    @Test
    fun `map version mark`() {
        fun mark(
            version: MapVersionStatus,
            label: String? = "v2026.12.01",
        ) = model(label = label, version = version).item(PreflightItemId.MAP_VERSION).mark

        assertEquals(PreflightMark.NONE, mark(MapVersionStatus.UNKNOWN))
        assertEquals(PreflightMark.DONE, mark(MapVersionStatus.UP_TO_DATE))
        assertEquals(PreflightMark.NEW_VERSION, mark(MapVersionStatus.NEWER))
        assertEquals(PreflightMark.NONE, mark(MapVersionStatus.NEWER, label = null))
        assertEquals(
            Messages.MapUpdate.VERSION_UNREADABLE,
            model(label = null).item(PreflightItemId.MAP_VERSION).status,
        )
    }
}
