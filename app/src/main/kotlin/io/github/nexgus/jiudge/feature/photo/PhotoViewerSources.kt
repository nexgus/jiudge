package io.github.nexgus.jiudge.feature.photo

import android.content.Context
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoMark
import io.github.nexgus.jiudge.core.paths.PhotoStore
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.service.recording.RecordingService
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import kotlinx.coroutines.flow.StateFlow

/** 一條錄製軌跡中照片複本仍存在的照片. [recId] 為 null 時沒有照片. */
data class TrackPhotos(
    val recId: String?,
    val photos: List<PhotoMark>,
)

/** 已儲存的錄製軌跡的照片. */
interface SavedPhotos {
    /** 讀取檔案, 不可在主執行緒呼叫. 錯誤時拋出 JiudgeException. */
    fun load(file: String): TrackPhotos

    /** 從軌跡移除. 不可在主執行緒呼叫. 錯誤時拋出 JiudgeException. */
    fun remove(
        file: String,
        photo: String,
    )

    /** 移除完成, 使地圖上的張數與照片標記更新. */
    suspend fun changed(file: String)
}

/** 本次錄製的照片. */
interface LivePhotos {
    val recId: String?
    val photos: StateFlow<List<PhotoMark>>

    /** 刪除照片複本. 不可在主執行緒呼叫. 錯誤時拋出 JiudgeException. */
    fun delete(
        recId: String,
        photo: String,
    )

    fun removed(photo: String)
}

class StoredPhotos(
    private val store: PathStore,
    private val opened: OpenedPaths,
) : SavedPhotos {
    override fun load(file: String): TrackPhotos = store.load(file).let { TrackPhotos(it.recId, it.photos) }

    override fun remove(
        file: String,
        photo: String,
    ) = store.removePhoto(file, photo)

    override suspend fun changed(file: String) = opened.reload(file)
}

class RecordingPhotos(
    private val context: Context,
    private val store: PhotoStore,
) : LivePhotos {
    override val recId: String? get() = RecordingStatus.recId.value

    override val photos: StateFlow<List<PhotoMark>> = RecordingStatus.photos

    override fun delete(
        recId: String,
        photo: String,
    ) = store.remove(recId, photo)

    override fun removed(photo: String) = RecordingService.photoRemoved(context, photo)
}
