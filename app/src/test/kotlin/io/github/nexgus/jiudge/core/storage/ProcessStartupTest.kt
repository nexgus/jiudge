package io.github.nexgus.jiudge.core.storage

import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.IOException
import java.io.InputStream

class ProcessStartupTest {
    @get:Rule
    val dirs = StorageRule()

    private val start = 1_766_112_000_000L
    private var prefs = FakePreferences()

    private fun work(
        access: Boolean = true,
        openAsset: (String) -> InputStream = { "asset $it".byteInputStream() },
    ) = StartupWork(dirs.app, dirs.jiudge.takeIf { access }, AppSettings(prefs), openAsset)

    /** 先前版本的資料, 加上本版每一種須清除的殘留. */
    private fun installEverything() {
        dirs.reset()
        prefs = FakePreferences(mapOf("video_active" to "上山-1.jsonl", "show_slope" to true))
        LegacyFixture.installAll(dirs.app)
        val recording = listOf(LegacyFixture.header(start), LegacyFixture.point(start + 1_000)).joinToString("\n")
        LegacyFixture.installRecording(dirs.jiudge, start, recording)
        LegacyFixture.installRecording(dirs.jiudge, start - 1, LegacyFixture.header(start - 1), age = 1)
        dirs.jiudge.put("paths/上山-1.jsonl")
        dirs.jiudge.put("paths/上山-1.jsonl.tmp")
        dirs.jiudge.put("exports/.a.gpx.1a2b3c4d.tmp")
        dirs.app.put("share/a.gpx")
        dirs.app.put("mapdata/basemap-100/a.part")
        dirs.app.put("mapdata/basemap-200/a.part")
        dirs.app.put("routing-profiles/hiking-mountain.brf", "stale")
    }

    private fun state() = dirs.snapshot() to prefs.all

    @Test
    fun `data of the previous version is converted and leftovers are removed`() {
        installEverything()
        work().run()
        val files =
            dirs
                .snapshot()
                .filterValues { it != null }
                .keys
                .filterNot { it.startsWith("app/map/") || it.startsWith("app/brouter/") }
        assertEquals(
            setOf(
                "app/mapdata/manifest.json",
                "app/mapdata/basemap-200/a.part",
                "app/recording/journal.jsonl",
                "app/routing-profiles/hiking-mountain.brf",
                "app/routing-profiles/hiking-mountain-tough.brf",
                "Jiudge/paths/上山-1.jsonl",
            ),
            files.toSet(),
        )
        assertEquals("asset hiking-mountain.brf", File(AppPaths.routingProfiles, "hiking-mountain.brf").readText())
        assertEquals(emptyList<String>(), MapDataManifest.missingItems(MapDataHealth))
        assertEquals(VideoResult.Failed(ErrorCode.INTERRUPTED), AppSettings(prefs).videoResult)
        assertTrue(AppSettings(prefs).showSlope)
        assertTrue(AppSettings(prefs).preflightAutoShown)
    }

    @Test
    fun `the preflight check still opens after a download that was not finished in the previous version`() {
        LegacyFixture.installAll(dirs.app)
        File(dirs.app, "brouter").deleteRecursively()
        work().run()
        assertFalse(AppSettings(prefs).preflightAutoShown)
    }

    @Test
    fun `being killed after any step gives the same result as a single run`() {
        installEverything()
        work().run()
        val expected = state()
        for (count in 0..work().steps.size) {
            installEverything()
            work().steps.take(count).forEach { it() }
            work().run()
            assertEquals("killed after $count steps", expected, state())
        }
    }

    @Test
    fun `being killed before the version record is deleted gives the same result`() {
        installEverything()
        work().run()
        val expected = state()
        installEverything()
        work().steps.first().invoke()
        LegacyFixture.installVersions(dirs.app)
        work().run()
        assertEquals(expected, state())
    }

    @Test
    fun `being killed while writing the converted files gives the same result`() {
        installEverything()
        work().run()
        val expected = state()
        installEverything()
        dirs.app.put("mapdata/.manifest.json.1a2b3c4d.tmp", "{")
        dirs.app.put("recording/.journal.jsonl.1a2b3c4d.tmp", "{")
        work().run()
        assertEquals(expected, state())
    }

    @Test
    fun `being killed before the old recordings are deleted gives the same result`() {
        installEverything()
        val old = JiudgeDirs.paths().listFiles { f -> f.name.startsWith(".recording-") }!!.associate { it.name to it.readText() }
        LegacyRecording.convert(dirs.jiudge, AppPaths.journal)
        val journal = AppPaths.journal.readText()
        old.forEach { (name, text) -> dirs.jiudge.put("paths/$name", text) }
        work().run()
        assertEquals(journal, AppPaths.journal.readText())
        assertTrue(old.keys.none { File(JiudgeDirs.paths(), it).exists() })
    }

    @Test
    fun `without storage access the Jiudge folder is untouched until access is granted`() {
        installEverything()
        val before = dirs.snapshot().filterKeys { it.startsWith("Jiudge") }
        work(access = false).run()
        assertEquals(before, dirs.snapshot().filterKeys { it.startsWith("Jiudge") })
        assertFalse(AppPaths.journal.exists())
        assertTrue(AppPaths.manifest.exists())

        assertTrue(LegacyRecording.convert(dirs.jiudge, AppPaths.journal))
        assertFalse(LegacyRecording.convert(dirs.jiudge, AppPaths.journal))
    }

    @Test
    fun `one failing step does not stop the others`() {
        installEverything()
        dirs.app.put("recording", "a file in the way")
        work { throw IOException("asset") }.run()
        assertTrue(AppPaths.manifest.exists())
        assertFalse(dirs.app.has("share/a.gpx"))
        assertFalse(dirs.jiudge.has("paths/上山-1.jsonl.tmp"))
        assertTrue(dirs.jiudge.has("paths/.recording-$start.jsonl"))
        assertEquals("stale", File(AppPaths.routingProfiles, "hiking-mountain.brf").readText())
        assertEquals(VideoResult.Failed(ErrorCode.INTERRUPTED), AppSettings(prefs).videoResult)
    }

    @Test
    fun `a new installation only gets the routing profiles`() {
        work().run()
        assertEquals(
            setOf("app/routing-profiles/hiking-mountain.brf", "app/routing-profiles/hiking-mountain-tough.brf"),
            dirs.snapshot().filterValues { it != null }.keys,
        )
        assertEquals(emptyMap<String, Any>(), prefs.all)
    }

    @Test
    fun `waiters are released when the work ends`() =
        runBlocking {
            val gate = StartupGate()
            val waiter = async { gate.await() }
            yield()
            assertFalse(waiter.isCompleted)
            gate.open {}
            withTimeout(5_000) { waiter.await() }
            gate.await()
        }

    @Test
    fun `waiters are released when the work fails`() =
        runBlocking {
            for (failure in listOf(IllegalStateException(), OutOfMemoryError())) {
                val gate = StartupGate()
                gate.open { throw failure }
                withTimeout(5_000) { gate.await() }
            }
        }
}
