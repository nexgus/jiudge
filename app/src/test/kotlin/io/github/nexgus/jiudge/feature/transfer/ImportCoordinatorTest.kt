package io.github.nexgus.jiudge.feature.transfer

import io.github.nexgus.jiudge.app.Screen
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.TimeProblem
import io.github.nexgus.jiudge.core.paths.plan
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.has
import io.github.nexgus.jiudge.core.storage.put
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.SequenceInputStream

private const val NOW = 1_797_000_000_000L
private const val PENDING = "import/pending.gpx"

class ImportCoordinatorTest {
    @get:Rule
    val dirs = StorageRule()

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val io = QueuedDispatcher()
    private val store = PathStore()

    @After
    fun tearDown() = scope.cancel()

    /** 一次行程執行. [ready] 為 true 時已完成第一次進入地圖畫面的處理. */
    private inner class App(
        ready: Boolean = true,
        root: Screen = Screen.Map,
    ) : ImportHost {
        val navigator = ScreenNavigator().apply { reset(root) }
        val opened = OpenedPaths(scope, store, { access }, Dispatchers.Unconfined)
        val messages = mutableListOf<String>()
        var access = true
        var accessAnswer = CompletableDeferred(true)
        var status = MapStatus()
        var leaves = 0
        val importer = ImportCoordinator(scope, navigator, store, opened, this, awaitStartup = {}, now = { NOW }, io = io)
        val dialog get() = importer.dialog.value
        val name get() = (dialog as ImportDialog.Name).name
        val pendingDone = CompletableDeferred<Unit>()

        init {
            if (ready) launchPending()
        }

        fun launchPending() {
            scope.launch {
                importer.importPending()
                pendingDone.complete(Unit)
            }
        }

        fun change(status: MapStatus) {
            this.status = status
            importer.setMapStatus(status)
        }

        override fun hasFileAccess(): Boolean = access

        override suspend fun requireFileAccess(): Boolean = access || accessAnswer.await()

        override fun leaveMapMode() {
            leaves++
            change(status.copy(mode = MapMode.MAP))
        }

        override fun showMessage(text: String) {
            messages += text
        }
    }

    private class Source(
        private val content: () -> InputStream,
        private val name: String? = "下載的檔案.gpx",
        private val size: Long? = null,
    ) : GpxSource {
        var opens = 0

        constructor(text: String, name: String? = "下載的檔案.gpx") : this({ text.byteInputStream() }, name)

        override fun displayName(): String? = name

        override fun size(): Long? = size

        override fun open(): InputStream {
            opens++
            return content()
        }
    }

    private fun gpx(
        name: String? = null,
        points: Int = 3,
        timed: Boolean = true,
    ): String {
        val list =
            (0 until points).joinToString("") {
                val time = if (timed) "<time>2025-12-19T00:00:0${it}Z</time>" else ""
                """<trkpt lat="24.${it}1" lon="121.0">$time</trkpt>"""
            }
        val title = name?.let { "<name>$it</name>" }.orEmpty()
        return "<gpx><trk>$title<trkseg>$list</trkseg></trk></gpx>"
    }

    private fun hasCopy() = dirs.app.has(PENDING) || dirs.app.has("import/pending.json") || pendingFiles().isNotEmpty()

    private fun pendingFiles() =
        File(dirs.app, "import")
            .list()
            .orEmpty()
            .filter { "pending" in it }

    private fun saved() = store.list().paths

    private fun App.assertFailed(text: String) {
        assertEquals(ImportDialog.Failed("無法匯入", text), dialog)
        assertFalse(hasCopy())
        assertTrue(saved().isEmpty())
    }

    @Test
    fun `a file from another app is read at once and imported under the confirmed name`() {
        val app = App()
        app.importer.receive(Source(gpx("合歡山")))
        assertEquals(ImportDialog.Name("合歡山"), app.dialog)
        app.importer.confirm("合歡北峰")
        assertNull(app.dialog)
        val path = saved().single()
        assertEquals("合歡北峰", path.name)
        assertEquals(PathKind.TRACK, path.kind)
        assertEquals(SavedPath.ORIGIN_IMPORT, path.origin)
        assertEquals(NOW, path.createdAt)
        assertEquals(
            listOf(path.file),
            app.opened.paths.value
                .map { it.file },
        )
        assertEquals(listOf("已匯入「合歡北峰」。"), app.messages)
    }

