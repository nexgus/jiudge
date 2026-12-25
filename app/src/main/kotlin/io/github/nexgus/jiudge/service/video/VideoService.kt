package io.github.nexgus.jiudge.service.video

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.nexgus.jiudge.R
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.photos.PhotoReader
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeDirs
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MediaScan
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import io.github.nexgus.jiudge.core.storage.SafeWrite
import io.github.nexgus.jiudge.core.storage.VideoResult
import io.github.nexgus.jiudge.core.storage.randomHex
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * 影片製作的前景服務 (PIS §4.1.3, §7.2). 一次只製作一部影片.
 *
 * 命令, 狀態與通知皆在負責畫面的執行緒處理.
 */
class VideoService : Service() {
    /**
     * @property file 錄製軌跡的路線指稱.
     * @property target 匯出的檔名.
     * @property photos 選取的照片.
     */
    private class Request(
        val file: String,
        val target: String,
        val lengthSec: Int,
        val photos: Set<PhotoKey>,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val settings by lazy { AppSettings(this) }
    private var job: Job? = null

    /** 影片已製作完成, 正在成為匯出的檔案. 這時不再接受停止. */
    private var isPublishing = false
    private var lastStartId = 0
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        lastStartId = startId
        val file = intent?.getStringExtra(EXTRA_FILE)
        val target = intent?.getStringExtra(EXTRA_TARGET)
        if (intent?.action == ACTION_START && file != null && target != null) {
            val names = intent.getStringArrayListExtra(EXTRA_PHOTOS).orEmpty()
            val times = intent.getLongArrayExtra(EXTRA_PHOTO_TIMES) ?: LongArray(0)
            val photos = names.zip(times.asList(), ::PhotoKey).toSet()
            begin(Request(file, target, intent.getIntExtra(EXTRA_LENGTH, VideoTimeline.MIN_LENGTH_S), photos))
        } else {
            stopWork(null)
        }
        return START_NOT_STICKY
    }

    /** Android 15 以上的累計執行時間已達上限. */
    override fun onTimeout(
        startId: Int,
        fgsType: Int,
    ) = stopWork(ErrorCode.ENCODER_FAILED)

    override fun onDestroy() {
        releaseLock()
        scope.cancel()
        super.onDestroy()
    }

    private fun begin(request: Request) {
        if (job != null) return
        VideoStatus.set(VideoState.Running(request.file, 0))
        if (!enterForeground()) {
            report(VideoResult.Failed(ErrorCode.ENCODER_FAILED))
            finish()
            return
        }
        acquireLock()
        lateinit var started: Job
        started =
            scope.launch {
                val percent = MutableStateFlow(0)
                val updates =
                    launch {
                        launch { percent.collect { VideoStatus.set(VideoState.Running(request.file, it)) } }
                        notifyProgress(percent)
                    }
                try {
                    ProcessStartup.await()
                    val result = workLock.withLock { produce(request, percent) }
                    updates.cancel()
                    show(result)
                } finally {
                    updates.cancel()
                    if (job === started) finish()
                }
            }
        job = started
    }

