package io.github.nexgus.jiudge.feature.files

import androidx.compose.foundation.lazy.LazyListState
import io.github.nexgus.jiudge.app.Screen
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.paths.Listing
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.ManagerSort
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.PathSummary
import io.github.nexgus.jiudge.core.storage.PathSummaryCache
import io.github.nexgus.jiudge.core.storage.Summary
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 檔案管理畫面的對話框, 由 [FileManagerDialogs] 顯示. [Rename] 與 [Delete] 的 `isBusy` 為進行中. */
sealed interface FileDialog {
    /** [isError] 為 true 時, [name] 為與其他路線重複的名稱. */
    data class Rename(
        val file: String,
        val name: String,
        val isError: Boolean = false,
        val isBusy: Boolean = false,
    ) : FileDialog

    /** [isOpened] 為已開啟的路線, [hasPhotos] 為有照片複本隨之刪除. */
    data class Delete(
        val file: String,
        val name: String,
        val isOpened: Boolean,
        val hasPhotos: Boolean,
        val isBusy: Boolean = false,
    ) : FileDialog

    data class Failed(
        val title: String,
        val message: String,
    ) : FileDialog
}

/**
 * 檔案管理畫面的狀態 (PES §6, §11.5). 只在負責畫面的執行緒上呼叫, 讀寫檔案在 [io] 進行.
 *
 * 依 [navigator] 得知畫面的開啟與離開: 每次看得到時重新掃描, 因為統計畫面移除地點時檔名可能改變;
 * 離開時清除搜尋欄. 由統計畫面返回時, 搜尋與捲動位置不變.
 */
