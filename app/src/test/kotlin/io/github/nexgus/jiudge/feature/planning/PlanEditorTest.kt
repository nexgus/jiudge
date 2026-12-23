package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.overlay.PathStyleKind
import io.github.nexgus.jiudge.core.paths.AddedPlace
import io.github.nexgus.jiudge.core.paths.HiddenPlace
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PlanDraft
import io.github.nexgus.jiudge.core.paths.PlanSegment
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.ll
import io.github.nexgus.jiudge.core.paths.plan
import io.github.nexgus.jiudge.core.routing.RouteResult
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.FakePreferences
import io.github.nexgus.jiudge.core.storage.JiudgeException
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
    private val opened = OpenedPaths(scope, AppSettings(FakePreferences()), store, { true }, Dispatchers.Unconfined)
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

        override suspend fun isReadable() = readable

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
        val centered = mutableListOf<LatLong>()
        val framed = mutableListOf<List<LatLong>>()

        override fun crosshair() = if (hasMap) Crosshair(at, 50.0, 100.0) else null

        override fun centerOn(at: LatLong) {
            centered += at
        }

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

    private fun PlanEditor.aim(at: LatLong) {
        host.at = at
        onCrosshairMoved()
    }

    private fun PlanEditor.press(
        key: PlanKey,
        at: LatLong? = null,
    ) {
        at?.let { aim(it) }
        onKey(key)
    }

    private fun PlanEditor.addPoints(vararg points: Int) = points.forEach { press(PlanKey.ADD, p(it)) }

    private val PlanEditor.points get() = state.value!!.doc.waypoints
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

    /** 儲存並開啟一條含自行加入與已移除的地點的規劃路線. */
    private fun existing(
        vararg segments: PlanSegment = arrayOf(seg(0, 1), seg(1, 2)),
        name: String = "原路線",
    ): String =
        runBlocking {
            val path = plan(*segments, createdAt = 5).copy(added = ADDED, hidden = HIDDEN, unknown = listOf("""{"k":"new"}"""))
            store.saveNew(path, name).also { opened.open(it) }
        }

    private fun offer(editor: PlanEditor) = scope.launch { editor.offerDraft() }

    // 按鍵列.

    @Test
    fun `keys depend on where the crosshair is`() {
        editor.startNew()
        val rest = listOf(PlanKey.REMOVE_LAST, PlanKey.STATS, PlanKey.SAVE, PlanKey.CANCEL)
        assertEquals(listOf(PlanKey.ADD) + rest, editor.keys)
        assertEquals(listOf(PlanKey.ADD, PlanKey.CANCEL), editor.enabled)
        editor.addPoints(0)
        assertEquals(listOf(PlanKey.MOVE_POINT, PlanKey.REMOVE_POINT) + rest, editor.keys)
        assertEquals(listOf(PlanKey.MOVE_POINT, PlanKey.REMOVE_POINT, PlanKey.REMOVE_LAST, PlanKey.CANCEL), editor.enabled)
        editor.addPoints(1)
        assertEquals(editor.keys, editor.enabled)
        editor.aim(ll(24.005, 121.0))
        assertEquals(listOf(PlanKey.INSERT_POINT) + rest, editor.keys)
        assertEquals(editor.keys, editor.enabled)
        editor.aim(p(5))
        assertEquals(listOf(PlanKey.ADD) + rest, editor.keys)
    }

    @Test
    fun `measuring has no key to save`() {
        editor.startMeasure(null)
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
        editor.aim(ll(24.005, 121.0))
        assertFalse(PlanKey.INSERT_POINT in editor.enabled)
        assertFalse(PlanKey.REMOVE_LAST in editor.enabled)
        editor.press(PlanKey.INSERT_POINT)
        editor.press(PlanKey.REMOVE_LAST)
        for (end in 0..1) {
            editor.aim(p(end))
            assertEquals(listOf(PlanKey.STATS, PlanKey.SAVE, PlanKey.CANCEL), editor.enabled)
            editor.press(PlanKey.MOVE_POINT)
            editor.press(PlanKey.REMOVE_POINT)
        }
        assertNull(editor.state.value!!.moving)
        assertEquals(listOf(p(0), p(1)), editor.points)
        // 其後可以加入點, 該點也可以移除.
        editor.addPoints(2)
        editor.press(PlanKey.REMOVE_LAST)
        assertEquals(listOf(p(0), p(1)), editor.points)
        assertFalse(editor.state.value!!.isChanged)
    }

    // 點與路段.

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
            listOf(p(1), road, added),
            editor.state.value!!
                .doc.segments
                .last()
                .points,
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
        // 按鍵列不隨準心改變.
        editor.press(PlanKey.REMOVE_POINT, p(0))
        assertEquals(PlanKey.ADD, editor.keys.first())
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
    fun `points are removed with a new route only between neighbours`() {
        editor.startNew()
        editor.addPoints(0, 1, 2, 3)
        routing.routes.clear()
        editor.press(PlanKey.REMOVE_POINT, p(1))
        assertEquals(listOf(p(0), p(2), p(3)), editor.points)
        assertEquals(listOf(p(0) to p(2)), routing.routes)
        editor.press(PlanKey.REMOVE_POINT, p(0))
        editor.press(PlanKey.REMOVE_LAST)
        assertEquals(listOf(p(2)), editor.points)
        assertEquals(1, routing.routes.size)
        editor.press(PlanKey.REMOVE_LAST)
        assertTrue(
            editor.state.value!!
                .doc.isEmpty,
        )
        assertTrue(
            editor.state.value!!
                .painted.points
                .isEmpty(),
        )
    }

    @Test
    fun `a point that cannot be bypassed stays`() {
        editor.startNew()
        editor.addPoints(0, 1, 2)
        routing.routeError = ErrorCode.ROUTE_NOT_FOUND
        editor.press(PlanKey.REMOVE_POINT, p(1))
        assertEquals(3, editor.points.size)
        assertEquals(listOf(Messages.Planning.ROUTE_NOT_FOUND), host.messages)
    }

    @Test
    fun `each point can be moved and only its segments change`() {
        editor.startNew()
        editor.addPoints(0, 1, 2)
        for ((point, routes) in listOf(0 to 1, 1 to 2, 2 to 1)) {
            routing.routes.clear()
            val to = ll(24 + point / 100.0, 121.01)
            editor.press(PlanKey.MOVE_POINT, p(point))
            assertEquals(p(point), host.centered.last())
            assertEquals(listOf(PlanKey.CONFIRM_MOVE, PlanKey.CANCEL_MOVE), editor.keys)
            val painted = editor.state.value!!.painted
            assertEquals(point, painted.points.indexOfFirst { it.isMoving })
            assertTrue(painted.pendingM != null)
            editor.press(PlanKey.CONFIRM_MOVE, to)
            assertEquals(to, editor.points[point])
            assertEquals(routes, routing.routes.size)
            assertNull(editor.state.value!!.moving)
        }
    }

    @Test
    fun `a failed move stays in the step and cancelling restores the point`() {
        editor.startNew()
        editor.addPoints(0, 1)
        val before = editor.state.value!!.doc
        val draft = draft()
        editor.press(PlanKey.MOVE_POINT, p(1))
        editor.press(PlanKey.CONFIRM_MOVE, ll(24.00003, 121.0))
        assertEquals(listOf(Messages.Planning.TOO_CLOSE), host.messages)
        routing.routeError = ErrorCode.ROUTE_NOT_FOUND
        editor.press(PlanKey.CONFIRM_MOVE, p(5))
        assertTrue(editor.state.value!!.moving != null)
        val gate = CompletableDeferred<Unit>()
        routing.routeError = null
        routing.gate = gate
        editor.press(PlanKey.CONFIRM_MOVE)
        assertEquals(emptyList<PlanKey>(), editor.enabled)
        // 返回鍵先停止計算, 再取消移動.
        editor.back()
        assertTrue(editor.state.value!!.moving != null)
        editor.back()
        assertNull(editor.state.value!!.moving)
        assertEquals(before, editor.state.value!!.doc)
        assertEquals(draft, draft())
    }

    @Test
    fun `an inserted point is kept only after it is confirmed`() {
        editor.startNew()
        editor.addPoints(0, 1)
        val before = editor.state.value!!.doc
        val draft = draft()
        val middle = ll(24.005, 121.0)
        editor.press(PlanKey.INSERT_POINT, middle)
        assertEquals(
            3,
            editor.state.value!!
                .painted
                .points.size,
        )
        assertEquals(before, editor.state.value!!.doc)
        assertEquals(draft, draft())
        editor.press(PlanKey.CANCEL_MOVE)
        assertEquals(before, editor.state.value!!.doc)
        assertEquals(PlanKey.INSERT_POINT, editor.keys.first())
        editor.press(PlanKey.INSERT_POINT)
        val to = ll(24.005, 121.01)
        editor.press(PlanKey.CONFIRM_MOVE, to)
        assertEquals(listOf(p(0), to, p(1)), editor.points)
        assertEquals(editor.points, draft()!!.waypoints)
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
    fun `measuring starts from the present location`() {
        editor.startMeasure(p(3))
        assertEquals(listOf(p(3)), editor.points)
        editor.endMeasure()
        routing.snapError = { ErrorCode.NO_ROAD_NEARBY }
        editor.startMeasure(p(3))
        assertTrue(
            editor.state.value!!
                .doc.isEmpty,
        )
        assertEquals(listOf(Messages.Planning.NO_ROAD_AT_START), host.messages)
    }

    @Test
    fun `measuring to a place needs a road at both ends`() {
        editor.measureTo(p(0), p(3))
        assertEquals(listOf(p(0), p(3)), editor.points)
        editor.back()
        assertNull(editor.state.value)
        for ((bad, message) in listOf(p(0) to Messages.Planning.NO_ROAD_AT_LOCATION, p(3) to Messages.Planning.NO_ROAD_AT_PLACE)) {
            routing.snapError = { if (it == bad) ErrorCode.NO_ROAD_NEARBY else null }
            editor.measureTo(p(0), p(3))
            assertNull(editor.state.value)
            assertEquals(message, host.messages.last())
        }
        routing.snapError = { null }
        routing.routeError = ErrorCode.ROUTE_NOT_FOUND
        editor.measureTo(p(0), p(3))
        assertEquals(listOf(p(0)), editor.points)
        assertEquals(Messages.Planning.ROUTE_NOT_FOUND, host.messages.last())
    }

    @Test
    fun `back stops the check before measuring to a place`() {
        val gate = CompletableDeferred<Unit>()
        routing.gate = gate
        editor.measureTo(p(0), p(3))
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
        assertEquals(listOf(file, "原路線"), listOf(draft.source, draft.name))
        assertEquals(listOf(ADDED, HIDDEN), listOf(draft.added, draft.hidden))
        assertEquals(1, draft.unknown.size)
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
            file.put(PlanDraft("", null, SavedPath.ORIGIN_JIUDGE, points.map(::p), points.toList().zipWithNext(::seg)))
        put(0)
        put(0, 1)
        runWrites()
        assertEquals(listOf(p(0), p(1)), draft()!!.waypoints)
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
        assertEquals(listOf(ADDED, HIDDEN), listOf(current.added, current.hidden))
        assertEquals(5L, current.createdAt)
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
        assertEquals(2, draft()!!.waypoints.size)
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
    fun `an edited plan replaces its file`() {
        val file = existing()
        editor.startEdit(file)
        editor.addPoints(3)
        editor.press(PlanKey.SAVE)
        assertEquals(PlanDialog.Save("原路線"), editor.dialog.value)
        editor.save("改名")
        val saved = opened.paths.value.single()
        assertEquals("改名", saved.path.name)
        assertEquals(5L, saved.path.createdAt)
        assertEquals(listOf(ADDED, HIDDEN), listOf(saved.path.added, saved.path.hidden))
        assertEquals(1, store.list().paths.size)
    }

    @Test
    fun `an edited plan can keep its name`() {
        editor.startEdit(existing())
        editor.addPoints(3)
        editor.press(PlanKey.SAVE)
        editor.save("原路線")
        assertNull(editor.state.value)
        val saved = opened.paths.value.single()
        assertEquals(listOf(4, 3), listOf(saved.path.waypoints.size, saved.path.segments.size))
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
        dirs.jiudge.resolve("paths").deleteRecursively()
        dirs.jiudge.put("paths", "")
        editor.save("新路線")
        assertEquals(Messages.Common.SAVE_FAILED_TITLE, (editor.dialog.value as PlanDialog.Failure).title)
        editor.closeDialog()
        assertEquals(2, editor.points.size)
        assertTrue(draft() != null)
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
        assertEquals(2, store.load(file).segments.size)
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
        val ADDED = listOf(AddedPlace("0a1b2c3d", "涼亭", ll(24.005, 121.0), 3.0))
        val HIDDEN = listOf(HiddenPlace("山", "peak", ll(24.006, 121.0)))
    }
}
