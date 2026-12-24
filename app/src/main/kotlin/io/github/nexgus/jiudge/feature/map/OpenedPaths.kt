package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.overlay.countPasses
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.SafeWrite
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.mapsforge.core.model.LatLong
import java.io.IOException

private const val VERSION = 1

/**
 * 一條已開啟的路線.
 *
 * @property id 開啟期間不變, 改名與重新讀取後亦同. 關閉後再開啟者為另一個值.
 * @property parts 各不相連的部分的折線.
 * @property passCount 經過同一處的最大次數. 為 1 時不能切換去回程.
 * @property topPass 最上層為第幾次經過, 自 1 起算.
 */
data class OpenedPath(
    val id: Long,
    val file: String,
    val path: SavedPath,
    val parts: List<List<LatLong>>,
    val distanceM: Double,
    val passCount: Int,
    val topPass: Int = 1,
)

/**
 * 已開啟的路線與其疊放順序 (PES §6.2, PIS §2.8). 只在負責畫面的執行緒上呼叫, 讀寫檔案在 [io] 進行.
 *
 * [restore] 完成之前不寫入清單, 使沒有檔案存取權時不遺失先前的清單.
 */
class OpenedPaths(
    private val scope: CoroutineScope,
    private val store: PathStore,
    private val hasFileAccess: () -> Boolean,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * 接續錄製的原檔移出之前的內容.
     *
     * @property path 移出時尚未開啟者為 null.
     * @property below 原本在其下的路線, 以 [OpenedPath.id] 表示.
     */
    private class TakenOut(
        val file: String,
        val path: OpenedPath?,
        val below: Set<Long>,
    )

    private val _paths = MutableStateFlow<List<OpenedPath>>(emptyList())
    private val _shown = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** 由下層到上層. */
    val paths: StateFlow<List<OpenedPath>> = _paths.asStateFlow()

    /** 使用者開啟的路線的檔案, 包括已開啟而再次點選者. 地圖須框住它並顯示路線卡. */
    val shown: SharedFlow<String> = _shown.asSharedFlow()

    // 依呼叫的順序讀取與加入.
    private val reading = Mutex()
    private val writing = Mutex()
    private var isRestored = false
    private var lastId = 0L
    private var taken: TakenOut? = null

    /** 因接續錄製而移出的檔案. */
    val takenOut: String? get() = taken?.file

    /** 恢復上次已開啟的路線. 沒有檔案存取權時不讀取, 取得權限後須再呼叫. 已恢復時沒有作用. */
    suspend fun restore() = reading.withLock { restoreLocked() }

    private suspend fun restoreLocked() {
        if (isRestored || !hasFileAccess()) return
        val stored = withContext(io) { readList() }
        val files = withContext(io) { stored.map { store.referenceOf(it) }.distinct() }
        val opened =
            files.mapNotNull { file ->
                try {
                    read(file)
                } catch (e: JiudgeException) {
                    if (e.code == ErrorCode.NO_ACCESS) return
                    null
                }
            }
        isRestored = true
        _paths.value = opened.filter { it.file != takenOut }
        if (_paths.value.map { it.file } != stored) persist()
    }

    /**
     * 開啟 [file] 並移到最上層.
     *
     * @throws JiudgeException `NOT_FOUND`, `UNREADABLE` 或 `NO_ACCESS`. 已開啟的路線維持不變.
     */
    suspend fun open(file: String) {
        reading.withLock {
            restoreLocked()
            val opened = read(file)
            val previous = _paths.value.firstOrNull { it.file == file }
            update { it.filterNot { path -> path.file == file } + opened.continuing(previous) }
        }
        _shown.tryEmit(file)
    }

    fun close(file: String) = update { it.filterNot { path -> path.file == file } }

    fun closeAll() = update { emptyList() }

    /** [file] 已被刪除. */
    fun deleted(file: String) = close(file)

    /** [old] 已改名為 [new], 維持原本的順序. */
    suspend fun renamed(
        old: String,
        new: String,
    ) = refresh(old, new)

    /** 重新讀取 [file], 供內容改變後使用. */
    suspend fun reload(file: String) = refresh(file, file)

    /**
     * 移出檔案已不在原處的路線, 例如使用者以檔案管理程式刪除, 或搬到另一個子資料夾. 尚未恢復時沒有作用, 因為恢復時
     * 同樣略過這些檔案.
     */
    suspend fun dropMissing() =
        reading.withLock {
            if (!isRestored || !hasFileAccess()) return@withLock
            val files = _paths.value.map { it.file }
            val missing = withContext(io) { files.filterNot(store::exists) }
            update { it.filterNot { path -> path.file in missing } }
        }

    /** [file] 開始接續錄製, 錄製期間自清單移出 (PIS §2.8). */
    fun takeOut(file: String) {
        if (takenOut == file) return
        val index = _paths.value.indexOfFirst { it.file == file }
        val below = _paths.value.take(index.coerceAtLeast(0))
        taken = TakenOut(file, _paths.value.getOrNull(index), below.mapTo(mutableSetOf()) { it.id })
        update { it.filterNot { path -> path.file == file } }
    }

    /** 接續錄製沒有儲存, 把 [file] 放回原位置. 移出之前沒有開啟, 或移出後行程重新執行過者, 放在最上層. */
    suspend fun putBack(file: String) =
        reading.withLock {
            restoreLocked()
            val previous = taken?.takeIf { it.file == file }
            taken = null
            val path = previous?.path ?: readOrNull(file) ?: return@withLock
            update { paths ->
                val others = paths.filterNot { it.file == file }
                val index = if (previous?.path == null) others.size else others.indexOfLast { it.id in previous.below } + 1
                others.take(index) + path + others.drop(index)
            }
        }

    /** 編輯或錄製的結果已存成 [saved]. 以它取代 [source] 並移到最上層. [source] 為 null 時為新檔. */
    suspend fun replaced(
        source: String?,
        saved: String,
    ) = reading.withLock {
        restoreLocked()
        if (source != null && source == takenOut) taken = null
        val opened = readOrNull(saved)
        update { it.filterNot { path -> path.file == source || path.file == saved } + listOfNotNull(opened) }
    }

    /** 改由下一次經過的部分在最上層. 沒有重複經過時沒有作用. */
    fun nextPass(file: String) {
        _paths.value =
            _paths.value.map { if (it.file == file && it.passCount > 1) it.copy(topPass = it.topPass % it.passCount + 1) else it }
    }

    /** 讀取途中被關閉的路線不再加入. 檔案已不存在者移除, 其他原因而無法讀取者維持原本的內容. */
    private suspend fun refresh(
        old: String,
        new: String,
    ) = reading.withLock {
        restoreLocked()
        if (_paths.value.none { it.file == old }) return@withLock
        var isMissing = false
        val opened =
            try {
                read(new)
            } catch (e: JiudgeException) {
                isMissing = e.code == ErrorCode.NOT_FOUND
                null
            }
        update { paths ->
            paths.mapNotNull {
                when {
                    it.file != old -> it
                    isMissing -> null
                    else -> opened?.continuing(it) ?: it.copy(file = new)
                }
            }
        }
    }

    /** 為重新讀取 [previous] 的結果, 沿用不寫入檔案的部分. */
    private fun OpenedPath.continuing(previous: OpenedPath?) =
        if (previous == null) this else copy(id = previous.id, topPass = previous.topPass.coerceAtMost(passCount))

    private suspend fun readOrNull(file: String): OpenedPath? =
        try {
            read(file)
        } catch (_: JiudgeException) {
            null
        }

    private suspend fun read(file: String): OpenedPath {
        val id = ++lastId
        return withContext(io) {
            val path = store.load(file)
            val parts = path.parts()
            OpenedPath(id, file, path, parts, parts.sumOf(GeoMath::length), countPasses(parts))
        }
    }

    private fun update(change: (List<OpenedPath>) -> List<OpenedPath>) {
        val changed = change(_paths.value)
        if (changed == _paths.value) return
        _paths.value = changed
        persist()
    }

    private fun persist() {
        if (!isRestored) return
        // 寫入時才取得內容, 使較早的寫入不會蓋過較晚的.
        scope.launch(io) { writing.withLock { writeList(_paths.value.map { it.file }) } }
    }

    private fun readList(): List<String> =
        try {
            val json = JSONObject(AppPaths.openedPaths.readText())
            val files = json.getJSONArray("paths")
            if (json.optInt("v") == VERSION) List(files.length()) { files.getString(it) }.distinct() else emptyList()
        } catch (_: IOException) {
            emptyList()
        } catch (_: JSONException) {
            emptyList()
        }

    /** 失敗時不告知, 因為只影響下次啟動時顯示的路線. */
    private fun writeList(files: List<String>) {
        val text = JSONObject().put("v", VERSION).put("paths", JSONArray(files)).toString()
        try {
            SafeWrite.write(AppPaths.openedPaths) { it.write(text.toByteArray()) }
        } catch (_: IOException) {
            return
        }
    }
}
