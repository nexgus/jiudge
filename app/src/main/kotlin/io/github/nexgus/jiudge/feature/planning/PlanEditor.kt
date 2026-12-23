package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.overlay.CrosshairTarget
import io.github.nexgus.jiudge.core.paths.AddedPlace
import io.github.nexgus.jiudge.core.paths.HiddenPlace
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PlanDraft
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.routing.RouteResult
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.mapsforge.core.model.LatLong
import kotlin.coroutines.coroutineContext

/** 新的點與相鄰的點至少須相距此距離 (PIS §5.3). */
private const val MIN_SPACING_M = 5.0

/** 規劃與量測需要地圖畫面與主 Activity 進行的操作. */
internal interface PlanHost {
    /** 準心目前所在之處. 地圖檢視尚未建立時為 null, 這時放點的操作不進行. */
    fun crosshair(): Crosshair?

    /** 把 [at] 移到準心. */
    fun centerOn(at: LatLong)

    /** 框住整條路線. */
    fun frame(points: List<LatLong>)

    /** 開啟編輯中的規劃路線的統計畫面. */
    fun openStats()

    /** 檢查檔案存取權. 未授予時顯示訊息並回傳 false. */
    suspend fun requireFiles(): Boolean

    fun showMessage(text: String)
}

/**
 * 規劃路線的編輯與量測 (PES 第 5 章, PIS §5.3). 只在負責畫面的執行緒上呼叫.
 *
 * @param measure 在背景計算資訊列的數值. 同時只呼叫一次, 無法計算時拋出 [JiudgeException].
 */
