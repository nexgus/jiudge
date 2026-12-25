package io.github.nexgus.jiudge.service.video

import android.opengl.GLES30
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer

/** 手機的 OpenGL ES 或編碼器無法完成工作. */
internal fun encoderFailed(reason: String): JiudgeException = JiudgeException(ErrorCode.ENCODER_FAILED, IllegalStateException(reason))

/** 先前的 OpenGL ES 呼叫失敗時拋出. [step] 為紀錄中的步驟名稱. */
internal fun checkGl(step: String) {
    val error = GLES30.glGetError()
    if (error == GLES30.GL_NO_ERROR) return
    if (error == GLES30.GL_OUT_OF_MEMORY) throw JiudgeException(ErrorCode.OUT_OF_MEMORY, IllegalStateException(step))
    throw encoderFailed("$step: GL error 0x${Integer.toHexString(error)}")
}

internal fun checkFramebuffer(step: String) {
    val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
    if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) throw encoderFailed("$step: framebuffer 0x${Integer.toHexString(status)}")
}

/** 一組著色器. */
internal class GlProgram(
    vertex: String,
    fragment: String,
) {
    private val id = GLES30.glCreateProgram()
    private val locations = HashMap<String, Int>()

    init {
        val shaders =
            listOf(GLES30.GL_VERTEX_SHADER to vertex, GLES30.GL_FRAGMENT_SHADER to fragment).map { (type, source) ->
                compile(type, source)
            }
        shaders.forEach { GLES30.glAttachShader(id, it) }
        GLES30.glLinkProgram(id)
        shaders.forEach(GLES30::glDeleteShader)
        val linked = IntArray(1)
        GLES30.glGetProgramiv(id, GLES30.GL_LINK_STATUS, linked, 0)
        if (linked[0] == 0) throw encoderFailed("link: ${GLES30.glGetProgramInfoLog(id)}")
    }

    private fun compile(
        type: Int,
        source: String,
    ): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) throw encoderFailed("compile: ${GLES30.glGetShaderInfoLog(shader)}")
        return shader
    }

    fun use() = GLES30.glUseProgram(id)

    /** 名稱為 [name] 的 uniform 的位置. */
    operator fun get(name: String): Int = locations.getOrPut(name) { GLES30.glGetUniformLocation(id, name) }
}

private inline fun newId(generate: (IntArray) -> Unit): Int = IntArray(1).also(generate)[0]

internal fun newTexture(): Int = newId { GLES30.glGenTextures(1, it, 0) }

internal fun newBuffer(): Int = newId { GLES30.glGenBuffers(1, it, 0) }

internal fun newVertexArray(): Int = newId { GLES30.glGenVertexArrays(1, it, 0) }

internal fun newFramebuffer(): Int = newId { GLES30.glGenFramebuffers(1, it, 0) }

internal fun newRenderbuffer(): Int = newId { GLES30.glGenRenderbuffers(1, it, 0) }

/** 設定目前的 2D 紋理的縮放方式, 邊緣以外取最近的邊緣. */
internal fun setTextureFilter(minimize: Int) {
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, minimize)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
}

internal fun directBuffer(bytes: Int): ByteBuffer = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder())

internal fun floatBufferOf(values: FloatArray): FloatBuffer =
    directBuffer(values.size * Float.SIZE_BYTES).asFloatBuffer().put(values).also {
        it.position(0)
    }

internal fun intBufferOf(values: IntArray): IntBuffer =
    directBuffer(values.size * Int.SIZE_BYTES).asIntBuffer().put(values).also {
        it.position(0)
    }

/** 顏色的紅, 綠, 藍三個分量, 0 至 1. */
internal fun rgbOf(color: Int): FloatArray = FloatArray(3) { (color shr (16 - 8 * it) and 0xFF) / 255f }
