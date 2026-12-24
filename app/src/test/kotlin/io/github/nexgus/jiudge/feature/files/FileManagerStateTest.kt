package io.github.nexgus.jiudge.feature.files

import io.github.nexgus.jiudge.app.Screen
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoMark
import io.github.nexgus.jiudge.core.paths.plan
import io.github.nexgus.jiudge.core.paths.track
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.FakePreferences
import io.github.nexgus.jiudge.core.storage.ManagerSort
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.has
import io.github.nexgus.jiudge.core.storage.put
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.feature.map.RecordingStatusRule
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mapsforge.core.model.LatLong
import java.io.File

private const val REC_ID = "20251219-104000-ab12"

class FileManagerStateTest {
    @get:Rule
    val dirs = StorageRule()

    @get:Rule
    internal val status = RecordingStatusRule()

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val navigator = ScreenNavigator().apply { reset(Screen.Map) }
    private val settings = AppSettings(FakePreferences())
    private val store = PathStore()
    private val opened = OpenedPaths(scope, store, { true }, Dispatchers.Unconfined)
    private val messages = mutableListOf<String>()

    @After
    fun tearDown() = scope.cancel()

    private fun create() = FileManagerState(scope, navigator, settings, store, opened, { messages += it }, Dispatchers.Unconfined)

    private fun shown() = create().also { navigator.open(Screen.Files) }

    private fun FileManagerState.names() = list.value.rows.map { it.name }

    private fun FileManagerState.row(name: String) = list.value.rows.single { it.name == name }

    @Test
    fun `every opening lists the current files and clears the search`() {
        store.saveNew(track(), "a")
        val state = shown()
        assertEquals(listOf("a"), state.names())
        state.search("x")
        assertEquals(Messages.Files.NO_MATCH, state.list.value.note)
        store.saveNew(track(), "b")
        dirs.jiudge.put("paths/壞-1.jsonl", "damaged")
        navigator.close()
        assertEquals("", state.list.value.query)
        navigator.open(Screen.Files)
        assertEquals(listOf("a", "b"), state.names())
        assertEquals(1, state.list.value.unreadable)
        assertTrue(dirs.app.walk().any { it.isFile && "readable" in it.readText() })
    }

    @Test
    fun `the search survives a visit to the statistics`() {
        store.saveNew(track(), "a")
        val state = shown()
        state.search("A")
        val file = state.row("a").file
        state.openStats(state.row("a"))
        assertEquals(Screen.Stats(StatsTarget.Saved(file)), navigator.current)
        store.saveNew(track(), "ab")
        navigator.close()
        assertEquals("A", state.list.value.query)
        assertEquals("統計畫面期間的改變", listOf("a", "ab"), state.names())
    }

    @Test
    fun `changes made elsewhere appear only while the screen is open`() {
        val state = create()
        store.saveNew(track(), "a")
        state.filesChanged()
        assertTrue(state.names().isEmpty())
        navigator.open(Screen.Files)
        store.saveNew(track(), "b")
        state.filesChanged()
        assertEquals(listOf("a", "b"), state.names())
    }

    @Test
    fun `the tab and the order are remembered`() {
        store.saveNew(plan(), "p")
        val state = shown()
        assertEquals(PathKind.TRACK, state.list.value.kind)
        assertEquals(ManagerSort.ADDED, state.list.value.sort)
        state.selectKind(PathKind.PLAN)
        state.selectSort(ManagerSort.ACTIVITY)
        assertEquals(listOf("p"), state.names())
        val next = create().list.value
        assertEquals(PathKind.PLAN, next.kind)
        assertEquals(ManagerSort.ACTIVITY, next.sort)
    }

    @Test
    fun `opening a path returns to the map`() {
        val file = store.saveNew(track(), "a")
        val state = shown()
        state.open(state.row("a"))
        assertEquals(Screen.Map, navigator.current)
        assertEquals(listOf(file), opened.paths.value.map { it.file })
    }

    @Test
    fun `the track being continued is already on the map`() {
        val file = store.saveNew(track(), "a")
        val state = shown()
        RecordingStatus.mutableSourceFile.value = file
        state.open(state.row("a"))
        assertEquals(Screen.Files, navigator.current)
        assertTrue(opened.paths.value.isEmpty())
        assertEquals(listOf(Messages.Files.ALREADY_ON_MAP), messages)
    }

