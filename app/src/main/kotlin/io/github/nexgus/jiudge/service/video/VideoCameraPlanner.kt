package io.github.nexgus.jiudge.service.video

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** 一部影片每一格的視角 (PIS §5.12.2). */
internal class VideoCameras(
    val intro: Camera,
    val outro: Camera,
    /** 推進段每一格的視角. */
    private val chase: List<Camera>,
) {
    fun at(moment: Moment): Camera {
        val camera = chase[roundUp(moment.advanced * VideoFrame.FPS).toInt().coerceAtMost(chase.lastIndex)]
        return when (moment.phase) {
            VideoPhase.INTRO -> intro
            VideoPhase.OUTRO -> smoothStep(moment.elapsed / OUTRO_TURN_S).let { mix(camera, outro, it, it) }
            VideoPhase.ADVANCE ->
                if (moment.advanced < INTRO_TURN_S) {
                    mix(intro, camera, smoothStep(moment.advanced / INTRO_TURN_S), smoothStep(moment.advanced / INTRO_TARGET_S))
                } else {
                    camera
                }
        }
    }

    companion object {
        /** 片頭的視角轉為推進的視角的秒數. */
        const val INTRO_TURN_S = 1.8

        /** 注視點由片頭移到推進的秒數. 較短, 使位置不離開畫面. */
        private const val INTRO_TARGET_S = 1.1
        private const val OUTRO_TURN_S = 1.2

        /** 以方位, 俯角與距離內插, 使鏡頭不越過注視點的正上方而突然翻轉. [targetT] 為注視點的比例. */
        private fun mix(
            a: Camera,
            b: Camera,
            t: Double,
            targetT: Double,
        ): Camera {
            val from = a.eye - a.target
            val to = b.eye - b.target
            val turn = shortestTurn(atan2(to.x, to.z) - atan2(from.x, from.z))
            val azimuth = atan2(from.x, from.z) + turn * t
            val pitch = lerp(asin(from.y / from.length), asin(to.y / to.length), t)
            val distance = exp(lerp(ln(from.length), ln(to.length), t))
            val target = lerp(a.target, b.target, targetT)
            val offset = Vec3(cos(pitch) * sin(azimuth), sin(pitch), cos(pitch) * cos(azimuth))
            return Camera(target + offset * distance, target)
        }
    }
}

/** 差距為 [angle] 的兩個方位之間較短的轉動, 介於正負半圈之間. */
private fun shortestTurn(angle: Double): Double = angle - 2 * PI * roundUp(angle / (2 * PI))

/**
 * 在繪製之前決定每一格的視角 (PIS §5.12.2). 方位為鏡頭朝向的水平方向, 自正北順時針計算, 單位為弧度.
 *
 * @param distance 推進段的鏡頭距離.
 * @param advanceS 推進段的秒數.
 */