    @Test
    fun `the name is prefilled with the file name when the file has none`() {
        val app = App()
        app.importer.receive(Source(gpx()))
        assertEquals("下載的檔案", app.name)
    }

    @Test
    fun `a picked file keeps the file manager until it is imported`() {
        val app = App()
        app.navigator.open(Screen.Files)
        app.importer.receive(Source(gpx("a")), isPicked = true)
        assertEquals("a", app.name)
        assertEquals(Screen.Files, app.navigator.current)
        app.importer.cancel()
        assertNull(app.dialog)
        assertEquals(Screen.Files, app.navigator.current)
        assertTrue(saved().isEmpty())
        app.importer.receive(Source(gpx("a")), isPicked = true)
        app.importer.confirm("a")
        assertEquals(Screen.Map, app.navigator.current)
    }

    @Test
    fun `a file from another app closes the screens above the map first`() {
        for (screen in listOf(Screen.Files, Screen.Preflight)) {
            val app = App()
            app.navigator.open(screen)
            app.importer.receive(Source(gpx("a")))
            assertEquals(Screen.Map, app.navigator.current)
            assertEquals("a", app.name)
        }
    }

    @Test
    fun `reading shows the indicator and going back imports nothing`() {
        val app = App()
        app.navigator.open(Screen.Files)
        io.isPaused = true
        app.importer.receive(Source(gpx("a")), isPicked = true)
        assertEquals(ImportDialog.Reading, app.dialog)
        app.importer.cancelReading()
        assertNull(app.dialog)
        io.runAll()
        assertNull(app.dialog)
    }

    @Test
    fun `a dialog or a route calculation on the map defers the file`() {
        for (busy in listOf(MapStatus(hasDialog = true), MapStatus(isCalculating = true))) {
            val app = App()
            app.change(busy)
            app.importer.receive(Source(gpx("a")))
            assertNull(app.dialog)
            assertTrue(dirs.app.has(PENDING))
            app.change(MapStatus())
            assertEquals("a", app.name)
            assertTrue(hasCopy())
            app.importer.confirm("a")
            assertFalse(hasCopy())
            store.delete(saved().single().file)
        }
    }

    @Test
    fun `a newer file replaces the waiting one`() {
        val app = App()
        app.change(MapStatus(hasDialog = true))
        app.importer.receive(Source(gpx("a")))
        app.importer.receive(Source(gpx("b")))
        app.change(MapStatus())
        assertEquals("b", app.name)
        app.importer.cancel()
        assertNull(app.dialog)
        assertFalse(hasCopy())
    }

    @Test
    fun `a file received while naming another waits and survives its removal`() {
        val app = App()
        app.change(MapStatus(hasDialog = true))
        app.importer.receive(Source(gpx("a")))
        app.change(MapStatus())
        app.importer.receive(Source(gpx("b")))
        assertEquals("a", app.name)
        app.importer.cancel()
        assertEquals("b", app.name)
        app.importer.confirm("b")
        assertEquals(listOf("b"), saved().map { it.name })
        assertFalse(hasCopy())
    }

    @Test
    fun `editing rejects the file`() {
        val app = App()
        app.change(MapStatus(MapMode.EDITING))
        val source = Source(gpx("a"))
        app.importer.receive(source)
        assertNull(app.dialog)
        assertEquals(listOf(Messages.Import.WHILE_EDITING), app.messages)
        assertEquals(0, source.opens)
        assertFalse(hasCopy())
    }

    @Test
    fun `a file that waited for a dialog is rejected when editing follows`() {
        val app = App()
        app.change(MapStatus(MapMode.EDITING, hasDialog = true))
        app.importer.receive(Source(gpx("a")))
        assertTrue(app.messages.isEmpty())
        app.change(MapStatus(MapMode.EDITING))
        assertEquals(listOf(Messages.Import.WHILE_EDITING), app.messages)
        assertFalse(hasCopy())
        app.change(MapStatus())
        assertNull(app.dialog)
    }

