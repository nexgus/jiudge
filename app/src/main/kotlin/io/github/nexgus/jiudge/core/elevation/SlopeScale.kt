package io.github.nexgus.jiudge.core.elevation

/** 坡度的分級, 依行進方向 (PES 表 7-2). */
enum class SlopeClass { STEEP_UP, UP, GENTLE, DOWN, STEEP_DOWN }

/** 坡度分級的界線 (PIS 表 5-2) 與顏色 (UX 表 3-4). */
object SlopeScale {
    private const val MODERATE_DEG = 4f
    private const val STEEP_DEG = 16f

    fun classOf(slopeDeg: Float): SlopeClass =
        when {
            slopeDeg >= STEEP_DEG -> SlopeClass.STEEP_UP
            slopeDeg >= MODERATE_DEG -> SlopeClass.UP
            slopeDeg > -MODERATE_DEG -> SlopeClass.GENTLE
            slopeDeg > -STEEP_DEG -> SlopeClass.DOWN
            else -> SlopeClass.STEEP_DOWN
        }

    /** UX 表 3-4 的色值, 不隨深色模式改變. */
    fun color(slope: SlopeClass): Int =
        when (slope) {
            SlopeClass.STEEP_UP -> 0xFF8D2A0E
            SlopeClass.UP -> 0xFFE65100
            SlopeClass.GENTLE -> 0xFF8A8F94
            SlopeClass.DOWN -> 0xFF2F6FDB
            SlopeClass.STEEP_DOWN -> 0xFF1A237E
        }.toInt()
}
