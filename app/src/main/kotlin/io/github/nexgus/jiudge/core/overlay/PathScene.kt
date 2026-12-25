package io.github.nexgus.jiudge.core.overlay

import io.github.nexgus.jiudge.core.elevation.SlopeProfile
import io.github.nexgus.jiudge.core.map.MapProjection
import org.mapsforge.core.model.LatLong
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow

/** 路線總寬的一半, dp. */
internal const val HALF_WIDTH_DP = LINE_WIDTH_DP / 2

/** 第一個方向箭頭在 [ARROW_SPACING_DP] 的一半處. */
private const val ARROW_SPACING_DP = 64.0

/** 距線的兩端此距離以內不畫箭頭. 兩個箭頭的中心亦不小於此距離. dp. */
private const val ARROW_CLEARANCE_DP = 14.0

/** 箭頭的方向取前後各此距離的兩點. */
private const val ARROW_REACH_DP = 3.0

/** 沿線的距離大於直線距離的此倍數, 才是折返. */
private const val MIN_DETOUR = 3

/**
 * 取得一個不相連的部分的坡度. [previous] 為同一部分先前的結果, 供只續算新增的部分. 該部分的前段可能已經改變.
 */
fun interface SlopeSource {
    fun profile(
        part: List<LatLong>,
        previous: SlopeProfile?,
    ): SlopeProfile
}

/**
 * 沿線的一個方向箭頭.
 *
 * @property x 位置, 單位同 [PathShape.x].
 * @property directionX 行進方向的單位向量.
 * @property nearby 此處的其他次經過. 第 n 次為第 n 個位元.
 */
internal class ArrowSpot(
    val x: Double,
    val y: Double,
    val directionX: Double,
    val directionY: Double,
    val pass: Int,
    val nearby: Long,
)

/**
 * 疊圖中的一條路線.
 *
 * @property runs 依次數分成的各段, 由下而上排列.
 * @property slopes 地圖上的坡度分段. 尚未計算完成時為空.
 * @property arrows 可以畫的方向箭頭, 尚未考慮與標記的重疊.
 * @property isMuted 以 40% 不透明畫出.
 */
internal class SceneItem(
    val path: PaintedPath,
    val shape: PathShape,
    val runs: List<PassRun>,
    val slopes: List<SlopeRun>,
    val arrows: List<ArrowSpot>,
    val isMuted: Boolean,
) {
    val line: PathLine get() = shape.line
}

/**
 * 在某一縮放下畫出全部路線所需的幾何. 建立後不再改變, 平移與旋轉地圖時沿用. 由下而上排列.
 *
 * @property worldDp 建立時全世界的寬度, dp.
 */
class PathScene internal constructor(
    internal val items: List<SceneItem>,
    internal val worldDp: Double,
) {
    companion object {
        /**
         * 計算 [paths] 在 [projection] 的縮放下的幾何. [density] 為每 dp 的像素數, [slopes] 為 null 時不計算坡度.
         * 計算量與路線的長度成正比, 不可在主執行緒呼叫.
         */
        fun of(
            paths: List<PaintedPath>,
            projection: MapProjection,
            density: Float,
            slopes: SlopeSource? = null,
        ): PathScene {
            val builder = SceneBuilder()
            val sampling = samplingOf(projection, density)
            val scene = builder.update(paths, sampling)
            return if (slopes == null) scene else builder.withSlopes(slopes)
        }
    }
}

/** 地圖在 [projection] 的縮放下全世界的寬度, 像素. */
internal fun worldPixels(projection: MapProjection): Double = projection.tileSize * 2.0.pow(projection.camera.zoom)

internal fun samplingOf(
    projection: MapProjection,
    density: Float,
): Sampling = Sampling.onScreen(worldPixels(projection) / density, projection.metersPerPixel * density)

/** 是否以 40% 不透明畫出 (PIS §5.9, UX §5.1). */
internal fun isMuted(
    path: PaintedPath,
    all: List<PaintedPath>,
): Boolean =
    when {
        all.any { it.kind.isBeingPlaced } -> !path.kind.isBeingPlaced
        all.any { it.isSelected } -> path.kind.isOpened && !path.isSelected
        else -> false
    }

/** 由下而上的順序 (UX §5.7). */
internal fun stacked(paths: List<PaintedPath>): List<PaintedPath> = paths.sortedWith(compareBy({ it.isSelected }, { it.kind.level }))

/**
 * 建立 [PathScene], 並保留各路線的計算結果, 使未改變的路線不重新計算, 錄製中的軌跡只續算新增的部分.
 *
 * 不可由多個執行緒同時使用.
 */
