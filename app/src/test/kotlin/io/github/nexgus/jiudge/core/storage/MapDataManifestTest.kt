package io.github.nexgus.jiudge.core.storage

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import kotlin.concurrent.thread

class MapDataManifestTest {
    @get:Rule
    val dirs = StorageRule()

    private fun item(
        id: String,
        version: Long = 100,
        text: String = "content",
    ): ManifestItem {
        File(AppPaths.versionDir(id, version), "data.bin").apply { parentFile!!.mkdirs() }.writeText(text)
        return ManifestItem(
            id = id,
            dir = "mapdata/$id-$version",
            files = listOf(ManifestFile("data.bin", text.length.toLong())),
            sources = listOf(ManifestSource("$id.zip", 1_766_112_000_000L), ManifestSource("other", null)),
            label = if (id == MapDataManifest.THEME) "v2026.12.17" else null,
        )
    }

    private fun installAll() = MapDataManifest.ITEMS.forEach { MapDataManifest.commitItem(item(it)) }

    private fun missing() = MapDataManifest.missingItems(MapDataHealth)

    @Test
    fun `nothing installed`() {
        assertNull(MapDataManifest.current())
        assertNull(MapDataManifest.pending())
        assertFalse(MapDataManifest.applyPending())
        assertEquals(MapDataManifest.ITEMS, missing())
    }

    @Test
    fun `items are read back as written`() {
        val items = MapDataManifest.ITEMS.map { item(it) }
        items.reversed().forEach(MapDataManifest::commitItem)
        assertEquals(Manifest(items), MapDataManifest.current())
        assertEquals(emptyList<String>(), missing())
    }

    @Test
    fun `the file follows the documented format`() {
        MapDataManifest.commitItem(item(MapDataManifest.THEME))
        val json = JSONObject(AppPaths.manifest.readText())
        assertEquals(1, json.getInt("v"))
        val entry = json.getJSONArray("items").getJSONObject(0)
        assertEquals("theme", entry.getString("id"))
        assertEquals("mapdata/theme-100", entry.getString("dir"))
        assertEquals("v2026.12.17", entry.getString("label"))
        assertEquals("data.bin", entry.getJSONArray("files").getJSONObject(0).getString("path"))
        assertEquals(7, entry.getJSONArray("files").getJSONObject(0).getLong("size"))
        val sources = entry.getJSONArray("sources")
        assertEquals("theme.zip", sources.getJSONObject(0).getString("name"))
        assertEquals(1_766_112_000_000L, sources.getJSONObject(0).getLong("lastModified"))
        assertFalse(sources.getJSONObject(1).has("lastModified"))
    }

    @Test
    fun `commitItem replaces the same item and raises the generation`() {
        val before = MapDataManifest.generation.value
        MapDataManifest.commitItem(item(MapDataManifest.DEM, 100))
        MapDataManifest.commitItem(item(MapDataManifest.DEM, 200))
        assertEquals(before + 2, MapDataManifest.generation.value)
        assertEquals(
            "mapdata/dem-200",
            MapDataManifest
                .current()!!
                .items
                .single()
                .dir,
        )
    }

    @Test
    fun `pending holds the current items with the updated ones replaced until applied`() {
        installAll()
        val before = MapDataManifest.generation.value
        MapDataManifest.writePending(listOf(item(MapDataManifest.BASEMAP, 200)))
        assertEquals("mapdata/basemap-100", MapDataManifest.current()!!.item("basemap")!!.dir)
        assertEquals(before, MapDataManifest.generation.value)
        assertEquals(4, MapDataManifest.pending()!!.items.size)

        assertTrue(MapDataManifest.applyPending())
        assertEquals("mapdata/basemap-200", MapDataManifest.current()!!.item("basemap")!!.dir)
        assertEquals("mapdata/theme-100", MapDataManifest.current()!!.item("theme")!!.dir)
        assertEquals(before + 1, MapDataManifest.generation.value)
        assertNull(MapDataManifest.pending())
        assertFalse(MapDataManifest.applyPending())
    }

