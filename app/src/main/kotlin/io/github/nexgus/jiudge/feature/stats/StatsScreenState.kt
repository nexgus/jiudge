package io.github.nexgus.jiudge.feature.stats

import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.paths.AddedPlace
import io.github.nexgus.jiudge.core.paths.HiddenPlace
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.places.PlaceIndexState
import io.github.nexgus.jiudge.core.places.ProfileMark
import io.github.nexgus.jiudge.core.places.ProfilePlaces
import io.github.nexgus.jiudge.core.profile.Axis
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.StatsAxis
import io.github.nexgus.jiudge.core.storage.randomHex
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
    /** 一次開啟的路線. [file] 為 null 時檔案尚未定案, 不能增減地點. */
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

    private var subject: Subject? = null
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
        _ui.value = StatsUi()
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
                error("沒有本次錄製的內容")
            }

            null -> {
                Unit
            }
        }
    }

    private fun open(read: suspend () -> Subject) {
        opening =
            scope.launch {
                try {
                    val opened = read()
                    subject = opened
                    val isTrack = opened.path.kind == PathKind.TRACK
                    val isNewPlan = opened.file == null && opened.path.name.isBlank()
                    _ui.update { it.copy(title = if (isNewPlan) Messages.Stats.NEW_PLAN_TITLE else opened.path.name, isTrack = isTrack) }
                    opened.stats = withContext(io) { source.compute(opened.path) }
                    refreshMarks()
                } catch (e: JiudgeException) {
                    _ui.update { it.copy(failure = e.code.reason) }
                }
            }
    }

    /**
     * 重新標示地點, 並顯示統計的結果. 依呼叫的順序進行, 每次使用當時最新的內容.
     *
     * @param addedId 剛加入的地點. 游標仍在加入處時移到它的標記.
     */
    private suspend fun refreshMarks(addedId: String? = null) =
        marking.withLock {
            val current = subject ?: return@withLock
            val stats = current.stats ?: return@withLock
            val path = current.path
            val marks =
                withContext(io) {
                    ProfilePlaces.mark(current.parts, stats.profile, source.places(), path.added, path.hidden)
                }
            if (subject !== current) return@withLock
            val added = path.added.firstOrNull { it.id == addedId }
            _ui.update { old ->
                val shown =
                    old.copy(
                        stats = stats,
                        marks = marks,
                        hidden = path.hidden,
                        canEditPlaces = current.file != null,
                        dialog = old.dialog.takeUnless { it == StatsDialog.Hidden && path.hidden.isEmpty() },
                    )
                val mark = marks.firstOrNull { added != null && it.addedId == added.id && old.cursorSample?.distanceM == added.distanceM }
                val moved = if (mark != null) shown.copy(cursor = mark.sample, picked = mark) else shown
                if (old.stats == null) moved.copy(axis = storedAxis(moved)) else moved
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

    fun openAdd() = _ui.update { ui -> ui.copy(dialog = ui.cursor?.let(StatsDialog::Add)) }

    fun openRename() =
        _ui.update { ui ->
            val mark = ui.cursorMark
            ui.copy(dialog = mark?.addedId?.let { StatsDialog.Rename(it, mark.name) })
        }

    fun openHidden() = _ui.update { it.copy(dialog = StatsDialog.Hidden) }

    fun closeDialog() = _ui.update { it.copy(dialog = null) }

    /** 以對話框輸入的 [name] 加入地點或改名. 名稱已去除前後的空白. */
    fun confirmName(name: String) {
        val current = subject ?: return
        val dialog = _ui.value.dialog
        closeDialog()
        when (dialog) {
            is StatsDialog.Add -> {
                val sample =
                    current.stats
                        ?.profile
                        ?.samples
                        ?.get(dialog.sample) ?: return
                val id = generateSequence { randomHex(ID_LENGTH) }.first { new -> current.path.added.none { it.id == new } }
                edit(current, addedId = id) { it.copy(added = it.added + AddedPlace(id, name, sample.at, sample.distanceM)) }
            }

            is StatsDialog.Rename -> {
                edit(current) { path ->
                    path.copy(added = path.added.map { if (it.id == dialog.id) it.copy(name = name) else it })
                }
            }

            StatsDialog.Hidden, null -> {
                Unit
            }
        }
    }

    /** 移除游標所在的地點. 自動標示的地點移除其每一處. */
    fun removePlace() {
        val current = subject ?: return
        val mark = _ui.value.cursorMark ?: return
        val place = mark.place
        if (place != null) {
            val hidden = HiddenPlace(place.name, place.kind, place.at)
            edit(current, onSaved = { offerUndo(current, mark.name) { it.restoring(hidden) } }) { path ->
                if (path.hidden.any(hidden::isSame)) path else path.copy(hidden = path.hidden + hidden)
            }
        } else {
            val removed = current.path.added.firstOrNull { it.id == mark.addedId } ?: return
            edit(
                current,
                onSaved = {
                    offerUndo(current, mark.name) { path ->
                        if (path.added.any { it.id == removed.id }) path else path.copy(added = path.added + removed)
                    }
                },
            ) { path -> path.copy(added = path.added.filter { it.id != removed.id }) }
        }
    }

    /** 恢復 "已移除的地點" 中的 [place]. */
    fun restorePlace(place: HiddenPlace) {
        edit(subject ?: return) { it.restoring(place) }
    }

    fun dismissPlaceFailure() {
        _placeFailure.value = null
    }

    private fun offerUndo(
        target: Subject,
        name: String,
        undo: (SavedPath) -> SavedPath,
    ) = showMessage(Messages.Stats.placeRemoved(name), SnackbarAction(Messages.Stats.UNDO) { edit(target, change = undo) })

    /**
     * 以 [change] 的結果取代 [target] 的檔案. 依呼叫的順序逐一進行, 每次先重新讀取檔案, 使先前開啟的統計畫面
     * 的 "復原" 不會蓋過之後的增減. 內容沒有改變時不寫入, 也不呼叫 [onSaved].
     */
    private fun edit(
        target: Subject,
        addedId: String? = null,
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
                    refreshMarks(addedId)
                    onSaved()
                    source.onReplaced(file, saved)
                } catch (e: JiudgeException) {
                    _placeFailure.value = e.code.reason
                }
            }
        }
    }

    private companion object {
        /** 地點的識別碼的字元數 (PIS §2.1.2). */
        const val ID_LENGTH = 8
    }
}

/** 寫入檔案時座標捨入至小數 7 位, 因此不要求位置完全相同. */
private const val ROUNDING_M = 1.0

private fun HiddenPlace.isSame(other: HiddenPlace): Boolean =
    name == other.name && kind == other.kind && GeoMath.distance(at, other.at) < ROUNDING_M

private fun SavedPath.restoring(place: HiddenPlace): SavedPath = copy(hidden = hidden.filterNot(place::isSame))
