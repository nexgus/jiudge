package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.overlay.PathStyleKind
import io.github.nexgus.jiudge.core.paths.HiddenPlace
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PlanDraft
import io.github.nexgus.jiudge.core.paths.PlanSegment
import io.github.nexgus.jiudge.core.paths.REC_ID
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.WaypointMark
import io.github.nexgus.jiudge.core.paths.everything
import io.github.nexgus.jiudge.core.paths.ll
import io.github.nexgus.jiudge.core.paths.plan
import io.github.nexgus.jiudge.core.paths.sectionsOf
import io.github.nexgus.jiudge.core.paths.waypoints
import io.github.nexgus.jiudge.core.routing.RouteResult
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.has
import io.github.nexgus.jiudge.core.storage.put
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mapsforge.core.model.LatLong
import kotlin.coroutines.CoroutineContext

class PlanEditorTest {
    @get:Rule
    val dirs = StorageRule()

    private val store = PathStore()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val opened = OpenedPaths(scope, store, { true }, Dispatchers.Unconfined)
    private val routing = FakeRouting()
    private val host = FakeHost()
    private val editor = create()

    @After
    fun tearDown() = scope.cancel()

    private class FakeRouting : PlanRouting {
        var readable = true
        var snapError: (LatLong) -> ErrorCode? = { null }
        var routeError: ErrorCode? = null

        /** 移入路網後的位置. */
        var snapTo: (LatLong) -> LatLong = { it }
        var gate: CompletableDeferred<Unit>? = null
        val routes = mutableListOf<Pair<LatLong, LatLong>>()

        override suspend fun isReadable(): Boolean {
            gate?.await()
            return readable
        }

        override suspend fun snap(
            p: LatLong,
            maxSnapM: Double,
        ): RouteResult {
            gate?.await()
            snapError(p)?.let { return RouteResult.Failed(it) }
            return RouteResult.Success(listOf(snapTo(p)), snapTo(p))
        }

        override suspend fun route(
            from: LatLong,
            to: LatLong,
            maxSnapM: Double,
        ): RouteResult {
            gate?.await()
            (routeError ?: snapError(from) ?: snapError(to))?.let { return RouteResult.Failed(it) }
            val points = listOf(snapTo(from), snapTo(to))
            routes += points.first() to points.last()
            return RouteResult.Success(points, points.last())
        }
    }

    private class FakeHost : PlanHost {
        var at: LatLong = ll(24.0, 121.0)
        var hasMap = true
        var filesGranted = true
        var statsOpened = 0
        val messages = mutableListOf<String>()
        val framed = mutableListOf<List<LatLong>>()

        override fun crosshair() = if (hasMap) Crosshair(at, 100.0) else null

        override fun frame(points: List<LatLong>) {
            framed += points
        }

        override fun openStats() {
            statsOpened++
        }

        override suspend fun requireFiles() = filesGranted

        override fun showMessage(text: String) {
            messages += text
        }
    }

    private fun create(
        measure: (List<List<LatLong>>) -> PlanTotals = { parts -> PlanTotals(parts.sumOf { it.size }.toDouble(), 1.0, 2.0) },
    ) = PlanEditor(scope, store, opened, routing, host, measure, { NOW }, Dispatchers.Unconfined)

    private fun p(i: Int) = ll(24 + i / 100.0, 121.0)

    private fun seg(
        from: Int,
        to: Int,
        imported: Boolean = false,
        gap: Boolean = false,
    ) = PlanSegment(listOf(p(from), p(to)), imported, gap)

    private fun PlanEditor.press(
        key: PlanKey,
        at: LatLong? = null,
    ) {
        at?.let { host.at = it }
        onKey(key)
    }

    private fun PlanEditor.addPoints(vararg points: Int) = points.forEach { press(PlanKey.ADD, p(it)) }

    private val PlanEditor.points get() =
        state.value!!
            .doc.pathPoints
            .map { it.at }
    private val PlanEditor.keys get() = state.value!!.keys.map { it.key }
    private val PlanEditor.enabled get() =
        state.value!!
            .keys
            .filter { it.isEnabled }
            .map { it.key }

    private fun draft(): PlanDraft? =
        AppPaths.draft
            .takeIf { it.exists() }
            ?.reader()
            ?.use(PlanDraft::read)

