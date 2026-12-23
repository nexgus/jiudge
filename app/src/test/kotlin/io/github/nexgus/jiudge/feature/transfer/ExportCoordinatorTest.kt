package io.github.nexgus.jiudge.feature.transfer

import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.track
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.has
import io.github.nexgus.jiudge.core.storage.put
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class ExportCoordinatorTest {
    @get:Rule
    val dirs = StorageRule()

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val io = QueuedDispatcher()
    private val store = PathStore()
    private val messages = mutableListOf<String>()
    private val shared = mutableListOf<File>()
    private var access = true
    private val exporter =
        ExportCoordinator(
            scope,
            store,
            object : ExportHost {
                override suspend fun requireFileAccess(): Boolean = access

                override fun shareGpx(file: File) {
                    shared += file
                }

                override fun showMessage(text: String) {
                    messages += text
                }
            },
            io,
        )

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `exporting replaces the previous file and tells its location`() {
        val file = store.saveNew(track(), "上山")
        dirs.jiudge.put("exports/上山.gpx", "old")
        exporter.exportGpx(file)
        val text = File(dirs.jiudge, "exports/上山.gpx").readText()
        assertTrue(text.contains("<trkpt"))
        assertEquals(1, messages.size)
        assertTrue(messages.single(), messages.single().startsWith("已存到 ") && "上山.gpx" in messages.single())
        assertFalse(exporter.busy.value)
        assertTrue(shared.isEmpty())
    }

    @Test
    fun `sharing opens the menu and replaces the previous shared file`() {
        exporter.shareGpx(store.saveNew(track(), "上山"))
        exporter.shareGpx(store.saveNew(track(), "下山"))
        assertEquals(listOf("上山.gpx", "下山.gpx"), shared.map { it.name })
        assertEquals(
            listOf("下山.gpx"),
            shared
                .last()
                .parentFile!!
                .list()!!
                .toList(),
        )
        assertTrue(shared.last().path.startsWith(dirs.app.path))
        assertFalse(dirs.jiudge.has("exports/下山.gpx"))
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `calls during an export are ignored`() {
        val (a, b) = listOf(store.saveNew(track(), "a"), store.saveNew(track(), "b"))
        io.isPaused = true
        exporter.exportGpx(a)
        assertTrue(exporter.busy.value)
        exporter.exportGpx(b)
        exporter.shareGpx(b)
        io.runAll()
        assertFalse(exporter.busy.value)
        assertEquals(1, messages.size)
        assertTrue(shared.isEmpty())
        assertFalse(dirs.jiudge.has("exports/b.gpx"))
    }

    @Test
    fun `a failure tells the reason and leaves no file`() {
        exporter.exportGpx("沒有-1.jsonl")
        assertEquals(ErrorCode.NOT_FOUND.reason, exporter.failure.value)
        assertFalse(exporter.busy.value)
        exporter.dismissFailure()
        assertNull(exporter.failure.value)

        val damaged = dirs.jiudge.put("paths/壞-1.jsonl", "damaged").name
        exporter.shareGpx(damaged)
        assertEquals(ErrorCode.UNREADABLE.reason, exporter.failure.value)
        assertTrue(shared.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `nothing is exported without file access`() {
        access = false
        exporter.exportGpx(store.saveNew(track(), "a"))
        assertFalse(dirs.jiudge.has("exports/a.gpx"))
        assertNull(exporter.failure.value)
        assertFalse(exporter.busy.value)
    }
}
