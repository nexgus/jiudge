package io.github.nexgus.jiudge.feature.photo

import io.github.nexgus.jiudge.app.Screen
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 檢視中的一張照片. [removable] 為 false 時 "從軌跡移除" 停用. */
data class ViewedPhoto(
    val file: String,
    val takenAt: Long,
    val removable: Boolean,
)

/** 須以對話框告知的失敗. [closesScreen] 為 true 時確認後關閉照片檢視畫面. */
data class PhotoFailure(
    val title: String,
    val reason: String,
    val closesScreen: Boolean,
)

/**
 * 照片檢視畫面顯示的內容.
 *
 * @property recId 照片所在的照片子資料夾. 尚未讀取時為 null.
 * @property index [photos] 中目前顯示者.
 * @property confirming 正在確認移除的照片.
 */
data class PhotoViewerUi(
    val recId: String? = null,
    val photos: List<ViewedPhoto> = emptyList(),
    val index: Int = 0,
    val confirming: String? = null,
    val isRemoving: Boolean = false,
    val failure: PhotoFailure? = null,
)

/**
 * 照片檢視畫面的狀態 (PIS §6.1). 依畫面堆疊最上層的 [Screen.Photos] 取得照片. 只在負責畫面的執行緒上呼叫.
 */
class PhotoViewerState(
    private val scope: CoroutineScope,
    private val navigator: ScreenNavigator,
    private val saved: SavedPhotos,
    private val live: LivePhotos,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _ui = MutableStateFlow(PhotoViewerUi())
    val ui: StateFlow<PhotoViewerUi> = _ui.asStateFlow()

    /** 目前開啟的已儲存軌跡的照片. 尚未讀取或檢視本次錄製時為 null. */
    private val loaded = MutableStateFlow<TrackPhotos?>(null)

    private val top = navigator.stack.map { it.lastOrNull() as? Screen.Photos }

    init {
        // 換到另一條軌跡或離開畫面時捨棄內容, 再次開啟時重新讀取.
        scope.launch {
            top.map { (it != null) to it?.file }.distinctUntilChanged().collectLatest { (isOpen, file) ->
                loaded.value = null
                _ui.value = PhotoViewerUi()
                if (isOpen) follow(file)
            }
        }
    }

    /** 使用者滑動到 [photo]. */
    fun showPhoto(photo: String) = navigator.showPhoto(photo)

    fun requestRemove(photo: String) {
        val current = _ui.value
        if (current.isRemoving || current.photos.none { it.file == photo && it.removable }) return
        _ui.update { it.copy(confirming = photo) }
    }

    fun cancelRemove() = _ui.update { it.copy(confirming = null) }

    fun confirmRemove() {
        val screen = navigator.current as? Screen.Photos ?: return
        val current = _ui.value
        val photo = current.confirming ?: return
        val recId = current.recId ?: return
        _ui.update { it.copy(confirming = null, isRemoving = true) }
        scope.launch {
            try {
                remove(screen.file, recId, photo)
            } catch (e: JiudgeException) {
                _ui.update { it.copy(failure = PhotoFailure(Messages.Photos.REMOVE_FAILED_TITLE, e.code.reason, closesScreen = false)) }
            } finally {
                _ui.update { it.copy(isRemoving = false) }
            }
        }
    }

    fun dismissFailure() {
        val failure = _ui.value.failure ?: return
        _ui.update { it.copy(failure = null) }
        if (failure.closesScreen) navigator.close()
    }

    /** 持續顯示 [file] (本次錄製時為 null) 的照片, 直到畫面關閉或換到另一條軌跡. */
    private suspend fun follow(file: String?) {
        val tracks =
            if (file == null) {
                live.photos.map { TrackPhotos(live.recId, it) }
            } else {
                try {
                    loaded.value = withContext(io) { saved.load(file) }
                } catch (e: JiudgeException) {
                    _ui.update {
                        it.copy(failure = PhotoFailure(Messages.Files.OPEN_FAILED_TITLE, e.code.reason, closesScreen = true))
                    }
                    return
                }
                loaded.filterNotNull()
            }
        combine(top, tracks) { screen, track -> screen?.takeIf { it.file == file }?.let { it to track } }
            .filterNotNull()
            .collect { (screen, track) -> show(screen, track) }
    }

    private suspend fun remove(
        file: String?,
        recId: String,
        photo: String,
    ) {
        withContext(io) { if (file == null) live.delete(recId, photo) else saved.remove(file, photo) }
        // 本次錄製的清單由錄製服務稍後更新, 因此先自畫面堆疊移除. 移除期間使用者可能已離開或開啟另一條軌跡.
        if ((navigator.current as? Screen.Photos)?.file == file) navigator.photoRemoved(photo)
        if (file == null) {
            live.removed(photo)
        } else {
            // 期間可能已開啟另一條軌跡, 以識別碼確認是同一個照片子資料夾.
            loaded.update { old ->
                if (old?.recId != recId) old else old.copy(photos = old.photos.filter { it.file != photo })
            }
            saved.changed(file)
        }
    }

    /** 只保留仍存在的照片; 已消失者自畫面堆疊移除, 全部消失時畫面隨之關閉. */
    private fun show(
        screen: Screen.Photos,
        track: TrackPhotos,
    ) {
        val marks = track.photos.associateBy { it.file }
        val gone = screen.photos.filterNot(marks::containsKey)
        if (gone.isNotEmpty()) {
            // 移除一張後畫面堆疊改變, 其餘的於下一次處理.
            navigator.photoRemoved(gone.first())
            return
        }
        val photos =
            screen.photos.map { file ->
                val mark = marks.getValue(file)
                ViewedPhoto(file, mark.takenAt, !mark.fromSource && track.recId != null)
            }
        _ui.update { old ->
            old.copy(
                recId = track.recId,
                photos = photos,
                index = screen.photos.indexOf(screen.current).coerceAtLeast(0),
                confirming = old.confirming?.takeIf { it in screen.photos },
            )
        }
    }
}
