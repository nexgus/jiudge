package io.github.nexgus.jiudge.feature.transfer

import io.github.nexgus.jiudge.app.Screen
import io.github.nexgus.jiudge.app.ScreenNavigator
import io.github.nexgus.jiudge.core.paths.GpxContent
import io.github.nexgus.jiudge.core.paths.GpxImporter
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.TimeProblem
import io.github.nexgus.jiudge.core.paths.suggestedName
import io.github.nexgus.jiudge.core.paths.timeProblem
import io.github.nexgus.jiudge.core.paths.toSavedPath
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

/** 匯入對主 Activity 的操作. */
interface ImportHost {
    fun hasFileAccess(): Boolean

    /** 沒有檔案存取權時要求. 未授予時由它告知使用者, 並回傳 false. */
    suspend fun requireFileAccess(): Boolean

    /** 結束量測或符號說明, 回到地圖狀態. 結束後須以 [ImportCoordinator.setMapStatus] 告知. */
    fun leaveMapMode()

    fun showMessage(text: String)
}

/** 匯入時顯示的對話框. */
sealed interface ImportDialog {
    /** 讀取檔案期間的處理中標示. */
    data object Reading : ImportDialog

    /**
     * [isError] 為 true 時, [name] 為與其他路線重複的名稱.
     *
     * @property kind 選擇的種類.
     * @property problem 不能匯入為錄製軌跡的原因, 可以時為 null.
     */
    data class Name(
        val name: String,
        val kind: PathKind = PathKind.TRACK,
        val problem: TimeProblem? = null,
        val isError: Boolean = false,
        val isSaving: Boolean = false,
    ) : ImportDialog

    data class Failed(
        val title: String,
        val message: String,
    ) : ImportDialog
}

/**
 * 匯入 GPX 檔的單一入口 (PES §6.4, PIS §6.4). 只在負責畫面的執行緒上呼叫.
 *
 * 其他 App 傳來的檔案不能立即匯入時, 先保留為副本. [importPending] 第一次呼叫之前收到者亦同,
 * 使行程啟動後的各個對話框依序出現 (PIS §6.5).
 */