internal class SceneBuilder {
    private var tracers = emptyList<Tracer>()
    private var paths = emptyList<PaintedPath>()

    /** 最近一次 [update] 加入了先前沒有的路線, 其坡度尚未計算. */
    var hasNewPath = false
        private set

    /** 含尚無任何點的編輯與量測, 其他路線依它變淡. */
    private var given = emptyList<PaintedPath>()

    /** 坡度沿用 [withSlopes] 先前的結果. 路線的點改變時, 該路線的坡度於再次呼叫 [withSlopes] 之前為空. */
    fun update(
        paths: List<PaintedPath>,
        sampling: Sampling,
    ): PathScene {
        val ordered = stacked(paths.filter { path -> path.parts.any { it.isNotEmpty() } })
        val unused = tracers.toMutableList()
        this.paths = ordered
        given = paths
        hasNewPath = false
        tracers =
            ordered.map { path ->
                val line = path.parts.filter { it.isNotEmpty() }
                val known = unused.maxByOrNull { it.commonPoints(line) }?.takeIf { it.commonPoints(line) > 0 }
                if (known == null) hasNewPath = true
                val tracer = known ?: Tracer()
                unused -= tracer
                tracer.also { it.trace(line, sampling) }
            }
        return scene(sampling.worldSize)
    }

    /** 計算坡度後的結果. [update] 之後才可呼叫. */
    fun withSlopes(source: SlopeSource): PathScene {
        tracers.forEach { it.sampleSlopes(source) }
        return scene(
            tracers
                .firstOrNull()
                ?.shape
                ?.sampling
                ?.worldSize ?: 0.0,
        )
    }

    /** 高程資料更換後, 先前的坡度不再適用. */
    fun forgetSlopes() = tracers.forEach { it.forgetSlopes() }

    private fun scene(worldDp: Double): PathScene {
        val arrows = placeArrows()
        val items =
            paths.mapIndexed { i, path ->
                val tracer = tracers[i]
                val top = tracer.topPass(path)
                SceneItem(
                    path = path,
                    shape = tracer.shape,
                    runs = tracer.runs.sortedBy { passRank(it.pass, top) },
                    slopes = tracer.slopes,
                    arrows = arrows[i],
                    isMuted = isMuted(path, given),
                )
            }
        return PathScene(items, worldDp)
    }

    /** 各路線可以畫的箭頭. 被上層蓋住者, 以及與已放置的箭頭太近者不畫. */
    private fun placeArrows(): List<List<ArrowSpot>> {
        val placed = HashMap<Pair<Long, Long>, MutableList<ArrowSpot>>()
        val result = MutableList(paths.size) { emptyList<ArrowSpot>() }
        for (i in paths.indices.reversed()) {
            val top = tracers[i].topPass(paths[i])
            val above = tracers.subList(i + 1, tracers.size)
            val spots = tracers[i].arrows
            // 折返處留下的箭頭須與在上的方向一致.
            result[i] =
                (if (top != 1 && tracers[i].passCount > 1) spots.asReversed() else spots).filter { spot ->
                    !isCovered(spot, top) &&
                        above.none { it.isWithin(spot.x, spot.y, HALF_WIDTH_DP) } &&
                        placed.addIfClear(spot)
                }
        }
        return result
    }

    private fun isCovered(
        spot: ArrowSpot,
        topPass: Int,
    ): Boolean {
        val own = passRank(spot.pass, topPass)
        return (1 until Long.SIZE_BITS).any { spot.nearby and (1L shl it) != 0L && passRank(it, topPass) > own }
    }

    private fun HashMap<Pair<Long, Long>, MutableList<ArrowSpot>>.addIfClear(spot: ArrowSpot): Boolean {
        val cellX = floor(spot.x / ARROW_CLEARANCE_DP).toLong()
        val cellY = floor(spot.y / ARROW_CLEARANCE_DP).toLong()
        for (dx in -1L..1L) {
            for (dy in -1L..1L) {
                val near = this[cellX + dx to cellY + dy] ?: continue
                if (near.any { hypot(it.x - spot.x, it.y - spot.y) < ARROW_CLEARANCE_DP }) return false
            }
        }
        getOrPut(cellX to cellY) { mutableListOf() } += spot
        return true
    }
}

/** 一條路線的計算結果與續算所需的資料. */
private class Tracer {
    private var line: PathLine? = null
    private var traced: PathShape? = null
    private val index = PassIndex()
    private var parts = emptyList<List<LatLong>>()
    private var sampled = emptyList<Pair<List<LatLong>, SlopeProfile>>()

