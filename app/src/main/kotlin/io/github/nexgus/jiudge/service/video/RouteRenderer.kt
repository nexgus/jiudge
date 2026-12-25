package io.github.nexgus.jiudge.service.video

import android.opengl.GLES30
import io.github.nexgus.jiudge.core.overlay.OverlayColors

/** 地形上的錄製軌跡的繪製 (PIS §5.12.4). 全部的函數須在持有 OpenGL ES 環境的執行緒呼叫. */
internal class RouteRenderer(
    route: VideoRoute,
    private val distance: Double,
) {
    private val program = GlProgram(VideoShaders.ROUTE_VERTEX, VideoShaders.ROUTE_FRAGMENT)
    private val vertexArray = newVertexArray()
    private val runs = recordedRuns(route.samples.recorded)
    private val lastSegment = route.points.lastIndex
    private val track = rgbOf(OverlayColors.TRACK)
    private val outline = rgbOf(OverlayColors.OUTLINE)
    private val points = newBuffer()

    init {
        GLES30.glBindVertexArray(vertexArray)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, newBuffer())
        val corners = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, corners.size * Float.SIZE_BYTES, floatBufferOf(corners), GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 0, 0)
        val positions = FloatArray(route.points.size * 3)
        route.points.forEachIndexed { i, p ->
            positions[i * 3] = p.x.toFloat()
            positions[i * 3 + 1] = p.y.toFloat()
            positions[i * 3 + 2] = p.z.toFloat()
        }
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, points)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, positions.size * Float.SIZE_BYTES, floatBufferOf(positions), GLES30.GL_STATIC_DRAW)
        for (attribute in 1..2) {
            GLES30.glEnableVertexAttribArray(attribute)
            GLES30.glVertexAttribDivisor(attribute, 1)
        }
        GLES30.glBindVertexArray(0)
        checkGl("route")
    }

    /**
     * 在地形之上畫出軌跡, 不改變深度.
     *
     * @param passed 已走過的取樣點的編號.
     * @param whole 整條軌跡的不透明度. 大於 0 時畫出整條, 否則只畫到 [passed].
     */
    fun draw(
        matrix: FloatArray,
        near: Double,
        far: Double,
        passed: Int,
        whole: Double,
    ) {
        val end = if (whole > 0) lastSegment else passed
        val alpha = if (whole > 0) whole.toFloat() else 1f
        val shown = runs.mapNotNull { run -> (run.first until minOf(run.last + 1, end)).takeUnless { it.isEmpty() } }
        if (shown.isEmpty()) return
        program.use()
        GLES30.glBindVertexArray(vertexArray)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, points)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glEnable(GLES30.GL_STENCIL_TEST)
        GLES30.glUniformMatrix4fv(program["uCamera"], 1, false, matrix, 0)
        GLES30.glUniform2f(program["uView"], VideoFrame.WIDTH.toFloat(), VideoFrame.HEIGHT.toFloat())
        GLES30.glUniform1f(program["uWidth"], WIDTH_PX)
        GLES30.glUniform1f(program["uLift"], (distance * 0.028).toFloat())
        GLES30.glUniform1f(program["uReference"], (distance * 1.19).toFloat())
        GLES30.glUniform2f(program["uDepth"], ((far + near) / (far - near)).toFloat(), (-2 * far * near / (far - near)).toFloat())
        drawPass(shown, track, HIDDEN_ALPHA * alpha, 0f, isHidden = true)
        drawPass(shown, outline, alpha, OUTLINE_PX, isHidden = false)
        drawPass(shown, track, alpha, 0f, isHidden = false)
        GLES30.glBindVertexArray(0)
        GLES30.glDisable(GLES30.GL_STENCIL_TEST)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glDepthMask(true)
    }

    /** 每個像素只畫一次, 使半透明的線在各段重疊之處不加深. [isHidden] 時只畫被地形遮住的部分. */
    private fun drawPass(
        shown: List<IntRange>,
        color: FloatArray,
        alpha: Float,
        outlinePx: Float,
        isHidden: Boolean,
    ) {
        GLES30.glUniform1f(program["uOutline"], outlinePx)
        GLES30.glUniform4f(program["uColor"], color[0], color[1], color[2], alpha)
        GLES30.glDepthFunc(if (isHidden) GLES30.GL_GREATER else GLES30.GL_LEQUAL)
        GLES30.glClear(GLES30.GL_STENCIL_BUFFER_BIT)
        GLES30.glStencilFunc(GLES30.GL_EQUAL, 0, 0xFF)
        GLES30.glStencilOp(GLES30.GL_KEEP, GLES30.GL_KEEP, GLES30.GL_INCR)
        for (run in shown) {
            for (attribute in 1..2) {
                GLES30.glVertexAttribPointer(attribute, 3, GLES30.GL_FLOAT, false, POINT_BYTES, (run.first + attribute - 1) * POINT_BYTES)
            }
            GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLE_STRIP, 0, 4, run.count())
        }
    }

    private companion object {
        const val WIDTH_PX = 15f
        const val OUTLINE_PX = 4f

        /** 被地形遮住的部分的不透明度. */
        const val HIDDEN_ALPHA = 0.32f
        const val POINT_BYTES = 3 * Float.SIZE_BYTES
    }
}

/** [recorded] 中連續為 true 的各段的編號. 兩段之間為錄製區段之間的空隙. */
internal fun recordedRuns(recorded: BooleanArray): List<IntRange> {
    val runs = mutableListOf<IntRange>()
    var from = 0
    for (i in 0..recorded.size) {
        if (i < recorded.size && recorded[i]) continue
        if (i > from) runs += from until i
        from = i + 1
    }
    return runs
}