class ImportCoordinator(
    private val scope: CoroutineScope,
    private val navigator: ScreenNavigator,
    private val store: PathStore,
    private val opened: OpenedPaths,
    private val host: ImportHost,
    private val awaitStartup: suspend () -> Unit = { ProcessStartup.await() },
    private val now: () -> Long = System::currentTimeMillis,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** 讀取完成, 等待使用者確認名稱與種類的內容. [copy] 為它的副本, 直接讀取來源者為 null. */
    private class Content(
        val gpx: GpxContent,
        val copy: PendingGpx.Copy?,
    )

    private val pending = PendingGpx()
    private val status = MutableStateFlow(MapStatus())
    private val _dialog = MutableStateFlow<ImportDialog?>(null)

    // 等待中或讀取中的工作. 顯示名稱對話框時已結束.
    private var work: Job? = null
    private var content: Content? = null
    private val isReady = MutableStateFlow(false)

    /** 目前的對話框, 由 [ImportDialogs] 顯示. */
    val dialog: StateFlow<ImportDialog?> = _dialog.asStateFlow()

    /** 地圖畫面的情形改變時呼叫. */
    fun setMapStatus(status: MapStatus) {
        this.status.value = status
    }

    /**
     * 匯入 [source]. 等待中或讀取中的前一個檔案由它取代.
     *
     * @param isPicked 來自檔案管理畫面的檔案挑選器. 其他 App 傳來者為 false, 這時先關閉地圖畫面之上的畫面.
     */
    fun receive(
        source: GpxSource,
        isPicked: Boolean = false,
    ) {
        stopWork()
        // 挑選檔案期間主 Activity 可能已重建而回到地圖畫面, 這時同其他 App 傳來者處理.
        val isInFiles = isPicked && navigator.current == Screen.Files
        if (!isInFiles) navigator.closeToMap()
        work = scope.launch { if (isInFiles) importPicked(source) else importExternal(source) }
    }

    /**
     * 匯入保留的副本, 並等待使用者處理完畢. 沒有副本時立即結束.
     *
     * 主 Activity 每次建立後, 第一次進入地圖畫面時必須呼叫一次, 在此之前收到的檔案只保留為副本.
     */
    suspend fun importPending() {
        isReady.value = true
        if (work?.isActive == true) {
            if (isFree()) _dialog.value = ImportDialog.Reading
        } else {
            work = scope.launch { importCopy() }
        }
        do {
            work?.join()
            _dialog.first { it == null }
        } while (work?.isActive == true)
    }

    /** 讀取期間按返回鍵, 不匯入任何東西. */
    fun cancelReading() {
        if (_dialog.value != ImportDialog.Reading) return
        stopWork()
        // 緊接著收到新的檔案時, 它會先取消此工作, 因此不會刪除新的副本.
        work = scope.launch { withContext(io) { pending.delete() } }
    }

    /** 名稱對話框的 "匯入". */
    fun confirm(name: String) {
        val shown = _dialog.value as? ImportDialog.Name ?: return
        val content = content ?: return
        if (shown.isSaving) return
        val saving = shown.copy(name = name, isError = false, isSaving = true)
        _dialog.value = saving
        scope.launch { save(content, saving) }
    }

    /** 名稱對話框中選擇種類. 停用的種類沒有作用. */
    fun select(kind: PathKind) {
        val shown = _dialog.value as? ImportDialog.Name ?: return
        if (shown.isSaving || (kind == PathKind.TRACK && shown.problem != null)) return
        _dialog.value = shown.copy(kind = kind)
    }

    /** 名稱對話框的 "取消". 寫入中時沒有作用. */
    fun cancel() {
        val shown = _dialog.value as? ImportDialog.Name ?: return
        if (shown.isSaving) return
        discard(content?.copy)
        content = null
        _dialog.value = null
    }

    fun dismissFailure() {
        if (_dialog.value is ImportDialog.Failed) _dialog.value = null
    }

    private fun stopWork() {
        work?.cancel()
        if (_dialog.value == ImportDialog.Reading) _dialog.value = null
    }

    private suspend fun importPicked(source: GpxSource) {
        if (host.requireFileAccess()) read(source, null)
    }

    private suspend fun importExternal(source: GpxSource) {
        awaitStartup()
        if (isReady.value && isFree() && (status.value.mode == MapMode.EDITING || host.hasFileAccess())) {
            if (awaitMap()) read(source, null) else withContext(io) { pending.delete() }
            return
        }
        // 要求檔案存取權時會離開 Jiudge, 因此同樣先保留副本.
        if (isReady.value && isFree()) _dialog.value = ImportDialog.Reading
        try {
            withContext(io) { pending.replace(source) { ensureActive() } }
        } catch (e: JiudgeException) {
            combine(navigator.stack, status, _dialog, isReady) { _, _, _, _ -> canTellFailure() }.first { it }
            fail(e, null)
            return
        }
        if (_dialog.value == ImportDialog.Reading) _dialog.value = null
        val screen = navigator.stack.first { it.isNotEmpty() }.last()
        if (screen == Screen.Download) host.showMessage(Messages.Download.GPX_BEFORE_READY)
        if (isReady.value) importCopy()
    }

    private suspend fun importCopy() {
        awaitStartup()
        val copy = withContext(io) { pending.load() } ?: return
        if (awaitMap() && host.requireFileAccess()) read(copy.source, copy) else discard(copy)
    }

    /** 等待可以匯入的時機, 並結束量測與符號說明. 編輯中不能匯入, 告知使用者並回傳 false. */
    private suspend fun awaitMap(): Boolean {
        while (true) {
            combine(navigator.stack, status, _dialog) { _, _, _ -> isFree() }.first { it }
            // 地圖畫面的數項狀態可能依序改變, 等同一次操作的改變皆完成後才判定.
            yield()
            if (!isFree()) continue
            when (status.value.mode) {
                MapMode.MAP -> return true
                MapMode.EDITING -> {
                    host.showMessage(Messages.Import.WHILE_EDITING)
                    return false
                }
                MapMode.MEASURE, MapMode.SYMBOL -> {
                    host.leaveMapMode()
                    status.first { it.mode != MapMode.MEASURE && it.mode != MapMode.SYMBOL }
                }
            }
        }
    }

    /** 下載畫面上立即告知, 不等到地圖資料下載完成. 其餘與匯入的時機相同. */
    private fun canTellFailure(): Boolean = if (navigator.current == Screen.Download) hasNoDialog() else isReady.value && isFree()

    private fun isFree(): Boolean = navigator.current == Screen.Map && !status.value.isCalculating && hasNoDialog()

    private fun hasNoDialog(): Boolean = !status.value.hasDialog && (_dialog.value == null || _dialog.value == ImportDialog.Reading)

    private suspend fun read(
        source: GpxSource,
        copy: PendingGpx.Copy?,
    ) {
        _dialog.value = ImportDialog.Reading
        try {
            val (gpx, name, problem) =
                withContext(io) {
                    if (copy == null) pending.delete()
                    val gpx = source.openLimited { ensureActive() }.use(GpxImporter::parse)
                    Triple(gpx, gpx.suggestedName(source.displayName()), gpx.timeProblem())
                }
            content = Content(gpx, copy)
            _dialog.value = ImportDialog.Name(name, if (problem == null) PathKind.TRACK else PathKind.PLAN, problem)
        } catch (e: JiudgeException) {
            fail(e, copy)
        }
    }

    private suspend fun save(
        content: Content,
        shown: ImportDialog.Name,
    ) {
        val name = shown.name
        val file =
            try {
                withContext(io) { store.saveNew(content.gpx.toSavedPath(name, now(), shown.kind), name) }
            } catch (e: JiudgeException) {
                if (e.code == ErrorCode.DUPLICATE_NAME) {
                    _dialog.value = shown.copy(isError = true, isSaving = false)
                } else {
                    this.content = null
                    fail(e, content.copy)
                }
                return
            }
        this.content = null
        discard(content.copy)
        host.showMessage(Messages.Import.imported(name))
        val failure =
            try {
                opened.open(file)
                null
            } catch (e: JiudgeException) {
                ImportDialog.Failed(Messages.Files.OPEN_FAILED_TITLE, e.code.reason)
            }
        navigator.closeToMap()
        _dialog.value = failure
    }

    private fun fail(
        e: JiudgeException,
        copy: PendingGpx.Copy?,
    ) {
        discard(copy)
        _dialog.value = ImportDialog.Failed(Messages.Import.FAILED_TITLE, importFailureText(e.code))
    }

    private fun discard(copy: PendingGpx.Copy?) {
        if (copy != null) scope.launch(io) { pending.delete(copy) }
    }
}

/** "無法匯入" 對話框的內文 (PIS 表 6-3). */
internal fun importFailureText(code: ErrorCode): String =
    when (code) {
        ErrorCode.FILE_TOO_LARGE -> Messages.Import.TOO_LARGE
        ErrorCode.GPX_INVALID -> Messages.Import.INVALID
        ErrorCode.GPX_TOO_FEW_POINTS -> Messages.Import.TOO_FEW_POINTS
        ErrorCode.SOURCE_UNREADABLE -> Messages.Import.UNREADABLE
        else -> code.reason
    }
