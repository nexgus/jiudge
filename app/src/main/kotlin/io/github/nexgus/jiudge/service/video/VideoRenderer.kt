package io.github.nexgus.jiudge.service.video

import android.opengl.GLES30

/** 把每一格畫到編碼器的輸入畫面. 全部的函數須在持有 OpenGL ES 環境的執行緒呼叫. */
internal class VideoRenderer(
    plane: LocalPlane,
    private val distance: Double,
    radiusM: Double,
) {
    val terrain = TerrainRenderer(plane, distance, radiusM)
    private val sprites = SpriteRenderer()
    private lateinit var routeRenderer: RouteRenderer
    private lateinit var route: VideoRoute
    private var far = MIN_FAR_M
    private val target = newFramebuffer()

    /** 手機支援的紋理邊長. */
    val maxTextureSide: Int = IntArray(1).also { GLES30.glGetIntegerv(GLES30.GL_MAX_TEXTURE_SIZE, it, 0) }[0]

    init {
        // 編碼器的輸入畫面沒有多重取樣, 因此先畫到 4 倍取樣的畫面再複製.
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, target)
        attach(GLES30.GL_RGBA8, GLES30.GL_COLOR_ATTACHMENT0)
        attach(GLES30.GL_DEPTH24_STENCIL8, GLES30.GL_DEPTH_STENCIL_ATTACHMENT)
        checkFramebuffer("target")
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        checkGl("target")
    }

    private fun attach(
        format: Int,
        attachment: Int,
    ) {
        val buffer = newRenderbuffer()
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, buffer)
        GLES30.glRenderbufferStorageMultisample(GLES30.GL_RENDERBUFFER, SAMPLES, format, VideoFrame.WIDTH, VideoFrame.HEIGHT)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, attachment, GLES30.GL_RENDERBUFFER, buffer)
    }

    /** [overviewM] 為片頭與片尾的鏡頭距離中的較大者. 軌跡很長時, 畫面涵蓋的範圍隨之加遠. */
    fun setRoute(
        next: VideoRoute,
        overviewM: Double,
    ) {
        route = next
        routeRenderer = RouteRenderer(next, distance)
        far = maxOf(MIN_FAR_M, overviewM * 3)
    }

    fun draw(
        shot: VideoShot,
        items: List<OverlayItem>,
    ) {
        val matrix = shot.camera.matrix(NEAR_M, far)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, target)
        GLES30.glViewport(0, 0, VideoFrame.WIDTH, VideoFrame.HEIGHT)
        terrain.draw(shot.camera, matrix)
        routeRenderer.draw(matrix, NEAR_M, far, route.passedAt(shot.fraction), shot.wholeRoute)

        GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, target)
        GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, 0)
        GLES30.glBlitFramebuffer(
            0,
            0,
            VideoFrame.WIDTH,
            VideoFrame.HEIGHT,
            0,
            0,
            VideoFrame.WIDTH,
            VideoFrame.HEIGHT,
            GLES30.GL_COLOR_BUFFER_BIT,
            GLES30.GL_NEAREST,
        )
        GLES30.glInvalidateFramebuffer(GLES30.GL_READ_FRAMEBUFFER, DISCARDED.size, DISCARDED, 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        sprites.draw(items)
    }

    private companion object {
        const val SAMPLES = 4
        const val NEAR_M = 10.0
        const val MIN_FAR_M = 120_000.0
        val DISCARDED = intArrayOf(GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_DEPTH_STENCIL_ATTACHMENT)
    }
}
