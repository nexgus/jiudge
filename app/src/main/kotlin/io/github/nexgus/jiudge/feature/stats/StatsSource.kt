package io.github.nexgus.jiudge.feature.stats

import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.TrackPoint
import io.github.nexgus.jiudge.core.paths.TrackSection
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.places.PlaceIndex
import io.github.nexgus.jiudge.core.places.PlaceIndexState
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.flow.StateFlow

/** 統計畫面對路線與地點的存取. */
internal interface StatsSource {
    val placeIndex: StateFlow<PlaceIndexState>

    /** 編輯中的規劃路線目前的內容. 新規劃的名稱為空字串. 在負責畫面的執行緒呼叫. */
    fun editing(): SavedPath

    /** 本次錄製目前的內容. 在負責畫面的執行緒呼叫. */
    fun recording(): RecordingSnapshot

    /** [file] 為接續錄製中的原檔, 尚未定案而不能移除地點. */
    fun isBeingRecorded(file: String): Boolean

    /** 在背景執行緒呼叫. 失敗時拋出 [JiudgeException]. */
    suspend fun load(file: String): SavedPath

    /** 以 [path] 取代 [file], 回傳新的指稱. 在背景執行緒呼叫. 失敗時拋出 [JiudgeException]. */
    suspend fun replace(
        file: String,
        path: SavedPath,
    ): String

    /** [file] 的內容已改變, 指稱現為 [saved]. 在負責畫面的執行緒呼叫. 不拋出例外, 因為檔案已經寫入. */
    suspend fun onReplaced(
        file: String,
        saved: String,
    )

    /** 在背景執行緒呼叫. 失敗時拋出 [JiudgeException]. */
    fun compute(path: SavedPath): TraceStats

    /** 地點索引尚未備妥時為 null. 在背景執行緒呼叫. */
    fun places(): List<Place>?
}

/**
 * 開啟統計畫面當下的本次錄製.
 *
 * @property sections 各錄製區段的點, 接續錄製時先為原檔的部分.
 * @property ends 各錄製區段結束的時刻. 進行中的區段計算至開啟統計畫面的時刻.
 * @property source 接續錄製的原檔的指稱.
 */
internal class RecordingSnapshot(
    private val sections: List<List<TrackPoint>>,
    private val ends: List<Long?>,
    val source: String?,
) {
    /** 供統計使用的路線. [original] 為原檔的內容, 用於來源與先前移除的地點. */
    fun toPath(original: SavedPath?): SavedPath =
        SavedPath(
            name = Messages.Stats.RECORDING_TITLE,
            createdAt = 0,
            // 接續匯入的軌跡時, 儲存後的來源仍為匯入.
            origin = original?.origin ?: SavedPath.ORIGIN_JIUDGE,
            kind = PathKind.TRACK,
            sections = sections.mapIndexed { i, points -> TrackSection(points, ends.getOrNull(i)) },
            hidden = original?.hidden.orEmpty(),
        )
}

/** [path] 的統計, 供統計畫面與存成的圖片共用. 會讀取高程資料, 不可在主執行緒呼叫. */
internal fun statsOf(path: SavedPath): TraceStats {
    val times = path.statsTimes()
    return TraceStatsCalculator.compute(
        parts = path.parts(),
        times = times,
        sectionEnds = times?.let { path.sections.map { it.endedAt } },
        // 每次建立新的 DemElevation, 因為已取消的計算可能仍在執行, 而它不可由多個執行緒同時使用.
        dem = DemElevation(),
    )
}

/** @param editingPlan 編輯中的規劃路線目前的內容. 新規劃的名稱為空字串. */
internal class StoredStatsSource(
    private val store: PathStore,
    private val opened: OpenedPaths,
    private val editingPlan: () -> SavedPath,
) : StatsSource {
    override val placeIndex: StateFlow<PlaceIndexState> get() = PlaceIndex.state

    override fun editing(): SavedPath = editingPlan()

    override fun recording(): RecordingSnapshot =
        with(RecordingStatus) {
            // 目前的區段尚未寫入點時, 最後一個區段已結束.
            val finished = if (info.value.runningSince == null) ends.value else ends.value.dropLast(1) + System.currentTimeMillis()
            RecordingSnapshot(parts.value, finished, sourceFile.value)
        }

    override fun isBeingRecorded(file: String): Boolean = file == RecordingStatus.sourceFile.value

    override suspend fun load(file: String): SavedPath = store.load(file)

    override suspend fun replace(
        file: String,
        path: SavedPath,
    ): String = store.replace(file, path, path.name)

    override suspend fun onReplaced(
        file: String,
        saved: String,
    ) = if (saved == file) opened.reload(file) else opened.renamed(file, saved)

    override fun compute(path: SavedPath): TraceStats = statsOf(path)

    override fun places(): List<Place>? = PlaceIndex.places()
}
