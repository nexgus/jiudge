package io.github.nexgus.jiudge.app

import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.FakePreferences
import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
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
    private var conversions = 0

    private val launch =
        LaunchCoordinator(
            navigator = navigator,
            settings = settings,
            convertLegacyRecording = {
                conversions++
                true
            },
            awaitStartup = {},
            io = Dispatchers.Unconfined,
        )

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
    fun `legacy recordings are converted only with file access`() =
        runBlocking {
            launch.onResume(filesGranted = false)
            assertEquals(0, conversions)
            launch.onResume(filesGranted = true)
            assertEquals(1, conversions)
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
