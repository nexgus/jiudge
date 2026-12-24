package io.github.nexgus.jiudge.feature.map

import android.content.Context
import io.github.nexgus.jiudge.service.recording.RecordingService

/** 畫面對錄製服務的命令 (PIS 表 4-2). */
internal interface RecordingCommands {
    fun startNew()

    fun startContinuation(file: String)

    fun pause()

    fun resume()

    fun save(name: String)

    fun discard()
}

internal class ServiceRecordingCommands(
    private val context: Context,
) : RecordingCommands {
    override fun startNew() = RecordingService.startNew(context)

    override fun startContinuation(file: String) = RecordingService.startContinuation(context, file)

    override fun pause() = RecordingService.pause(context)

    override fun resume() = RecordingService.resume(context)

    override fun save(name: String) = RecordingService.save(context, name)

    override fun discard() = RecordingService.discard(context)
}