    @Test
    fun `a path that cannot be opened keeps the screen and updates the list`() {
        val file = store.saveNew(track(), "a")
        val state = shown()
        val row = state.row("a")
        store.delete(file)
        state.open(row)
        assertEquals(FileDialog.Failed("無法開啟", ErrorCode.NOT_FOUND.reason), state.dialog.value)
        assertEquals(Screen.Files, navigator.current)
        assertTrue(state.names().isEmpty())
        state.dismissDialog()
        assertNull(state.dialog.value)
    }

    @Test
    fun `renaming updates the row and the opened path`() =
        runBlocking {
            val file = store.saveNew(track(), "a")
            opened.open(file)
            val state = shown()
            state.askRename(state.row("a"))
            assertEquals(FileDialog.Rename(file, "a"), state.dialog.value)
            state.rename("b")
            assertNull(state.dialog.value)
            assertEquals(listOf("已改名為「b」。"), messages)
            assertEquals(listOf("b"), state.names())
            assertEquals(listOf("b"), opened.paths.value.map { it.path.name })
            assertEquals(
                state.row("b").file,
                opened.paths.value
                    .single()
                    .file,
            )
        }

    @Test
    fun `a taken name keeps the input and asks again`() {
        val file = store.saveNew(track(), "a")
        store.saveNew(plan(), "b")
        val state = shown()
        state.askRename(state.row("a"))
        state.rename("b")
        assertEquals(FileDialog.Rename(file, "b", isError = true), state.dialog.value)
        assertTrue(messages.isEmpty())
        assertEquals(listOf("a"), state.names())
        state.rename("c")
        assertEquals(listOf("c"), state.names())
    }

    @Test
    fun `a failed renaming tells the reason and changes nothing`() {
        val file = store.saveNew(track(), "a")
        val state = shown()
        state.askRename(state.row("a"))
        store.lock(file)
        state.rename("b")
        assertEquals(FileDialog.Failed("改名失敗", ErrorCode.LOCKED.reason), state.dialog.value)
        assertEquals(listOf("a"), state.names())
        assertTrue(messages.isEmpty())
        store.unlock(file)
    }

    @Test
    fun `deleting removes the file from the list and the map`() =
        runBlocking {
            val file = store.saveNew(track(), "a")
            opened.open(file)
            val state = shown()
            state.askDelete(state.row("a"))
            val dialog = state.dialog.value as FileDialog.Delete
            assertEquals("確定要刪除「a」嗎？刪除後無法復原。它會從地圖上移除。", dialog.message())
            state.delete()
            assertNull(state.dialog.value)
            assertEquals(listOf("已刪除「a」。"), messages)
            assertTrue(state.names().isEmpty())
            assertTrue(opened.paths.value.isEmpty())
            assertFalse(File(dirs.jiudge, "paths/$file").exists())
        }

    @Test
    fun `the confirmation mentions the photos that go with the track`() {
        dirs.jiudge.put("photos/$REC_ID/1.jpg")
        val photo = PhotoMark("1.jpg", 0, LatLong(24.0, 121.0))
        store.saveNew(track(recId = REC_ID, photos = listOf(photo)), "a")
        val state = shown()
        state.askDelete(state.row("a"))
        assertEquals("確定要刪除「a」嗎？刪除後無法復原。它的照片也會一併刪除。", (state.dialog.value as FileDialog.Delete).message())
        state.dismissDialog()
        assertTrue(dirs.jiudge.has("photos/$REC_ID/1.jpg"))
        store.saveNew(track(recId = REC_ID, photos = listOf(photo)), "b")
        state.askDelete(state.row("a"))
        assertFalse((state.dialog.value as FileDialog.Delete).hasPhotos)
    }

    @Test
    fun `a failed deletion tells the reason and keeps the row`() {
        val file = store.saveNew(track(), "a")
        val state = shown()
        state.askDelete(state.row("a"))
        store.lock(file)
        state.delete()
        assertEquals(FileDialog.Failed("刪除失敗", ErrorCode.LOCKED.reason), state.dialog.value)
        assertEquals(listOf("a"), state.names())
        store.unlock(file)
    }

    @Test
    fun `leaving the screen closes the rename dialog`() {
        store.saveNew(track(), "a")
        val state = shown()
        state.askRename(state.row("a"))
        navigator.closeToMap()
        assertNull(state.dialog.value)
    }

    @Test
    fun `an unreadable folder is explained`() {
        val paths = File(dirs.jiudge, "paths").apply { mkdirs() }
        paths.setReadable(false)
        try {
            val list = shown().list.value
            assertTrue(list.isFailed)
            assertEquals(Messages.Permission.NO_FILE_ACCESS, list.note)
        } finally {
            paths.setReadable(true)
        }
    }
}