    /** 儲存並開啟一條含已移除的地點的規劃路線. */
    private fun existing(
        vararg segments: PlanSegment = arrayOf(seg(0, 1), seg(1, 2)),
        name: String = "原路線",
    ): String =
        runBlocking {
            val path = plan(*segments, createdAt = 5).copy(hidden = HIDDEN, unknown = listOf("""{"k":"new"}"""))
            store.saveNew(path, name).also { opened.open(it) }
        }

    private fun offer(editor: PlanEditor) = scope.launch { editor.offerDraft() }

    // 按鍵列.

    @Test
    fun `the keys are fixed and enabled by what there is`() {
        editor.startNew()
        val keys = listOf(PlanKey.ADD, PlanKey.REMOVE_LAST, PlanKey.STATS, PlanKey.SAVE, PlanKey.CANCEL)
        assertEquals(keys, editor.keys)
        assertEquals(listOf(PlanKey.ADD, PlanKey.CANCEL), editor.enabled)
        editor.addPoints(0)
        assertEquals(keys, editor.keys)
        assertEquals(listOf(PlanKey.ADD, PlanKey.REMOVE_LAST, PlanKey.CANCEL), editor.enabled)
        editor.addPoints(1)
        assertEquals(keys, editor.keys)
        assertEquals(keys, editor.enabled)
    }

    @Test
    fun `the keys tell what they do`() {
        assertEquals(listOf("加入一點", "取消一點", "統計", "儲存", "放棄編輯"), PlanMode.EDITING.keys.map { it.label })
        assertEquals(listOf("加入一點", "取消一點", "結束"), PlanMode.MEASURE.keys.map { it.label })
    }

    @Test
    fun `measuring has no key to save`() {
        editor.startMeasure()
        assertEquals(listOf(PlanKey.ADD, PlanKey.REMOVE_LAST, PlanKey.END_MEASURE), editor.keys)
        editor.addPoints(0, 1)
        assertEquals(
            PathStyleKind.MEASURE,
            editor.state.value!!
                .painted
                .kind,
        )
        assertFalse(editor.state.value!!.isChanged)
        assertNull(editor.current())
        assertNull(draft())
        editor.press(PlanKey.END_MEASURE)
        assertNull(editor.state.value)
        assertTrue(store.list().paths.isEmpty())
    }

    @Test
    fun `an imported segment keeps its shape`() {
        editor.startEdit(existing(seg(0, 1, imported = true)))
        assertEquals(listOf(PlanKey.ADD, PlanKey.STATS, PlanKey.SAVE, PlanKey.CANCEL), editor.enabled)
        editor.press(PlanKey.REMOVE_LAST)
        assertEquals(listOf(p(0), p(1)), editor.points)
        // 其後可以加入點, 該點也可以移除.
        editor.addPoints(2)
        editor.press(PlanKey.REMOVE_LAST)
        assertEquals(listOf(p(0), p(1)), editor.points)
        assertFalse(editor.state.value!!.isChanged)
    }

    // 點與路段.

    @Test
    fun `points can be added on the route and on its points so the way back is planned too`() {
        editor.startNew()
        editor.addPoints(0, 2)
        // 依序為路線的中間, 既有的點與起點.
        editor.addPoints(1, 2, 0)
        assertEquals(listOf(p(0), p(2), p(1), p(2), p(0)), editor.points)
        assertEquals(listOf(p(0) to p(2), p(2) to p(1), p(1) to p(2), p(2) to p(0)), routing.routes)
        assertTrue(host.messages.isEmpty())
        editor.press(PlanKey.REMOVE_LAST)
        assertEquals(listOf(p(0), p(2), p(1), p(2)), editor.points)
    }

    @Test
    fun `adding again at the last point does nothing but tell why`() {
        for (start in listOf(editor::startNew, editor::startMeasure)) {
            start()
            host.messages.clear()
            editor.addPoints(0, 1, 1)
            editor.press(PlanKey.ADD, ll(24.01004, 121.0))
            assertEquals(listOf(p(0), p(1)), editor.points)
            assertEquals(List(2) { Messages.Planning.TOO_CLOSE }, host.messages)
            editor.back()
            editor.confirmDiscard()
        }
    }

