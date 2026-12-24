package io.github.nexgus.jiudge.feature.transfer

import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.paths.GpxExporter
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.exportFileName
import io.github.nexgus.jiudge.core.paths.numberedExportFileName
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
import kotlinx.coroutines.channels.Channel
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

private const val GPX_SUFFIX = ".gpx"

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

    private val _busy = MutableStateFlow(false)
    private val _failure = MutableStateFlow<String?>(null)

    /** 進行中時, 畫面上匯出與分享的操作停用. */
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** 檔名已存在而等待使用者選擇時的對話框, 由 [ExportDialogs] 顯示. */
    val dialog: StateFlow<ExportDialog?> = _dialog.asStateFlow()

    /** 失敗的原因, 由 [ExportDialogs] 顯示. 沒有須告知的失敗時為 null. */
    val failure: StateFlow<String?> = _failure.asStateFlow()

    /** 把路線檔案 [file] 存成匯出子資料夾中的 GPX 檔. 檔名已存在時先詢問使用者. */
    fun exportGpx(file: String) =
        start {
            val dir = JiudgeDirs.exports()
            val path = withContext(io) { store.load(file) }
            val target = chooseTarget(dir, path.name) ?: return@start
            val saved = withContext(io) { writeGpx(path, target).also(MediaScan::notify) }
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
                    val path = store.load(file)
                    writeGpx(path, File(AppPaths.share, exportFileName(path.name, GPX_SUFFIX))).also { new ->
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

    /** 名稱為 [name] 的路線匯出的檔案. 使用者取消時為 null. */
    private suspend fun chooseTarget(
        dir: File,
        name: String,
    ): File? {
        val first = File(dir, exportFileName(name, GPX_SUFFIX))
        if (!exists(first)) return first
        val numbered = withContext(io) { File(dir, numberedExportFileName(name, GPX_SUFFIX) { File(dir, it).exists() }) }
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
                        val renamed = File(dir, exportFileName(answer.name, GPX_SUFFIX))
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
        path: SavedPath,
        target: File,
    ): File {
        SafeWrite.write(target) { GpxExporter.write(path, it, DemElevation()) }
        return target
    }
}
