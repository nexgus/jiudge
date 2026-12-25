package io.github.nexgus.jiudge.feature.files

import android.graphics.Bitmap
import androidx.compose.foundation.lazy.LazyListState
import io.github.nexgus.jiudge.app.Screen
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.paths.Listing
import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.photos.AlbumPhoto
import io.github.nexgus.jiudge.core.photos.PhotoReader
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.ManagerSort
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.PathSummary
import io.github.nexgus.jiudge.core.storage.PathSummaryCache
import io.github.nexgus.jiudge.core.storage.Summary
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.feature.photo.PhotoDescriptionEditor
import io.github.nexgus.jiudge.feature.photo.SavedDescription
import io.github.nexgus.jiudge.feature.transfer.PhotoSearchResult
import io.github.nexgus.jiudge.feature.transfer.VideoPhoto
import io.github.nexgus.jiudge.feature.transfer.VideoPhotos
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.service.video.VideoTimeline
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

/** 影片長度的預設值與級距, 單位為秒. */
internal const val DEFAULT_VIDEO_LENGTH_S = 45
internal const val VIDEO_LENGTH_STEP_S = 5

/** 檔案管理畫面的對話框, 由 [FileManagerDialogs] 顯示. [Rename] 與 [Delete] 的 `isBusy` 為進行中. */
sealed interface FileDialog {
    /** [isError] 為 true 時, [name] 為與其他路線重複的名稱. */
    data class Rename(
        val file: String,
        val name: String,
        val isError: Boolean = false,
        val isBusy: Boolean = false,
    ) : FileDialog

    /** [isOpened] 為已開啟的路線. */
    data class Delete(
        val file: String,
        val name: String,
        val isOpened: Boolean,
        val isBusy: Boolean = false,
    ) : FileDialog

    /** [next] 為關閉後接著顯示的對話框. */
    data class Failed(
        val title: String,
        val message: String,
        val next: Video? = null,
    ) : FileDialog

    /** "搜尋照片" 對話框, 詢問是否在製作影片前搜尋照片. [isSearching] 為搜尋中, 這時不能關閉. */
    data class SearchPhotos(
        val file: String,
        val isSearching: Boolean = false,
    ) : FileDialog

    /**
     * "製作影片" 對話框.
     *
     * @property photos 可以放入影片的照片, 依拍攝時刻排列.
     * @property canDescribe 可以編輯照片的描述. 接續錄製中的原檔為 false.
     * @property found 搜尋後加入的照片張數, 沒有找到時為 0. 沒有搜尋時為 null.
     * @property selected 已選取的照片.
     */
    data class Video(
        val file: String,
        val photos: List<VideoPhoto>,
        val canDescribe: Boolean = true,
        val found: Int? = null,
        val lengthSec: Int = DEFAULT_VIDEO_LENGTH_S,
        val selected: Set<PhotoKey> = photos.mapTo(mutableSetOf()) { it.album.key },
    ) : FileDialog {
        /** 加上照片後的影片全長. */
        val totalSec: Int get() = VideoTimeline.totalSeconds(lengthSec, photos.filter { it.album.key in selected }.map { it.description })
    }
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
    private val onRenamed: suspend (old: String, new: String) -> Unit,
    private val descriptions: PhotoDescriptionEditor,
    private val reader: PhotoReader,
    private val videoPhotos: suspend (file: String) -> VideoPhotos?,
    private val searchPhotos: suspend (file: String) -> PhotoSearchResult,
    private val makeVideo: (file: String, lengthSec: Int, photos: List<PhotoKey>) -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private var listing: Listing? = null
    private var failure: String? = null
    private var entries: Map<String, Summary>? = null
    private val scanning = Mutex()
    private var isOpening = false
    private var isAskingVideo = false

    private val _list = MutableStateFlow(fileListOf(null, null, settings.managerKind, settings.managerSort, ""))
    private val _dialog = MutableStateFlow<FileDialog?>(null)

    val list: StateFlow<FileList> = _list.asStateFlow()
    val dialog: StateFlow<FileDialog?> = _dialog.asStateFlow()

    /** 由統計畫面返回時, 清單維持原本的捲動位置. */
    internal val scroll = LazyListState()

