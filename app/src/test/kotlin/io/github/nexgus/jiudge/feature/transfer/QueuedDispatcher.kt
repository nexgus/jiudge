package io.github.nexgus.jiudge.feature.transfer

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlin.coroutines.CoroutineContext

/** 工作停留在佇列中, 直到 [runAll]. 用於檢查讀寫檔案期間的狀態. [isPaused] 為 false 時立即執行. */
class QueuedDispatcher : CoroutineDispatcher() {
    private val queue = ArrayDeque<Runnable>()
    var isPaused = false

    override fun isDispatchNeeded(context: CoroutineContext): Boolean = isPaused

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        queue += block
    }

    fun runAll() {
        isPaused = false
        while (queue.isNotEmpty()) queue.removeFirst().run()
    }
}
