package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.photoPosition
import io.github.nexgus.jiudge.core.photos.AlbumPhoto
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.photos.PhotoMark
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.service.recording.RecordedPhoto
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 已開啟的路線與本次錄製的照片中, 在相簿找得到者 (PIS §5.4.3). 結果只保存於記憶體. 只在負責畫面的執行緒上呼叫.
 */
class PhotoLookup(
    private val scope: CoroutineScope,
    private val album: PhotoAlbum,
    private val paths: OpenedPaths,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * 一條路線最近一次尋找的結果.
     *
     * @property path 尋找時的內容, 以物件識別判定路線是否已重新讀取.
     */
    private class Looked(
        val path: SavedPath,
        val found: Map<PhotoKey, AlbumPhoto>,
    )

    private val _opened = MutableStateFlow<Map<String, List<PhotoMark>>>(emptyMap())
    private val _recording = MutableStateFlow<List<PhotoMark>>(emptyList())

    /** 各條已開啟的路線的照片, 以路線指稱為鍵, 依拍攝時刻排列. 尚未尋找完成的路線不在其中. */
    val opened: StateFlow<Map<String, List<PhotoMark>>> = _opened.asStateFlow()

    /** 本次錄製的照片, 依拍攝時刻排列. 未錄製時為空. */
    val recording: StateFlow<List<PhotoMark>> = _recording.asStateFlow()

    /** 要求尋找. true 為全部的照片, false 為有變動的部分. */
    private val requests = Channel<Boolean>(Channel.UNLIMITED)
    private var observing: AutoCloseable? = null

    /** 以 [OpenedPath.id] 為鍵, 使改名後仍可沿用上一次的結果. */
    private var looked = emptyMap<Long, Looked>()

    /** 本次錄製已尋找過的照片. 找不到者為 null. */
    private var live = emptyMap<PhotoKey, AlbumPhoto?>()

    init {
        scope.launch {
            paths.paths.collect { current ->
                val files = current.mapTo(mutableSetOf()) { it.file }
                val ids = current.mapTo(mutableSetOf()) { it.id }
                looked = looked.filterKeys { it in ids }
                _opened.update { shown -> shown.filterKeys { it in files } }
                if (current.any(::isChanged)) requests.trySend(false)
            }
        }
        scope.launch {
            RecordingStatus.photos.collect { photos ->
                val keys = photos.mapTo(mutableSetOf()) { it.photo.key }
                live = live.filterKeys { it in keys }
                publishRecording(photos)
                if (keys.any { it !in live }) requests.trySend(false)
            }
        }
        scope.launch {
            for (first in requests) {
                // 相簿一次改變會收到數個通知, 已在等候的要求以一次尋找完成.
                val waiting = generateSequence { requests.tryReceive().getOrNull() }.toList()
                search(isAll = first || waiting.any { it })
            }
        }
    }

    /** 主 Activity 進入 `onStart` 時呼叫. 重新尋找全部的照片, 並開始監看相簿的改變. */
    fun start() {
        if (observing != null) return
        observing = album.observe(::refresh)
        refresh()
    }

    /** 主 Activity 進入 `onStop` 時呼叫. */
    fun stop() {
        observing?.close()
        observing = null
    }

    /** 重新尋找全部的照片. 取得檔案存取權時呼叫, 可由任何執行緒呼叫. */
    fun refresh() {
        requests.trySend(true)
    }

    private fun isChanged(path: OpenedPath): Boolean = looked[path.id]?.path !== path.path || path.file !in _opened.value

    private suspend fun search(isAll: Boolean) {
        val targets = paths.paths.value.filter { isAll || isChanged(it) }
        val liveKeys =
            RecordingStatus.photos.value
                .map { it.photo.key }
                .filter { isAll || it !in live }
        val keys = targets.flatMapTo(liveKeys.toMutableSet()) { path -> path.path.photos.map { it.key } }
        val found = withContext(io) { find(keys) }
        for (target in targets) {
            val album = found ?: looked[target.id]?.found.orEmpty()
            val marks = withContext(io) { marksOf(target.path, album) }
            // 尋找期間已移出地圖或重新讀取的路線不採用, 後者另有一次尋找.
            if (paths.paths.value.none { it.file == target.file && it.id == target.id && it.path === target.path }) continue
            looked = looked + (target.id to Looked(target.path, album))
            _opened.update { it + (target.file to marks) }
        }
        val photos = RecordingStatus.photos.value
        val present = photos.mapTo(mutableSetOf()) { it.photo.key }
        live = live + liveKeys.filter { it in present }.associateWith { if (found == null) live[it] else found[it] }
        publishRecording(photos)
    }

    /** 沒有檔案存取權時視為找不到. 其他的失敗為 null, 這時沿用上一次的結果. */
    private fun find(keys: Set<PhotoKey>): Map<PhotoKey, AlbumPhoto>? =
        if (keys.isEmpty()) {
            emptyMap()
        } else {
            try {
                album.find(keys)
            } catch (e: JiudgeException) {
                if (e.code == ErrorCode.NO_ACCESS) emptyMap() else null
            }
        }

    private fun marksOf(
        path: SavedPath,
        found: Map<PhotoKey, AlbumPhoto>,
    ): List<PhotoMark> =
        path.photos
            .sortedBy { it.key.takenAt }
            .mapNotNull { photo -> found[photo.key]?.let { markOf(photo, it, path) } }

    private fun markOf(
        photo: PathPhoto,
        album: AlbumPhoto,
        path: SavedPath,
    ): PhotoMark? = photoPosition(path.sections, photo.key.takenAt)?.let { PhotoMark(photo, album, it) }

    private fun publishRecording(photos: List<RecordedPhoto>) {
        _recording.value =
            photos.mapNotNull { (photo, at) ->
                val album = live[photo.key]
                if (album == null || at == null) null else PhotoMark(photo, album, at)
            }
    }
}