    /**
     * 製作一部影片, 並記錄結果 (PIS §2.11). 停止時拋出 [CancellationException], 這時不記錄結果.
     *
     * 不論結果為何, 結束時暫存皆已刪除.
     */
    private suspend fun produce(
        request: Request,
        percent: MutableStateFlow<Int>,
    ): VideoResult {
        val dir = File(AppPaths.video, randomHex(8))
        var result: VideoResult? = null
        try {
            withContext(Dispatchers.IO) { settings.beginVideo(request.file) }
            val target = File(JiudgeDirs.exports(), request.target)
            val producer = VideoProducer(PhotoAlbum(this), PhotoReader(this), dir) { percent.value = it }
            val temp = producer.produce(request.file, request.lengthSec, request.photos, target)
            // 停止若已送達, 上一行已拋出例外. 自此不再接受停止.
            isPublishing = true
            withContext(NonCancellable + Dispatchers.IO) { SafeWrite.publish(temp, target) }
            MediaScan.notify(target)
            result = VideoResult.Done(target.name)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // 停止的同時發生的錯誤不是製作的結果.
            currentCoroutineContext().ensureActive()
            Log.e(TAG, "video failed", e)
            result = VideoResult.Failed(codeOf(e))
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                dir.deleteRecursively()
                settings.endVideo(result)
            }
        }
        return result!!
    }

    private fun codeOf(e: Throwable): ErrorCode =
        when (e) {
            is JiudgeException -> e.code
            is OutOfMemoryError -> ErrorCode.OUT_OF_MEMORY
            is IOException -> SafeWrite.toJiudgeException(e).code
            else -> ErrorCode.ENCODER_FAILED
        }

    /** 停止製作並立即結束服務, 暫存由製作的工作刪除. [error] 為 null 時為使用者取消, 不告知. */
    private fun stopWork(error: ErrorCode?) {
        if (isPublishing) return
        if (job != null) {
            job?.cancel()
            if (error == null) {
                settings.endVideo(null)
                VideoStatus.set(VideoState.Idle)
            } else {
                report(VideoResult.Failed(error))
            }
        }
        finish()
    }

    /** 記錄並告知結果. */
    private fun report(result: VideoResult) {
        settings.endVideo(result)
        show(result)
    }

    /** 告知已記錄的結果. */
    private fun show(result: VideoResult) {
        VideoStatus.set(
            when (result) {
                is VideoResult.Done -> VideoState.Done(result.file)
                is VideoResult.Failed -> VideoState.Failed(result.error)
            },
        )
        notifications().notify(RESULT_ID, resultNotification(result))
    }

    private fun finish() {
        job = null
        isPublishing = false
        releaseLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        // 之後另有命令送達時, 服務繼續執行.
        stopSelf(lastStartId)
    }

    /** 系統不允許成為前景服務時為 false, 例如 Android 15 的累計執行時間已達上限. */
    private fun enterForeground(): Boolean =
        try {
            val notification = progressNotification(0)
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM ->
                    startForeground(PROGRESS_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                    startForeground(PROGRESS_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
                else -> startForeground(PROGRESS_ID, notification)
            }
            true
        } catch (e: IllegalStateException) {
            Log.w(TAG, "cannot enter foreground", e)
            false
        }

    private suspend fun notifyProgress(percent: StateFlow<Int>) {
        percent.collect {
            notifications().notify(PROGRESS_ID, progressNotification(it))
            // 更新過於頻繁時系統捨棄通知, 使最後的進度沒有顯示.
            delay(NOTIFICATION_INTERVAL_MS)
        }
    }

    private fun notifications(): NotificationManager = getSystemService(NotificationManager::class.java)

    private fun progressNotification(percent: Int): Notification =
        NotificationCompat
            .Builder(this, PROGRESS_CHANNEL)
            .setSmallIcon(R.drawable.ms_movie)
            .setColor(PRIMARY_LIGHT)
            .setContentTitle(Messages.Video.NOTIFICATION_TITLE)
            .setContentText("$percent%")
            .setProgress(100, percent, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(activityIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)))
            .addAction(
                0,
                Messages.Video.CANCEL,
                PendingIntent.getService(this, 0, intent(this, ACTION_CANCEL), PendingIntent.FLAG_IMMUTABLE),
            ).build()

    private fun resultNotification(result: VideoResult): Notification {
        val builder =
            NotificationCompat
                .Builder(this, RESULT_CHANNEL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
        when (result) {
            is VideoResult.Done ->
                builder
                    .setSmallIcon(R.drawable.ms_movie)
                    .setColor(PRIMARY_LIGHT)
                    .setContentTitle(Messages.Video.DONE_TITLE)
                    .setContentText(JiudgeDirs.displayPath(File(JiudgeDirs.exports(), result.file)))
                    .setContentIntent(activityIntent(Intent(ACTION_SHOW_EXPORTS)))
            is VideoResult.Failed ->
                builder
                    .setSmallIcon(R.drawable.ms_error)
                    .setColor(ERROR_LIGHT)
                    .setContentTitle(Messages.Video.FAILED_TITLE)
                    .setContentIntent(activityIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)))
        }
        return builder.build()
    }

    private fun activityIntent(intent: Intent): PendingIntent =
        PendingIntent.getActivity(this, 0, intent.setClassName(this, MAIN_ACTIVITY), PendingIntent.FLAG_IMMUTABLE)

    private fun acquireLock() {
        wakeLock =
            getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, LOCK_TAG)
                .apply {
                    setReferenceCounted(false)
                    acquire()
                }
    }

    private fun releaseLock() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    companion object {
        /** 完成的通知點選後, 主 Activity 收到的 action. 顯示匯出子資料夾. */
        const val ACTION_SHOW_EXPORTS = "io.github.nexgus.jiudge.action.SHOW_EXPORTS"

        private const val TAG = "VideoService"
        private const val LOCK_TAG = "Jiudge:VideoService"
        private const val PROGRESS_CHANNEL = "video_progress"
        private const val PROGRESS_ID = 3001
        private const val RESULT_CHANNEL = "video_result"
        private const val RESULT_ID = 3002
        private const val NOTIFICATION_INTERVAL_MS = 500L
        private const val MAIN_ACTIVITY = "io.github.nexgus.jiudge.MainActivity"

        /** 主要色與錯誤色的淺色值 (UX 表 3-1). 通知不隨深淺色改變. */
        private const val PRIMARY_LIGHT = 0xFF326941.toInt()
        private const val ERROR_LIGHT = 0xFFBA1A1A.toInt()

        private const val ACTION_START = "io.github.nexgus.jiudge.action.MAKE_VIDEO"
        private const val ACTION_CANCEL = "io.github.nexgus.jiudge.action.CANCEL_VIDEO"
        private const val EXTRA_FILE = "file"
        private const val EXTRA_TARGET = "target"
        private const val EXTRA_LENGTH = "length"
        private const val EXTRA_PHOTOS = "photos"
        private const val EXTRA_PHOTO_TIMES = "photo_times"

        /** 停止後的工作可能尚在刪除暫存, 新的工作須等它結束. 由前後的服務實例共用. */
        private val workLock = Mutex()

        /**
         * 把錄製軌跡 [file] 製作成影片. 製作中忽略. 只在主 Activity 位於前景時呼叫.
         *
         * @param target 匯出子資料夾中的檔名, 含副檔名. 已有同名的檔案時取代它.
         * @param lengthSec 影片的長度, 不含照片.
         * @param photos 選取的照片.
         */
        fun start(
            context: Context,
            file: String,
            target: String,
            lengthSec: Int,
            photos: List<PhotoKey>,
        ) = ignoringBackground {
            val command =
                intent(context, ACTION_START)
                    .putExtra(EXTRA_FILE, file)
                    .putExtra(EXTRA_TARGET, target)
                    .putExtra(EXTRA_LENGTH, lengthSec)
                    .putStringArrayListExtra(EXTRA_PHOTOS, photos.mapTo(ArrayList()) { it.file })
                    .putExtra(EXTRA_PHOTO_TIMES, LongArray(photos.size) { photos[it].takenAt })
            ContextCompat.startForegroundService(context, command)
        }

        /** 停止製作, 不留下影片. 沒有製作時沒有作用. */
        fun cancel(context: Context) = ignoringBackground { context.startService(intent(context, ACTION_CANCEL)) }

        private fun intent(
            context: Context,
            action: String,
        ): Intent = Intent(context, VideoService::class.java).setAction(action)

        /** 主 Activity 在呼叫的同時進入背景時, 系統不允許啟動服務. 該命令不執行, 狀態不變. */
        private fun ignoringBackground(send: () -> Unit) {
            try {
                send()
            } catch (e: IllegalStateException) {
                Log.w(TAG, "command ignored in background", e)
            }
        }
    }
}
