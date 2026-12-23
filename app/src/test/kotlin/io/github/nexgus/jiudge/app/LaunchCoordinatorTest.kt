package io.github.nexgus.jiudge.app

import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.FakePreferences
import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.MapDataManifest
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

    private val launch =
        LaunchCoordinator(
            navigator = navigator,
            settings = settings,
            convertLegacyRecording = {
                events += "convert"
                true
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

    @After
    fun tearDown() = scope.cancel()

    @Before
    fun setUp() {
        AppPaths.setRoot(folder.root)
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
            launch.onResume(filesGranted = false)
            assertTrue(events.isEmpty())
            launch.onResume(filesGranted = true)
            assertEquals(listOf("convert", "restore"), events)
        }

    @Test
    fun `the draft is offered on the map before the pending import`() {
        draftAnswer = CompletableDeferred()
        navigator.reset(Screen.Map)
        navigator.open(Screen.Preflight)
        scope.launch { launch.followMap() }
        assertTrue(events.isEmpty())
        navigator.close()
        assertEquals(listOf("draft"), events)
        draftAnswer!!.complete(Unit)
        assertEquals(listOf("draft", "import"), events)
        navigator.open(Screen.Files)
        navigator.close()
        assertEquals("only once", listOf("draft", "import"), events)
    }

    @Test
    fun `the draft is offered again when map data changes`() {
        navigator.reset(Screen.Map)
        scope.launch { launch.followMap() }
        navigator.open(Screen.Files)
        MapDataManifest.commitItem(install(MapDataManifest.ITEMS.first(), 1))
        assertEquals(listOf("draft", "import"), events)
        navigator.close()
        assertEquals(listOf("draft", "import", "draft"), events)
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
