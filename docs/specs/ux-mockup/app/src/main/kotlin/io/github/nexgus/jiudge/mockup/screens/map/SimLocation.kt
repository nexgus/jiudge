package io.github.nexgus.jiudge.mockup.screens.map

import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.state.FixSource
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.state.RecordingPhase
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * 模擬的現在位置.
 *
 * @param headingDeg 標記的方向 (方位角); null 為不顯示方向 (PES §4.2).
 * @param travelDeg 行進方向, 行進方向朝上的模式使用; 靜止且沒有方向感測器時為 null.
 * @param speedMps 速度 (公尺/秒).
 * @param accuracyM 水平精度 (公尺).
 */
internal data class SimFix(
    val at: MapPoint,
    val fix: FixSource,
    val headingDeg: Float?,
    val travelDeg: Float?,
    val speedMps: Double,
    val accuracyM: Float,
)

/**
 * 依全域狀態模擬緩慢移動的現在位置 (PES §4.2). 未錄製時在半屏山步道口附近緩慢徘徊 (低於每秒 0.5 m, 視為靜止);
 * 定位中位於本次錄製的起點附近; 錄製中由本次錄製的最後一點沿步道往無耳茶壺山以每秒 0.8 m 前進; 已暫停時停在最後一點.
 */
internal object SimLocation {
    private val trail = SampleData.liveTrail
    private val idleCenter = MapPoint(trail[0].x + 20, trail[0].y - 15)
    private val recordedEnd = SampleData.liveRecorded.last()

    fun at(
        s: MockState,
        tSec: Long,
    ): SimFix? {
        val fix = s.effectiveFix
        if (fix == FixSource.NONE) return null
        val t = if (fix == FixSource.STALE) 0L else tSec
        val compass = (200.0 + 25.0 * sin(t / 12.0)).toFloat()
        val acc =
            when {
                s.recording == RecordingPhase.LOCATING -> (s.locatingAccuracyM ?: 120).toFloat()
                fix == FixSource.NETWORK -> 45f
                else -> 6f
            }
        return when (s.recording) {
            RecordingPhase.RECORDING -> {
                val start = s.liveParts.lastOrNull()?.lastOrNull()?.p ?: recordedEnd
                val path = listOf(start) + SampleData.liveAhead
                val (p, dir) = along(path, t * 0.8)
                val moving = p != path.last()
                val heading = if (s.hasCompass) compass else if (moving) dir else null
                SimFix(p, fix, heading, if (moving) dir else heading, if (moving) 0.8 else 0.0, acc)
            }
            RecordingPhase.PAUSED, RecordingPhase.UNSAVED -> {
                val p = s.liveParts.lastOrNull()?.lastOrNull()?.p ?: recordedEnd
                SimFix(p, fix, if (s.hasCompass) compass else null, if (s.hasCompass) compass else null, 0.0, acc)
            }
            RecordingPhase.LOCATING -> {
                val p = MapPoint(trail[0].x + 4 * cos(t / 9.0), trail[0].y + 4 * sin(t / 9.0))
                SimFix(p, fix, if (s.hasCompass) compass else null, if (s.hasCompass) compass else null, 0.2, acc)
            }
            RecordingPhase.IDLE -> {
                val p = MapPoint(idleCenter.x + 6 * cos(t / 20.0), idleCenter.y + 6 * sin(t / 20.0))
                SimFix(p, fix, if (s.hasCompass) compass else null, if (s.hasCompass) compass else null, 0.3, acc)
            }
        }
    }

    /** 錄製寫入第一點之前的暫定起點 (PES 表 9-3): 精度最佳的一個定位, 位於起點旁. */
    fun provisionalStart(): MapPoint = MapPoint(trail[0].x - 18, trail[0].y + 14)

    /** 沿折線走 [dist] 公尺的位置與該處的方向. */
    private fun along(
        path: List<MapPoint>,
        dist: Double,
    ): Pair<MapPoint, Float> {
        var left = dist
        for (i in 1 until path.size) {
            val a = path[i - 1]
            val b = path[i]
            val len = a.distanceTo(b)
            val dir = ((Math.toDegrees(atan2(b.x - a.x, b.y - a.y)) + 360) % 360).toFloat()
            if (left <= len) {
                val f = if (len == 0.0) 0.0 else left / len
                return MapPoint(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f) to dir
            }
            left -= len
        }
        val a = path[path.size - 2]
        val b = path.last()
        return b to ((Math.toDegrees(atan2(b.x - a.x, b.y - a.y)) + 360) % 360).toFloat()
    }
}