    init {
        scope.launch { descriptions.saved.collect(::described) }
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

    /** 照片的寫入使路線檔案的指稱由 [old] 改為 [new] (PIS §4.2.7). */
    fun renamed(
        old: String,
        new: String,
    ) {
        fun FileDialog.Video.follow() = if (file == old) copy(file = new) else this
        _dialog.value =
            when (val shown = _dialog.value) {
                is FileDialog.Video -> shown.follow()
                is FileDialog.SearchPhotos -> if (shown.file == old) shown.copy(file = new) else shown
                is FileDialog.Failed -> shown.copy(next = shown.next?.follow())
                is FileDialog.Rename, is FileDialog.Delete, null -> shown
            }
        filesChanged()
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
        val isOpened = opened.paths.value.any { it.file == path.file }
        _dialog.value = FileDialog.Delete(path.file, path.name, isOpened)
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

    /**
     * 讀取錄製軌跡 [file] 的照片後顯示 "製作影片" 對話框, 沒有照片而可以搜尋時先詢問 (PIS §5.4.6).
     * 期間離開畫面或開啟其他對話框時不顯示.
     *
     * 地圖畫面的路線卡同樣由此顯示對話框 (PES §10.4).
     */
    fun askVideo(file: String) {
        if (isAskingVideo) return
        isAskingVideo = true
        val screen = navigator.current
        scope.launch {
            try {
                val found = videoPhotos(file) ?: return@launch
                if (navigator.current != screen || _dialog.value != null) return@launch
                val video = FileDialog.Video(file, found.photos, found.canDescribe)
                _dialog.value =
                    when {
                        found.albumError != null ->
                            FileDialog.Failed(Messages.MakeVideo.SEARCH_FAILED_TITLE, found.albumError.reason, next = video)
                        found.canSearch -> FileDialog.SearchPhotos(file)
                        else -> video
                    }
            } catch (e: JiudgeException) {
                fail(Messages.MakeVideo.FAILED_TITLE, e)
            } finally {
                isAskingVideo = false
            }
        }
    }

    /** "搜尋照片" 對話框的 "搜尋". 對話框維持開啟, 直到得知可以放入影片的照片. */
    fun searchPhotos() {
        val shown = _dialog.value as? FileDialog.SearchPhotos ?: return
        if (shown.isSearching) return
        _dialog.value = shown.copy(isSearching = true)
        scope.launch {
            when (val result = searchPhotos(shown.file)) {
                is PhotoSearchResult.Added -> showFound(result)
                is PhotoSearchResult.SearchFailed ->
                    _dialog.value =
                        FileDialog.Failed(Messages.MakeVideo.SEARCH_FAILED_TITLE, result.error.reason, next = withoutPhotos(shown.file))
                is PhotoSearchResult.SaveFailed -> {
                    val message = Messages.Common.saveFailedBody(result.error.reason)
                    _dialog.value = FileDialog.Failed(Messages.Common.SAVE_FAILED_TITLE, message, next = withoutPhotos(shown.file))
                    filesChanged()
                }
            }
        }
    }

    /** 搜尋已成功, 因此不再詢問, 這次相簿無法查詢時也不告知. */
    private suspend fun showFound(result: PhotoSearchResult.Added) {
        if (result.count > 0) filesChanged()
        try {
            val found = videoPhotos(result.file)
            _dialog.value = found?.let { FileDialog.Video(result.file, it.photos, it.canDescribe, found = result.count) }
        } catch (e: JiudgeException) {
            fail(Messages.MakeVideo.FAILED_TITLE, e)
        }
    }

    /** "搜尋照片" 對話框的 "不搜尋". */
    fun skipPhotoSearch() {
        val shown = _dialog.value as? FileDialog.SearchPhotos ?: return
        if (!shown.isSearching) _dialog.value = withoutPhotos(shown.file)
    }

    private fun withoutPhotos(file: String) = FileDialog.Video(file, emptyList())

    fun setVideoLength(seconds: Int) = changeVideo { it.copy(lengthSec = seconds) }

    fun toggleVideoPhoto(photo: PhotoKey) =
        changeVideo { it.copy(selected = if (photo in it.selected) it.selected - photo else it.selected + photo) }

    fun selectAllVideoPhotos() = changeVideo { shown -> shown.copy(selected = shown.photos.mapTo(mutableSetOf()) { it.album.key }) }

    fun selectNoVideoPhotos() = changeVideo { it.copy(selected = emptySet()) }

    /** 開啟 [photo] 的 "照片描述" 對話框. 不能編輯時沒有作用. */
    fun describeVideoPhoto(photo: PhotoKey) {
        val shown = _dialog.value as? FileDialog.Video ?: return
        if (!shown.canDescribe) return
        val described = shown.photos.find { it.album.key == photo } ?: return
        descriptions.open(shown.file, PathPhoto(photo, described.description))
    }

    private fun described(saved: SavedDescription) =
        changeVideo { shown ->
            if (shown.file != saved.file) return@changeVideo shown
            shown.copy(photos = shown.photos.map { if (it.album.key == saved.photo) it.copy(description = saved.text) else it })
        }

    /** 照片的縮圖, 見 [PhotoReader.thumbnail]. 不可在主執行緒呼叫. */
    internal fun thumbnail(
        photo: AlbumPhoto,
        px: Int,
    ): Bitmap = reader.thumbnail(photo, px)

    /** 關閉 "製作影片" 對話框並開始製作. */
    fun startVideo() {
        val shown = _dialog.value as? FileDialog.Video ?: return
        _dialog.value = null
        makeVideo(shown.file, shown.lengthSec, shown.photos.map { it.album.key }.filter { it in shown.selected })
    }

    private fun changeVideo(change: (FileDialog.Video) -> FileDialog.Video) {
        val shown = _dialog.value as? FileDialog.Video ?: return
        _dialog.value = change(shown)
    }

    /** 關閉對話框, 接著顯示的對話框見 [FileDialog.Failed.next]. 改名, 刪除或搜尋照片進行中時沒有作用. */
    fun dismissDialog() {
        val shown = _dialog.value
        if (!shown.isBusy()) _dialog.value = (shown as? FileDialog.Failed)?.next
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
            is FileDialog.SearchPhotos -> isSearching
            is FileDialog.Failed, is FileDialog.Video, null -> false
        }

    /** 失敗的原因可能是檔案已被其他 App 移走, 因此重新掃描. */
    private fun fail(
        title: String,
        e: JiudgeException,
    ) {
        _dialog.value = FileDialog.Failed(title, e.code.reason)
        filesChanged()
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
