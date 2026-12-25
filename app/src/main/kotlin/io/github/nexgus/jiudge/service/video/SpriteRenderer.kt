package io.github.nexgus.jiudge.service.video

import android.opengl.GLES30
import android.opengl.GLUtils

/** 疊在地形之上的圖片的繪製. 全部的函數須在持有 OpenGL ES 環境的執行緒呼叫. */
internal class SpriteRenderer {
    private class Uploaded(
        val texture: Int,
        var version: Int,
    )

    private val program = GlProgram(VideoShaders.SPRITE_VERTEX, VideoShaders.SPRITE_FRAGMENT)

    // 方塊的四個角由頂點的編號得出, 不需要頂點資料.
    private val vertexArray = newVertexArray()
    private val uploaded = HashMap<OverlayImage, Uploaded>()

    /** 依序畫出 [items], 並釋放不再顯示的圖片的紋理. */
    fun draw(items: List<OverlayItem>) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindVertexArray(vertexArray)
        program.use()
        GLES30.glUniform1i(program["uImage"], 0)
        GLES30.glUniform2f(program["uView"], VideoFrame.WIDTH.toFloat(), VideoFrame.HEIGHT.toFloat())
        for (item in items) {
            bind(item.image)
            GLES30.glUniform4f(program["uRect"], item.left.toFloat(), item.top.toFloat(), item.width.toFloat(), item.height.toFloat())
            GLES30.glUniform1f(program["uAlpha"], item.alpha.toFloat())
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        }
        GLES30.glBindVertexArray(0)
        GLES30.glDisable(GLES30.GL_BLEND)
        release(uploaded.keys - items.mapTo(HashSet()) { it.image })
    }

    private fun bind(image: OverlayImage) {
        val known = uploaded[image]
        if (known == null) {
            val texture = newTexture()
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, image.bitmap, 0)
            if (image.isZoomed) GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
            setTextureFilter(if (image.isZoomed) GLES30.GL_LINEAR_MIPMAP_LINEAR else GLES30.GL_LINEAR)
            uploaded[image] = Uploaded(texture, image.version)
            checkGl("sprite")
            return
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, known.texture)
        if (known.version != image.version) {
            GLUtils.texSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, image.bitmap)
            known.version = image.version
        }
    }

    private fun release(images: Set<OverlayImage>) {
        for (image in images) GLES30.glDeleteTextures(1, intArrayOf(uploaded.remove(image)!!.texture), 0)
    }
}
