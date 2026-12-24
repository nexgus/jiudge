package io.github.nexgus.jiudge.service.recording

import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlin.coroutines.CoroutineContext

/** 單元測試用的虛擬時間. 工作與 delay 只在 [runFor] 時依時刻的順序執行. */
@OptIn(InternalCoroutinesApi::class, ExperimentalCoroutinesApi::class)
class RecordingAlertsTime :
    CoroutineDispatcher(),
    Delay {
    private class Entry(
        val at: Long,
        val task: Runnable,
    )

    private val queue = mutableListOf<Entry>()
    var now = 0L
        private set

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        queue += Entry(now, block)
    }

    override fun scheduleResumeAfterDelay(
        timeMillis: Long,
        continuation: CancellableContinuation<Unit>,
    ) {
        queue += Entry(now + timeMillis) { with(continuation) { resumeUndispatched(Unit) } }
    }

    fun runFor(ms: Long) {
        val end = now + ms
        while (true) {
            val next = queue.filter { it.at <= end }.minByOrNull { it.at } ?: break
            queue -= next
            now = next.at
            next.task.run()
        }
        now = end
    }
}