    @Test
    fun `measuring and the symbol mode end before importing`() {
        for (mode in listOf(MapMode.MEASURE, MapMode.SYMBOL)) {
            val app = App()
            app.change(MapStatus(mode))
            app.importer.receive(Source(gpx("a")))
            assertEquals(1, app.leaves)
            assertEquals(MapMode.MAP, app.status.mode)
            assertEquals("a", app.name)
        }
    }

    @Test
    fun `the download screen defers the file and tells the user`() {
        val app = App(root = Screen.Download)
        app.importer.receive(Source(gpx("a")))
        assertEquals(listOf(Messages.Download.GPX_BEFORE_READY), app.messages)
        assertNull(app.dialog)
        app.navigator.downloadCompleted(showPreflight = true)
        assertNull(app.dialog)
        app.navigator.close()
        assertEquals("a", app.name)
        app.importer.cancel()
        assertFalse(hasCopy())
    }

    @Test
    fun `a waiting copy is imported after the process restarts`() {
        App(root = Screen.Download).importer.receive(Source(gpx(), "行前.gpx"))
        scope.coroutineContext[kotlinx.coroutines.Job]!!.children.forEach { it.cancel() }
        assertTrue(hasCopy())
        val app = App()
        assertEquals("行前", app.name)
        assertFalse(app.pendingDone.isCompleted)
        app.importer.confirm("行前")
        assertTrue(app.pendingDone.isCompleted)
        assertFalse(hasCopy())
    }

    @Test
    fun `without a copy the launch continues at once`() {
        assertTrue(App().pendingDone.isCompleted)
    }

    @Test
    fun `an incomplete copy is removed`() {
        dirs.app.put(PENDING, gpx())
        val app = App()
        assertTrue(app.pendingDone.isCompleted)
        assertNull(app.dialog)
        assertFalse(hasCopy())
    }

    @Test
    fun `a file that starts the app waits for its turn in the launch dialogs`() {
        val app = App(ready = false)
        app.importer.receive(Source(gpx("a")))
        assertNull(app.dialog)
        assertTrue(hasCopy())
        app.launchPending()
        assertEquals("a", app.name)
        assertFalse(app.pendingDone.isCompleted)
        app.importer.cancel()
        assertTrue(app.pendingDone.isCompleted)
    }

    @Test
    fun `the launch waits until a failure is dismissed`() {
        val app = App(ready = false)
        app.importer.receive(Source("text"))
        app.launchPending()
        assertEquals(ImportDialog.Failed("無法匯入", Messages.Import.INVALID), app.dialog)
        assertFalse(app.pendingDone.isCompleted)
        app.importer.dismissFailure()
        assertTrue(app.pendingDone.isCompleted)
    }

    @Test
    fun `without file access the copy is kept until the user answers`() {
        for (answer in listOf(true, false)) {
            val app = App()
            app.access = false
            app.accessAnswer = CompletableDeferred()
            app.importer.receive(Source(gpx("a")))
            assertNull(app.dialog)
            assertTrue(hasCopy())
            app.accessAnswer.complete(answer)
            assertEquals(if (answer) ImportDialog.Name("a") else null, app.dialog)
            app.importer.cancel()
            assertFalse(hasCopy())
        }
    }

    @Test
    fun `a file over the limit is not opened when its size is known`() {
        val app = App()
        val source = Source({ gpx().byteInputStream() }, size = MAX_GPX_BYTES + 1)
        app.importer.receive(source)
        app.assertFailed("檔案超過 50 MB。")
        assertEquals(0, source.opens)
    }

    @Test
    fun `the limit applies while reading or copying a file of unknown size`() {
        for (waits in listOf(false, true)) {
            val exact = App()
            exact.change(MapStatus(hasDialog = waits))
            exact.importer.receive(Source({ padded(MAX_GPX_BYTES) }))
            exact.change(MapStatus())
            assertEquals("下載的檔案", exact.name)
            exact.importer.cancel()

            val over = App()
            over.change(MapStatus(hasDialog = waits))
            over.importer.receive(Source({ padded(MAX_GPX_BYTES + 1) }))
            over.change(MapStatus())
            over.assertFailed("檔案超過 50 MB。")
        }
    }

