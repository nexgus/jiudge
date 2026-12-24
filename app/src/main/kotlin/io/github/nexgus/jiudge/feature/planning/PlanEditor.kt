package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PlanDraft
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.joined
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

/** 新的點與最後一點至少須相距此距離 (PIS §5.3). */
private const val MIN_SPACING_M = 5.0

/** 規劃與量測需要地圖畫面與主 Activity 進行的操作. */
internal interface PlanHost {
    /** 準心目前所在之處. 地圖檢視尚未建立時為 null, 這時放點的操作不進行. */
    fun crosshair(): Crosshair?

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
     * 編輯的對象. 新規劃的 [file] 為 null, [base] 的名稱為空字串.
     *
     * @property createdAt 沒有可以更新的檔案時為 null, 即新規劃, 或草稿的原檔已不存在或無法讀取.
     * @property original 進入編輯時的內容, 用於判定是否有未儲存的變更.
     * @property base 點以外的內容, 例如照片與移除的地點, 儲存時原樣寫回. 其中的點與加入時間不使用.
     */
    private class Subject(
        val file: String? = null,
        val createdAt: Long? = null,
        val original: PlanDoc = PlanDoc.EMPTY,
        val base: SavedPath = SavedPath("", PathKind.PLAN, 0, SavedPath.ORIGIN_JIUDGE),
    ) {
        val name: String get() = base.name
    }

    /** 操作不生效. [error] 為 null 時表示太接近最後一點. */
    private class Rejected(
        val error: ErrorCode?,
    ) : Exception()

    private val _state = MutableStateFlow<PlanState?>(null)
    private val _dialog = MutableStateFlow<PlanDialog?>(null)
    private val _isStarting = MutableStateFlow(false)

    /** 不在編輯或量測中時為 null. */
    val state: StateFlow<PlanState?> = _state.asStateFlow()
    val dialog: StateFlow<PlanDialog?> = _dialog.asStateFlow()

    /** 正在讀取檔案或檢查路網資料. 完成後才進入編輯或量測. */
    val isStarting: StateFlow<Boolean> = _isStarting.asStateFlow()

    private val drafts = DraftFile(scope, io)
    private var subject = Subject()
    private var starting: Job? = null
    private var computing: Job? = null
    private var totalling: Job? = null
    private val measuring = Mutex()
    private var isAskingForFiles = false

    /** 儲存失敗時使用者已輸入的名稱, 供再次儲存時顯示. */
    private var typedName: String? = null

    /** 未儲存的規劃的對話框所指的草稿, 與等待該對話框處理完的 [offerDraft]. */
    private var offered: PlanDraft? = null
    private var answered: CompletableDeferred<Unit>? = null

    /** 可能有尚未詢問的草稿. 詢問之前不能進入編輯, 否則新的草稿會蓋過它. */
    private var mayHaveDraft = true

    // 進入與離開.

    fun startNew() = startEditing { enter(PlanMode.EDITING, PlanDoc.EMPTY, Subject()) }

    /** 編輯已開啟的規劃路線. 無法讀取時以對話框告知. */
    fun startEdit(file: String) =
        startEditing {
            if (!host.requireFiles()) return@startEditing
            val path =
                try {
                    withContext(io) { store.load(file) }
                } catch (e: JiudgeException) {
                    _dialog.value = PlanDialog.Failure(Messages.Files.OPEN_FAILED_TITLE, e.code.reason)
                    return@startEditing
                }
            if (path.kind != PathKind.PLAN) return@startEditing
            val doc = PlanDoc.of(path.sections)
            enter(PlanMode.EDITING, doc, Subject(file, path.createdAt, doc, path))
            host.frame(doc.parts.flatten())
        }

    /** 按 "量測". */
    fun startMeasure() = start { enter(PlanMode.MEASURE, PlanDoc.EMPTY, Subject()) }

    /** 結束量測, 不在量測中時沒有作用. 量測中收到 GPX 檔時亦由此結束. */
    fun endMeasure() {
        if (_state.value?.mode == PlanMode.MEASURE) leave()
    }

