package io.github.nexgus.jiudge.feature.stats

import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.paths.HiddenPlace
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.places.PlaceIndexState
import io.github.nexgus.jiudge.core.places.ProfileMark
import io.github.nexgus.jiudge.core.places.ProfilePlaces
import io.github.nexgus.jiudge.core.profile.Axis
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.StatsAxis
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.SnackbarAction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 統計畫面 (PES 第 8 章, §11.6). 只在負責畫面的執行緒上呼叫.
 *
 * [scope] 須比畫面長, 使畫面關閉後仍完成地點的寫入, 並可以復原移除的地點.
 */
internal class StatsScreenState(
    private val scope: CoroutineScope,
    private val settings: AppSettings,
    private val source: StatsSource,
    private val showMessage: (String, SnackbarAction?) -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** 一次開啟的路線. [file] 為 null 時檔案尚未定案, 不能移除地點. */
    private class Subject(
        var file: String?,
        var path: SavedPath,
    ) {
        val parts = path.parts()

        /** 計算完成之前為 null. */
        var stats: TraceStats? = null
    }

    private val _ui = MutableStateFlow(StatsUi())
    private val _placeFailure = MutableStateFlow<String?>(null)

    val ui: StateFlow<StatsUi> = _ui.asStateFlow()

    /** 地點寫入失敗的原因. 沒有須告知的失敗時為 null. 畫面關閉後按 "復原" 也可能失敗. */
    val placeFailure: StateFlow<String?> = _placeFailure.asStateFlow()

    /** 最近一次開啟的對象. */
    private var target: StatsTarget? = null
    private var subject: Subject? = null

    /** 顯示中的已儲存的路線目前的指稱. 對象不是已儲存的路線時為 null. */
    val savedTarget: StatsTarget.Saved?
        get() = (target as? StatsTarget.Saved)?.let { StatsTarget.Saved(subject?.file ?: it.file) }

    /** 最近一次移除地點的路線, 供畫面關閉後復原. */
    private var undoable: Subject? = null
    private var opening: Job? = null
    private val writing = Mutex()
    private val marking = Mutex()

    init {
        scope.launch {
            source.placeIndex
                .map { it == PlaceIndexState.Ready }
                .distinctUntilChanged()
                .collect { refreshMarks() }
        }
    }

    /** 顯示 [target] 目前的內容. 為 null 時統計畫面已關閉. */
    fun show(target: StatsTarget?) {
        opening?.cancel()
        subject = null
        this.target = target
        _ui.value = StatsUi(isSaved = target is StatsTarget.Saved)
        when (target) {
            is StatsTarget.Saved -> {
                // 等待先前的寫入, 使讀取的內容包括它.
                open { Subject(target.file, writing.withLock { withContext(io) { source.load(target.file) } }) }
            }

            StatsTarget.Editing -> {
                val path = source.editing()
                open { Subject(null, path) }
            }

            StatsTarget.Recording -> {
                val snapshot = source.recording()
                open { Subject(null, snapshot.toPath(snapshot.source?.let { original(it) })) }
            }

            null -> {
                Unit
            }
        }
    }

    /** 接續錄製的原檔. 無法讀取時, 統計仍以本次錄製的點計算. */
    private suspend fun original(file: String): SavedPath? =
        try {
            withContext(io) { source.load(file) }
        } catch (_: JiudgeException) {
            null
        }

    private fun open(read: suspend () -> Subject) {
        opening =
            scope.launch {
                try {
                    val opened = read()
                    subject = opened
                    val isNewPlan = opened.file == null && opened.path.name.isBlank()
                    val timeRecord = withContext(io) { opened.path.timeRecord }
                    val title = if (isNewPlan) Messages.Stats.NEW_PLAN_TITLE else opened.path.name
                    _ui.update { it.copy(title = title, timeRecord = timeRecord) }
                    opened.stats = withContext(io) { source.compute(opened.path) }
                    refreshMarks()
                } catch (e: JiudgeException) {
                    _ui.update { it.copy(failure = e.code.reason) }
                }
            }
    }

    /**
     * 重新標示地點, 並顯示統計的結果. 依呼叫的順序進行, 每次使用當時最新的內容.
     */
    private suspend fun refreshMarks() =
        marking.withLock {
            val current = subject ?: return@withLock
            val stats = current.stats ?: return@withLock
            val path = current.path
            val marks =
                withContext(io) {
                    ProfilePlaces.mark(current.parts, stats.profile, source.places().orEmpty(), path.hidden)
                }
            if (subject !== current) return@withLock
            _ui.update { old ->
                val shown =
                    old.copy(
                        stats = stats,
                        marks = marks,
                        canRemovePlaces = current.file?.let { !source.isBeingRecorded(it) } == true,
                    )
                if (old.stats == null) shown.copy(axis = storedAxis(shown)) else shown
            }
        }

    /** 記住的橫軸不適用於這條路線時為距離, 而不改變記住的值. */
    private fun storedAxis(ui: StatsUi): Axis = if (ui.canSelectTime && settings.statsAxis == StatsAxis.TIME) Axis.TIME else Axis.DISTANCE

    fun selectAxis(axis: Axis) {
        // 只能以距離為橫軸時, 點選 "距離" 不改變記住的值.
        if (axis == _ui.value.axis) return
        settings.statsAxis = if (axis == Axis.TIME) StatsAxis.TIME else StatsAxis.DISTANCE
        _ui.update { it.copy(axis = axis) }
    }

    /** 游標移到取樣點 [sample]. 為 null 時關閉游標. */
    fun moveCursor(sample: Int?) = _ui.update { it.copy(cursor = sample, picked = null) }

    fun moveCursorTo(mark: ProfileMark) = _ui.update { it.copy(cursor = mark.sample, picked = mark) }

    /** 移除游標所在的地點的每一處. */
    fun removePlace() {
        val current = subject ?: return
        val place = _ui.value.cursorMark?.place ?: return
        val hidden = HiddenPlace(place.name, place.kind, place.at)
        edit(current, onSaved = { offerUndo(current, hidden) }) { path ->
            if (path.hidden.any(hidden::isSame)) path else path.copy(hidden = path.hidden + hidden)
        }
    }

    fun dismissPlaceFailure() {
        _placeFailure.value = null
    }

    private fun offerUndo(
        target: Subject,
        place: HiddenPlace,
    ) {
        undoable = target
        showMessage(
            Messages.Stats.placeRemoved(place.name),
            SnackbarAction(Messages.Stats.UNDO) { edit(target) { it.restoring(place) } },
        )
    }

    /** [old] 已改名為 [new], 使先前移除的地點仍可復原. */
    suspend fun renamed(
        old: String,
        new: String,
    ) = writing.withLock {
        for (same in setOfNotNull(undoable, subject)) if (same.file == old) same.file = new
    }

    /**
     * 以 [change] 的結果取代 [target] 的檔案. 依呼叫的順序逐一進行, 每次先重新讀取檔案, 使先前開啟的統計畫面
     * 的 "復原" 不會蓋過之後的移除. 內容沒有改變時不寫入, 也不呼叫 [onSaved].
     */
    private fun edit(
        target: Subject,
        onSaved: () -> Unit = {},
        change: (SavedPath) -> SavedPath,
    ) {
        scope.launch {
            writing.withLock {
                val file = target.file ?: return@withLock
                try {
                    val path = withContext(io) { source.load(file) }
                    val changed = change(path)
                    if (changed == path) return@withLock
                    val saved = withContext(io) { source.replace(file, changed) }
                    // 復原時, 同一個檔案可能已由另一次開啟的統計畫面顯示.
                    for (same in setOfNotNull(target, subject).filter { it.file == file }) {
                        same.file = saved
                        same.path = changed
                    }
                    refreshMarks()
                    onSaved()
                    source.onReplaced(file, saved)
                } catch (e: JiudgeException) {
                    _placeFailure.value = e.code.reason
                }
            }
        }
    }
}

/** 寫入檔案時座標捨入至小數 7 位, 因此不要求位置完全相同. */
private const val ROUNDING_M = 1.0

private fun HiddenPlace.isSame(other: HiddenPlace): Boolean =
    name == other.name && kind == other.kind && GeoMath.distance(at, other.at) < ROUNDING_M

private fun SavedPath.restoring(place: HiddenPlace): SavedPath = copy(hidden = hidden.filterNot(place::isSame))