    @Test
    fun `a point is added where it was moved onto the road`() {
        routing.snapTo = { ll(it.latitude, 121.0005) }
        editor.startNew()
        editor.addPoints(0, 1)
        val (a, b) = listOf(ll(24.0, 121.0005), ll(24.01, 121.0005))
        assertEquals(listOf(a, b), editor.points)
        assertEquals(listOf(a to b), routing.routes)
        assertEquals(PlanTotals(2.0, 1.0, 2.0), editor.state.value!!.totals)
    }

    @Test
    fun `a failed point leaves everything unchanged and tells why`() {
        editor.startNew()
        editor.addPoints(0)
        val before = draft()
        routing.snapError = { if (it == p(1)) ErrorCode.NO_ROAD_NEARBY else null }
        editor.addPoints(1)
        routing.snapError = { null }
        for (error in listOf(ErrorCode.ROUTE_NOT_FOUND, ErrorCode.ROUTE_TIMEOUT, ErrorCode.NO_ROAD_NEARBY)) {
            routing.routeError = error
            editor.addPoints(1)
        }
        routing.routeError = null
        routing.snapTo = { ll(24.00004, 121.0) }
        editor.addPoints(1)
        assertEquals(
            listOf(
                Messages.Planning.NO_ROAD_NEARBY,
                Messages.Planning.ROUTE_NOT_FOUND,
                Messages.Planning.ROUTE_TIMEOUT,
                Messages.Planning.ROUTE_NOT_FOUND,
                Messages.Planning.TOO_CLOSE,
            ),
            host.messages,
        )
        assertEquals(listOf(p(0)), editor.points)
        assertEquals(before, draft())
        assertFalse(editor.state.value!!.isComputing)
    }

    @Test
    fun `an end off the road is joined to the nearest road`() {
        editor.startEdit(existing(seg(0, 1, imported = true)))
        routing.snapTo = { ll(it.latitude, 121.0002) }
        editor.addPoints(2)
        val (road, added) = listOf(ll(24.01, 121.0002), ll(24.02, 121.0002))
        assertEquals(listOf(p(0), p(1), added), editor.points)
        assertEquals(
            listOf(p(0), p(1), road, added),
            editor.state.value!!
                .doc.parts
                .single(),
        )
    }

    @Test
    fun `only one operation runs at a time and back stops it`() {
        editor.startNew()
        editor.addPoints(0)
        val before = draft()
        val gate = CompletableDeferred<Unit>()
        routing.gate = gate
        editor.addPoints(1)
        val computing = editor.state.value!!
        assertTrue(computing.isComputing)
        assertEquals(emptyList<PlanKey>(), editor.enabled)
        assertEquals(listOf(PlanKey.ADD), computing.keys.filter { it.isBusy }.map { it.key })
        editor.press(PlanKey.REMOVE_LAST)
        assertTrue(editor.back())
        assertFalse(editor.state.value!!.isComputing)
        gate.complete(Unit)
        assertEquals(listOf(p(0)), editor.points)
        assertEquals(before, draft())
        assertEquals(emptyList<String>(), host.messages)
        routing.gate = null
        editor.addPoints(1)
        assertEquals(listOf(p(0), p(1)), editor.points)
    }

    @Test
    fun `points are removed from the last one without a new route`() {
        editor.startNew()
        editor.addPoints(0, 1, 2)
        routing.routes.clear()
        for (left in 2 downTo 0) {
            editor.press(PlanKey.REMOVE_LAST)
            assertEquals(List(left, ::p), editor.points)
        }
        assertTrue(routing.routes.isEmpty())
        val state = editor.state.value!!
        assertTrue(state.doc.isEmpty)
        assertTrue(state.painted.points.isEmpty())
    }

    @Test
    fun `unreadable routing data ends an empty plan but keeps a started one`() {
        val dialog = PlanDialog.Failure(Messages.Planning.ROUTING_UNREADABLE_TITLE, Messages.Planning.ROUTING_UNREADABLE_BODY)
        routing.readable = false
        editor.startNew()
        assertEquals(dialog, editor.dialog.value)
        assertNull(editor.state.value)
        editor.closeDialog()
        routing.readable = true
        editor.startNew()
        routing.snapError = { ErrorCode.ROUTING_UNREADABLE }
        editor.addPoints(0)
        assertEquals(dialog, editor.dialog.value)
        assertNull(editor.state.value)
        routing.snapError = { null }
        editor.startNew()
        editor.addPoints(0, 1)
        routing.snapError = { ErrorCode.ROUTING_UNREADABLE }
        editor.addPoints(2)
        assertEquals(dialog, editor.dialog.value)
        assertEquals(2, editor.points.size)
        assertFalse(editor.state.value!!.isComputing)
    }

