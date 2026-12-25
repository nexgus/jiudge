package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.core.places.PlaceKind

/** 一個山頭. [at] 高於地表, 避免標示被所在的地形遮住. */
internal class Peak(
    val label: String,
    val elevationM: Int,
    val at: Vec3,
) {
    companion object {
        private const val LIFT_M = 8.0

        /** [places] 中有海拔且位於網面範圍內的山頭. */
        fun of(
            places: List<Place>,
            plane: LocalPlane,
            grid: TerrainGrid,
        ): List<Peak> =
            places.mapNotNull { place ->
                val elevation = place.elevationM
                if (place.kind != PlaceKind.SUMMIT.code || elevation == null) return@mapNotNull null
                val x = plane.x(place.at.longitude)
                val z = plane.z(place.at.latitude)
                val column = (x - grid.originX) / grid.stepX
                val row = (z - grid.originZ) / grid.stepZ
                if (column < 0 || row < 0 || column > grid.columns - 1 || row > grid.rows - 1) return@mapNotNull null
                Peak("${place.name} $elevation", elevation, Vec3(x, grid.height(x, z) * HEIGHT_SCALE + LIFT_M, z))
            }
    }
}

/** 一格中顯示的一個山頭. */
internal class ShownPeak(
    val peak: Peak,
    val at: ScreenPoint,
    val textSize: Int,
    val alpha: Double,
)

/**
 * 選出每一格標示的山頭, 並使出現與消失漸變 (PIS §5.12.4). 須依格的順序呼叫.
 *
 * @param distance 推進段的鏡頭距離.
 * @param textWidth 指定的文字與字高的寬度.
 */
internal class PeakLabels(
    private val peaks: List<Peak>,
    private val terrain: TerrainGrid,
    private val distance: Double,
    private val textWidth: (String, Int) -> Float,
) {
    private class Candidate(
        val index: Int,
        val at: ScreenPoint,
        val priority: Double,
    )

    /** 各山頭漸變的格數, 0 為不顯示, [FADE_FRAMES] 為完全顯示. */
    private val levels = IntArray(peaks.size)
    private val widths = HashMap<Pair<Int, Int>, Float>()

    /** 依第一格的視角使漸變完成, 影片開頭因此不出現漸變. */
    fun settle(
        camera: Camera,
        avoided: List<Area>,
    ) = repeat(FADE_FRAMES) { next(camera, avoided) }

    /** [avoided] 為不可遮住的範圍. */
    fun next(
        camera: Camera,
        avoided: List<Area>,
    ): List<ShownPeak> {
        val candidates =
            peaks.indices
                .mapNotNull { i ->
                    val at = camera.project(peaks[i].at)
                    val isInView =
                        at.depth > MIN_DEPTH_M && at.depth < FAR_DISTANCES * distance + FAR_EXTRA_M && at.x in SHOWN_X && at.y in SHOWN_Y
                    if (!isInView) return@mapNotNull null
                    val kept = if (levels[i] > 0) KEPT_BONUS else 0.0
                    Candidate(i, at, peaks[i].elevationM / 100.0 - NEARNESS * at.depth / distance + kept)
                }.sortedByDescending { it.priority }
        val shown = placed(candidates, camera, avoided)
        for (i in levels.indices) levels[i] = (levels[i] + if (i in shown) 1 else -1).coerceIn(0, FADE_FRAMES)
        return candidates.filter { levels[it.index] > 0 }.map {
            ShownPeak(peaks[it.index], it.at, textSize(it.at.depth), levels[it.index].toDouble() / FADE_FRAMES)
        }
    }

    private fun placed(
        candidates: List<Candidate>,
        camera: Camera,
        avoided: List<Area>,
    ): Set<Int> {
        val taken = avoided.toMutableList()
        val shown = HashSet<Int>()
        for (candidate in candidates) {
            if (shown.size == MAX_SHOWN) break
            val size = textSize(candidate.at.depth)
            val width = widths.getOrPut(candidate.index to size) { textWidth(peaks[candidate.index].label, size) }
            val half = width / 2 + 14.0
            val box = candidate.at.run { Area(x - half, y - size - 44, x + half, y + 10) }
            if (box.left < SCREEN_MARGIN || box.right > VideoFrame.WIDTH - SCREEN_MARGIN || taken.any(box::intersects)) continue
            if (isHidden(peaks[candidate.index].at, camera.eye)) continue
            taken += box
            shown += candidate.index
        }
        return shown
    }

    private fun textSize(depth: Double): Int =
        when {
            depth < 2 * distance -> 34
            depth < 3.7 * distance -> 29
            else -> 25
        }

    private fun isHidden(
        at: Vec3,
        eye: Vec3,
    ): Boolean {
        val from = at.copy(y = at.y + SIGHT_LIFT_M)
        return (1 until SIGHT_STEPS).any { i ->
            val p = lerp(from, eye, i.toDouble() / SIGHT_STEPS)
            terrain.height(p.x, p.z) * HEIGHT_SCALE > p.y
        }
    }

    private companion object {
        const val MAX_SHOWN = 7
        const val NEARNESS = 1.6
        const val KEPT_BONUS = 2.0
        const val MIN_DEPTH_M = 150.0
        const val FAR_DISTANCES = 6.4
        const val FAR_EXTRA_M = 3_000.0

        // 山頭的位置的範圍. 下緣之下為片尾的卡片與推進段的資訊方塊.
        val SHOWN_X = 40.0..1040.0
        val SHOWN_Y = 110.0..1600.0
        const val SCREEN_MARGIN = 12.0
        const val SIGHT_LIFT_M = 12.0
        const val SIGHT_STEPS = 40

        /** 以 1/3 秒漸變. */
        const val FADE_FRAMES = 10
    }
}