class FileManagerState(
    private val scope: CoroutineScope,
    private val navigator: ScreenNavigator,
    private val settings: AppSettings,
    private val store: PathStore,
    private val opened: OpenedPaths,
    private val showMessage: (String) -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val onRenamed: suspend (old: String, new: String) -> Unit = { _, _ -> },
) {
    private var listing: Listing? = null
    private var failure: String? = null
    private var entries: Map<String, Summary>? = null
    private val scanning = Mutex()
    private var isOpening = false

    private val _list = MutableStateFlow(fileListOf(null, null, settings.managerKind, settings.managerSort, ""))
    private val _dialog = MutableStateFlow<FileDialog?>(null)

    val list: StateFlow<FileList> = _list.asStateFlow()
    val dialog: StateFlow<FileDialog?> = _dialog.asStateFlow()

    /** 由統計畫面返回時, 清單維持原本的捲動位置. */
    internal val scroll = LazyListState()

    init {
        scope.launch {
            var isOpen = false
            navigator.stack
                .map { stack -> stack.takeIf { Screen.Files in it }?.let { it.last() == Screen.Files } }
                .distinctUntilChanged()
                .collect { isOnTop ->
                    when (isOnTop) {
                        true -> {
                            // 由統計畫面返回時不檢查, 因為移除地點後的改名可能尚未通知 [opened].
                            if (!isOpen) scope.launch { opened.dropMissing() }
                            scope.launch { rescan() }
                        }
                        // 其上有統計畫面.
                        false -> Unit
                        null -> reset()
                    }
                    isOpen = isOnTop != null
                }
        }
    }

    /** 其他畫面改變了路線檔案. 畫面未開啟時不掃描, 因為開啟時會重新掃描. */
    fun filesChanged() {
        if (Screen.Files in navigator.stack.value) scope.launch { rescan() }
    }

    fun search(query: String) = show(query = query)

    fun selectKind(kind: PathKind) {
        settings.managerKind = kind
        show(kind = kind)
    }

    fun selectSort(sort: ManagerSort) {
        settings.managerSort = sort
        show(sort = sort)
    }

    /** 開啟 [path] 並回到地圖畫面. 接續錄製中的原檔已以錄製中的樣式顯示, 因此不開啟 (PES §6.3). */
    fun open(path: PathSummary) {
        if (isOpening) return
        if (path.file == RecordingStatus.sourceFile.value) {
            showMessage(Messages.Files.ALREADY_ON_MAP)
            return
        }
        isOpening = true
        scope.launch {
            try {
                opened.open(path.file)
                navigator.closeToMap()
            } catch (e: JiudgeException) {
                fail(Messages.Files.OPEN_FAILED_TITLE, e)
            } finally {
                isOpening = false
            }
        }
    }

    fun openStats(path: PathSummary) = navigator.open(Screen.Stats(StatsTarget.Saved(path.file)))

    fun askRename(path: PathSummary) {
        _dialog.value = FileDialog.Rename(path.file, path.name)
    }

    fun rename(name: String) {
        val shown = _dialog.value as? FileDialog.Rename ?: return
        if (shown.isBusy) return
        _dialog.value = shown.copy(name = name, isError = false, isBusy = true)
        scope.launch {
            try {
                val renamed = withContext(io) { store.rename(shown.file, name) }
                _dialog.value = null
                showMessage(Messages.Files.renamed(name))
                onRenamed(shown.file, renamed)
                opened.renamed(shown.file, renamed)
                rescan()
            } catch (e: JiudgeException) {
                if (e.code == ErrorCode.DUPLICATE_NAME) {
                    _dialog.value = shown.copy(name = name, isError = true)
                } else {
                    fail(Messages.Files.RENAME_FAILED_TITLE, e)
                }
            }
        }
    }

    fun askDelete(path: PathSummary) {
        scope.launch {
            try {
                val hasPhotos = withContext(io) { store.exclusivePhotos(path.file).isNotEmpty() }
                if (navigator.current != Screen.Files || _dialog.value != null) return@launch
                val isOpened = opened.paths.value.any { it.file == path.file }
                _dialog.value = FileDialog.Delete(path.file, path.name, isOpened, hasPhotos)
            } catch (e: JiudgeException) {
                fail(Messages.Files.DELETE_FAILED_TITLE, e)
            }
        }
    }

    fun delete() {
        val shown = _dialog.value as? FileDialog.Delete ?: return
        if (shown.isBusy) return
        _dialog.value = shown.copy(isBusy = true)
        scope.launch {
            try {
                withContext(io) { store.delete(shown.file) }
                opened.deleted(shown.file)
                _dialog.value = null
                showMessage(Messages.Files.deleted(shown.name))
                rescan()
            } catch (e: JiudgeException) {
                fail(Messages.Files.DELETE_FAILED_TITLE, e)
            }
        }
    }

    /** 關閉對話框. 改名或刪除進行中時沒有作用. */
    fun dismissDialog() {
        if (!_dialog.value.isBusy()) _dialog.value = null
    }

    private fun reset() {
        val shown = _dialog.value
        if (shown !is FileDialog.Failed && !shown.isBusy()) _dialog.value = null
        show(query = "")
        scroll.requestScrollToItem(0)
    }

    private fun FileDialog?.isBusy(): Boolean =
        when (this) {
            is FileDialog.Rename -> isBusy
            is FileDialog.Delete -> isBusy
            is FileDialog.Failed, null -> false
        }

    /** 失敗的原因可能是檔案已被其他 App 移走, 因此重新掃描. */
    private suspend fun fail(
        title: String,
        e: JiudgeException,
    ) {
        _dialog.value = FileDialog.Failed(title, e.code.reason)
        rescan()
    }

    /** 未改變的檔案採用前次的摘要, 因此改名或刪除之後只讀取受影響的檔案. */
    private suspend fun rescan() =
        scanning.withLock {
            try {
                val scanned =
                    withContext(io) {
                        val cached = entries ?: PathSummaryCache.load()
                        store.scan(cached).also { if (it != cached) PathSummaryCache.save(it) }
                    }
                entries = scanned
                listing = Listing.of(scanned)
                failure = null
            } catch (e: JiudgeException) {
                listing = null
                failure = if (e.code == ErrorCode.NO_ACCESS) Messages.Permission.NO_FILE_ACCESS else e.code.reason
            }
            refresh()
        }

    private fun show(
        kind: PathKind = _list.value.kind,
        sort: ManagerSort = _list.value.sort,
        query: String = _list.value.query,
    ) {
        val shown = _list.value
        if (kind == shown.kind && sort == shown.sort && query == shown.query) return
        scroll.requestScrollToItem(0)
        _list.value = fileListOf(listing, failure, kind, sort, query)
    }

    private fun refresh() {
        val shown = _list.value
        // 清單依項目維持捲動位置, 停在頂端時須另行指定, 才看得到新加入的檔案.
        if (scroll.firstVisibleItemIndex == 0 && scroll.firstVisibleItemScrollOffset == 0) scroll.requestScrollToItem(0)
        _list.value = fileListOf(listing, failure, shown.kind, shown.sort, shown.query)
    }
}
