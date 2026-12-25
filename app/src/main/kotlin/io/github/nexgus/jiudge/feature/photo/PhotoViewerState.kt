package io.github.nexgus.jiudge.feature.photo

import io.github.nexgus.jiudge.app.Screen
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.photos.AlbumPhoto
import io.github.nexgus.jiudge.core.photos.PhotoMark
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.feature.map.PhotoLookup
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 檢視中的一張照片.
 *
 * @property description 沒有描述時為 null.
 * @property isEditable 為 false 時 "編輯描述" 與 "從軌跡移除" 停用, 因為照片來自接續錄製中的原檔.
 */
data class ViewedPhoto(
    val album: AlbumPhoto,
    val description: String?,
    val isEditable: Boolean,
) {
    val key: PhotoKey get() = album.key
}

/**
 * 照片檢視畫面顯示的內容.
 *
 * @property index [photos] 中目前顯示者.
 * @property confirming 正在確認移除的照片.
 * @property failure 移除失敗的原因.
 */
data class PhotoViewerUi(
    val photos: List<ViewedPhoto> = emptyList(),
    val index: Int = 0,
    val confirming: PhotoKey? = null,
    val isRemoving: Boolean = false,
    val failure: String? = null,
)

/**
 * 照片檢視畫面的狀態 (PIS §4.2.12, §6.1). 依畫面堆疊最上層的 [Screen.Photos] 顯示照片, 在相簿中找不到者自清單移除.
 * 描述的編輯由 [descriptions] 負責.
 * 只在負責畫面的執行緒上呼叫.
 *
 * @param removeRecorded 向錄製服務送出移除本次錄製的照片的命令, 結果為 [RecordingStatus.photoEdit].
 * @param onRenamed 移除使路線檔案的指稱改變, 引數為原指稱與新指稱. 返回時全部的模組皆已改用新的指稱.
 */
