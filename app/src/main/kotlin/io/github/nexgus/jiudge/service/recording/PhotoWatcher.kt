package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.photos.covers
import io.github.nexgus.jiudge.core.storage.JiudgeException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext

/**
 * 錄製期間監看手機的相簿, 把錄製中以相機拍攝的照片加入本次錄製 (PIS §5.4.2). 只交付照片的識別, 不讀取像素.
 *
 * 只在 [scope] 的執行緒呼叫, [onAdded] 在同一個執行緒執行. 查詢相簿在 [io] 進行.
 */
class PhotoWatcher(
    private val album: PhotoAlbum,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val onAdded: (List<PhotoKey>) -> Unit,
) {
    private var intervals: List<LongRange> = emptyList()
    private var watch: Watch? = null

    /** 相簿中最大的照片識別碼, 供 [start] 使用. 無法查詢時為 0, 這時只依拍攝時刻排除先前的照片. */
    suspend fun latestPhotoId(): Long =
        withContext(io) {
            try {
                album.latestId()
            } catch (_: JiudgeException) {
                0
            }
        }

    /** 開始監看識別碼大於 [sinceId] 的照片. 已監看時先停止. */
    fun start(sinceId: Long) {
        stop()
        watch = Watch(sinceId)
    }

    /** 停止監看. 之後不再呼叫 [onAdded]. */
    fun stop() {
        watch?.stop()
        watch = null
    }

    /** 本行程中錄製中的期間. 進行中的期間的結束時刻為 [Long.MAX_VALUE]. */
    fun setRecordingIntervals(intervals: List<LongRange>) {
        this.intervals = intervals
    }

    /** 查詢一次, 並等待查得的照片加入. 未監看時立即返回. */
    suspend fun checkNow() {
        val current = watch ?: return
        val done = CompletableDeferred<Unit>()
        current.request(done)
        // 等待途中停止監看時, 要求不會完成.
        select {
            done.onAwait {}
            current.job.onJoin {}
        }
    }

    /** 一次監看. 全部的查詢在同一個工作中依序進行, 因此同一張照片只處理一次. */
    private inner class Watch(
        private val sinceId: Long,
    ) {
        private val requests = Channel<CompletableDeferred<Unit>>(Channel.UNLIMITED)

        /** 已判定的照片. 較晚寫完的照片識別碼可能較小, 因此逐張記錄, 不以最大的識別碼代替. */
        private val handled = mutableSetOf<Long>()

        val job: Job = scope.launch { run() }
        private val observing = album.observe { request(CompletableDeferred()) }

        init {
            // 取得識別碼之後, 開始監看之前存入的照片沒有通知.
            request(CompletableDeferred())
        }

        fun request(done: CompletableDeferred<Unit>) {
            requests.trySend(done)
        }

        fun stop() {
            observing.close()
            job.cancel()
        }

        private suspend fun run() {
            for (first in requests) {
                // 一次拍攝會收到數個通知, 已在等候的要求以一次查詢完成.
                val answered = listOf(first) + generateSequence { requests.tryReceive().getOrNull() }
                check()
                answered.forEach { it.complete(Unit) }
            }
        }

        /** 相簿無法查詢時不加入, 於下次查詢時再處理. */
        private suspend fun check() {
            val known = handled.toSet()
            val found =
                withContext(io) {
                    try {
                        album.newCameraPhotos(sinceId, known)
                    } catch (_: JiudgeException) {
                        null
                    }
                } ?: return
            handled += found.rejectedIds
            found.photos.mapTo(handled) { it.id }
            val added = found.photos.map { it.key }.filter { intervals.covers(it.takenAt) }
            if (added.isNotEmpty()) onAdded(added)
        }
    }
}
