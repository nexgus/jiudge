package io.github.nexgus.jiudge.feature.stats

import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.places.PlaceIndex
import io.github.nexgus.jiudge.core.places.PlaceIndexState
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import kotlinx.coroutines.flow.StateFlow

/** 統計畫面對路線與地點的存取. */
internal interface StatsSource {
    val placeIndex: StateFlow<PlaceIndexState>

    /** 編輯中的規劃路線目前的內容. 新規劃的名稱為空字串. 在負責畫面的執行緒呼叫. */
    fun editing(): SavedPath

    /** 在背景執行緒呼叫. 失敗時拋出 [JiudgeException]. */
    suspend fun load(file: String): SavedPath

    /** 以 [path] 取代 [file], 回傳新檔名. 在背景執行緒呼叫. 失敗時拋出 [JiudgeException]. */
    suspend fun replace(
        file: String,
        path: SavedPath,
    ): String

    /** [file] 的內容已改變, 檔名現為 [saved]. 在負責畫面的執行緒呼叫. 不拋出例外, 因為檔案已經寫入. */
    suspend fun onReplaced(
        file: String,
        saved: String,
    )

    /** 在背景執行緒呼叫. 失敗時拋出 [JiudgeException]. */
    fun compute(path: SavedPath): TraceStats

    /** 地點索引尚未備妥時為 null. 在背景執行緒呼叫. */
    fun places(): List<Place>?
}

/** @param editingPlan 編輯中的規劃路線目前的內容. 新規劃的名稱為空字串. */
internal class StoredStatsSource(
    private val store: PathStore,
    private val opened: OpenedPaths,
    private val editingPlan: () -> SavedPath,
) : StatsSource {
    override val placeIndex: StateFlow<PlaceIndexState> get() = PlaceIndex.state

    override fun editing(): SavedPath = editingPlan()

    override suspend fun load(file: String): SavedPath = store.load(file)

    override suspend fun replace(
        file: String,
        path: SavedPath,
    ): String = store.replace(file, path, path.name)

    override suspend fun onReplaced(
        file: String,
        saved: String,
    ) = if (saved == file) opened.reload(file) else opened.renamed(file, saved)

    // 每次建立新的 DemElevation, 因為已取消的計算可能仍在執行, 而它不可由多個執行緒同時使用.
    override fun compute(path: SavedPath): TraceStats {
        val sections = path.sections.takeIf { path.kind == PathKind.TRACK }
        return TraceStatsCalculator.compute(
            parts = path.parts(),
            times = sections?.map { section -> section.points.map { it.timeMs } },
            sectionEnds = sections?.map { it.endedAt },
            dem = DemElevation(),
        )
    }

    override fun places(): List<Place>? = PlaceIndex.places()
}