internal class VideoCameraPlanner(
    private val route: VideoRoute,
    private val terrain: TerrainGrid,
    private val distance: Double,
    private val advanceS: Double,
) {
    /** 推進段每一格的位置. */
    private val path: List<Vec3> = (advanceS * VideoFrame.FPS).toInt().let { n -> List(n + 1) { route.positionAt(it.toDouble() / n) } }
    private val last = path.lastIndex

    /** 基準點, 即平滑後的位置. */
    private val base: List<Vec3>

    /** 行進方向, 相鄰兩格的差距不超過半圈. */
    private val heading: DoubleArray

    init {
        fun smooth(
            seconds: Double,
            axis: (Vec3) -> Double,
        ) = gaussianSmooth(DoubleArray(path.size) { axis(path[it]) }, seconds * VideoFrame.FPS)
        val x = smooth(POSITION_SMOOTHING_S) { it.x }
        val y = smooth(POSITION_SMOOTHING_S) { it.y }
        val z = smooth(POSITION_SMOOTHING_S) { it.z }
        base = List(path.size) { Vec3(x[it], y[it], z[it]) }
        val courseX = smooth(HEADING_SMOOTHING_S) { it.x }
        val courseZ = smooth(HEADING_SMOOTHING_S) { it.z }
        val raw =
            DoubleArray(path.size) {
                val from = maxOf(0, it - HEADING_REACH)
                val to = minOf(last, it + HEADING_REACH)
                atan2(courseX[to] - courseX[from], courseZ[from] - courseZ[to])
            }
        for (i in 1..last) raw[i] = raw[i - 1] + shortestTurn(raw[i] - raw[i - 1])
        heading = gaussianSmooth(raw, HEADING_SMOOTHING_S * VideoFrame.FPS)
    }

    /**
     * 決定全部的視角. 各步的代價在 [dispatcher] 上同時計算.
     *
     * @param introArea 片頭的錄製軌跡在畫面上的範圍.
     * @param outroArea 片尾的錄製軌跡在畫面上的範圍.
     */
    suspend fun plan(
        introArea: Area,
        outroArea: Area,
        dispatcher: CoroutineDispatcher,
    ): VideoCameras {
        val (azimuths, pitches) = smoothed(choose(costs(dispatcher)))
        val chase = List(path.size) { chaseCamera(it, azimuths[it], pitches[it]) }
        val joined = roundUp(VideoCameras.INTRO_TURN_S * VideoFrame.FPS).toInt().coerceAtMost(last)
        return VideoCameras(
            intro = overview(introArea, azimuths[joined]),
            outro = overview(outroArea, azimuths[last]),
            chase = chase,
        )
    }

    /** 第 [frame] 格以方位 [azimuth] 與俯角 [pitch] 觀看的鏡頭. 往行進方向偏移, 使位置的前方留有較多的畫面. */
    private fun chaseCamera(
        frame: Int,
        azimuth: Double,
        pitch: Double,
    ): Camera {
        val between = heading[frame] - azimuth
        val aside = sin(between) * SIDE_SHIFT * distance
        val ahead = cos(between) * AHEAD_SHIFT * distance
        val at = base[frame]
        val s = sin(azimuth)
        val c = cos(azimuth)
        val shifted = Vec3(at.x + c * aside, at.y, at.z + s * aside)
        val back = distance * cos(pitch)
        return Camera(
            eye = Vec3(shifted.x - s * back, shifted.y + distance * sin(pitch), shifted.z + c * back),
            target = Vec3(shifted.x + s * ahead, shifted.y, shifted.z - c * ahead),
        )
    }

    /** 每一步各候選的代價 (PIS 表 5-5), 不含轉動. */
    private suspend fun costs(dispatcher: CoroutineDispatcher): Array<FloatArray> {
        val steps = ceil(last / STEP_FRAMES.toDouble()).toInt() + 1
        val descent = descent()
        val normals = List(path.size) { slopeNormal(path[it]) }
        return coroutineScope {
            (0 until steps)
                .chunked(STEPS_PER_JOB)
                .map { chunk ->
                    async(dispatcher) {
                        chunk.map { step ->
                            ensureActive()
                            stepCosts(minOf(last, step * STEP_FRAMES), descent, normals)
                        }
                    }
                }.awaitAll()
                .flatten()
                .toTypedArray()
        }
    }

    /** 各格前方 1 秒的下坡程度, 0 為平路或上坡, 1 為坡度達 [FULL_DESCENT] 的下坡. */
    private fun descent(): DoubleArray {
        val raw =
            DoubleArray(path.size) {
                val from = path[it]
                val to = path[minOf(last, it + VideoFrame.FPS)]
                val run = hypot(to.x - from.x, to.z - from.z)
                if (run < 1) 0.0 else ((from.y - to.y) / HEIGHT_SCALE / run / FULL_DESCENT).coerceIn(0.0, 1.0)
            }
        return gaussianSmooth(raw, DESCENT_SMOOTHING_S * VideoFrame.FPS)
    }

    /** [p] 處坡面的單位法向量, 以東西與南北兩側的高差計算. */
    fun slopeNormal(p: Vec3): Vec3 {
        fun height(
            dx: Double,
            dz: Double,
        ) = terrain.height(p.x + dx, p.z + dz) * HEIGHT_SCALE
        return Vec3(
            -(height(SLOPE_REACH_M, 0.0) - height(-SLOPE_REACH_M, 0.0)) / (2 * SLOPE_REACH_M),
            1.0,
            -(height(0.0, SLOPE_REACH_M) - height(0.0, -SLOPE_REACH_M)) / (2 * SLOPE_REACH_M),
        ).normalized()
    }

    private fun stepCosts(
        frame: Int,
        descent: DoubleArray,
        normals: List<Vec3>,
    ): FloatArray {
        val costs = FloatArray(CANDIDATES)
        for (level in PITCHES.indices) {
            val steep = PITCH_COST * (level + 0.3 * level * level)
            for (k in 0 until AZIMUTHS) {
                val azimuth = k * 2 * PI / AZIMUTHS
                val view = View(chaseCamera(frame, azimuth, PITCHES[level]))
                val behind = FOLLOW_COST * (1 - DESCENT_FREEDOM * descent[frame]) * (1 - cos(azimuth - heading[frame]))
                val cost = behind + steep + unseenCost(view, frame) + squeezeCost(view, frame) + facingCost(view, frame, normals)
                costs[level * AZIMUTHS + k] = cost.toFloat()
            }
        }
        return costs
    }

    /** 鏡頭的位置與方向, 展開為數值以縮短計算時間. */
    private class View(
        camera: Camera,
    ) {
        private val ex = camera.eye.x
        private val ey = camera.eye.y
        private val ez = camera.eye.z
        private val fx = camera.forward.x
        private val fy = camera.forward.y
        private val fz = camera.forward.z
        private val rx = camera.right.x
        private val rz = camera.right.z
        private val ux = camera.up.x
        private val uy = camera.up.y
        private val uz = camera.up.z

        fun depth(p: Vec3): Double = (p.x - ex) * fx + (p.y - ey) * fy + (p.z - ez) * fz

        /** 在鏡頭右方的距離. */
        fun across(p: Vec3): Double = (p.x - ex) * rx + (p.z - ez) * rz

        /** 在鏡頭上方的距離. */
        fun above(p: Vec3): Double = (p.x - ex) * ux + (p.y - ey) * uy + (p.z - ez) * uz

        /** [p] 是否在留有餘裕的畫面內, 且到鏡頭的視線不低於地形. */
        fun sees(
            p: Vec3,
            terrain: TerrainGrid,
        ): Boolean {
            val depth = depth(p)
            if (depth <= 0) return false
            if (abs(across(p) / depth * Camera.SCALE_X) > VISIBLE_SIDE) return false
            val height = above(p) / depth * Camera.SCALE_Y
            if (height > VISIBLE_TOP || height < VISIBLE_BOTTOM) return false
            for (t in SIGHT_STEPS) {
                val ground = terrain.coarseHeight(p.x + (ex - p.x) * t, p.z + (ez - p.z) * t) * HEIGHT_SCALE
                if (ground > p.y + (ey - p.y) * t) return false
            }
            return true
        }

        /** [p] 處單位法向量為 [normal] 的坡面與視線的內積. 1 為正對鏡頭, 0 為側對. */
        fun facing(
            p: Vec3,
            normal: Vec3,
        ): Double {
            val x = ex - p.x
            val y = ey - p.y
            val z = ez - p.z
            return (normal.x * x + normal.y * y + normal.z * z) / sqrt(x * x + y * y + z * z)
        }
    }

    /** 看不到位置或前方的路線 (PIS 表 5-6). */
    private fun unseenCost(
        view: View,
        frame: Int,
    ): Double {
        var cost = 0.0
        for (i in LOOK_FRAMES.indices) {
            val at = frame + LOOK_FRAMES[i]
            if (at in 0..last && !view.sees(path[at], terrain)) cost += LOOK_COSTS[i]
        }
        return cost
    }

    /** 前方的路線在畫面上的長度小於正對它觀看時應有的長度. */
    private fun squeezeCost(
        view: View,
        frame: Int,
    ): Double {
        var shown = 0.0
        var full = 0.0
        var previousX = 0.0
        var previousY = 0.0
        var previousDepth = 0.0
        for (at in frame..minOf(last, frame + SQUEEZE_REACH) step SQUEEZE_STEP) {
            val p = path[at]
            val depth = maxOf(1.0, view.depth(p))
            val x = view.across(p) / depth
            val y = view.above(p) / depth
            if (at > frame) {
                shown += hypot(x - previousX, y - previousY)
                full += (p - path[at - SQUEEZE_STEP]).length / ((depth + previousDepth) / 2)
            }
            previousX = x
            previousY = y
            previousDepth = depth
        }
        return if (full > 0) SQUEEZE_COST * maxOf(0.0, SQUEEZE_LIMIT - shown / full) / SQUEEZE_LIMIT else 0.0
    }

    /** 前方的坡面側對鏡頭. */
    private fun facingCost(
        view: View,
        frame: Int,
        normals: List<Vec3>,
    ): Double {
        var sum = 0.0
        var count = 0
        for (at in frame..minOf(last, frame + FACING_REACH) step FACING_STEP) {
            sum += maxOf(0.0, FACING_LIMIT - view.facing(path[at], normals[at]))
            count++
        }
        return FACING_COST * sum / count / FACING_LIMIT
    }

    /** 以動態規劃選出代價總和最小的候選, 每步一個. */
    private fun choose(costs: Array<FloatArray>): IntArray {
        var best = costs.first().copyOf()
        val from = Array(costs.size) { ShortArray(if (it == 0) 0 else CANDIDATES) }
        for (step in 1 until costs.size) {
            val next = FloatArray(CANDIDATES)
            for (level in PITCHES.indices) {
                for (k in 0 until AZIMUTHS) {
                    var least = Double.POSITIVE_INFINITY
                    var source = 0
                    for (tilt in -MAX_TILT..MAX_TILT) {
                        if (level + tilt !in PITCHES.indices) continue
                        for (turn in -MAX_TURN..MAX_TURN) {
                            val candidate = (level + tilt) * AZIMUTHS + (k + turn + AZIMUTHS) % AZIMUTHS
                            val cost = best[candidate] + TURN_COST * turn * turn + TILT_COST * tilt * tilt
                            if (cost < least) {
                                least = cost
                                source = candidate
                            }
                        }
                    }
                    val i = level * AZIMUTHS + k
                    next[i] = (least + costs[step][i]).toFloat()
                    from[step][i] = source.toShort()
                }
            }
            best = next
        }
        val chosen = IntArray(costs.size)
        chosen[costs.lastIndex] = best.indices.minBy { best[it] }
        for (step in costs.lastIndex downTo 1) chosen[step - 1] = from[step][chosen[step]].toInt()
        return chosen
    }

    /** 各步的候選展開為每一格的方位與俯角. */
    private fun smoothed(chosen: IntArray): Pair<DoubleArray, DoubleArray> {
        val azimuths = DoubleArray(chosen.size) { (chosen[it] % AZIMUTHS) * 2 * PI / AZIMUTHS }
        for (i in 1 until azimuths.size) azimuths[i] = azimuths[i - 1] + shortestTurn(azimuths[i] - azimuths[i - 1])
        val pitches = DoubleArray(chosen.size) { PITCHES[chosen[it] / AZIMUTHS] }

        fun spread(values: DoubleArray): DoubleArray {
            val perFrame =
                DoubleArray(path.size) {
                    val step = minOf(values.size - 2, it / STEP_FRAMES)
                    lerp(values[step], values[step + 1], it.toDouble() / STEP_FRAMES - step)
                }
            return gaussianSmooth(perFrame, TURN_SMOOTHING_S * VideoFrame.FPS)
        }
        return spread(azimuths) to spread(pitches)
    }

    /** 片頭與片尾的視角. [neighbor] 為相接的推進段的方位. */
    private fun overview(
        area: Area,
        neighbor: Double,
    ): Camera {
        val samples = route.points.indices step ceil(route.points.size / OVERVIEW_SAMPLES).toInt()
        return (0 until OVERVIEW_AZIMUTHS)
            .map { it * 2 * PI / OVERVIEW_AZIMUTHS }
            .map { azimuth ->
                val camera = fit(area, azimuth)
                val hidden = samples.count { terrain.hides(camera.eye, route.points[it], OVERVIEW_LIFT_M) }.toDouble() / samples.count()
                val turn = (1 - cos(azimuth - neighbor)) / 2
                val north = (1 - cos(azimuth)) / 2
                camera to camera.distance * (1 + 1.5 * hidden) * (1 + turn) * (1 + 0.15 * north)
            }.minBy { it.second }
            .first
    }

    /** 朝向 [azimuth], 使整條錄製軌跡落在 [area] 內的鏡頭. */
    private fun fit(
        area: Area,
        azimuth: Double,
    ): Camera {
        val stride = ceil(route.points.size / FIT_SAMPLES).toInt()
        val points = route.points.filterIndexed { i, _ -> i % stride == 0 || i == route.points.lastIndex }

        fun middle(axis: (Vec3) -> Double) = (points.minOf(axis) + points.maxOf(axis)) / 2
        val direction = Vec3(-sin(azimuth) * cos(OVERVIEW_PITCH), sin(OVERVIEW_PITCH), cos(azimuth) * cos(OVERVIEW_PITCH))
        var target = Vec3(middle { it.x }, middle { it.y }, middle { it.z })
        var away = FIT_START_M
        repeat(FIT_ROUNDS) {
            val camera = Camera(target + direction * away, target)
            var left = Double.POSITIVE_INFINITY
            var right = Double.NEGATIVE_INFINITY
            var top = Double.POSITIVE_INFINITY
            var bottom = Double.NEGATIVE_INFINITY
            for (p in points) {
                val shown = camera.project(p)
                left = minOf(left, shown.x)
                right = maxOf(right, shown.x)
                top = minOf(top, shown.y)
                bottom = maxOf(bottom, shown.y)
            }
            val scale = away * Camera.METERS_PER_PIXEL * FIT_SHIFT
            val dx = (left + right - area.left - area.right) / 2 * scale
            val dy = (top + bottom - area.top - area.bottom) / 2 * scale
            target = target + camera.right * dx - camera.up * dy
            val fill = maxOf((right - left) / area.width, (bottom - top) / area.height)
            away = maxOf(MIN_DISTANCE_M, away * (1 + (fill - 1) * FIT_ZOOM))
        }
        return Camera(target + direction * away, target)
    }

    private companion object {
        const val HEADING_SMOOTHING_S = 1.0

        /** 行進方向取前後各 0.5 秒的連線. */
        const val HEADING_REACH = 15
        const val SIDE_SHIFT = 0.07
        const val AHEAD_SHIFT = 0.146

        const val STEP_FRAMES = 6
        const val STEPS_PER_JOB = 8
        const val AZIMUTHS = 72
        val PITCHES = doubleArrayOf(34.6, 42.0, 50.0, 58.0, 66.0, 74.0).map { it * PI / 180 }.toDoubleArray()
        val CANDIDATES = AZIMUTHS * PITCHES.size
        const val TURN_SMOOTHING_S = 0.35

        const val FOLLOW_COST = 1.5
        const val DESCENT_FREEDOM = 0.7
        const val DESCENT_SMOOTHING_S = 0.5
        const val FULL_DESCENT = 0.25
        const val PITCH_COST = 0.6

        const val TURN_COST = 0.12
        const val TILT_COST = 0.15
        const val MAX_TURN = 2
        const val MAX_TILT = 1

        const val SQUEEZE_COST = 8.0
        const val SQUEEZE_LIMIT = 0.7
        const val SQUEEZE_REACH = 45
        const val SQUEEZE_STEP = 5

        const val FACING_COST = 20.0
        const val FACING_LIMIT = 0.7
        const val FACING_REACH = 60
        const val FACING_STEP = 10
        const val SLOPE_REACH_M = 45.0

        // 可見的取樣點 (相對於該步的格數) 與看不到時的代價 (PIS 表 5-6).
        val LOOK_FRAMES = intArrayOf(-4, -2, 0, 2, 4, 7, 9, 11, 14, 16, 19, 21, 23, 26, 28, 31, 33, 36, 41, 47, 53, 60)
        val LOOK_COSTS =
            LOOK_FRAMES
                .map {
                    when (it) {
                        -4, 36 -> 3.0
                        -2 -> 5.0
                        0 -> 6.0
                        41 -> 2.0
                        47 -> 1.5
                        53, 60 -> 1.0
                        else -> 4.0
                    }
                }.toDoubleArray()

        // 距左右兩邊 5%, 上緣 3.5%, 下緣 18%, 換算為 -1 至 1 的畫面座標.
        const val VISIBLE_SIDE = 0.9
        const val VISIBLE_TOP = 0.93
        const val VISIBLE_BOTTOM = -0.64

        /** 視線的檢查點, 接近路線的一端較密. */
        val SIGHT_STEPS = DoubleArray(35) { ((it + 1) / 36.0).pow(1.5) }

        const val OVERVIEW_PITCH = 48 * PI / 180
        const val OVERVIEW_AZIMUTHS = 24
        const val OVERVIEW_SAMPLES = 80.0

        /** 檢查片頭與片尾的軌跡是否被遮住時, 高於路線的距離. */
        const val OVERVIEW_LIFT_M = 8.0

        const val FIT_START_M = 5_000.0
        const val FIT_ROUNDS = 40
        const val FIT_SAMPLES = 600.0
        const val FIT_SHIFT = 0.8
        const val FIT_ZOOM = 0.7
    }
}
