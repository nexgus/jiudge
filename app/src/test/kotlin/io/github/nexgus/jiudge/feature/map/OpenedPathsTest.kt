package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PlanSegment
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.FakePreferences
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.put
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.mapsforge.core.model.LatLong
import java.io.File

class OpenedPathsTest {
    @get:Rule
    val dirs = StorageRule()

    private val store = PathStore()
    private val settings = AppSettings(FakePreferences())
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private var granted = true

    @After
    fun tearDown() = scope.cancel()

    private fun create() = OpenedPaths(scope, settings, store, { granted }, Dispatchers.Unconfined)

    private fun line(vararg lats: Double) = lats.map { LatLong(it, 121.0) }

    private fun save(
        name: String,
        line: List<LatLong> = line(24.0, 24.01),
    ): String {
        val path = SavedPath(name, PathKind.PLAN, 1, SavedPath.ORIGIN_JIUDGE, segments = listOf(PlanSegment(line)))
        return store.saveNew(path, name)
    }

    private fun OpenedPaths.names() = paths.value.map { it.path.name }

    private fun written(): List<String> {
        val files = JSONObject(File(dirs.app, "state/opened.json").readText()).getJSONArray("paths")
        return List(files.length()) { files.getString(it) }
    }

    @Test
    fun `the latest opened path is on top and opening again moves it to the top`() =
        runBlocking {
            val (a, b) = listOf(save("a"), save("b"))
            val opened = create()
            opened.open(a)
            opened.open(b)
            assertEquals(listOf("a", "b"), opened.names())
            opened.open(a)
            assertEquals(listOf("b", "a"), opened.names())
            assertEquals(listOf(b, a), written())
            val top = opened.paths.value.last()
            assertEquals(1112.0, top.distanceM, 5.0)
        }

    @Test
    fun `opened paths are restored in order without the missing and damaged ones`() =
        runBlocking {
            val (a, b, c) = listOf(save("a"), save("b"), save("c"))
            create().apply { listOf(c, a, b).forEach { open(it) } }
            store.delete(a)
            dirs.jiudge.put("paths/$b", "damaged")
            val opened = create()
            opened.restore()
            assertEquals(listOf("c"), opened.names())
            assertEquals(listOf(c), written())
        }

    @Test
    fun `the list is kept until files can be read`() =
        runBlocking {
            val (a, b) = listOf(save("a"), save("b"))
            create().open(a)
            granted = false
            val opened = create()
            opened.restore()
            opened.closeAll()
            assertEquals(emptyList<String>(), opened.names())
            assertEquals(listOf(a), written())
            granted = true
            opened.open(b)
            assertEquals(listOf("a", "b"), opened.names())
        }

    @Test
    fun `a damaged list is treated as empty`() =
        runBlocking {
            for (text in listOf("{", """{"v":2,"paths":["a"]}""", """{"v":1}""")) {
                dirs.app.put("state/opened.json", text)
                assertEquals(emptyList<String>(), create().apply { restore() }.names())
            }
        }

    @Test
    fun `failing to open keeps the opened paths`() =
        runBlocking {
            val opened = create()
            opened.open(save("a"))
            dirs.jiudge.put("paths/bad.jsonl", "damaged")
            for ((file, code) in listOf("none.jsonl" to ErrorCode.NOT_FOUND, "bad.jsonl" to ErrorCode.UNREADABLE)) {
                assertEquals(code, assertThrows(JiudgeException::class.java) { runBlocking { opened.open(file) } }.code)
            }
            assertEquals(listOf("a"), opened.names())
        }

    @Test
    fun `renaming keeps the order and replacing moves to the top`() =
        runBlocking {
            val (a, b) = listOf(save("a"), save("b"))
            val opened = create()
            opened.open(a)
            opened.open(b)
            val renamed = store.rename(a, "c")
            opened.renamed(a, renamed)
            assertEquals(listOf("c", "b"), opened.names())
            val saved = store.replace(renamed, store.load(renamed), "d")
            opened.replaced(renamed, saved)
            assertEquals(listOf("b", "d"), opened.names())
            opened.replaced(null, save("e"))
            assertEquals(listOf("b", "d", "e"), opened.names())
            opened.deleted(b)
            assertEquals(listOf("d", "e"), opened.names())
            assertEquals(opened.paths.value.map { it.file }, written())
            opened.closeAll()
            assertEquals(emptyList<String>(), written())
        }

    @Test
    fun `events about a path that is not opened change nothing`() =
        runBlocking {
            val (a, b) = listOf(save("a"), save("b"))
            val opened = create()
            opened.open(a)
            opened.reload(b)
            opened.renamed(b, b)
            opened.close(b)
            opened.nextPass(b)
            assertEquals(listOf("a"), opened.names())
        }

    @Test
    fun `the top pass cycles and survives a reload`() =
        runBlocking {
            val back = save("back", line(24.0, 24.01, 24.0))
            val once = save("once")
            val opened = create()
            opened.open(back)
            opened.open(once)

            fun topPasses() = opened.paths.value.associate { it.path.name to it.topPass }
            assertEquals(listOf(2, 1), opened.paths.value.map { it.passCount })
            opened.nextPass(back)
            opened.nextPass(once)
            assertEquals(mapOf("back" to 2, "once" to 1), topPasses())
            opened.reload(back)
            assertEquals(2, topPasses()["back"])
            opened.nextPass(back)
            assertEquals(1, topPasses()["back"])
        }

    @Test
    fun `the slope hint is given once and only while the slope is off`() =
        runBlocking {
            val a = save("a")
            val opened = create()
            val shown = mutableListOf<ShownPath>()
            val collecting = launch(Dispatchers.Unconfined) { opened.shown.collect { shown += it } }
            settings.showSlope = true
            opened.open(a)
            settings.showSlope = false
            opened.open(a)
            opened.open(a)
            assertEquals(listOf(false, true, false), shown.map { it.hintSlope })
            collecting.cancel()
        }

    @Test
    fun `the id is kept while a path stays opened`() =
        runBlocking {
            val a = save("a")
            val opened = create()

            fun id() =
                opened.paths.value
                    .single()
                    .id
            opened.open(a)
            val first = id()
            opened.open(a)
            opened.reload(a)
            val renamed = store.rename(a, "b")
            opened.renamed(a, renamed)
            assertEquals(first, id())
            opened.replaced(renamed, renamed)
            assertNotEquals(first, id())
            val second = id()
            opened.close(renamed)
            opened.open(renamed)
            assertNotEquals(second, id())
        }
}