    @Test
    fun `a damaged pending file never replaces the manifest`() {
        installAll()
        AppPaths.pendingManifest.writeText("""{"v":1,"items":[{"id":"basemap"""")
        assertNull(MapDataManifest.pending())
        assertFalse(MapDataManifest.applyPending())
        assertEquals(4, MapDataManifest.current()!!.items.size)
    }

    @Test
    fun `a damaged manifest counts as absent`() {
        val damaged =
            listOf("", "{", "[]", """{"v":2,"items":[]}""", """{"v":1}""", """{"v":1,"items":[1]}""", """{"v":1,"items":[{"id":"x"}]}""")
        for (text in damaged) {
            dirs.app.put("mapdata/manifest.json", text)
            assertNull(text, MapDataManifest.current())
            assertEquals(MapDataManifest.ITEMS, missing())
        }
    }

    @Test
    fun `an unreadable manifest is not overwritten by a single item`() {
        // 以資料夾佔用檔名, 使讀取失敗而不是內容無法解析.
        dirs.app.put("mapdata/manifest.json/child")
        assertNull(MapDataManifest.current())
        assertThrows(JiudgeException::class.java) { MapDataManifest.commitItem(item(MapDataManifest.DEM)) }
    }

    @Test
    fun `missingItems reports wrong sizes and absent files`() {
        installAll()
        dirs.app.put("mapdata/theme-100/data.bin", "truncated!")
        File(dirs.app, "mapdata/dem-100/data.bin").delete()
        assertEquals(listOf("theme", "dem"), missing())
    }

    @Test
    fun `missingItems reports items recorded as unreadable`() {
        installAll()
        MapDataHealth.markUnreadable(MapDataManifest.ROUTING)
        assertEquals(listOf("routing"), missing())
    }

    @Test
    fun `an unreadable record is kept once and read by the next process`() {
        installAll()
        repeat(2) { MapDataHealth.markUnreadable(MapDataManifest.BASEMAP) }
        val json = JSONObject(AppPaths.unreadable.readText())
        assertEquals(1, json.getInt("v"))
        val entry = json.getJSONArray("items").getJSONObject(0)
        assertEquals(1, json.getJSONArray("items").length())
        assertEquals("basemap", entry.getString("id"))
        assertEquals("mapdata/basemap-100", entry.getString("dir"))
        assertEquals(setOf("basemap"), MapDataHealth.unreadableItems())
    }

    @Test
    fun `records of a replaced folder are deleted`() {
        installAll()
        MapDataHealth.markUnreadable(MapDataManifest.BASEMAP)
        MapDataHealth.markUnreadable(MapDataManifest.THEME)
        MapDataManifest.commitItem(item(MapDataManifest.BASEMAP, 200))
        assertEquals(setOf("theme"), MapDataHealth.unreadableItems())
        assertFalse(AppPaths.unreadable.readText().contains("basemap"))
        assertEquals(listOf("theme"), missing())
    }

    @Test
    fun `items that are not installed and the DEM are not recorded`() {
        MapDataHealth.markUnreadable(MapDataManifest.BASEMAP)
        installAll()
        MapDataHealth.markUnreadable(MapDataManifest.DEM)
        assertFalse(AppPaths.unreadable.exists())
        assertEquals(emptySet<String>(), MapDataHealth.unreadableItems())
    }

    @Test
    fun `a damaged record or a failed write does not throw`() {
        installAll()
        AppPaths.unreadable.writeText("{")
        assertEquals(emptySet<String>(), MapDataHealth.unreadableItems())
        AppPaths.unreadable.delete()
        dirs.app.put("mapdata/unreadable.json/child")
        MapDataHealth.markUnreadable(MapDataManifest.BASEMAP)
        assertEquals(emptySet<String>(), MapDataHealth.unreadableItems())
    }

    @Test
    fun `concurrent commits do not lose items`() {
        val items = MapDataManifest.ITEMS.map { item(it) }
        repeat(20) {
            AppPaths.manifest.delete()
            items.map { thread { MapDataManifest.commitItem(it) } }.forEach { it.join() }
            assertEquals(4, MapDataManifest.current()!!.items.size)
        }
    }
}