    @Test
    fun `totals without elevation still have the distance`() {
        val editor = create { throw JiudgeException(ErrorCode.STATS_FAILED) }
        editor.startNew()
        editor.addPoints(0, 1)
        val totals = editor.state.value!!.totals
        assertEquals(1112.0, totals.distanceM, 5.0)
        assertNull(totals.ascentM)
    }

    // 量測.

    @Test
    fun `measuring starts without any point`() {
        editor.startMeasure()
        assertTrue(
            editor.state.value!!
                .doc.isEmpty,
        )
        assertTrue(routing.routes.isEmpty())
        assertTrue(host.messages.isEmpty())
    }

    @Test
    fun `back stops the check of the routing data`() {
        val gate = CompletableDeferred<Unit>()
        routing.gate = gate
        editor.startMeasure()
        assertTrue(editor.isStarting.value)
        assertTrue(editor.back())
        gate.complete(Unit)
        assertFalse(editor.isStarting.value)
        assertNull(editor.state.value)
        assertFalse(editor.back())
    }

    // 草稿.

    @Test
    fun `the draft exists only while there are unsaved changes`() {
        val file = existing()
        editor.startEdit(file)
        assertEquals(listOf(listOf(p(0), p(1), p(2))), host.framed)
        assertNull(draft())
        editor.addPoints(3)
        val draft = draft()!!
        assertEquals(listOf(file, "原路線"), listOf(draft.source, draft.path.name))
        assertEquals(HIDDEN, draft.path.hidden)
        assertEquals(1, draft.path.unknown.size)
        assertTrue(editor.state.value!!.isChanged)
        editor.press(PlanKey.REMOVE_LAST)
        assertFalse(editor.state.value!!.isChanged)
        assertNull(draft())
    }

    @Test
    fun `writes that run late do not bring back an older draft`() {
        // 寫入延後到測試執行時才進行, 且順序相反.
        val writes = ArrayDeque<Runnable>()
        val late =
            object : CoroutineDispatcher() {
                override fun dispatch(
                    context: CoroutineContext,
                    block: Runnable,
                ) {
                    writes.addLast(block)
                }
            }

        fun runWrites() {
            while (writes.isNotEmpty()) writes.removeLast().run()
        }
        val file = DraftFile(scope, late)

        fun put(vararg points: Int) =
            file.put(PlanDraft(null, plan().copy(sections = sectionsOf(points.map(::p), points.toList().zipWithNext(::seg)))))
        put(0)
        put(0, 1)
        runWrites()
        assertEquals(listOf(p(0), p(1)), draft()!!.path.waypoints)
        put(0, 1, 2)
        file.put(null)
        runWrites()
        assertFalse(AppPaths.draft.exists())
    }

    @Test
    fun `a draft continues with the same content`() {
        val file = existing(seg(0, 1), seg(2, 3, gap = true))
        editor.startEdit(file)
        editor.addPoints(4)
        val before = editor.state.value!!.doc

        val again = create()
        val offering = offer(again)
        assertEquals(PlanDialog.Draft, again.dialog.value)
        again.closeDialog()
        assertEquals(PlanDialog.Draft, again.dialog.value)
        assertTrue(offering.isActive)
        again.resumeDraft()
        assertTrue(offering.isCompleted)
        assertNull(again.dialog.value)
        val state = again.state.value!!
        assertEquals(before, state.doc)
        assertEquals(file, state.editedFile)
        assertTrue(state.isChanged)
        val current = again.current()!!
        assertEquals(HIDDEN, current.hidden)
        assertEquals(5L, current.createdAt)
    }

    /** 儲存並編輯一條具備每一種資料的規劃路線, 例如由錄製軌跡的目錄移入者. */
    private fun editEverything(): String {
        dirs.jiudge.put("photos/$REC_ID/a.jpg")
        val file = store.saveNew(everything(PathKind.PLAN), "全部")
        runBlocking { opened.open(file) }
        editor.startEdit(file)
        return file
    }

