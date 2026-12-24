package io.github.nexgus.jiudge.feature.transfer

import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.paths.GpxExporter
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.exportFileName
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.JiudgeDirs
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MediaScan
import io.github.nexgus.jiudge.core.storage.SafeWrite
import io.github.nexgus.jiudge.core.storage.openFolder
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.SnackbarAction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 匯出與分享對主 Activity 的操作. */
interface ExportHost {
    /** 沒有檔案存取權時要求. 未授予時由它告知使用者, 並回傳 false. */
    suspend fun requireFileAccess(): Boolean

    /** 開啟 Android 的分享選單, 見 [shareGpxFile]. */
    fun shareGpx(file: File)

    /** 以手機的檔案管理程式開啟 [dir], 見 [openFolder]. 無法開啟時為 false. */
    fun openFolder(dir: File): Boolean

    fun showMessage(
        text: String,
        action: SnackbarAction? = null,
    )
}

/**
 * 匯出與分享 GPX 檔 (PES §10.1, §10.2). 只在負責畫面的執行緒上呼叫.
 *
 * 同一時間只進行一項, 進行中的呼叫沒有作用.
 */
class ExportCoordinator(
    private val scope: CoroutineScope,
    private val store: PathStore,
    private val host: ExportHost,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _busy = MutableStateFlow(false)
    private val _failure = MutableStateFlow<String?>(null)

    /** 進行中時, 畫面上匯出與分享的操作停用. */
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** 失敗的原因, 由 [ExportDialogs] 顯示. 沒有須告知的失敗時為 null. */
    val failure: StateFlow<String?> = _failure.asStateFlow()

    /** 把路線檔案 [file] 存成匯出子資料夾中的 GPX 檔. */
    fun exportGpx(file: String) =
        start {
            val dir = JiudgeDirs.exports()
            val saved = withContext(io) { writeGpx(file, dir).also(MediaScan::notify) }
            val location = JiudgeDirs.displayPath(saved)
            val open =
                SnackbarAction(Messages.Export.OPEN_LOCATION) {
                    if (!host.openFolder(dir)) host.showMessage(Messages.Export.cannotOpen(location))
                }
            host.showMessage(Messages.Export.saved(location), open)
        }

    /** 把路線檔案 [file] 寫成專屬空間中的 GPX 檔, 並開啟分享選單. */
    fun shareGpx(file: String) =
        start {
            val shared =
                withContext(io) {
                    writeGpx(file, AppPaths.share).also { new ->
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

    fun dismissFailure() {
        _failure.value = null
    }

    private fun start(work: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        scope.launch {
            try {
                if (host.requireFileAccess()) work()
            } catch (e: JiudgeException) {
                _failure.value = e.code.reason
            } finally {
                _busy.value = false
            }
        }
    }

    private fun writeGpx(
        file: String,
        dir: File,
    ): File {
        val path: SavedPath = store.load(file)
        val target = File(dir, exportFileName(path.name, ".gpx"))
        SafeWrite.write(target) { GpxExporter.write(path, it, DemElevation()) }
        return target
    }
}