    /**
     * 行程啟動後第一次進入地圖畫面時呼叫 (PIS §6.5). 有草稿時顯示 "未儲存的規劃" 對話框, 使用者選擇後返回.
     * 在此之前即進入編輯時, 由 [startEditing] 呼叫.
     */
    suspend fun offerDraft() {
        if (offered != null) {
            answered?.await()
            return
        }
        if (!mayHaveDraft || _state.value != null || _isStarting.value) return
        // 讀取期間不能進入編輯, 否則新的草稿會蓋過尚未詢問的草稿.
        _isStarting.value = true
        val content =
            try {
                drafts.read()
            } finally {
                _isStarting.value = false
            }
        when (content) {
            DraftFile.Content.None -> mayHaveDraft = false
            DraftFile.Content.Unreadable -> {
                mayHaveDraft = false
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
            val file = draft.source?.let { withContext(io) { store.referenceOf(it, PathKind.PLAN) } }
            val source =
                file?.let {
                    try {
                        withContext(io) { store.load(file) }
                    } catch (_: JiudgeException) {
                        null
                    }
                }
            val doc = PlanDoc.of(draft.path.sections)
            val original = source?.let { PlanDoc.of(it.sections) } ?: PlanDoc.EMPTY
            mayHaveDraft = false
            enter(PlanMode.EDITING, doc, Subject(file, source?.createdAt, original, draft.path))
            host.frame(doc.parts.flatten())
        }.invokeOnCompletion { answer?.complete(Unit) }
    }

    /** 刪除草稿. 被編輯的規劃路線仍在已開啟路線的清單中, 不須另行恢復 (PIS §2.8). */
    fun discardDraft() {
        if (offered == null) return
        closeOffer()
        mayHaveDraft = false
        drafts.put(null)
        answered?.complete(Unit)
    }

    private fun closeOffer() {
        offered = null
        _dialog.value = null
    }

    /** 有尚未詢問的草稿時先行詢問. 使用者繼續編輯草稿時, 不進行 [block]. */
    private fun startEditing(block: suspend () -> Unit) {
        if (!mayHaveDraft) {
            start(block)
            return
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            offerDraft()
            if (!mayHaveDraft) start(block)
        }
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
        typedName = null
        if (left.mode == PlanMode.EDITING) drafts.put(null)
    }

    // 地圖畫面的事件.

    /**
     * 按返回鍵 (PES 表 11-5). 依序為停止計算, 放棄編輯或結束量測. 不在編輯或量測中時為 false.
     */
    fun back(): Boolean {
        if (_isStarting.value) {
            starting?.cancel()
            return true
        }
        val current = _state.value ?: return false
        when {
            current.isComputing -> stopComputing()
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
            PlanKey.REMOVE_LAST -> commit(doc.withoutLast())
            PlanKey.STATS -> host.openStats()
            PlanKey.SAVE -> askToSave()
            PlanKey.CANCEL -> cancelEditing()
            PlanKey.END_MEASURE -> leave()
        }
    }

    // 點與路段.

    private fun add(doc: PlanDoc) {
        val crosshair = host.crosshair() ?: return
        compute {
            val last = doc.last
            if (last == null) {
                doc.appended(snapped(crosshair.at, crosshair.snapM), emptyList())
            } else {
                val route = routed(last, crosshair.at, crosshair.snapM)
                if (GeoMath.distance(last, route.last()) <= MIN_SPACING_M) throw Rejected(null)
                doc.appended(route.last(), route)
            }
        }
    }

    /** 進行一次路線計算, 成功時以 [result] 的結果取代內容, 失敗時顯示原因而內容不變. */
    private fun compute(result: suspend () -> PlanDoc) {
        val operation = PlanOperation()
        _state.value = _state.value?.copy(operation = operation)
        computing =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    val doc = result()
                    coroutineContext.ensureActive()
                    commit(doc)
                } catch (e: Rejected) {
                    coroutineContext.ensureActive()
                    reject(e.error)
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
        _state.value = current.copy(doc = doc, isChanged = isChanged, operation = null)
        updateTotals(doc)
        // 與原本的內容相同, 或沒有任何點時, 沒有可以恢復的變更.
        if (current.mode == PlanMode.EDITING) drafts.put(if (isChanged && !doc.isEmpty) draftOf(doc) else null)
    }

    private fun reject(error: ErrorCode?) {
        if (error == ErrorCode.ROUTING_UNREADABLE) {
            // 沒有任何點時不能進行任何操作, 因此離開. 已有內容時留下, 使規劃仍可儲存.
            if (_state.value?.doc?.isEmpty == true) leave()
            showUnreadable()
            return
        }
        host.showMessage(
            when (error) {
                null -> Messages.Planning.TOO_CLOSE
                ErrorCode.NO_ROAD_NEARBY -> Messages.Planning.NO_ROAD_NEARBY
                ErrorCode.ROUTE_TOUGH_ONLY -> Messages.Planning.ROUTE_TOUGH_ONLY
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

    /**
     * 已確定的點 [from] 到新的點 [to] 的路線. 終點為 [to] 移入路網後的位置.
     *
     * [from] 先移到最近的路再計算, 兩者之間以直線連接. 匯入的路段的端點可能不在路網上.
     */
    private suspend fun routed(
        from: LatLong,
        to: LatLong,
        maxSnapM: Double,
    ): List<LatLong> =
        when (val result = routing.route(roadNear(from), to, maxSnapM)) {
            is RouteResult.Success -> joined(from, result.points, result.points.last())
            is RouteResult.Failed -> {
                if (result.error != ErrorCode.NO_ROAD_NEARBY) throw Rejected(result.error)
                // 新的點附近有路時, 是該處的路與另一端不相通, BRouter 因此把端點移到遠處.
                snapped(to, maxSnapM)
                throw Rejected(ErrorCode.ROUTE_NOT_FOUND)
            }
        }

    private suspend fun roadNear(point: LatLong): LatLong =
        when (val result = routing.snap(point, Double.POSITIVE_INFINITY)) {
            is RouteResult.Success -> result.snappedTo
            is RouteResult.Failed ->
                throw Rejected(if (result.error == ErrorCode.NO_ROAD_NEARBY) ErrorCode.ROUTE_NOT_FOUND else result.error)
        }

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
        return subject.base.copy(createdAt = subject.createdAt ?: now(), sections = doc.sections)
    }

    private fun draftOf(doc: PlanDoc) = PlanDraft(subject.file, subject.base.copy(sections = doc.sections))

    /** 有既有的檔案可以更新時, 先選擇存檔或另存新檔. */
    private fun saveDialog(): PlanDialog =
        if (subject.createdAt != null) PlanDialog.Choose(subject.name) else PlanDialog.Save(typedName ?: subject.name)

    private fun askToSave() {
        if (isAskingForFiles) return
        isAskingForFiles = true
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                if (host.requireFiles() && _state.value != null) _dialog.value = saveDialog()
            } finally {
                isAskingForFiles = false
            }
        }
    }

    /** 選擇存檔. 以編輯的內容更新既有的規劃路線, 名稱不變. */
    fun overwrite() {
        val shown = _dialog.value as? PlanDialog.Choose ?: return
        val file = subject.file ?: return
        if (shown.isSaving) return
        _dialog.value = shown.copy(isSaving = true)
        write(shown.name, isCopy = true) { path -> update(path, file, shown.name) }
    }

    /** 選擇另存新檔, 改為輸入名稱. */
    fun askCopyName() {
        val shown = _dialog.value as? PlanDialog.Choose ?: return
        if (!shown.isSaving) _dialog.value = PlanDialog.Save(typedName ?: shown.name, isCopy = true)
    }

    /** 名稱對話框的 "儲存". 一律存成新的規劃路線, 另存新檔時既有的規劃路線不變. */
    fun save(name: String) {
        val shown = _dialog.value as? PlanDialog.Save ?: return
        if (shown.isSaving) return
        _dialog.value = PlanDialog.Save(name, shown.isCopy, isSaving = true)
        typedName = name
        write(name, shown.isCopy) { path -> store.saveNew(path.copy(createdAt = now()), name) }
    }

    /** 以 [block] 寫入並回傳檔案的指稱. 成功時離開編輯, 地圖上的原路線改為儲存的路線. */
    private fun write(
        name: String,
        isCopy: Boolean,
        block: (SavedPath) -> String,
    ) {
        val path = current() ?: return
        val file = subject.file
        scope.launch {
            try {
                val saved = withContext(io) { block(path) }
                opened.replaced(file, saved)
                leave()
                host.showMessage(Messages.Planning.saved(name))
            } catch (e: JiudgeException) {
                _dialog.value =
                    if (e.code == ErrorCode.DUPLICATE_NAME) {
                        PlanDialog.Save(name, isCopy, isNameTaken = true)
                    } else {
                        PlanDialog.Failure(Messages.Common.SAVE_FAILED_TITLE, Messages.Common.saveFailedBody(e.code.reason))
                    }
            }
        }
    }

    /** 原檔在編輯期間消失或無法讀取時, 存成新的規劃路線 (PIS §2.3). */
    private fun update(
        path: SavedPath,
        file: String,
        name: String,
    ): String {
        val original =
            try {
                store.load(file)
            } catch (e: JiudgeException) {
                if (e.code != ErrorCode.NOT_FOUND && e.code != ErrorCode.UNREADABLE) throw e
                return store.saveNew(path.copy(createdAt = now()), name)
            }
        return store.replace(file, path.copy(createdAt = original.createdAt), name)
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
        val isSaving = (shown as? PlanDialog.Save)?.isSaving == true || (shown as? PlanDialog.Choose)?.isSaving == true
        if (shown == PlanDialog.Draft || isSaving) return
        _dialog.value = null
    }
}