    /** 共 [size] 位元組的有效 GPX 檔, 其餘以空白補足. */
    private fun padded(size: Long): InputStream {
        val content = gpx().toByteArray()
        val spaces =
            object : InputStream() {
                private var left = size - content.size

                override fun read(): Int = if (left-- > 0) ' '.code else -1

                override fun read(
                    buffer: ByteArray,
                    offset: Int,
                    length: Int,
                ): Int {
                    if (left <= 0) return -1
                    val count = minOf(left, length.toLong()).toInt()
                    buffer.fill(' '.code.toByte(), offset, offset + count)
                    left -= count
                    return count
                }
            }
        return SequenceInputStream(ByteArrayInputStream(content), spaces)
    }

    @Test
    fun `each kind of failure is explained`() {
        val cases =
            listOf(
                Source("not gpx") to "這不是有效的 GPX 檔。",
                Source(gpx(points = 1)) to "檔案裡的點少於 2 個。",
                Source({ throw IOException("gone") }) to "無法讀取這個檔案。",
                Source({ throw SecurityException("revoked") }) to "無法讀取這個檔案。",
            )
        for ((source, expected) in cases) {
            val app = App()
            app.importer.receive(source)
            app.assertFailed(expected)
            app.importer.dismissFailure()
            assertNull(app.dialog)
        }
    }

    @Test
    fun `a file that cannot be copied is explained when the map is free`() {
        for (busy in listOf(MapStatus(hasDialog = true), MapStatus(isCalculating = true))) {
            val app = App()
            app.change(busy)
            app.importer.receive(Source({ throw IOException("gone") }))
            assertNull(app.dialog)
            app.change(MapStatus())
            app.assertFailed("無法讀取這個檔案。")
        }
    }

    @Test
    fun `a copy failure waits for its turn in the launch dialogs`() {
        val app = App(ready = false)
        app.importer.receive(Source({ throw IOException("gone") }))
        assertNull(app.dialog)
        app.launchPending()
        app.assertFailed("無法讀取這個檔案。")
        assertFalse(app.pendingDone.isCompleted)
        app.importer.dismissFailure()
        assertTrue(app.pendingDone.isCompleted)
    }

    @Test
    fun `a copy failure is told at once on the download screen`() {
        val app = App(ready = false, root = Screen.Download)
        app.importer.receive(Source({ throw IOException("gone") }))
        app.assertFailed("無法讀取這個檔案。")
        assertTrue(app.messages.isEmpty())
    }

    @Test
    fun `a file without times becomes a plan added at the time of import`() {
        val app = App()
        app.importer.receive(Source(gpx("a", points = 2, timed = false)))
        app.importer.confirm("a")
        val path = saved().single()
        assertEquals(PathKind.PLAN, path.kind)
        assertEquals(SavedPath.ORIGIN_IMPORT, path.origin)
        assertEquals(NOW, path.createdAt)
        assertEquals(NOW, path.activityAt)
    }

    /** 各點的時間為 [seconds], null 為沒有時間. */
    private fun timed(vararg seconds: Int?): Source {
        val points =
            seconds.map { s ->
                """<trkpt lat="24.0" lon="121.0">${s?.let { "<time>2025-12-19T00:00:0${it}Z</time>" }.orEmpty()}</trkpt>"""
            }
        return Source("<gpx><trk><name>a</name><trkseg>${points.joinToString("")}</trkseg></trk></gpx>")
    }

    @Test
    fun `parts of one point each are imported`() {
        val app = App()
        val point = """<trkseg><trkpt lat="24.0" lon="121.0"/></trkseg>"""
        app.importer.receive(Source("<gpx><trk>$point$point</trk></gpx>"))
        app.importer.confirm("a")
        assertEquals(listOf(1, 1), store.load(saved().single().file).sections.map { it.points.size })
    }

