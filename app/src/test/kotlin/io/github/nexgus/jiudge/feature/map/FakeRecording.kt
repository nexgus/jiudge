package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.service.recording.GuidanceEndReason
import io.github.nexgus.jiudge.service.recording.GuidanceTarget
import kotlinx.coroutines.CompletableDeferred

/** 只記下送出的命令. */
internal class FakeRecordingCommands : RecordingCommands {
    val sent = mutableListOf<String>()
    var target: GuidanceTarget? = null

    override fun startNew() {
        sent += "start"
    }

    override fun startContinuation(file: String) {
        sent += "continue $file"
    }

    override fun pause() {
        sent += "pause"
    }

    override fun resume() {
        sent += "resume"
    }

    override fun save(name: String) {
        sent += "save $name"
    }

    override fun discard() {
        sent += "discard"
    }

    override fun setGuidance(target: GuidanceTarget) {
        this.target = target
        sent += "guide"
    }

    override fun reverseGuidance() {
        sent += "reverse"
    }

    override fun endGuidance(reason: GuidanceEndReason) {
        sent += "end $reason"
    }
}

internal class FakeRecordingHost : RecordingHost {
    var isAllowed = true

    /** 有值時, 要求權限直到它完成. */
    var asking: CompletableDeferred<Unit>? = null
    var closed = 0
    var changed = 0
    val messages = mutableListOf<String>()

    override suspend fun requestForRecording() = ask()

    override suspend fun requestForResuming() = ask()

    override suspend fun requireFiles() = ask()

    override fun closeToMap() {
        closed++
    }

    override fun filesChanged() {
        changed++
    }

    override fun showMessage(text: String) {
        messages += text
    }

    private suspend fun ask(): Boolean {
        asking?.await()
        return isAllowed
    }
}
