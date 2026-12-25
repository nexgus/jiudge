package io.github.nexgus.jiudge.service.video

import android.graphics.Bitmap
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * 3D 地形的繪製 (PIS §5.12.3). 全部的函數須在持有 OpenGL ES 環境的執行緒呼叫.
 *
 * @param distance 推進段的鏡頭距離.
 * @param radiusM 錄製軌跡的外接矩形的對角線的一半.
 */
internal class TerrainRenderer(
    private val plane: LocalPlane,
    private val distance: Double,
    private val radiusM: Double,
) {
    private val program = GlProgram(VideoShaders.TERRAIN_VERTEX, VideoShaders.TERRAIN_FRAGMENT)
    private val depthProgram = GlProgram(VideoShaders.TERRAIN_VERTEX, VideoShaders.DEPTH_FRAGMENT)
    private val textures = IntArray(TEXTURES)
    private val scales = FloatArray(TEXTURES * 2)
    private val offsets = FloatArray(TEXTURES * 2)

    private lateinit var mesh: TerrainMesh
    private val vertexArray = newVertexArray()
    private val vertices = newBuffer()

    /** 各種大小的塊的索引. */
    private val indices = HashMap<Pair<Int, Int>, Int>()

    private val sun: Vec3 = Vec3(cos(SUN_HEIGHT) * sin(SUN_AZIMUTH), sin(SUN_HEIGHT), -cos(SUN_HEIGHT) * cos(SUN_AZIMUTH))
    private val shadowRadius = radiusM + maxOf(3_500.0, 1.5 * distance)
    private val light = lightMatrix()
    private var shadow = 0
    private val sky = rgbOf(VideoColors.SKY)

    /** 上傳一張貼圖, 不釋放 [bitmap]. [index] 依序為近景, 中景與遠景. */
    fun setTexture(
        index: Int,
        spec: TextureSpec,
        bitmap: Bitmap,
    ) {
        val mapping = spec.mapping(plane)
        scales[index * 2] = mapping.scaleX.toFloat()
        scales[index * 2 + 1] = mapping.scaleY.toFloat()
        offsets[index * 2] = mapping.offsetX.toFloat()
        offsets[index * 2 + 1] = mapping.offsetY.toFloat()
        textures[index] = newTexture()
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures[index])
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        setTextureFilter(GLES30.GL_LINEAR_MIPMAP_LINEAR)
        if (GLES30.glGetString(GLES30.GL_EXTENSIONS).orEmpty().contains("GL_EXT_texture_filter_anisotropic")) {
            val most = FloatArray(1)
            GLES30.glGetFloatv(GLES11Ext.GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT, most, 0)
            GLES30.glTexParameterf(GLES30.GL_TEXTURE_2D, GLES11Ext.GL_TEXTURE_MAX_ANISOTROPY_EXT, minOf(ANISOTROPY, most[0]))
        }
        checkGl("texture $index")
    }

    /** 建立網面與山影. */
    fun setMesh(next: TerrainMesh) {
        mesh = next
        GLES30.glBindVertexArray(vertexArray)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vertices)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, mesh.vertexBytes, null, GLES30.GL_STATIC_DRAW)
        checkGl("mesh")
        val access = GLES30.GL_MAP_WRITE_BIT or GLES30.GL_MAP_INVALIDATE_BUFFER_BIT
        val mapped = GLES30.glMapBufferRange(GLES30.GL_ARRAY_BUFFER, 0, mesh.vertexBytes, access) as? ByteBuffer
        if (mapped == null) {
            checkGl("mesh")
            throw encoderFailed("mesh: buffer not mapped")
        }
        mesh.writeVertices(mapped.order(ByteOrder.nativeOrder()))
        if (!GLES30.glUnmapBuffer(GLES30.GL_ARRAY_BUFFER)) throw encoderFailed("mesh: buffer lost")
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glEnableVertexAttribArray(1)
        for (block in mesh.blocks) indices.getOrPut(block.width to block.height) { indexBuffer(block.width, block.height) }
        GLES30.glBindVertexArray(0)
        checkGl("mesh")
        drawShadow()
    }

    private fun indexBuffer(
        width: Int,
        height: Int,
    ): Int {
        val values = TerrainMesh.indices(mesh.columns, width, height)
        return newBuffer().also {
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, it)
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, values.size * Int.SIZE_BYTES, intBufferOf(values), GLES30.GL_STATIC_DRAW)
        }
    }

    /** 平行光的投影. 光線朝向海拔約 800 m 的原點, 範圍涵蓋錄製軌跡與其周圍. */
    private fun lightMatrix(): FloatArray {
        val target = Vec3(0.0, 800 * HEIGHT_SCALE, 0.0)
        val eye = target + sun * (shadowRadius * 1.5 + 5_000)
        val right = (Vec3(0.0, 1.0, 0.0) cross sun).normalized()
        val up = sun cross right
        val near = 1_000.0
        val far = shadowRadius * 3 + 10_000

        fun column(
            x: Double,
            y: Double,
            z: Double,
            w: Double,
        ) = floatArrayOf(
            (x / shadowRadius).toFloat(),
            (y / shadowRadius).toFloat(),
            ((-2 * z - (far + near) * w) / (far - near)).toFloat(),
            w.toFloat(),
        )
        return column(right.x, up.x, sun.x, 0.0) + column(right.y, up.y, sun.y, 0.0) + column(right.z, up.z, sun.z, 0.0) +
            column(-(right dot eye), -(up dot eye), -(sun dot eye), 1.0)
    }

    private fun drawShadow() {
        shadow = newTexture()
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadow)
        GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, GLES30.GL_DEPTH_COMPONENT32F, SHADOW_SIDE, SHADOW_SIDE)
        setTextureFilter(GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_MODE, GLES30.GL_COMPARE_REF_TO_TEXTURE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_FUNC, GLES30.GL_LEQUAL)
        val target = newFramebuffer()
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, target)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadow, 0)
        GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
        GLES30.glReadBuffer(GLES30.GL_NONE)
        checkFramebuffer("shadow")
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glDepthMask(true)
        GLES30.glViewport(0, 0, SHADOW_SIDE, SHADOW_SIDE)
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        depthProgram.use()
        drawBlocks(depthProgram, light)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glDeleteFramebuffers(1, intArrayOf(target), 0)
        checkGl("shadow")
    }

    /** 以 [matrix] 投影, 略過不在畫面內的塊. */
    private fun drawBlocks(
        used: GlProgram,
        matrix: FloatArray,
    ) {
        GLES30.glUniformMatrix4fv(used["uCamera"], 1, false, matrix, 0)
        GLES30.glUniform4f(used["uGrid"], mesh.originX.toFloat(), mesh.originZ.toFloat(), mesh.stepX.toFloat(), mesh.stepZ.toFloat())
        GLES30.glUniform1i(used["uColumns"], mesh.columns)
        GLES30.glBindVertexArray(vertexArray)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vertices)
        for (block in mesh.blocks) {
            if (!block.isVisible(matrix)) continue
            GLES30.glUniform2i(used["uBlock"], block.column, block.row)
            GLES30.glVertexAttribPointer(0, 1, GLES30.GL_FLOAT, false, TerrainMesh.VERTEX_BYTES, block.vertexOffset)
            GLES30.glVertexAttribPointer(1, 2, GLES30.GL_SHORT, true, TerrainMesh.VERTEX_BYTES, block.vertexOffset + Float.SIZE_BYTES)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.getValue(block.width to block.height))
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, TerrainMesh.indexCount(block.width, block.height), GLES30.GL_UNSIGNED_INT, 0)
        }
        GLES30.glBindVertexArray(0)
    }

    /** 以天空的顏色清除畫面, 再畫出地形. [matrix] 為 [camera] 的投影. */
    fun draw(
        camera: Camera,
        matrix: FloatArray,
    ) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_STENCIL_TEST)
        GLES30.glClearColor(sky[0], sky[1], sky[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT or GLES30.GL_STENCIL_BUFFER_BIT)
        program.use()
        GLES30.glUniformMatrix4fv(program["uLight"], 1, false, light, 0)
        GLES30.glUniform3f(program["uSun"], sun.x.toFloat(), sun.y.toFloat(), sun.z.toFloat())
        GLES30.glUniform3f(program["uEye"], camera.eye.x.toFloat(), camera.eye.y.toFloat(), camera.eye.z.toFloat())
        GLES30.glUniform3fv(program["uSky"], 1, sky, 0)
        val latitude = plane.center.latitude * PI / 180
        GLES30.glUniform4f(
            program["uMeters"],
            plane.metersPerLongitude.toFloat(),
            plane.metersPerLatitude.toFloat(),
            cos(latitude).toFloat(),
            tan(latitude).toFloat(),
        )
        GLES30.glUniform2fv(program["uScale"], TEXTURES, scales, 0)
        GLES30.glUniform2fv(program["uOffset"], TEXTURES, offsets, 0)
        GLES30.glUniform1f(program["uShadowBias"], (29 / (shadowRadius * 3 + 9_000)).toFloat())
        GLES30.glUniform1f(program["uHaze"], maxOf(9_000.0, 6.5 * distance).toFloat())
        listOf("uNear", "uMiddle", "uFar", "uShadow").forEachIndexed { unit, name ->
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (unit < TEXTURES) textures[unit] else shadow)
            GLES30.glUniform1i(program[name], unit)
        }
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        drawBlocks(program, matrix)
    }

    private companion object {
        const val TEXTURES = 3
        const val ANISOTROPY = 16f
        const val SHADOW_SIDE = 4096
        const val SUN_AZIMUTH = 315 * PI / 180
        const val SUN_HEIGHT = 45 * PI / 180
    }
}