    @Test
    fun `a file with times is a track unless a plan is selected, with the same content`() {
        val app = App()
        app.importer.receive(timed(1, 1, 3))
        assertEquals(ImportDialog.Name("a", PathKind.TRACK, null), app.dialog)
        app.importer.confirm("a")
        app.importer.receive(timed(1, 1, 3))
        app.importer.select(PathKind.PLAN)
        assertEquals(ImportDialog.Name("a", PathKind.PLAN, null), app.dialog)
        app.importer.select(PathKind.TRACK)
        app.importer.select(PathKind.PLAN)
        app.importer.confirm("b")
        val (track, plan) = saved().sortedBy { it.name }.map { store.load(it.file) }
        assertEquals(listOf(PathKind.TRACK, PathKind.PLAN), listOf(track.kind, plan.kind))
        assertEquals(track, plan.copy(name = "a", kind = PathKind.TRACK))
        assertEquals(
            3,
            plan.sections
                .single()
                .points
                .count { it.timeMs != null },
        )
        assertEquals(setOf("tracks", "plans"), saved().map { it.file.substringBefore("/") }.toSet())
    }

    @Test
    fun `a file whose times cannot make a track is a plan and tells why`() {
        val cases =
            listOf(
                timed(null, null) to TimeProblem.NONE,
                timed(1, null, 3) to TimeProblem.PARTIAL,
                timed(1, 3, 2) to TimeProblem.REVERSED,
            )
        for ((source, problem) in cases) {
            val app = App()
            app.importer.receive(source)
            assertEquals(ImportDialog.Name("a", PathKind.PLAN, problem), app.dialog)
            app.importer.select(PathKind.TRACK)
            assertEquals(PathKind.PLAN, (app.dialog as ImportDialog.Name).kind)
            app.importer.confirm("a")
            val summary = saved().single()
            assertEquals(PathKind.PLAN, summary.kind)
            store.delete(summary.file)
        }
    }

    @Test
    fun `the selected kind survives a duplicate name`() {
        store.saveNew(plan(), "a")
        val app = App()
        app.importer.receive(timed(1, 2))
        app.importer.select(PathKind.PLAN)
        app.importer.confirm("a")
        assertEquals(ImportDialog.Name("a", PathKind.PLAN, isError = true), app.dialog)
        app.importer.select(PathKind.TRACK)
        app.importer.select(PathKind.PLAN)
        assertTrue((app.dialog as ImportDialog.Name).isError)
        app.importer.confirm("b")
        assertEquals(PathKind.PLAN, saved().single { it.name == "b" }.kind)
    }

    @Test
    fun `a duplicate name keeps the input and asks again`() {
        store.saveNew(plan(), "a")
        val app = App()
        app.change(MapStatus(hasDialog = true))
        app.importer.receive(Source(gpx("b")))
        app.change(MapStatus())
        app.importer.confirm("a")
        assertEquals(ImportDialog.Name("a", isError = true), app.dialog)
        assertTrue(app.messages.isEmpty())
        assertTrue(hasCopy())
        app.importer.confirm("c")
        assertEquals(setOf("a", "c"), saved().map { it.name }.toSet())
        assertFalse(hasCopy())
    }

    @Test
    fun `nothing else happens while the path is being written`() {
        val app = App()
        app.importer.receive(Source(gpx("a")))
        io.isPaused = true
        app.importer.confirm("a")
        assertEquals(ImportDialog.Name("a", isSaving = true), app.dialog)
        app.importer.confirm("a")
        app.importer.cancel()
        io.runAll()
        assertEquals(listOf("a"), saved().map { it.name })
        assertEquals(1, app.messages.size)
    }

    @Test
    fun `a write failure tells the reason and removes the copy`() {
        val app = App()
        app.change(MapStatus(hasDialog = true))
        app.importer.receive(Source(gpx("a")))
        app.change(MapStatus())
        // 以檔案佔用路線子資料夾的名稱, 使寫入失敗.
        for (dir in listOf("plans", "tracks")) {
            File(dirs.jiudge, dir).deleteRecursively()
            dirs.jiudge.put(dir)
        }
        app.importer.confirm("a")
        val failed = app.dialog as ImportDialog.Failed
        assertEquals("無法匯入", failed.title)
        assertEquals(ErrorCode.DIR_CREATE_FAILED.reason, failed.message)
        assertFalse(hasCopy())
    }
}
