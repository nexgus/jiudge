package io.github.nexgus.jiudge.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class StartupCleanupTest {
    @get:Rule
    val dirs = StorageRule()

    private val app get() = dirs.app

    private fun files(root: File): Set<String> =
        root
            .walk()
            .filter { it.isFile }
            .map { it.relativeTo(root).path }
            .toSet()

    @Test
    fun `temporary files in the Jiudge folder are deleted`() {
        val kept =
            setOf(
                "paths/上山-1.jsonl",
                "paths/.recording-1.jsonl",
                "paths/notes.tmp",
                "exports/上山.gpx",
                "exports/x.migrating",
                "photos/20251219-104000-abcd/a.jpg",
                "photos/20251219-104000-abcd/.a.jpg.1a2b3c4d.tmp",
                "plans/x.jsonl.tmp",
                "other/.x.jsonl.1a2b3c4d.tmp",
                ".outside.tmp",
            )
        val removed =
            setOf(
                "paths/.上山-1.jsonl.1a2b3c4d.tmp",
                "paths/上山-1.jsonl.tmp",
                "paths/.recording-1.jsonl.tmp",
                "paths/上山-1.jsonl.migrating",
                "plans/.上山-1.jsonl.1a2b3c4d.tmp",
                "tracks/.上山-1.jsonl.1a2b3c4d.tmp",
                "exports/.上山.gpx.1a2b3c4d.tmp",
            )
        (kept + removed).forEach { dirs.jiudge.put(it) }
        StartupCleanup.cleanJiudge(dirs.jiudge)
        assertEquals(kept, files(dirs.jiudge))
    }

    @Test
    fun `a finished temporary file of the previous version replaces the missing path`() {
        val content = "${LegacyFixture.header(1)}\n${LegacyFixture.point(2)}\n"
        dirs.jiudge.put("paths/lost-1.jsonl.tmp", content)
        dirs.jiudge.put("paths/torn-1.jsonl.tmp", content.dropLast(5))
        dirs.jiudge.put("paths/empty-1.jsonl.tmp", "")
        dirs.jiudge.put("paths/other-1.jsonl.tmp", "text\n")
        dirs.jiudge.put("paths/present-1.jsonl", "present")
        dirs.jiudge.put("paths/present-1.jsonl.tmp", content)
        StartupCleanup.cleanJiudge(dirs.jiudge)
        assertEquals(setOf("paths/lost-1.jsonl", "paths/present-1.jsonl"), files(dirs.jiudge))
        assertEquals(content, dirs.jiudge.resolve("paths/lost-1.jsonl").readText())
        assertEquals("present", dirs.jiudge.resolve("paths/present-1.jsonl").readText())
    }

    @Test
    fun `a missing Jiudge folder is not created`() {
        dirs.jiudge.deleteRecursively()
        StartupCleanup.cleanJiudge(dirs.jiudge)
        assertFalse(dirs.jiudge.exists())
    }

    @Test
    fun `share, video and temporary files in the app folder are deleted`() {
        val kept =
            setOf(
                "recording/journal.jsonl",
                "planning/draft.jsonl",
                "import/pending.gpx",
                "import/pending.json",
                "mapdata/basemap-1/a.zip.part",
                "mapdata/basemap-1/a.zip.part.meta",
                "state/opened.json",
            )
        val removed =
            setOf(
                "share/上山.gpx",
                "video/snapshot/photos/a.jpg",
                "video/out.mp4",
                "state/.opened.json.1a2b3c4d.tmp",
                "mapdata/.manifest.json.1a2b3c4d.tmp",
                "mapdata/basemap-1/..complete.json.1a2b3c4d.tmp",
            )
        (kept + removed).forEach { app.put(it) }
        StartupCleanup.cleanApp(app)
        assertEquals(kept, files(app))
        assertFalse(app.has("video/snapshot"))
    }

    private fun version(name: String) = app.put("mapdata/$name/data")

    private fun item(
        id: String,
        dir: String,
    ) = ManifestItem(id, dir, listOf(ManifestFile("data", 1)), emptyList())

    private fun versions() =
        File(app, "mapdata")
            .listFiles()!!
            .filter { it.isDirectory }
            .map { it.name }
            .sorted()

    @Test
    fun `versions older than the one in use are deleted and the newest unused one is kept`() {
        listOf("basemap-100", "basemap-200", "basemap-300", "basemap-400", "dem-50", "dem-60").forEach(::version)
        MapDataManifest.commitItem(item("basemap", "mapdata/basemap-200"))
        MapDataManifest.commitItem(item("dem", "mapdata/dem-60"))
        StartupCleanup.deleteOldVersions(app)
        assertEquals(listOf("basemap-200", "basemap-400", "dem-60"), versions())
    }

    @Test
    fun `n is compared as a number`() {
        listOf("basemap-999", "basemap-1000").forEach(::version)
        StartupCleanup.deleteOldVersions(app)
        assertEquals(listOf("basemap-1000"), versions())
    }

    @Test
    fun `both lists count as in use`() {
        listOf("basemap-100", "basemap-150", "basemap-200").forEach(::version)
        MapDataManifest.commitItem(item("basemap", "mapdata/basemap-100"))
        MapDataManifest.writePending(listOf(item("basemap", "mapdata/basemap-200")))
        StartupCleanup.deleteOldVersions(app)
        assertEquals(listOf("basemap-100", "basemap-200"), versions())
        MapDataManifest.applyPending()
        StartupCleanup.deleteOldVersions(app)
        assertEquals(listOf("basemap-200"), versions())
    }

    @Test
    fun `an unfinished update of the previous version's data is kept`() {
        listOf("basemap-100", "basemap-200").forEach(::version)
        MapDataManifest.commitItem(item("basemap", "map"))
        StartupCleanup.deleteOldVersions(app)
        assertEquals(listOf("basemap-200"), versions())
    }

    @Test
    fun `other folders and an unfinished first download are kept`() {
        listOf("routing-100", "other", "theme-x").forEach(::version)
        StartupCleanup.deleteOldVersions(app)
        assertEquals(listOf("other", "routing-100", "theme-x"), versions())
    }

    @Test
    fun `nothing is deleted when a list cannot be read`() {
        listOf("basemap-100", "basemap-200").forEach(::version)
        app.put("mapdata/manifest.json/child")
        assertTrue(runCatching { StartupCleanup.deleteOldVersions(app) }.isFailure)
        assertEquals(listOf("basemap-100", "basemap-200", "manifest.json"), versions())
    }
}