class PhotoViewerState(
    private val scope: CoroutineScope,
    private val navigator: ScreenNavigator,
    private val lookup: PhotoLookup,
    private val descriptions: PhotoDescriptionEditor,
    private val store: PathStore,
    private val opened: OpenedPaths,
    private val removeRecorded: (PhotoKey) -> Unit,
    private val onRenamed: suspend (old: String, new: String) -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _ui = MutableStateFlow(PhotoViewerUi())
    val ui: StateFlow<PhotoViewerUi> = _ui.asStateFlow()

    /** 移除進行中. 離開畫面後仍可能為 true. */
    private val isRemoving = MutableStateFlow(false)

    /** 由本畫面開啟 "照片描述" 對話框的照片. 對話框關閉後為 null. */
    private var describing: PhotoKey? = null

    init {
        val screens = navigator.stack.map { it.lastOrNull() as? Screen.Photos }
        scope.launch {
            val busy = combine(isRemoving, descriptions.dialog) { removing, dialog -> removing to dialog }
            combine(screens, opened.paths, lookup.opened, lookup.recording, busy) { screen, _, _, _, _ -> screen }
                .collect(::show)
        }
    }

    /** 使用者滑動到 [photo]. */
    fun showPhoto(photo: PhotoKey) = navigator.showPhoto(photo)

    /** 開啟 "照片描述" 對話框. */
    fun describe(photo: PhotoKey) {
        val screen = navigator.current as? Screen.Photos ?: return
        // 移除與寫入描述共用錄製服務的結果, 不同時進行.
        if (isRemoving.value || descriptions.dialog.value != null) return
        val viewed = _ui.value.photos.find { it.key == photo && it.isEditable } ?: return
        describing = photo
        descriptions.open(screen.file, PathPhoto(photo, viewed.description))
    }

    fun requestRemove(photo: PhotoKey) {
        val current = _ui.value
        if (current.isRemoving || descriptions.dialog.value != null || current.photos.none { it.key == photo && it.isEditable }) return
        _ui.update { it.copy(confirming = photo) }
    }

    fun cancelRemove() = _ui.update { it.copy(confirming = null) }

    fun confirmRemove() {
        val screen = navigator.current as? Screen.Photos ?: return
        val photo = _ui.value.confirming ?: return
        if (isRemoving.value) return
        isRemoving.value = true
        _ui.update { it.copy(confirming = null, isRemoving = true) }
        scope.launch {
            try {
                val file = if (screen.file == null) removeFromRecording(photo) else removeFromPath(screen.file, photo)
                // 期間使用者可能已離開或開啟另一條路線的照片.
                if ((navigator.current as? Screen.Photos)?.file == file) navigator.photoRemoved(photo)
            } catch (e: JiudgeException) {
                if (navigator.current is Screen.Photos) _ui.update { it.copy(failure = e.code.reason) }
            } finally {
                isRemoving.value = false
            }
        }
    }

    fun dismissFailure() = _ui.update { it.copy(failure = null) }

    /** 回傳移除後的路線指稱. */
    private suspend fun removeFromPath(
        file: String,
        photo: PhotoKey,
    ): String {
        val saved = withContext(io) { store.removePhoto(file, photo) }
        if (saved == file) opened.reload(file) else onRenamed(file, saved)
        return saved
    }

    /** 等待錄製服務的結果. 錄製已結束時命令沒有作用, 畫面隨本次錄製的照片消失而關閉. */
    private suspend fun removeFromRecording(photo: PhotoKey): String? {
        RecordingStatus.consumePhotoEdit()
        removeRecorded(photo)
        val edit =
            combine(RecordingStatus.photoEdit, RecordingStatus.state) { edit, state ->
                edit.takeIf { it?.photo == photo && it.isRemoval } to state
            }.first { (edit, state) -> edit != null || state == RecState.IDLE }.first
        RecordingStatus.consumePhotoEdit()
        edit?.error?.let { throw JiudgeException(it) }
        return null
    }

    private fun show(screen: Screen.Photos?) {
        if (descriptions.dialog.value == null) describing = null
        // 先前的變動可能已改變畫面堆疊, 以目前的為準.
        if (screen == null || navigator.current != screen) {
            if (navigator.current !is Screen.Photos) {
                _ui.value = PhotoViewerUi()
                closeDescription()
            }
            return
        }
        // 移除期間, 畫面堆疊, 已開啟的路線與尋找的結果依序更新, 因此不判定照片是否消失.
        if (isRemoving.value) {
            _ui.update { it.copy(isRemoving = true) }
            return
        }
        // 寫入描述期間同樣不判定, 此時指稱可能正在改變.
        if (descriptions.dialog.value?.isSaving == true) return
        if (screen.file != null && opened.paths.value.none { it.file == screen.file }) {
            navigator.close()
            return
        }
        // 尚未尋找完成時為 null, 這時維持原來的內容.
        val marks = if (screen.file == null) lookup.recording.value else lookup.opened.value[screen.file]
        val shown = marks?.map(::viewed) ?: _ui.value.photos.filter { it.key in screen.photos }
        // 尋找的結果晚於路線的內容更新, 描述以後者為準, 儲存後立即顯示新的描述.
        val texts = currentDescriptions(screen.file)
        val found = shown.map { if (it.key in texts) it.copy(description = texts[it.key]) else it }
        val photos = found.associateBy { it.key }
        val gone = screen.photos.filterNot(photos::containsKey)
        if (marks != null && gone.isNotEmpty()) {
            // 畫面堆疊改變後再次進行, 全部消失時畫面隨之關閉.
            gone.forEach(navigator::photoRemoved)
            return
        }
        if (describing != null && describing !in screen.photos) closeDescription()
        _ui.update { old ->
            old.copy(
                photos = screen.photos.mapNotNull(photos::get),
                index = screen.photos.indexOf(screen.current).coerceAtLeast(0),
                confirming = old.confirming?.takeIf { it in screen.photos },
                isRemoving = false,
            )
        }
    }

    /** 本畫面開啟的對話框隨照片消失而關閉. 尚未告知的儲存失敗保留到使用者關閉告知. */
    private fun closeDescription() {
        val dialog = descriptions.dialog.value ?: return
        if (describing == null || dialog.isSaving || dialog.failure != null) return
        describing = null
        descriptions.cancel()
    }

    private fun currentDescriptions(file: String?): Map<PhotoKey, String?> {
        val photos =
            if (file == null) {
                RecordingStatus.photos.value.map { it.photo }
            } else {
                opened.paths.value
                    .find { it.file == file }
                    ?.path
                    ?.photos
                    .orEmpty()
            }
        return photos.associate { it.key to it.description }
    }

    private fun viewed(mark: PhotoMark) = ViewedPhoto(mark.album, mark.photo.description, !mark.photo.fromSource)
}
