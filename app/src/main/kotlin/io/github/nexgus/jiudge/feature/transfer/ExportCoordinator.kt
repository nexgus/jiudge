package io.github.nexgus.jiudge.feature.transfer

import io.github.nexgus.jiudge.app.StatsTarget
import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.paths.GpxExporter
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.exportFileName
import io.github.nexgus.jiudge.core.paths.numberedExportFileName
import io.github.nexgus.jiudge.core.photos.AlbumPhoto
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.photos.PhotoReader
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeDirs
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MediaScan
import io.github.nexgus.jiudge.core.storage.SafeWrite
import io.github.nexgus.jiudge.core.storage.VideoResult
import io.github.nexgus.jiudge.core.storage.openFolder
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.feature.stats.statsTimes
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.service.video.VideoState
import io.github.nexgus.jiudge.service.video.VideoStatus
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.SnackbarAction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** 匯出, 分享與影片對主 Activity 的操作. */
interface ExportHost {
    /** 沒有檔案存取權時要求. 未授予時由它告知使用者, 並回傳 false. */
    suspend fun requireFileAccess(): Boolean

    /** 開啟 Android 的分享選單, 見 [shareGpxFile]. */
    fun shareGpx(file: File)

    /** 以手機的檔案管理程式開啟 [dir], 見 [openFolder]. 無法開啟時為 false. */
    fun openFolder(dir: File): Boolean

    /** 開始製作影片. [target] 為匯出的檔名, [photos] 為選取的照片. */
    fun startVideo(
        file: String,
        target: String,
        lengthSec: Int,
        photos: List<PhotoKey>,
    )

    fun showMessage(
        text: String,
        action: SnackbarAction? = null,
    )
}

private const val GPX_SUFFIX = ".gpx"
private const val IMAGE_SUFFIX = ".png"
private const val VIDEO_SUFFIX = ".mp4"

/** 可以放入影片的一張照片. [description] 在沒有描述時為 null. */
data class VideoPhoto(
    val album: AlbumPhoto,
    val description: String?,
)

/**
 * 一條錄製軌跡可以放入影片的照片 (PIS §5.4.6).
 *
 * @property photos 在相簿中找到且可以讀取的照片, 依拍攝時刻排列.
 * @property canSearch 沒有照片, 而可以搜尋錄製時拍攝的照片. 有照片而全部無法讀取時為 false.
 * @property canDescribe 可以編輯描述. 接續錄製中的原檔為 false.
 * @property albumError 相簿無法查詢的原因, 這時 [photos] 為空.
 */
data class VideoPhotos(
    val photos: List<VideoPhoto> = emptyList(),
    val canSearch: Boolean = false,
    val canDescribe: Boolean = true,
    val albumError: ErrorCode? = null,
)

/** 製作影片前搜尋照片的結果 (PIS §5.4.6). */
sealed interface PhotoSearchResult {
    /** [file] 為寫入後的路線指稱. [count] 為加入的張數, 沒有找到照片時為 0. */
    data class Added(
        val file: String,
        val count: Int,
    ) : PhotoSearchResult

    /** 相簿無法查詢. */
    data class SearchFailed(
        val error: ErrorCode,
    ) : PhotoSearchResult

    /** 路線檔案無法讀取或寫入. */
    data class SaveFailed(
        val error: ErrorCode,
    ) : PhotoSearchResult
}

/** 匯出或分享的失敗. [isSharing] 決定對話框的標題. */
data class ExportFailure(
    val isSharing: Boolean,
    val reason: String,
)

/** 匯出的檔名已存在時的對話框 (PES 第 10 章). */
sealed interface ExportDialog {
    /** 選擇處理的方式. [fileName] 為已存在的檔名, [numbered] 為自動編號的檔名. */
    data class Exists(
        val fileName: String,
        val numbered: String,
    ) : ExportDialog

    /** 輸入檔案的名稱, 不含副檔名. [isError] 為 [name] 也已存在. */
    data class Rename(
        val name: String,
        val isError: Boolean = false,
    ) : ExportDialog
}