    /** [path] 在最後加上 [points] 個點之後的內容. */
    private fun assertOnlyAdded(
        path: SavedPath,
        points: Int,
    ) {
        val before = everything(PathKind.PLAN)
        assertEquals(before.copy(sections = emptyList()), path.copy(name = "", createdAt = before.createdAt, sections = emptyList()))
        // 沒有標記的最後一點與標為不能移除的路段的終點意義相同, 加點之後才仍可辨認.
        val sections =
            before.sections.map { section ->
                val last = section.points.last()
                val isMarked = section.points.size == 1 || last.mark != null
                section.copy(points = section.points.dropLast(1) + if (isMarked) last else last.copy(mark = WaypointMark.FIXED))
            }
        assertEquals(sections.dropLast(1), path.sections.dropLast(1))
        val (old, new) = sections.last().points to path.sections.last().points
        assertEquals(old, new.take(old.size))
        assertEquals(points, new.drop(old.size).count { it.mark == WaypointMark.PLAN })
    }

    @Test
    fun `editing keeps everything but the added points`() {
        val file = editEverything()
        assertFalse(PlanKey.REMOVE_LAST in editor.enabled)
        editor.addPoints(3, 4)
        editor.press(PlanKey.REMOVE_LAST)
        editor.press(PlanKey.SAVE)
        editor.overwrite()
        assertOnlyAdded(store.load(file), 1)
        editor.startEdit(file)
        editor.addPoints(5)
        editor.press(PlanKey.SAVE)
        editor.askCopyName()
        editor.save("副本")
        assertOnlyAdded(store.load(file), 1)
        assertOnlyAdded(
            store.load(
                store
                    .list()
                    .paths
                    .single { it.name == "副本" }
                    .file,
            ),
            2,
        )
    }

    @Test
    fun `a draft keeps everything of the edited path`() {
        val file = editEverything()
        editor.addPoints(3)
        val again = create()
        offer(again)
        again.resumeDraft()
        assertEquals(editor.state.value!!.doc, again.state.value!!.doc)
        assertOnlyAdded(again.current()!!, 1)
        again.press(PlanKey.REMOVE_LAST)
        assertFalse(again.state.value!!.isChanged)
        assertNull(draft())
        again.addPoints(3)
        again.press(PlanKey.SAVE)
        again.overwrite()
        assertOnlyAdded(store.load(file), 1)
    }

    @Test
    fun `a draft of a previous version finds the edited plan`() {
        // 前一版以檔名指稱, 而兩個目錄可能有同名的檔案.
        val leg = """{"k":"seg","i":0,"pts":[[24.0,121.0],[24.01,121.0]]}"""
        val header = """{"v":3,"name":"原路線","createdAt":5,"origin":"jiudge"}"""
        dirs.jiudge.put("plans/a.jsonl", header + "\n" + leg)
        dirs.jiudge.put("tracks/a.jsonl", header + "\n" + """{"k":"pt","lat":24.0,"lon":121.0,"t":1}""")
        val waypoints = (0..2).map { """{"k":"wpt","i":$it,"lat":${24 + it / 100.0},"lon":121.0}""" }
        val added = """{"k":"seg","i":1,"pts":[[24.01,121.0],[24.02,121.0]]}"""
        for (source in listOf("a.jsonl", "../plans/a.jsonl")) {
            val lines = listOf("""{"v":3,"name":"原路線","origin":"jiudge","source":"$source"}""") + waypoints + leg + added
            dirs.app.put("planning/draft.jsonl", lines.joinToString("\n"))
            val again = create()
            offer(again)
            again.resumeDraft()
            assertEquals("plans/a.jsonl", again.state.value!!.editedFile)
            assertEquals(listOf(p(0), p(1), p(2)), again.points)
            assertTrue(again.state.value!!.isChanged)
            again.press(PlanKey.REMOVE_LAST)
            assertFalse(again.state.value!!.isChanged)
            again.back()
        }
    }

    @Test
    fun `a draft with a single point continues`() {
        editor.startNew()
        editor.addPoints(0)
        val again = create()
        offer(again)
        again.resumeDraft()
        assertEquals(listOf(p(0)), again.points)
        again.addPoints(1)
        assertEquals(2, draft()!!.path.waypoints.size)
    }

