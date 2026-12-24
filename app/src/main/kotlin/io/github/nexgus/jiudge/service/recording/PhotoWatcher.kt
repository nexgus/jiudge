package io.github.nexgus.jiudge.service.recording

import android.content.Context
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import java.time.ZoneId

private const val RECHECK_MS = 500L

// 照片檔的大小不再改變而仍無法讀取時, 重試約 10 秒後視為失敗.
private const val UNREADABLE_CHECKS = 20

/**
 * 錄製期間監看手機的相簿, 把相機 App 拍攝的照片加入本次錄製 (PIS §5.4).
 *
 * 照片剛存入相簿時檔案可能尚未寫完, 因此檔案的大小連續兩次檢查皆相同才處理.
 *
 * 只在 [scope] 的執行緒呼叫, [onAdded] 在同一個執行緒執行. 讀寫檔案在 [io] 進行.
 *
 * @param onFailed 有一張照片未能加入. 每張只呼叫一次, 在 [io] 執行.
 * @param onAdded 照片複本已寫入, 參數為複本的檔名與拍攝時刻.
 */
class PhotoWatcher internal constructor(
    private val album: PhotoAlbum,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
    private val onFailed: (ErrorCode) -> Unit,
    private val onAdded: (file: String, takenAt: Long) -> Unit,
) {
    constructor(
        context: Context,
        scope: CoroutineScope,
        onAdded: (file: String, takenAt: Long) -> Unit,
    ) : this(MediaStoreAlbum(context), scope, Dispatchers.IO, AppSettings(context)::addPhotoFailure, onAdded)

    @Volatile
    private var intervals: List<LongRange> = emptyList()
    private var watch: Watch? = null

    /** 相簿中最大的照片識別碼, 供 [start] 使用. 無法讀取相簿時為 0, 這時只依拍攝時刻排除先前的照片. */
    suspend fun latestPhotoId(): Long =
        withContext(io) {
            try {
                album.latestId()
            } catch (_: JiudgeException) {
                0
            }
        }

    /** 開始監看識別碼大於 [sinceId] 的照片. 已監看時先停止. */
    fun start(
        recId: String,
        sinceId: Long,
    ) {
        stop()
        watch = Watch(recId, sinceId)
    }

    /**
     * 停止監看. 尚未開始處理的照片不再加入.
     *
     * 正在寫入的複本仍會寫完並交付, 回傳的工作於其後結束. 刪除照片複本之前須先等待它.
     */
    fun stop(): Job? {
        val stopped = watch ?: return null
        watch = null
        stopped.stop()
        return stopped.job
    }

    /** 本行程中錄製中的期間. 進行中的期間的結束時刻為 [Long.MAX_VALUE]. */
    fun setRecordingIntervals(intervals: List<LongRange>) {
        this.intervals = intervals
    }

    /** 查詢一次, 並等待查得的與處理中的照片完成或失敗. 未監看時立即返回. */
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

    /** 檔案尚未寫完或無法讀取的照片. [checks] 為大小維持 [size] 的檢查次數, 無法開啟時 [size] 為 null. */
    private data class Waiting(
        val photo: AlbumPhoto,
        val size: Long?,
        val checks: Int,
    )

    /** 一次監看. 全部的查詢與處理在同一個工作中依序進行, 因此同一張照片只處理一次. */
    private inner class Watch(
        private val recId: String,
        private val sinceId: Long,
    ) {
        private val requests = Channel<CompletableDeferred<Unit>>(Channel.UNLIMITED)

        /** 已加入, 不符合條件或已失敗的照片. 較晚寫完的照片識別碼可能較小, 因此逐張記錄, 不以最大的識別碼代替. */
        private val handled = mutableSetOf<Long>()
        private val waiting = mutableMapOf<Long, Waiting>()

        val job: Job = scope.launch { run() }
        private val unregister = album.observe { request(CompletableDeferred()) }

        init {
            // 取得識別碼之後, 開始監看之前存入的照片沒有通知.
            request(CompletableDeferred())
        }

        fun request(done: CompletableDeferred<Unit>) {
            requests.trySend(done)
        }

        fun stop() {
            unregister()
            job.cancel()
        }

        private suspend fun run() {
            for (first in requests) {
                // 一次拍攝會收到數個通知, 已在等候的要求以一次查詢完成.
                val answered = listOf(first) + generateSequence { requests.tryReceive().getOrNull() }
                checkAll()
                answered.forEach { it.complete(Unit) }
            }
        }

        private suspend fun checkAll() {
            while (true) {
                val photos = withContext(io) { unhandled() }
                val cameraApps = if (photos.isEmpty()) emptySet() else withContext(io) { album.cameraApps() }
                for (photo in photos) {
                    currentCoroutineContext().ensureActive()
                    examine(photo, cameraApps)
                }
                if (waiting.isEmpty()) return
                delay(RECHECK_MS)
            }
        }

        private fun unhandled(): List<AlbumPhoto> {
            val photos =
                try {
                    album.photosAfter(sinceId).filter { it.id !in handled }
                } catch (_: JiudgeException) {
                    return waiting.values.map { it.photo }
                }
            // 等候期間被刪除的照片不處理也不計數.
            waiting.keys.retainAll(photos.mapTo(mutableSetOf()) { it.id })
            return photos
        }

        private suspend fun examine(
            photo: AlbumPhoto,
            cameraApps: Set<String>,
        ) {
            if (!photo.mayBeFromCamera(cameraApps)) return finish(photo)
            val size = withContext(io) { orNull { album.size(photo.id) } }
            val seen = waiting[photo.id]
            if (seen == null || seen.size != size) {
                waiting[photo.id] = Waiting(photo, size, 1)
                return
            }
            val error = if (size == null || size == 0L) ErrorCode.SOURCE_UNREADABLE else add(photo)
            when {
                error == null -> finish(photo)

                error == ErrorCode.SOURCE_UNREADABLE && seen.checks < UNREADABLE_CHECKS ->
                    waiting[photo.id] = Waiting(photo, size, seen.checks + 1)

                else -> {
                    finish(photo)
                    withContext(io) {
                        val takenAt = photo.takenAt(ZoneId.systemDefault()) { orNull { album.exif(photo.id) } }
                        if (intervals.covers(takenAt)) onFailed(error)
                    }
                }
            }
        }

        private fun finish(photo: AlbumPhoto) {
            waiting -= photo.id
            handled += photo.id
        }

        /** 符合條件時加入. 不符合條件時同樣為 null, 失敗時為原因. */
        private suspend fun add(photo: AlbumPhoto): ErrorCode? =
            // 停止監看時, 已開始寫入的複本仍須交付, 否則沒有任何紀錄指向它.
            withContext(NonCancellable) {
                val added =
                    try {
                        withContext(io) { acceptedAt(photo)?.let { album.copy(recId, photo.id, it) to it } }
                    } catch (e: JiudgeException) {
                        return@withContext e.code
                    }
                added?.let { (file, takenAt) -> onAdded(file, takenAt) }
                null
            }

        /** 應加入的照片的拍攝時刻. 不應加入時為 null. */
        private fun acceptedAt(photo: AlbumPhoto): Long? {
            val exif by lazy { album.exif(photo.id) }
            val takenAt = photo.takenAt(ZoneId.systemDefault()) { exif }
            if (!intervals.covers(takenAt)) return null
            return takenAt.takeIf { photo.owner != null || exif.hasCamera }
        }

        private fun <T> orNull(read: () -> T): T? =
            try {
                read()
            } catch (_: JiudgeException) {
                null
            }
    }
}
