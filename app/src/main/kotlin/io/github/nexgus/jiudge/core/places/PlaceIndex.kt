package io.github.nexgus.jiudge.core.places

import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 地點索引的狀態. */
sealed interface PlaceIndexState {
    /** 尚未檢查, 或沒有底圖. */
    data object Idle : PlaceIndexState

    data class Building(
        val percent: Int,
    ) : PlaceIndexState

    data object Ready : PlaceIndexState

    /** 建立失敗, 下次行程啟動時再試. */
    data object Failed : PlaceIndexState
}

/** 行程內唯一的地點索引 (PIS §4.2.6). */
object PlaceIndex {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val keeper =
        PlaceIndexKeeper(
            scope = scope,
            basemap = ::installedBasemap,
            indexFile = { AppPaths.placesIndex },
            build = PlaceIndexBuilder::build,
            awaitStartup = ProcessStartup::await,
        )

    init {
        scope.launch { MapDataManifest.generation.drop(1).collect { keeper.basemapMayHaveChanged() } }
    }

    val state: StateFlow<PlaceIndexState> get() = keeper.state

    /** 進入地圖畫面時呼叫. 讀寫檔案與建立索引皆在背景進行. */
    fun ensureUpToDate() {
        keeper.ensureUpToDate()
    }

    /** [PlaceIndexState.Ready] 時的全部地點, 其餘狀態為 null. */
    fun places(): List<Place>? = keeper.places()

    internal fun installedBasemap(): File? {
        val item = MapDataManifest.current()?.item(MapDataManifest.BASEMAP) ?: return null
        val path = item.files.firstOrNull { it.path.endsWith(".map") }?.path ?: return null
        return File(AppPaths.resolve(item.dir), path).takeIf { it.isFile }
    }
}

/** [PlaceIndex] 的實作. 相依的部分由建構時傳入. */
internal class PlaceIndexKeeper(
    private val scope: CoroutineScope,
    private val basemap: () -> File?,
    private val indexFile: () -> File,
    private val build: suspend (File, (Int) -> Unit) -> List<Place>,
    private val awaitStartup: suspend () -> Unit,
) {
    private class Loaded(
        val stamp: PlaceIndexStore.Stamp,
        val places: List<Place>,
    )

    private val lock = Any()
    private val stateFlow = MutableStateFlow<PlaceIndexState>(PlaceIndexState.Idle)
    val state: StateFlow<PlaceIndexState> = stateFlow.asStateFlow()

    @Volatile
    private var loaded: Loaded? = null
    private var failed: PlaceIndexStore.Stamp? = null

    // 以下三項由 lock 保護.
    private var job: Job? = null
    private var again = false
    private var scanning: File? = null

    fun places(): List<Place>? = if (stateFlow.value == PlaceIndexState.Ready) loaded?.places else null

    /** 檢查或重建進行中再次呼叫時, 只在它結束後再檢查一次. */
    fun ensureUpToDate(): Job =
        synchronized(lock) {
            val running = job
            if (running != null && !running.isCompleted && !running.isCancelled) {
                again = true
                running
            } else {
                start(running)
            }
        }

    /** 曾經檢查過時才反應. 正在掃描的底圖已被取代時取消該次掃描. */
    fun basemapMayHaveChanged() {
        val latest = basemap()
        synchronized(lock) {
            if (job == null) return
            if (scanning != null && scanning != latest) job?.cancel()
        }
        ensureUpToDate()
    }

    private fun start(previous: Job?): Job {
        again = false
        return scope
            .launch {
                // 被取消的前一次工作可能還在讀取, 等它結束才能接手; 再次被取消也不可略過.
                withContext(NonCancellable) { previous?.join() }
                awaitStartup()
                do {
                    refresh()
                } while (synchronized(lock) { again.also { again = false } })
                // 迴圈結束與協程結束之間收到的要求, 由下一個協程處理.
            }.also { created ->
                job = created
                created.invokeOnCompletion { error ->
                    synchronized(lock) { if (error == null && again && job === created) start(null) }
                }
            }
    }

    private suspend fun refresh() {
        val map = basemap()
        if (map == null) {
            loaded = null
            stateFlow.value = PlaceIndexState.Idle
            return
        }
        // 在掃描之前取得, 掃描途中底圖改變時, 寫出的索引即視為不符.
        val stamp = PlaceIndexStore.stampOf(map)
        val index = indexFile()
        if (stamp == loaded?.stamp && stateFlow.value == PlaceIndexState.Ready && index.isFile) return
        if (stamp == failed) {
            stateFlow.value = PlaceIndexState.Failed
            return
        }
        val stored = PlaceIndexStore.read(index, stamp)
        if (stored != null) {
            publish(stamp, stored)
            return
        }
        stateFlow.value = PlaceIndexState.Building(0)
        loaded = null
        synchronized(lock) { scanning = map }
        try {
            val places = build(map) { stateFlow.value = PlaceIndexState.Building(it) }
            currentCoroutineContext().ensureActive()
            PlaceIndexStore.write(index, stamp, places)
            publish(stamp, places)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // 連 Error 一併攔截: 記憶體不足時地圖的其他功能照常使用 (PES §4.5).
            failed = stamp
            stateFlow.value = PlaceIndexState.Failed
        } finally {
            synchronized(lock) { scanning = null }
        }
    }

    private fun publish(
        stamp: PlaceIndexStore.Stamp,
        places: List<Place>,
    ) {
        loaded = Loaded(stamp, places)
        stateFlow.value = PlaceIndexState.Ready
    }
}
