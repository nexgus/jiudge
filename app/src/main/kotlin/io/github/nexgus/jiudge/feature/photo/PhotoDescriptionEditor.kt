package io.github.nexgus.jiudge.feature.photo

import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.paths.descriptionOf
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 寫入完成的描述. [file] 為寫入後的路線指稱, 本次錄製時為 null. [text] 為 null 時沒有描述. */
data class SavedDescription(
    val file: String?,
    val photo: PhotoKey,
    val text: String?,
)

/**
 * "照片描述" 對話框.
 *
 * @property text 開啟時的描述, 沒有描述時為空字串.
 * @property failure 儲存失敗的原因.
 */
data class DescriptionDialog(
    val text: String,
    val isSaving: Boolean = false,
    val failure: ErrorCode? = null,
)

/**
 * "照片描述" 對話框的狀態, 把描述寫入路線檔案或本次錄製 (PIS §5.4.5). 由照片檢視畫面與 "製作影片" 對話框共用.
 * 只在負責畫面的執行緒上呼叫.
 *
 * @param onRenamed 寫入使路線檔案的指稱改變, 引數為原指稱與新指稱. 返回時全部的模組皆已改用新的指稱.
 * @param describeRecorded 向錄製服務送出寫入本次錄製的照片描述的命令, 結果為 [RecordingStatus.photoEdit].
 */
class PhotoDescriptionEditor(
    private val scope: CoroutineScope,
    private val store: PathStore,
    private val opened: OpenedPaths,
    private val onRenamed: suspend (old: String, new: String) -> Unit,
    private val describeRecorded: (PhotoKey, String?) -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** 對話框的對象. [file] 為路線指稱, 本次錄製時為 null. */
    private class Target(
        val file: String?,
        val photo: PhotoKey,
    )

    private var target: Target? = null

    private val _dialog = MutableStateFlow<DescriptionDialog?>(null)
    val dialog: StateFlow<DescriptionDialog?> = _dialog.asStateFlow()

    private val _saved = MutableSharedFlow<SavedDescription>(extraBufferCapacity = 8)

    /** 描述寫入完成. */
    val saved: SharedFlow<SavedDescription> = _saved.asSharedFlow()

    /** 開啟對話框. [file] 為路線指稱, 本次錄製時為 null. 來自接續錄製中的原檔的照片沒有作用. */
    fun open(
        file: String?,
        photo: PathPhoto,
    ) {
        if (_dialog.value != null || photo.fromSource) return
        target = Target(file, photo.key)
        _dialog.value = DescriptionDialog(photo.description.orEmpty())
    }

    /** 儲存輸入的 [text]. 與開啟時的內容相同時只關閉對話框. */
    fun save(text: String) {
        val current = _dialog.value ?: return
        val target = target ?: return
        if (current.isSaving || current.failure != null) return
        val description = descriptionOf(text)
        if (description == descriptionOf(current.text)) {
            close()
            return
        }
        _dialog.value = current.copy(isSaving = true)
        scope.launch {
            try {
                val file = target.file?.let { saveToPath(it, target.photo, description) }
                if (file != null || saveToRecording(target.photo, description)) {
                    _saved.tryEmit(SavedDescription(file, target.photo, description))
                }
                close()
            } catch (e: JiudgeException) {
                _dialog.value = current.copy(failure = e.code)
            }
        }
    }

    /** 取消鍵或返回鍵. 儲存中沒有作用. */
    fun cancel() {
        if (_dialog.value?.isSaving == true) return
        close()
    }

    /** 關閉儲存失敗的告知, 回到 "照片描述" 對話框. */
    fun dismissFailure() {
        _dialog.value = _dialog.value?.copy(failure = null)
    }

    private fun close() {
        target = null
        _dialog.value = null
    }

    /** 回傳寫入後的路線指稱. */
    private suspend fun saveToPath(
        file: String,
        photo: PhotoKey,
        description: String?,
    ): String {
        val saved = withContext(io) { store.describePhoto(file, photo, description) }
        if (saved == file) opened.reload(file) else onRenamed(file, saved)
        return saved
    }

    /** 等待錄製服務的結果. 錄製已結束時命令沒有作用, 回傳 false. */
    private suspend fun saveToRecording(
        photo: PhotoKey,
        description: String?,
    ): Boolean {
        RecordingStatus.consumePhotoEdit()
        describeRecorded(photo, description)
        val edit =
            combine(RecordingStatus.photoEdit, RecordingStatus.state) { edit, state ->
                edit.takeIf { it?.photo == photo && !it.isRemoval } to state
            }.first { (edit, state) -> edit != null || state == RecState.IDLE }.first
        RecordingStatus.consumePhotoEdit()
        edit?.error?.let { throw JiudgeException(it) }
        return edit != null
    }
}
