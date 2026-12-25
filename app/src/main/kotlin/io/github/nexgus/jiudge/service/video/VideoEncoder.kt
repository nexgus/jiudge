package io.github.nexgus.jiudge.service.video

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.util.Log
import android.view.Surface
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import java.io.File
import java.io.IOException

/**
 * H.264 的編碼器, 它的輸入畫面與 MP4 檔 (PIS §5.12.5).
 *
 * 建立後, 目前的執行緒持有 OpenGL ES 的環境. 全部的函數須在同一個執行緒呼叫, 結束時須呼叫 [release].
 */
internal class VideoEncoder(
    private val file: File,
) {
    private val info = MediaCodec.BufferInfo()
    private var codec: MediaCodec? = null
    private var input: InputWindow? = null
    private var muxer: MediaMuxer? = null
    private var track = -1

    init {
        var isReady = false
        try {
            val started = startCodec()
            codec = started.first
            input = InputWindow(started.second)
            muxer = writing { MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4) }
            isReady = true
        } finally {
            if (!isReady) release()
        }
    }

    /** 編碼器被其他 App 佔用, 或不支援所需的格式時失敗. */
    private fun startCodec(): Pair<MediaCodec, Surface> {
        val created = encoding { MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC) }
        codec = created
        return encoding {
            created.configure(format(), null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = created.createInputSurface()
            created.start()
            created to surface
        }
    }

    private fun format(): MediaFormat =
        MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, VideoFrame.WIDTH, VideoFrame.HEIGHT).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, VideoFrame.FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, KEY_FRAME_INTERVAL_S)
            setInteger(MediaFormat.KEY_PROFILE, MediaCodecInfo.CodecProfileLevel.AVCProfileHigh)
            setInteger(MediaFormat.KEY_LEVEL, MediaCodecInfo.CodecProfileLevel.AVCLevel4)
            setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709)
            setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED)
            setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
            // 非即時的工作, 不以每秒 30 格為處理速度的上限.
            setInteger(MediaFormat.KEY_PRIORITY, 1)
        }

    /** 送出已畫好的第 [frame] 格, 並寫出已編碼的資料. */
    fun submit(frame: Int) {
        input!!.swap(frame * NANOS_PER_S / VideoFrame.FPS)
        while (drain(0)) Unit
    }

    /** 等待編碼完成並寫完檔案. */
    fun finish() {
        encoding { codec!!.signalEndOfInputStream() }
        var idle = 0
        while (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM == 0) {
            idle = if (drain(WAIT_US)) 0 else idle + 1
            if (idle * WAIT_US > MAX_IDLE_US) throw encoderFailed("encoder stalled")
        }
        writing { muxer!!.stop() }
    }

    /** 寫出一份編碼的結果. 沒有結果時為 false. */
    private fun drain(waitUs: Long): Boolean {
        val codec = codec!!
        val index = encoding { codec.dequeueOutputBuffer(info, waitUs) }
        if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            writing {
                track = muxer!!.addTrack(codec.outputFormat)
                muxer!!.start()
            }
            return true
        }
        if (index < 0) return false
        // 編碼的設定已包含在 MP4 檔的格式中.
        if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
            val data = encoding { codec.getOutputBuffer(index) } ?: throw encoderFailed("no output buffer")
            writing { muxer!!.writeSampleData(track, data, info) }
        }
        encoding { codec.releaseOutputBuffer(index, false) }
        return true
    }

    private inline fun <T> encoding(block: () -> T): T =
        try {
            block()
        } catch (e: RuntimeException) {
            throw JiudgeException(ErrorCode.ENCODER_FAILED, e)
        } catch (e: IOException) {
            throw JiudgeException(ErrorCode.ENCODER_FAILED, e)
        }

    // MediaMuxer 寫入失敗時不說明原因, 由剩餘的空間判定.
    private inline fun <T> writing(block: () -> T): T =
        try {
            block()
        } catch (e: RuntimeException) {
            throw writeFailure(e)
        } catch (e: IOException) {
            throw writeFailure(e)
        }

    private fun writeFailure(e: Exception): JiudgeException {
        val isFull = (file.absoluteFile.parentFile?.usableSpace ?: Long.MAX_VALUE) < MIN_SPACE_BYTES
        val code =
            when {
                isFull -> ErrorCode.NO_SPACE
                e is IOException -> ErrorCode.IO_ERROR
                else -> ErrorCode.ENCODER_FAILED
            }
        return JiudgeException(code, e)
    }

    /** 釋放編碼器與 OpenGL ES 的環境. 未寫完的檔案由呼叫者刪除. */
    fun release() {
        for (step in listOf({ muxer?.release() }, { input?.release() }, { codec?.release() })) {
            runCatching { step() }.onFailure { Log.w(TAG, "encoder not released", it) }
        }
        muxer = null
        input = null
        codec = null
    }

    private companion object {
        const val TAG = "VideoEncoder"
        const val BIT_RATE = 16_000_000
        const val KEY_FRAME_INTERVAL_S = 2
        const val NANOS_PER_S = 1_000_000_000L
        const val WAIT_US = 10_000L

        /** 編碼器超過此時間沒有輸出時視為失敗. */
        const val MAX_IDLE_US = 10_000_000L

        /** 剩餘的空間低於此值時, 寫入的失敗視為空間不足. */
        const val MIN_SPACE_BYTES = 4L * 1024 * 1024
    }
}