internal class PlanEditor(
    private val scope: CoroutineScope,
    private val store: PathStore,
    private val opened: OpenedPaths,
    private val routing: PlanRouting,
    private val host: PlanHost,
    private val measure: (List<List<LatLong>>) -> PlanTotals,
    private val now: () -> Long = System::currentTimeMillis,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * 編輯的對象. 新規劃的 [file] 為 null, [name] 為空字串.
     *
     * @property original 進入編輯時的內容, 用於判定是否有未儲存的變更.
     */
    private class Subject(
        val file: String? = null,
        val name: String = "",
        val createdAt: Long? = null,
        val origin: String = SavedPath.ORIGIN_JIUDGE,
        val original: PlanDoc = PlanDoc.EMPTY,
        val added: List<AddedPlace> = emptyList(),
        val hidden: List<HiddenPlace> = emptyList(),
        val unknown: List<String> = emptyList(),
    )

    /** 操作不生效. [error] 為 null 時表示太接近相鄰的點. */
    private class Rejected(
        val error: ErrorCode?,
    ) : Exception()

    private val _state = MutableStateFlow<PlanState?>(null)
    private val _dialog = MutableStateFlow<PlanDialog?>(null)
    private val _isStarting = MutableStateFlow(false)

    /** 不在編輯或量測中時為 null. */
    val state: StateFlow<PlanState?> = _state.asStateFlow()
    val dialog: StateFlow<PlanDialog?> = _dialog.asStateFlow()

    /** 正在讀取檔案, 或檢查 "量測到此" 的兩處. 完成後才進入編輯或量測. */
    val isStarting: StateFlow<Boolean> = _isStarting.asStateFlow()

    private val drafts = DraftFile(scope, io)
    private var subject = Subject()
    private var starting: Job? = null
    private var computing: Job? = null
    private var totalling: Job? = null
    private val measuring = Mutex()
    private var isAskingForFiles = false

    /** 未儲存的規劃的對話框所指的草稿, 與等待該對話框處理完的 [offerDraft]. */
    private var offered: PlanDraft? = null
    private var answered: CompletableDeferred<Unit>? = null

    // 進入與離開.

    fun startNew() = start { enter(PlanMode.EDITING, PlanDoc.EMPTY, Subject()) }

    /** 編輯已開啟的規劃路線. 無法讀取時以對話框告知. */
    fun startEdit(file: String) =
        start {
            if (!host.requireFiles()) return@start
            val path =
                try {
                    withContext(io) { store.load(file) }
                } catch (e: JiudgeException) {
                    _dialog.value = PlanDialog.Failure(Messages.Files.OPEN_FAILED_TITLE, e.code.reason)
                    return@start
                }
            if (path.kind != PathKind.PLAN) return@start
            val doc = PlanDoc.of(path.waypoints, path.segments)
            enter(
                PlanMode.EDITING,
                doc,
                Subject(file, path.name, path.createdAt, path.origin, doc, path.added, path.hidden, path.unknown),
            )
            host.frame(doc.parts.flatten())
        }

    /** 按 "量測". [here] 為現在位置, 沒有定位或位置過舊時為 null. */
    fun startMeasure(here: LatLong?) =
        start {
            enter(PlanMode.MEASURE, PlanDoc.EMPTY, Subject())
            val snapM = host.crosshair()?.snapM
            if (here == null || snapM == null) return@start
            compute(key = null, noRoad = Messages.Planning.NO_ROAD_AT_START) {
                PlanDoc.EMPTY.appended(snapped(here, snapM), emptyList())
            }
        }

    /** 按 "量測到此". 任一處附近沒有路時不進入量測 (PES §5.3). */
    fun measureTo(
        here: LatLong,
        place: LatLong,
    ) = start {
        val snapM = host.crosshair()?.snapM ?: return@start
        val first = snappedOrNull(here, snapM, Messages.Planning.NO_ROAD_AT_LOCATION) ?: return@start
        snappedOrNull(place, snapM, Messages.Planning.NO_ROAD_AT_PLACE) ?: return@start
        val doc = PlanDoc.EMPTY.appended(first, emptyList())
        enter(PlanMode.MEASURE, doc, Subject())
        compute(key = null) {
            val route = routed(first, place, snapM, newPoint = place)
            requireSpacing(route.last(), listOf(first))
            doc.appended(route.last(), route)
        }
    }

    /** 結束量測, 不在量測中時沒有作用. 量測中收到 GPX 檔時亦由此結束. */
    fun endMeasure() {
        if (_state.value?.mode == PlanMode.MEASURE) leave()
    }

    /**
     * 行程啟動後第一次進入地圖畫面時呼叫 (PIS §6.5). 有草稿時顯示 "未儲存的規劃" 對話框, 使用者選擇後返回.
     */
    suspend fun offerDraft() {
        if (_state.value != null || _isStarting.value) return
        // 讀取期間不能進入編輯, 否則新的草稿會蓋過尚未詢問的草稿.
        _isStarting.value = true
        val content =
            try {
                drafts.read()
            } finally {
                _isStarting.value = false
            }
        when (content) {
            DraftFile.Content.None -> Unit
            DraftFile.Content.Unreadable -> {
                drafts.put(null)
                host.showMessage(Messages.Planning.DRAFT_UNREADABLE)
            }
            is DraftFile.Content.Valid -> {
                val answer = CompletableDeferred<Unit>()
                offered = content.draft
                answered = answer
                _dialog.value = PlanDialog.Draft
                answer.await()
            }
        }
    }

    /** 以草稿的內容繼續編輯. 路網資料無法讀取時不進入, 草稿保留到下次啟動. */
    fun resumeDraft() {
        val draft = offered ?: return
        closeOffer()
        val answer = answered
        start {
            // 原檔已不存在或無法讀取時照常編輯, 於儲存時才成為新的規劃路線.
            val source =
                draft.source?.let { file ->
                    try {
                        withContext(io) { store.load(file) }
                    } catch (_: JiudgeException) {
                        null
                    }
                }
            val doc = PlanDoc.of(draft.waypoints, draft.segments)
            val original = source?.let { PlanDoc.of(it.waypoints, it.segments) } ?: PlanDoc.EMPTY
            enter(
                PlanMode.EDITING,
                doc,
                Subject(
                    draft.source,
                    draft.name,
                    source?.createdAt,
                    draft.origin,
                    original,
                    draft.added,
                    draft.hidden,
                    draft.unknown,
                ),
            )
            host.frame(doc.parts.flatten())
        }.invokeOnCompletion { answer?.complete(Unit) }
    }

    /** 刪除草稿. 被編輯的規劃路線仍在已開啟路線的清單中, 不須另行恢復 (PIS §2.8). */
    fun discardDraft() {
        if (offered == null) return
        closeOffer()
        drafts.put(null)
        answered?.complete(Unit)
    }

    private fun closeOffer() {
        offered = null
        _dialog.value = null
    }

    private fun start(block: suspend () -> Unit): Job {
        if (_state.value != null || _isStarting.value) return Job().apply { complete() }
        _isStarting.value = true
        // 立即開始執行, 使尚未開始即被取消時仍會復原旗標.
        return scope
            .launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    if (routing.isReadable()) block() else showUnreadable()
                } finally {
                    _isStarting.value = false
                }
            }.also { starting = it }
    }

    private fun enter(
        mode: PlanMode,
        doc: PlanDoc,
        subject: Subject,
    ) {
        this.subject = subject
        _state.value =
            PlanState(
                mode = mode,
                doc = doc,
                editedFile = subject.file,
                isChanged = mode == PlanMode.EDITING && doc != subject.original,
                target = targetIn(doc),
            )
        updateTotals(doc)
    }

    private fun leave() {
        val left = _state.value ?: return
        computing?.cancel()
        totalling?.cancel()
        _state.value = null
        _dialog.value = null
        subject = Subject()
        if (left.mode == PlanMode.EDITING) drafts.put(null)
    }

    // 地圖畫面的事件.

    /** 準心的位置或地圖的縮放改變. 不在編輯或量測中時沒有作用. */
    fun onCrosshairMoved() {
        val current = _state.value ?: return
        if (current.moving == null) _state.value = current.copy(target = targetIn(current.doc))
    }

    /**
     * 按返回鍵 (PES 表 11-5). 依序為停止計算, 取消移動, 取消編輯或結束量測. 不在編輯或量測中時為 false.
     */
    fun back(): Boolean {
        if (_isStarting.value) {
            starting?.cancel()
            return true
        }
        val current = _state.value ?: return false
        when {
            current.isComputing -> stopComputing()
            current.moving != null -> cancelMove()
            current.mode == PlanMode.EDITING -> cancelEditing()
            else -> leave()
        }
        return true
    }

    /** 按下按鍵列的按鍵. 停用的按鍵沒有作用. */
    fun onKey(key: PlanKey) {
        val current = _state.value ?: return
        if (current.keys.none { it.key == key && it.isEnabled }) return
        val doc = current.doc
        when (key) {
            PlanKey.ADD -> add(doc)
            PlanKey.MOVE_POINT -> (current.target as? CrosshairTarget.OnPoint)?.let { move(doc, it.index) }
            PlanKey.REMOVE_POINT -> (current.target as? CrosshairTarget.OnPoint)?.let { remove(doc, it.index) }
            PlanKey.INSERT_POINT ->
                (current.target as? CrosshairTarget.OnSegment)?.let {
                    move(doc.split(it.index, it.at), doc.insertedPoint(it.index))
                }
            PlanKey.CONFIRM_MOVE -> current.moving?.let(::confirmMove)
            PlanKey.CANCEL_MOVE -> cancelMove()
            PlanKey.REMOVE_LAST -> commit(doc.removed(doc.waypoints.lastIndex))
            PlanKey.STATS -> host.openStats()
            PlanKey.SAVE -> askName()
            PlanKey.CANCEL -> cancelEditing()
            PlanKey.END_MEASURE -> leave()
        }
    }

    // 點與路段.

    private fun add(doc: PlanDoc) {
        val crosshair = host.crosshair() ?: return
        compute(PlanKey.ADD) {
            val last = doc.waypoints.lastOrNull()
            if (last == null) {
                doc.appended(snapped(crosshair.at, crosshair.snapM), emptyList())
            } else {
                val route = routed(last, crosshair.at, crosshair.snapM, newPoint = crosshair.at)
                requireSpacing(route.last(), listOf(last))
                doc.appended(route.last(), route)
            }
        }
    }

    private fun remove(
        doc: PlanDoc,
        point: Int,
    ) {
        if (!doc.needsRouteToRemove(point)) {
            commit(doc.removed(point))
            return
        }
        val snapM = host.crosshair()?.snapM ?: return
        compute(PlanKey.REMOVE_POINT) {
            doc.removed(point, routed(doc.waypoints[point - 1], doc.waypoints[point + 1], snapM))
        }
    }

    private fun move(
        doc: PlanDoc,
        point: Int,
    ) {
        _state.value = _state.value?.copy(moving = MovingPoint(doc, point), target = null)
        host.centerOn(doc.waypoints[point])
    }

    /** 失敗或停止計算時留在移動的步驟, 使用者可以改移到他處. */
    private fun confirmMove(moving: MovingPoint) {
        val crosshair = host.crosshair() ?: return
        val (doc, point) = moving
        val previous = doc.previous(point)
        val next = doc.next(point)
        compute(PlanKey.CONFIRM_MOVE) {
            val (at, snapM) = crosshair.at to crosshair.snapM
            val before = previous?.let { routed(it, at, snapM, newPoint = at) }
            // 第二段由第一段的終點出發, 使兩段在同一處相接.
            val after = next?.let { routed(before?.last() ?: at, it, snapM, newPoint = at.takeIf { before == null }) }
            val to = before?.last() ?: after?.first() ?: snapped(at, snapM)
            requireSpacing(to, listOfNotNull(previous, next))
            doc.moved(point, to, before, after)
        }
    }

    private fun cancelMove() {
        val current = _state.value ?: return
        _state.value = current.copy(moving = null, target = targetIn(current.doc))
    }

    /**
     * 進行一次路線計算, 成功時以 [result] 的結果取代內容, 失敗時顯示原因而內容不變.
     *
     * @param noRoad 附近沒有路時的訊息.
     */
    private fun compute(
        key: PlanKey?,
        noRoad: String = Messages.Planning.NO_ROAD_NEARBY,
        result: suspend () -> PlanDoc,
    ) {
        val operation = PlanOperation(key, _state.value?.target)
        _state.value = _state.value?.copy(operation = operation)
        computing =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    val doc = result()
                    coroutineContext.ensureActive()
                    commit(doc)
                } catch (e: Rejected) {
                    coroutineContext.ensureActive()
                    reject(e.error, noRoad)
                } finally {
                    endOperation(operation)
                }
            }
    }

    private fun stopComputing() {
        computing?.cancel()
        _state.value?.operation?.let(::endOperation)
    }

    private fun endOperation(operation: PlanOperation) {
        val current = _state.value ?: return
        if (current.operation === operation) _state.value = current.copy(operation = null)
    }

    private fun commit(doc: PlanDoc) {
        val current = _state.value ?: return
        val isChanged = current.mode == PlanMode.EDITING && doc != subject.original
        _state.value =
            current.copy(doc = doc, isChanged = isChanged, moving = null, operation = null, target = targetIn(doc))
        updateTotals(doc)
        // 與原本的內容相同, 或沒有任何點時, 沒有可以恢復的變更.
        if (current.mode == PlanMode.EDITING) drafts.put(if (isChanged && !doc.isEmpty) draftOf(doc) else null)
    }

    private fun reject(
        error: ErrorCode?,
        noRoad: String,
    ) {
        if (error == ErrorCode.ROUTING_UNREADABLE) {
            // 沒有任何點時不能進行任何操作, 因此離開. 已有內容時留下, 使規劃仍可儲存.
            if (_state.value?.doc?.isEmpty == true) leave()
            showUnreadable()
            return
        }
        host.showMessage(
            when (error) {
                null -> Messages.Planning.TOO_CLOSE
                ErrorCode.NO_ROAD_NEARBY -> noRoad
                ErrorCode.ROUTE_TIMEOUT -> Messages.Planning.ROUTE_TIMEOUT
                else -> Messages.Planning.ROUTE_NOT_FOUND
            },
        )
    }

    private fun showUnreadable() {
        _dialog.value =
            PlanDialog.Failure(Messages.Planning.ROUTING_UNREADABLE_TITLE, Messages.Planning.ROUTING_UNREADABLE_BODY)
    }

    private suspend fun snapped(
        p: LatLong,
        maxSnapM: Double,
    ): LatLong =
        when (val result = routing.snap(p, maxSnapM)) {
            is RouteResult.Success -> result.snappedTo
            is RouteResult.Failed -> throw Rejected(result.error)
        }

    /** 失敗時顯示原因並回傳 null. */
    private suspend fun snappedOrNull(
        p: LatLong,
        maxSnapM: Double,
        noRoad: String,
    ): LatLong? =
        try {
            snapped(p, maxSnapM)
        } catch (e: Rejected) {
            reject(e.error, noRoad)
            null
        }

    /**
     * [from] 到 [to] 的路線, 兩端即為路段兩端的點. [newPoint] 為兩者之中由使用者放置的一端, 其位置取移入路網後的位置.
     *
     * 其餘的一端為已確定的點, 先移到最近的路再計算, 兩者之間以直線連接. 匯入的路段的端點可能不在路網上.
     */
    private suspend fun routed(
        from: LatLong,
        to: LatLong,
        maxSnapM: Double,
        newPoint: LatLong? = null,
    ): List<LatLong> {
        val start = if (from === newPoint) from else roadNear(from)
        val end = if (to === newPoint) to else roadNear(to)
        return when (val result = routing.route(start, end, maxSnapM)) {
            is RouteResult.Success ->
                joined(
                    if (from === newPoint) result.points.first() else from,
                    result.points,
                    if (to === newPoint) result.points.last() else to,
                )
            is RouteResult.Failed -> {
                if (result.error != ErrorCode.NO_ROAD_NEARBY) throw Rejected(result.error)
                // 新的點附近有路時, 是該處的路與另一端不相通, BRouter 因此把端點移到遠處.
                if (newPoint != null) snapped(newPoint, maxSnapM)
                throw Rejected(ErrorCode.ROUTE_NOT_FOUND)
            }
        }
    }

    private suspend fun roadNear(point: LatLong): LatLong =
        when (val result = routing.snap(point, Double.POSITIVE_INFINITY)) {
            is RouteResult.Success -> result.snappedTo
            is RouteResult.Failed ->
                throw Rejected(if (result.error == ErrorCode.NO_ROAD_NEARBY) ErrorCode.ROUTE_NOT_FOUND else result.error)
        }

    private fun requireSpacing(
        at: LatLong,
        neighbours: List<LatLong>,
    ) {
        if (neighbours.any { GeoMath.distance(it, at) <= MIN_SPACING_M }) throw Rejected(null)
    }

    private fun targetIn(doc: PlanDoc): CrosshairTarget? = host.crosshair()?.let(doc::target)

    /** 計算完成之前維持先前的數值, 使距離與爬升同時更新. */
    private fun updateTotals(doc: PlanDoc) {
        totalling?.cancel()
        totalling =
            scope.launch {
                val totals =
                    measuring.withLock {
                        withContext(io) {
                            try {
                                measure(doc.parts)
                            } catch (_: JiudgeException) {
                                PlanTotals(doc.lengthM, null, null)
                            }
                        }
                    }
                _state.value?.let { if (it.doc === doc) _state.value = it.copy(totals = totals) }
            }
    }

    // 儲存與取消.

    /** 編輯中的內容, 供統計畫面讀取. 新規劃的名稱為空字串. 不在編輯中時為 null. */
    fun current(): SavedPath? {
        val doc = _state.value?.takeIf { it.mode == PlanMode.EDITING }?.doc ?: return null
        return SavedPath(
            name = subject.name,
            kind = PathKind.PLAN,
            createdAt = subject.createdAt ?: now(),
            origin = subject.origin,
            waypoints = doc.waypoints,
            segments = doc.segments,
            added = subject.added,
            hidden = subject.hidden,
            unknown = subject.unknown,
        )
    }

    private fun draftOf(doc: PlanDoc) =
        PlanDraft(
            name = subject.name,
            source = subject.file,
            origin = subject.origin,
            waypoints = doc.waypoints,
            segments = doc.segments,
            added = subject.added,
            hidden = subject.hidden,
            unknown = subject.unknown,
        )

    private fun askName() {
        if (isAskingForFiles) return
        isAskingForFiles = true
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                if (host.requireFiles() && _state.value != null) _dialog.value = PlanDialog.Save(subject.name)
            } finally {
                isAskingForFiles = false
            }
        }
    }

    /** 儲存對話框的 "儲存". */
    fun save(name: String) {
        val shown = _dialog.value as? PlanDialog.Save ?: return
        val path = current() ?: return
        if (shown.isSaving) return
        _dialog.value = PlanDialog.Save(name, isSaving = true)
        val file = subject.file
        scope.launch {
            try {
                val saved = withContext(io) { write(path, file, name) }
                opened.replaced(file, saved)
                leave()
                host.showMessage(Messages.Planning.saved(name))
            } catch (e: JiudgeException) {
                if (e.code == ErrorCode.DUPLICATE_NAME) {
                    _dialog.value = PlanDialog.Save(name, isNameTaken = true)
                } else {
                    _dialog.value =
                        PlanDialog.Failure(Messages.Common.SAVE_FAILED_TITLE, Messages.Common.saveFailedBody(e.code.reason))
                }
            }
        }
    }

    /** 原檔已不存在或無法讀取時, 存成新的規劃路線 (PIS §2.3). */
    private fun write(
        path: SavedPath,
        file: String?,
        name: String,
    ): String {
        val original =
            try {
                file?.let(store::load)
            } catch (e: JiudgeException) {
                if (e.code != ErrorCode.NOT_FOUND && e.code != ErrorCode.UNREADABLE) throw e
                null
            }
        return if (file == null || original == null) {
            store.saveNew(path.copy(createdAt = now()), name)
        } else {
            store.replace(file, path.copy(createdAt = original.createdAt), name)
        }
    }

    private fun cancelEditing() {
        if (_state.value?.isChanged == true) _dialog.value = PlanDialog.Discard else leave()
    }

    /** 確認放棄未儲存的變更. */
    fun confirmDiscard() {
        if (_dialog.value == PlanDialog.Discard) leave()
    }

    /** 關閉對話框而不改變內容. 未儲存的規劃須選擇其中一個按鍵, 儲存中不能關閉. */
    fun closeDialog() {
        val shown = _dialog.value
        if (shown == PlanDialog.Draft || (shown as? PlanDialog.Save)?.isSaving == true) return
        _dialog.value = null
    }
}
