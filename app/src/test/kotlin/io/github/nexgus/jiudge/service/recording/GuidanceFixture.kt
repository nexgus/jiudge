package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.paths.TrackPoint
import org.mapsforge.core.model.LatLong
import kotlin.math.PI
import kotlin.math.cos

private const val LAT = 24.0
private const val LON = 121.0
private const val M_PER_DEG_LAT = 110_765.0
private val M_PER_DEG_LON = 111_412.9 * cos(LAT * PI / 180) - 93.5 * cos(3 * LAT * PI / 180)

/** 以原點往東 [x] m, 往北 [y] m 的位置. 在數公里內與實際距離相差不到千分之一. */
fun at(
    x: Double,
    y: Double = 0.0,
) = LatLong(LAT + y / M_PER_DEG_LAT, LON + x / M_PER_DEG_LON)

fun line(vararg xy: Pair<Int, Int>): List<LatLong> = xy.map { (x, y) -> at(x.toDouble(), y.toDouble()) }

fun fix(
    x: Double,
    y: Double = 0.0,
    timeMs: Long = 0,
) = at(x, y).let { LocationFix(it.latitude, it.longitude, timeMs, true, 5f, null, null, null, null) }

/** 依序經過 [xy], 每 [stepM] 一點的軌跡. */
fun track(
    vararg xy: Pair<Int, Int>,
    stepM: Double = 10.0,
): List<TrackPoint> {
    val points = mutableListOf(xy.first().first.toDouble() to xy.first().second.toDouble())
    for ((from, to) in xy.toList().zipWithNext()) {
        val dx = (to.first - from.first).toDouble()
        val dy = (to.second - from.second).toDouble()
        val steps = maxOf(1, (Math.hypot(dx, dy) / stepM).toInt())
        for (n in 1..steps) points += from.first + dx * n / steps to from.second + dy * n / steps
    }
    return points.map { (x, y) -> at(x, y).let { TrackPoint(it.latitude, it.longitude, 0) } }
}