/** 編碼器的輸入畫面 [surface] 的 OpenGL ES 環境. */
private class InputWindow(
    private val surface: Surface,
) {
    private val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var window: EGLSurface = EGL14.EGL_NO_SURFACE

    init {
        var isReady = false
        try {
            open()
            isReady = true
        } finally {
            if (!isReady) release()
        }
    }

    private fun open() {
        val version = IntArray(2)
        require(EGL14.eglInitialize(display, version, 0, version, 1), "initialize")
        val configs = arrayOfNulls<EGLConfig>(1)
        val found = IntArray(1)
        require(EGL14.eglChooseConfig(display, CONFIG, 0, configs, 0, 1, found, 0) && found[0] > 0, "config")
        context =
            EGL14.eglCreateContext(
                display,
                configs[0],
                EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE),
                0,
            )
        require(context != EGL14.EGL_NO_CONTEXT, "context")
        window = EGL14.eglCreateWindowSurface(display, configs[0], surface, intArrayOf(EGL14.EGL_NONE), 0)
        require(window != EGL14.EGL_NO_SURFACE, "surface")
        require(EGL14.eglMakeCurrent(display, window, window, context), "current")
    }

    /** 把畫好的內容送往編碼器. [timeNs] 為它在影片中的時刻. */
    fun swap(timeNs: Long) {
        EGLExt.eglPresentationTimeANDROID(display, window, timeNs)
        require(EGL14.eglSwapBuffers(display, window), "swap")
    }

    private fun require(
        isDone: Boolean,
        step: String,
    ) {
        if (!isDone) throw encoderFailed("EGL $step: 0x${Integer.toHexString(EGL14.eglGetError())}")
    }

    fun release() {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        if (window != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, window)
        if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
        EGL14.eglReleaseThread()
        surface.release()
    }

    private companion object {
        val CONFIG =
            intArrayOf(
                EGL14.EGL_RED_SIZE,
                8,
                EGL14.EGL_GREEN_SIZE,
                8,
                EGL14.EGL_BLUE_SIZE,
                8,
                EGL14.EGL_ALPHA_SIZE,
                8,
                EGL14.EGL_RENDERABLE_TYPE,
                EGLExt.EGL_OPENGL_ES3_BIT_KHR,
                EGL14.EGL_SURFACE_TYPE,
                EGL14.EGL_WINDOW_BIT,
                EGLExt.EGL_RECORDABLE_ANDROID,
                1,
                EGL14.EGL_NONE,
            )
    }
}