/**
 * 匯出與分享 GPX 檔, 存成圖片, 製作影片前搜尋照片, 以及發出影片製作的命令與告知其結果 (PES 第 10 章).
 * 只在負責畫面的執行緒上呼叫.
 *
 * GPX 與圖片同一時間只進行一項, 進行中的呼叫沒有作用. 影片由影片製作服務管理, 不受此限.
 *
 * @param pngOf 產生路線的 PNG 圖片, 見 [PathImage.create]. 在背景執行緒呼叫.
 * @param onRenamed 加入照片使路線檔案的指稱改變, 引數為原指稱與新指稱. 返回時全部的模組皆已改用新的指稱.
 */
class ExportCoordinator(
    private val scope: CoroutineScope,
    private val store: PathStore,
    private val opened: OpenedPaths,
    private val album: PhotoAlbum,
    private val reader: PhotoReader,
    private val pngOf: (SavedPath) -> ByteArray,
    private val host: ExportHost,
    private val settings: AppSettings,
    private val onRenamed: suspend (old: String, new: String) -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private sealed interface Answer {
        data object Replace : Answer

        data object Number : Answer

        data object AskName : Answer

        data class Rename(
            val name: String,
        ) : Answer

        data object Cancel : Answer
    }

    private val _dialog = MutableStateFlow<ExportDialog?>(null)

    // 每次詢問各用一個, 使關閉後才到的點選不影響下一次.
    private var answers: Channel<Answer>? = null

    // 對話框只有一個, 匯出與製作影片同時須詢問時, 後者等待.
    private val asking = Mutex()

    // 服務回報製作中之前, 選單尚未停用.
    private var isStartingVideo = false

    private val _busy = MutableStateFlow(false)
    private val _failure = MutableStateFlow<ExportFailure?>(null)
    private val _videoFailure = MutableStateFlow<String?>(null)

    /** 進行中時, 畫面上匯出, 分享與存成圖片的操作停用. */
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** 檔名已存在而等待使用者選擇時的對話框, 由 [ExportDialogs] 顯示. */
    val dialog: StateFlow<ExportDialog?> = _dialog.asStateFlow()

    /** 匯出, 分享或存成圖片的失敗, 由 [ExportDialogs] 顯示. 沒有須告知的失敗時為 null. */
    val failure: StateFlow<ExportFailure?> = _failure.asStateFlow()

    /** 影片製作失敗的原因, 由 [ExportDialogs] 顯示. */
    val videoFailure: StateFlow<String?> = _videoFailure.asStateFlow()

    /** 把路線檔案 [file] 存成匯出子資料夾中的 GPX 檔. 檔名已存在時先詢問使用者. */
    fun exportGpx(file: String) = export(file, GPX_SUFFIX, ::writeGpx)

    /** 把已儲存的路線 [target] 存成匯出子資料夾中的 PNG 圖片. 其他的對象沒有作用. 檔名已存在時先詢問使用者. */
    fun saveImage(target: StatsTarget) {
        if (target is StatsTarget.Saved) export(target.file, IMAGE_SUFFIX, ::writeImage)
    }

    private fun export(
        file: String,
        suffix: String,
        write: (SavedPath, File) -> Unit,
    ) = start(isSharing = false) {
        val dir = JiudgeDirs.exports()
        val path = withContext(io) { store.load(file) }
        val target = chooseTarget(dir, path.name, suffix) ?: return@start
        withContext(io) {
            write(path, target)
            MediaScan.notify(target)
        }
        val location = JiudgeDirs.displayPath(target)
        host.showMessage(Messages.Export.saved(location), openAction(dir, location))
    }

    private fun openAction(
        dir: File,
        location: String,
    ) = SnackbarAction(Messages.Export.OPEN_LOCATION) { open(dir, location) }

    private fun open(
        dir: File,
        location: String,
    ) {
        if (!host.openFolder(dir)) host.showMessage(Messages.Export.cannotOpen(location))
    }

    /**
     * 路線 [file] 可以放入影片的照片. 沒有檔案存取權而未授予時為 null.
     *
     * 路線檔案無法讀取時拋出 JiudgeException. 相簿無法查詢不是錯誤, 見 [VideoPhotos.albumError].
     */
    suspend fun videoPhotos(file: String): VideoPhotos? {
        if (!host.requireFileAccess()) return null
        return withContext(io) {
            val path = store.load(file)
            val isSource = file == RecordingStatus.sourceFile.value
            val found =
                try {
                    album.find(path.photos.map { it.key })
                } catch (e: JiudgeException) {
                    return@withContext VideoPhotos(canDescribe = !isSource, albumError = e.code)
                }
            VideoPhotos(
                photos =
                    path.photos
                        .sortedBy { it.key.takenAt }
                        .mapNotNull { photo -> found[photo.key]?.let { VideoPhoto(it, photo.description) } }
                        .filter { reader.isReadable(it.album) },
                canSearch = found.isEmpty() && !isSource && path.statsTimes() != null,
                canDescribe = !isSource,
            )
        }
    }

    /**
     * 搜尋手機裡錄製 [file] 時以相機拍攝的照片, 並加入這條錄製軌跡 (PIS §5.4.6). 不拋出錯誤.
     *
     * 返回時已開啟的路線, 以及使用原指稱的模組皆已更新.
     */
    suspend fun searchPhotos(file: String): PhotoSearchResult {
        val result = withContext(io) { findAndAdd(file) }
        if (result is PhotoSearchResult.Added && result.count > 0) {
            if (result.file == file) opened.reload(file) else onRenamed(file, result.file)
        }
        return result
    }

    private fun findAndAdd(file: String): PhotoSearchResult {
        val path =
            try {
                store.load(file)
            } catch (e: JiudgeException) {
                return PhotoSearchResult.SaveFailed(e.code)
            }
        val periods = path.statsTimes()?.let { TraceStatsCalculator.recordedPeriods(it, path.sections.map { part -> part.endedAt }) }
        val found =
            try {
                album.cameraPhotosIn(periods.orEmpty())
            } catch (e: JiudgeException) {
                return PhotoSearchResult.SearchFailed(e.code)
            }
        if (found.isEmpty()) return PhotoSearchResult.Added(file, 0)
        return try {
            store.addPhotos(file, found.map { it.key }).let { PhotoSearchResult.Added(it.file, it.count) }
        } catch (e: JiudgeException) {
            PhotoSearchResult.SaveFailed(e.code)
        }
    }

    /**
     * 把路線 [file] 製作成影片. 匯出的檔名已存在時先詢問使用者.
     *
     * @param lengthSec 影片的長度, 不含照片.
     * @param photos 選取的照片.
     */
    fun makeVideo(
        file: String,
        lengthSec: Int,
        photos: List<PhotoKey>,
    ) {
        if (isStartingVideo || VideoStatus.state.value is VideoState.Running) return
        isStartingVideo = true
        scope.launch {
            try {
                if (!host.requireFileAccess()) return@launch
                val name = withContext(io) { store.load(file) }.name
                val target = chooseTarget(JiudgeDirs.exports(), name, VIDEO_SUFFIX) ?: return@launch
                host.startVideo(file, target.name, lengthSec, photos)
                host.showMessage(Messages.MakeVideo.STARTED)
            } catch (e: JiudgeException) {
                _videoFailure.value = e.code.reason
            } finally {
                isStartingVideo = false
            }
        }
    }

    /** 告知尚未告知的影片製作結果, 沒有時沒有作用 (PIS §6.5). */
    fun tellVideoResult() {
        val result = settings.videoResult ?: return
        settings.clearVideoResult()
        when (result) {
            is VideoResult.Done -> {
                val dir = JiudgeDirs.exports()
                val location = JiudgeDirs.displayPath(File(dir, result.file))
                host.showMessage(Messages.MakeVideo.saved(location), openAction(dir, location))
            }
            is VideoResult.Failed -> _videoFailure.value = result.error.reason
        }
    }

    /** 使用者點選完成的通知: 開啟匯出子資料夾, 不再另行告知完成. */
    fun showExports() {
        val result = settings.videoResult
        settings.clearVideoResult()
        val dir = JiudgeDirs.exports()
        val file = (result as? VideoResult.Done)?.let { File(dir, it.file) }
        open(dir, JiudgeDirs.displayPath(file ?: dir))
    }

    /** 把路線檔案 [file] 寫成專屬空間中的 GPX 檔, 並開啟分享選單. */
    fun shareGpx(file: String) =
        start(isSharing = true) {
            val shared =
                withContext(io) {
                    val path = store.load(file)
                    File(AppPaths.share, exportFileName(path.name, GPX_SUFFIX)).also { new ->
                        writeGpx(path, new)
                        // 上次分享的檔案由本次取代 (PIS §4.3.3).
                        AppPaths.share
                            .listFiles()
                            .orEmpty()
                            .filter { it != new }
                            .forEach { it.delete() }
                    }
                }
            host.shareGpx(shared)
        }

    fun replace() = answer(Answer.Replace)

    fun autoNumber() = answer(Answer.Number)

    /** 改為由使用者輸入檔案的名稱. */
    fun askName() = answer(Answer.AskName)

    fun rename(name: String) = answer(Answer.Rename(name))

    /** 不匯出, 既有的檔案不變. */
    fun cancel() = answer(Answer.Cancel)

    private fun answer(answer: Answer) {
        answers?.trySend(answer)
    }

    /** 名稱為 [name] 的路線以副檔名 [suffix] 匯出的檔案. 使用者取消時為 null. */
    private suspend fun chooseTarget(
        dir: File,
        name: String,
        suffix: String,
    ): File? {
        val first = File(dir, exportFileName(name, suffix))
        if (!exists(first)) return first
        return asking.withLock { ask(dir, first, name, suffix) }
    }

    private suspend fun ask(
        dir: File,
        first: File,
        name: String,
        suffix: String,
    ): File? {
        val numbered = withContext(io) { File(dir, numberedExportFileName(name, suffix) { File(dir, it).exists() }) }
        val channel = Channel<Answer>(Channel.UNLIMITED)
        answers = channel
        _dialog.value = ExportDialog.Exists(first.name, numbered.name)
        try {
            for (answer in channel) {
                when (answer) {
                    Answer.Replace -> return first
                    Answer.Number -> return numbered
                    Answer.AskName -> _dialog.value = ExportDialog.Rename(name)
                    is Answer.Rename -> {
                        val renamed = File(dir, exportFileName(answer.name, suffix))
                        if (!exists(renamed)) return renamed
                        _dialog.value = ExportDialog.Rename(answer.name, isError = true)
                    }
                    Answer.Cancel -> return null
                }
            }
            return null
        } finally {
            answers = null
            _dialog.value = null
        }
    }

    private suspend fun exists(file: File): Boolean = withContext(io) { file.exists() }

    fun dismissFailure() {
        _failure.value = null
    }

    fun dismissVideoFailure() {
        _videoFailure.value = null
    }

    private fun start(
        isSharing: Boolean,
        work: suspend () -> Unit,
    ) {
        if (_busy.value) return
        _busy.value = true
        scope.launch {
            try {
                if (host.requireFileAccess()) work()
            } catch (e: JiudgeException) {
                _failure.value = ExportFailure(isSharing, e.code.reason)
            } finally {
                _busy.value = false
            }
        }
    }

    private fun writeGpx(
        path: SavedPath,
        target: File,
    ) = SafeWrite.write(target) { GpxExporter.write(path, it, DemElevation()) }

    private fun writeImage(
        path: SavedPath,
        target: File,
    ) {
        val png = pngOf(path)
        SafeWrite.write(target) { it.write(png) }
    }
}