    @Test
    fun `a discarded draft is deleted and the edited path stays opened`() {
        val file = existing()
        editor.startEdit(file)
        editor.addPoints(3)
        val again = create()
        val offering = offer(again)
        again.discardDraft()
        assertTrue(offering.isCompleted)
        assertFalse(AppPaths.draft.exists())
        assertNull(again.state.value)
        assertEquals(listOf(file), opened.paths.value.map { it.file })
    }

    @Test
    fun `an unreadable draft is deleted and told`() {
        dirs.app.put("planning/draft.jsonl", "damaged")
        val offering = offer(editor)
        assertTrue(offering.isCompleted)
        assertNull(editor.dialog.value)
        assertEquals(listOf(Messages.Planning.DRAFT_UNREADABLE), host.messages)
        assertFalse(dirs.app.has("planning/draft.jsonl"))
        offer(editor)
        assertEquals(1, host.messages.size)
    }

    @Test
    fun `a draft is kept when routing data is unreadable`() {
        editor.startNew()
        editor.addPoints(0)
        val again = create()
        val offering = offer(again)
        routing.readable = false
        again.resumeDraft()
        assertTrue(offering.isCompleted)
        assertTrue(again.dialog.value is PlanDialog.Failure)
        assertNull(again.state.value)
        assertTrue(draft() != null)
    }

    // 儲存與取消.

    @Test
    fun `a new plan is saved and opened`() {
        editor.startNew()
        editor.addPoints(0, 1)
        editor.press(PlanKey.STATS)
        assertEquals(1, host.statsOpened)
        editor.press(PlanKey.SAVE)
        assertEquals(PlanDialog.Save(""), editor.dialog.value)
        editor.save("新路線")
        assertNull(editor.state.value)
        assertNull(editor.dialog.value)
        assertNull(draft())
        val saved = opened.paths.value.single()
        assertEquals("新路線", saved.path.name)
        assertEquals(NOW, saved.path.createdAt)
        assertEquals(listOf(Messages.Planning.saved("新路線")), host.messages)
    }

    @Test
    fun `an edited plan updates its file without asking again`() {
        editor.startEdit(existing())
        editor.addPoints(3)
        editor.press(PlanKey.SAVE)
        assertEquals(PlanDialog.Choose("原路線"), editor.dialog.value)
        editor.overwrite()
        assertNull(editor.state.value)
        assertNull(editor.dialog.value)
        assertNull(draft())
        val saved = opened.paths.value.single()
        assertEquals("原路線", saved.path.name)
        assertEquals(5L, saved.path.createdAt)
        assertEquals(HIDDEN, saved.path.hidden)
        assertEquals(listOf(p(0), p(1), p(2), p(3)), saved.path.waypoints)
        assertEquals(1, saved.path.sections.size)
        assertEquals(1, store.list().paths.size)
        assertEquals(listOf(Messages.Planning.saved("原路線")), host.messages)
    }

    @Test
    fun `saving as another plan keeps the edited one`() {
        val file = existing()
        val before = store.load(file)
        editor.startEdit(file)
        editor.addPoints(3)
        editor.press(PlanKey.SAVE)
        editor.askCopyName()
        assertEquals(PlanDialog.Save("原路線", isCopy = true), editor.dialog.value)
        editor.save("原路線")
        assertEquals(PlanDialog.Save("原路線", isCopy = true, isNameTaken = true), editor.dialog.value)
        editor.save("新路線")
        assertNull(editor.state.value)
        assertEquals(before, store.load(file))
        val saved = opened.paths.value.single()
        assertEquals("新路線", saved.path.name)
        assertEquals(NOW, saved.path.createdAt)
        assertEquals(HIDDEN, saved.path.hidden)
        assertEquals(4, saved.path.waypoints.size)
        assertEquals(2, store.list().paths.size)
    }

    @Test
    fun `closing either dialog returns to editing`() {
        val file = existing()
        val before = store.load(file)
        editor.startEdit(file)
        editor.addPoints(3)
        editor.press(PlanKey.SAVE)
        editor.closeDialog()
        editor.press(PlanKey.SAVE)
        editor.askCopyName()
        editor.closeDialog()
        assertNull(editor.dialog.value)
        assertEquals(4, editor.points.size)
        assertEquals(before, store.load(file))
        assertEquals(1, store.list().paths.size)
    }

