package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.paths.TrackPoint
import org.mapsforge.core.model.LatLong
import kotlin.math.floor

/** 本次錄製在地圖上的折線. 每寫入一點時只轉換新增的部分, 其餘的錄製區段沿用同一個清單. */
internal class RecordedLine {
    private var sections = emptyList<List<TrackPoint>>()

    var parts = emptyList<List<LatLong>>()
        private set

    /** 經過的 1 度方格的數目. 增加時須重新檢查高程資料是否可以讀取. */
    val cellCount: Int get() = cells.size
    private val cells = mutableSetOf<Pair<Int, Int>>()

    fun update(new: List<List<TrackPoint>>) {
        if (new === sections) return
        parts =
            new.mapIndexed { i, section ->
                val known = sections.getOrNull(i)
                when {
                    known == null || !section.continues(known) -> section.map(::convert)
                    section.size == known.size -> parts[i]
                    else -> parts[i] + section.subList(known.size, section.size).map(::convert)
                }
            }
        if (new.isEmpty()) cells.clear()
        sections = new
    }

    private fun convert(point: TrackPoint): LatLong {
        cells += floor(point.lat).toInt() to floor(point.lon).toInt()
        return LatLong(point.lat, point.lon)
    }

    /** 錄製區段只增加點, 因此比較頭尾即可判定. */
    private fun List<TrackPoint>.continues(known: List<TrackPoint>): Boolean =
        known.isNotEmpty() && size >= known.size && first() == known.first() && this[known.size - 1] == known.last()
}
