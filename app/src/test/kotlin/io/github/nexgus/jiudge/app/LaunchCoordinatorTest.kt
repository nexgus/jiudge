package io.github.nexgus.jiudge.app

import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.FakePreferences
import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.feature.map.RecordingStatusRule
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.service.recording.RecoveryInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LaunchCoordinatorTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val navigator = ScreenNavigator()
    private val settings = AppSettings(FakePreferences(mapOf("preflight_auto_shown" to true)))
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val events = mutableListOf<String>()
    private var draftAnswer: CompletableDeferred<Unit>? = null
    private var recoveryAnswer: CompletableDeferred<Unit>? = null
    private var hasLegacy = true
    private var deletion: CompletableDeferred<Unit>? = null
    private var location = LocationAccess.PRECISE
    private val bound = mutableListOf<Boolean>()

    private val launcher =
        object : RecordingLauncher {
            override fun recover() {
                events += "recover"
            }

            override fun checkPhotos() {
                events += "check photos"
            }

            override fun setBound(bound: Boolean) {
                this@LaunchCoordinatorTest.bound += bound
            }
        }

    @get:Rule
    internal val status = RecordingStatusRule()

    private val launch =
        LaunchCoordinator(
            navigator = navigator,
            settings = settings,
            recording = launcher,
            offerRecovered = {
                events += "recovered"
                recoveryAnswer?.await()
            },
            tellVideoResult = { events += "video" },
            convertLegacyRecording = {
                events += "convert"
                hasLegacy
            },
            deletePhotoCopies = {
                events += "delete copies"
                deletion?.await()
            },
            restorePaths = { events += "restore" },
            offerDraft = {
                events += "draft"
                draftAnswer?.await()
            },
            importPending = { events += "import" },
            awaitStartup = {},
            io = Dispatchers.Unconfined,
        )

    private suspend fun resume(filesGranted: Boolean) =
        launch.onResume(PermissionStatus(filesGranted, location, background = false, notifications = true, batteryUnrestricted = true))

    @After
    fun tearDown() = scope.cancel()

    @Before
    fun setUp() {
        AppPaths.setRoot(folder.root)
        RecordingStatus.mutableRecoveryChecked.value = true
    }

    @Test
    fun `the download screen is shown when nothing is installed`() =
        runBlocking {
            launch.start()
            assertEquals(Screen.Download, navigator.current)
        }

    @Test
    fun `the download screen is shown when one item is incomplete`() =
        runBlocking {
            MapDataManifest.ITEMS.forEach { MapDataManifest.commitItem(install(it, 1)) }
            File(AppPaths.versionDir(MapDataManifest.ITEMS.last(), 1), "data").delete()
            launch.start()
            assertEquals(Screen.Download, navigator.current)
        }

    @Test
    fun `the map screen is shown when every item is complete`() =
        runBlocking {
            MapDataManifest.ITEMS.forEach { MapDataManifest.commitItem(install(it, 1)) }
            launch.start()
            assertEquals(Screen.Map, navigator.current)
        }

    @Test
    fun `the preflight check opens once when the first download finished without the download screen`() =
        runBlocking {
            settings.preflightAutoShown = false
            launch.start()
            assertFalse(settings.preflightAutoShown)
            MapDataManifest.ITEMS.forEach { MapDataManifest.commitItem(install(it, 1)) }
            launch.start()
            assertEquals(listOf(Screen.Map, Screen.Preflight), navigator.stack.value)
            launch.start()
            assertEquals(listOf<Screen>(Screen.Map), navigator.stack.value)
        }

    @Test
    fun `the pending manifest is applied before the check`() =
        runBlocking {
            MapDataManifest.writePending(MapDataManifest.ITEMS.map { install(it, 2) })
            launch.start()
            assertEquals(Screen.Map, navigator.current)
            assertFalse(AppPaths.pendingManifest.exists())
            assertTrue(MapDataManifest.current()!!.items.all { it.dir.endsWith("-2") })
        }

    @Test
    fun `conversion and restoration wait for file access`() =
        runBlocking {
            resume(filesGranted = false)
            assertTrue(events.isEmpty())
            resume(filesGranted = true)
            assertEquals(listOf("convert", "recover", "restore"), events - "delete copies")
        }

    @Test
    fun `an old recording is converted only when nothing is being recorded`() =
        runBlocking {
            hasLegacy = false
            resume(filesGranted = true)
            assertEquals("nothing to recover", listOf("convert", "restore"), events - "delete copies")
            events.clear()
            RecordingStatus.mutableState.value = RecState.RECORDING
            RecordingStatus.mutableForeground.value = true
            resume(filesGranted = true)
            assertEquals(listOf("restore"), events - "delete copies")
        }

    @Test
    fun `the notification is posted again only when a permission changed`() =
        runBlocking {
            resume(filesGranted = false)
            RecordingStatus.mutableState.value = RecState.PAUSED
            RecordingStatus.mutableForeground.value = true
            resume(filesGranted = false)
            assertTrue(events.isEmpty())
            location = LocationAccess.APPROXIMATE
            resume(filesGranted = false)
            assertEquals(listOf("recover"), events)
        }

    @Test
    fun `a recovered recording outside the foreground is tried again once location is granted`() =
        runBlocking {
            RecordingStatus.mutableState.value = RecState.PAUSED
            location = LocationAccess.DENIED
            resume(filesGranted = false)
            assertTrue(events.isEmpty())
            location = LocationAccess.APPROXIMATE
            resume(filesGranted = false)
            assertEquals(listOf("recover"), events)
        }

    @Test
    fun `the recovery is requested again until it was checked`() {
        RecordingStatus.mutableRecoveryChecked.value = false
        navigator.reset(Screen.Map)
        scope.launch { launch.followMap() }
        location = LocationAccess.DENIED
        scope.launch { resume(filesGranted = false) }
        scope.launch { resume(filesGranted = true) }
        assertEquals(listOf("recover", "recover"), events - "delete copies")
        events.clear()
        hasLegacy = false
        RecordingStatus.mutableRecoveryChecked.value = true
        assertEquals(setOf("recovered", "draft", "import", "video", "convert", "restore"), events.toSet())
        events.clear()
        runBlocking { resume(filesGranted = false) }
        assertTrue(events.isEmpty())
    }

    @Test
    fun `the photo copies are deleted with access, whatever the recording, without delaying the rest`() {
        deletion = CompletableDeferred()
        RecordingStatus.mutableState.value = RecState.RECORDING
        RecordingStatus.mutableForeground.value = true
        scope.launch { resume(filesGranted = false) }
        assertFalse("delete copies" in events)
        scope.launch { resume(filesGranted = true) }
        assertEquals(setOf("delete copies", "restore"), events.toSet() - "recover")
    }

    @Test
    fun `the service is held only until it is in the foreground`() {
        scope.launch { launch.holdRecording() }
        RecordingStatus.mutableState.value = RecState.PAUSED
        RecordingStatus.mutableForeground.value = true
        assertEquals(listOf(false, true, false), bound)
    }

    @Test
    fun `a video finished in the background is told on start after the first entry`() {
        launch.onStart()
        assertTrue(events.isEmpty())
        navigator.reset(Screen.Map)
        scope.launch { launch.followMap() }
        events.clear()
        RecordingStatus.mutableState.value = RecState.RECORDING
        launch.onStart()
        assertEquals(listOf("check photos", "video"), events)
    }

    @Test
    fun `a finished video is told only after the first entry`() {
        launch.onVideoFinished()
        assertTrue(events.isEmpty())
        navigator.reset(Screen.Map)
        scope.launch { launch.followMap() }
        events.clear()
        launch.onVideoFinished()
        assertEquals(listOf("video"), events)
    }

    @Test
    fun `a recording recovered later is asked after returning to the map`() {
        navigator.reset(Screen.Map)
        scope.launch { launch.followRecovered() }
        scope.launch { launch.followMap() }
        navigator.open(Screen.Preflight)
        events.clear()
        RecordingStatus.mutableRecovered.value = RecoveryInfo(1, 1.0)
        assertTrue(events.isEmpty())
        navigator.close()
        assertEquals(listOf("recovered"), events)
    }

    @Test
    fun `the unsaved recording is handled first`() {
        recoveryAnswer = CompletableDeferred()
        navigator.reset(Screen.Map)
        scope.launch { launch.followMap() }
        assertEquals(listOf("recovered"), events)
        recoveryAnswer!!.complete(Unit)
        assertEquals(listOf("recovered", "draft", "import", "video"), events)
    }

    @Test
    fun `the draft is offered on the map before the pending import`() {
        draftAnswer = CompletableDeferred()
        navigator.reset(Screen.Map)
        navigator.open(Screen.Preflight)
        scope.launch { launch.followMap() }
        assertTrue(events.isEmpty())
        navigator.close()
        assertEquals(listOf("recovered", "draft"), events)
        draftAnswer!!.complete(Unit)
        assertEquals(listOf("recovered", "draft", "import", "video"), events)
        navigator.open(Screen.Files)
        navigator.close()
        assertEquals("only once", listOf("recovered", "draft", "import", "video"), events)
    }

    @Test
    fun `the draft is offered again when map data changes`() {
        navigator.reset(Screen.Map)
        scope.launch { launch.followMap() }
        navigator.open(Screen.Files)
        MapDataManifest.commitItem(install(MapDataManifest.ITEMS.first(), 1))
        events.clear()
        navigator.close()
        assertEquals(listOf("draft"), events)
    }

    private fun install(
        id: String,
        startedAt: Long,
    ): ManifestItem {
        val dir = AppPaths.versionDir(id, startedAt).apply { mkdirs() }
        File(dir, "data").writeText("x")
        return ManifestItem(
            id = id,
            dir = dir.relativeTo(AppPaths.root).path,
            files = listOf(ManifestFile("data", 1)),
            sources = emptyList(),
            label = null,
        )
    }
}
