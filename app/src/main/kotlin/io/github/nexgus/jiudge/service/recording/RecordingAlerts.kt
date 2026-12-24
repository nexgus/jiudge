package io.github.nexgus.jiudge.service.recording

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val MINUTE_MS = 60_000L
private const val NO_FIX_AFTER_MS = 5 * MINUTE_MS

/**
 * 錄製中的異常的開始與結束 (PIS §5.1). 只在 [scope] 的執行緒呼叫, 回呼在同一個執行緒執行.
 *
 * 定位功能關閉與定位訊號中斷只在錄製中判定, 已暫停時兩者皆結束.
 *
 * @param clock 單調時鐘, 不受手機的時刻被調整影響.
 * @param onStarted 發出異常通知. 同一次異常只呼叫一次, 分鐘數更新時不呼叫.
 */
class RecordingAlerts(
    private val scope: CoroutineScope,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val onStarted: (RecAlert) -> Unit,
) {
    private val mutableActive = MutableStateFlow<Set<RecAlert>>(emptySet())

    /** 目前的異常. */
    val active: StateFlow<Set<RecAlert>> = mutableActive.asStateFlow()

    private var isServiceEnabled = true
    private var lastFixAt = 0L

    /** 錄製中才有值. */
    private var timer: Job? = null

    /** 收到任何一個定位. 計時以收到的當下為準, 因為衛星的時刻與手機的時鐘可能相差很多. */
    fun onFix() {
        lastFixAt = clock()
        clear<RecAlert.NoFix>()
    }

    /** 手機的定位功能的開關. 開始錄製之前即可呼叫. */
    fun onServiceEnabled(enabled: Boolean) {
        isServiceEnabled = enabled
        updateLocationOff()
    }

    /** 點無法寫入, 錄製轉為已暫停. 另須呼叫 [onPaused]. */
    fun onWriteFailed() = show(RecAlert.WriteFailed)

    /** 開始錄製, 或繼續錄製成功. */
    fun onResumed() {
        clear<RecAlert.WriteFailed>()
        clear<RecAlert.NoFix>()
        lastFixAt = clock()
        timer?.cancel()
        timer = scope.launch { watchSilence() }
        updateLocationOff()
    }

    fun onPaused() {
        timer?.cancel()
        timer = null
        clear<RecAlert.NoFix>()
        updateLocationOff()
    }

    /** 錄製轉為未錄製, 全部的異常結束. */
    fun onEnded() {
        onPaused()
        clear<RecAlert.WriteFailed>()
    }

    private suspend fun watchSilence() {
        while (true) {
            val silent = clock() - lastFixAt
            if (silent >= NO_FIX_AFTER_MS) show(RecAlert.NoFix((silent / MINUTE_MS).toInt()))
            delay(if (silent < NO_FIX_AFTER_MS) NO_FIX_AFTER_MS - silent else MINUTE_MS - silent % MINUTE_MS)
        }
    }

    private fun updateLocationOff() {
        if (timer != null && !isServiceEnabled) show(RecAlert.LocationOff) else clear<RecAlert.LocationOff>()
    }

    private fun show(alert: RecAlert) {
        val others = mutableActive.value.filterNot { it::class == alert::class }
        val isNew = others.size == mutableActive.value.size
        mutableActive.value = others.toSet() + alert
        if (isNew) onStarted(alert)
    }

    private inline fun <reified T : RecAlert> clear() {
        mutableActive.value = mutableActive.value.filterNot { it is T }.toSet()
    }
}
