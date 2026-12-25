package io.github.nexgus.jiudge.core.elevation

import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong

/** 高程資料的原始提供者, 供來源的標示使用 (PIS §5.11). */
enum class ElevationSource {
    /** 內政部的數值地形模型. */
    MOI,

    /** 宇宙航空研究開發機構 (JAXA) 的 ALOS World 3D - 30m. 用於內政部的資料未涵蓋的離島. */
    AW3D30,
    ;

    companion object {
        private val aw3d30Areas =
            listOf(
                // 馬祖, 烏坵, 北方三島.
                BoundingBox(25.91, 119.88, 26.43, 120.55),
                BoundingBox(24.94, 119.40, 25.05, 119.51),
                BoundingBox(25.40, 121.90, 25.66, 122.13),
            )

        /** [points] 所在的地區採用的提供者, 依宣告的順序排列. 沒有任何點時為空. */
        fun of(points: Iterable<LatLong>): Set<ElevationSource> =
            points.mapTo(sortedSetOf()) { p -> if (aw3d30Areas.any { it.contains(p) }) AW3D30 else MOI }
    }
}