    @Test
    fun `a plan whose file is gone becomes a new one`() {
        val file = existing()
        editor.startEdit(file)
        editor.addPoints(3)
        store.delete(file)
        val again = create()
        offer(again)
        again.resumeDraft()
        again.press(PlanKey.SAVE)
        // 沒有可以更新的檔案, 因此直接輸入名稱.
        assertEquals(PlanDialog.Save("原路線"), again.dialog.value)
        again.save("原路線")
        assertEquals(
            NOW,
            opened.paths.value
                .single()
                .path.createdAt,
        )
    }

    @Test
    fun `a taken name keeps the input`() {
        existing(name = "已有")
        editor.startNew()
        editor.addPoints(0, 1)
        editor.press(PlanKey.SAVE)
        editor.save("已有")
        assertEquals(PlanDialog.Save("已有", isNameTaken = true), editor.dialog.value)
        assertTrue(host.messages.isEmpty())
        assertEquals(2, editor.points.size)
        editor.save("另一個")
        assertNull(editor.state.value)
        assertEquals(2, store.list().paths.size)
    }

    @Test
    fun `nothing is lost when saving fails`() {
        editor.startNew()
        editor.addPoints(0, 1)
        host.filesGranted = false
        editor.press(PlanKey.SAVE)
        assertNull(editor.dialog.value)
        host.filesGranted = true
        editor.press(PlanKey.SAVE)
        // 路線子資料夾的位置被檔案佔用, 因此無法寫入.
        dirs.jiudge.resolve("plans").deleteRecursively()
        dirs.jiudge.put("plans", "")
        editor.save("新路線")
        assertEquals(Messages.Common.SAVE_FAILED_TITLE, (editor.dialog.value as PlanDialog.Failure).title)
        editor.closeDialog()
        assertEquals(2, editor.points.size)
        assertTrue(draft() != null)
        editor.press(PlanKey.SAVE)
        assertEquals(PlanDialog.Save("新路線"), editor.dialog.value)
    }

    @Test
    fun `a draft not yet asked about is asked before editing starts`() {
        editor.startNew()
        editor.addPoints(0, 1)
        val kept = draft()

        val again = create()
        again.startMeasure()
        offer(again)
        again.endMeasure()
        again.startNew()
        assertEquals(PlanDialog.Draft, again.dialog.value)
        assertNull(again.state.value)
        assertEquals(kept, draft())
        // 啟動流程隨後詢問時, 等待同一個對話框.
        val asking = offer(again)
        assertTrue(asking.isActive)
        again.resumeDraft()
        assertTrue(asking.isCompleted)
        assertEquals(2, again.points.size)

        val third = create()
        third.startNew()
        third.discardDraft()
        assertTrue(third.points.isEmpty())
        assertNull(draft())
    }

    @Test
    fun `cancelling asks only when there are unsaved changes`() {
        val file = existing()
        editor.startEdit(file)
        editor.back()
        assertNull(editor.state.value)
        editor.startEdit(file)
        editor.addPoints(3)
        for (cancel in listOf({ editor.back() }, { editor.press(PlanKey.CANCEL) })) {
            cancel()
            assertEquals(PlanDialog.Discard, editor.dialog.value)
            editor.closeDialog()
            assertEquals(4, editor.points.size)
        }
        editor.back()
        editor.confirmDiscard()
        assertNull(editor.state.value)
        assertNull(draft())
        assertEquals(listOf(file), opened.paths.value.map { it.file })
        assertEquals(2, store.load(file).waypoints.size - 1)
    }

    @Test
    fun `a plan that cannot be opened is not edited`() {
        editor.startEdit("missing.jsonl")
        assertEquals(
            PlanDialog.Failure(Messages.Files.OPEN_FAILED_TITLE, ErrorCode.NOT_FOUND.reason),
            editor.dialog.value,
        )
        assertNull(editor.state.value)
        host.filesGranted = false
        editor.closeDialog()
        editor.startEdit(existing())
        assertNull(editor.state.value)
        assertNull(editor.dialog.value)
    }

    @Test
    fun `nothing is added before the map is ready`() {
        host.hasMap = false
        editor.startNew()
        editor.press(PlanKey.ADD)
        assertTrue(
            editor.state.value!!
                .doc.isEmpty,
        )
        assertFalse(editor.state.value!!.isComputing)
    }

    private companion object {
        const val NOW = 1_800_000_000_000L
        val HIDDEN = listOf(HiddenPlace("山", "peak", ll(24.006, 121.0)))
    }
}