    val shape: PathShape get() = checkNotNull(traced)
    var runs = emptyList<PassRun>()
        private set
    var slopes = emptyList<SlopeRun>()
        private set
    var arrows = emptyList<ArrowSpot>()
        private set

    val passCount: Int get() = runs.maxOf { it.pass }

    /** 縮小地圖後重複經過的次數可能減少. 為 0 時以後經過者在上. */
    fun topPass(path: PaintedPath): Int = minOf(path.topPass, passCount)

    fun commonPoints(parts: List<List<LatLong>>): Int = line?.commonPoints(parts) ?: 0

    fun trace(
        parts: List<List<LatLong>>,
        sampling: Sampling,
    ) {
        val old = traced
        val oldLine = line
        val isSameScale = old != null && old.sampling.worldSize == sampling.worldSize
        val isSameLine = oldLine != null && oldLine.isSame(parts)
        if (isSameScale && isSameLine) return
        val newLine = if (isSameLine) checkNotNull(oldLine) else PathLine.of(parts, oldLine)
        // 每像素的地面距離隨畫面中央的緯度略微改變, 縮放相同時沿用原本的條件, 使先前的結果可以續用.
        val shape = if (isSameScale) PathShape.of(newLine, checkNotNull(old).sampling, old) else PathShape.of(newLine, sampling)
        runs = index.update(shape, if (isSameScale) PathShape.keptSamples(shape, checkNotNull(old)) else 0)
        line = newLine
        traced = shape
        this.parts = parts
        arrows = arrowsOf(shape)
        slopes = if (isSameLine && slopes.isNotEmpty()) slopesOf(shape) else emptyList()
    }

    fun sampleSlopes(source: SlopeSource) {
        if (slopes.isNotEmpty()) return
        sampled =
            parts.mapIndexed { i, part ->
                val known = sampled.getOrNull(i)
                if (known?.first == part) known else part to source.profile(part, known?.second)
            }
        slopes = slopesOf(shape)
    }

    fun forgetSlopes() {
        sampled = emptyList()
        slopes = emptyList()
    }

    fun isWithin(
        x: Double,
        y: Double,
        limit: Double,
    ): Boolean = shape.isWithin(x, y, limit)

    private fun slopesOf(shape: PathShape): List<SlopeRun> =
        sampled.flatMapIndexed { part, (_, profile) -> mergeShortRuns(slopeRunsOf(shape, part, profile)) }

    private fun arrowsOf(shape: PathShape): List<ArrowSpot> {
        val isRepeated = runs.any { it.pass > 1 }
        val from = DoubleArray(2)
        val to = DoubleArray(2)
        val at = DoubleArray(2)
        return runs.groupBy { it.part }.flatMap { (part, partRuns) ->
            val start = shape.startOf(part)
            val length = shape.endOf(part) - start
            var run = 0
            generateSequence(ARROW_SPACING_DP / 2) { it + ARROW_SPACING_DP }
                .takeWhile { it <= length - ARROW_CLEARANCE_DP }
                .map { distance ->
                    val s = start + distance
                    while (run < partRuns.lastIndex && partRuns[run].to <= s) run++
                    shape.positionAt(part, s - ARROW_REACH_DP, from)
                    shape.positionAt(part, s + ARROW_REACH_DP, to)
                    shape.positionAt(part, s, at)
                    val reach = hypot(to[0] - from[0], to[1] - from[1])
                    ArrowSpot(
                        x = at[0],
                        y = at[1],
                        directionX = if (reach > 0) (to[0] - from[0]) / reach else 0.0,
                        directionY = if (reach > 0) (to[1] - from[1]) / reach else 0.0,
                        pass = partRuns[run].pass,
                        nearby = if (isRepeated) otherPasses(shape, at[0], at[1], s) else 0L,
                    )
                }.toList()
        }
    }

    /** 沿線 [at] 處, 即 ([x], [y]), 在判定距離以內的其他次經過. 沿線的距離遠大於直線距離者為折返後的另一次經過, 不是相連的下一段. */
    private fun otherPasses(
        shape: PathShape,
        x: Double,
        y: Double,
        at: Double,
    ): Long {
        val reach = shape.sampling.reach
        var result = 0L
        index.forNear(x, y) { j ->
            val gap = hypot(shape.x[j] - x, shape.y[j] - y)
            if (gap <= reach && abs(shape.length[j] - at) > maxOf(reach, MIN_DETOUR * gap)) {
                result = result or (1L shl minOf(passOf(j), Long.SIZE_BITS - 1))
            }
        }
        return result
    }

    private fun passOf(sample: Int): Int {
        val found = runs.binarySearch { it.first - sample }
        return runs[if (found >= 0) found else -found - 2].pass
    }
}
