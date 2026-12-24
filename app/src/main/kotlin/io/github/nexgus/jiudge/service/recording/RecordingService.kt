package io.github.nexgus.jiudge.service.recording

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat
import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.elevation.RunningTotals
import io.github.nexgus.jiudge.core.location.GpsSource
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoStore
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeDirs
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors

/**
 * 錄製服務 (PIS §4.1.2, §7.3).
 *
 * 錄製的工作由 [RecordingServiceWork] 在專用執行緒上進行. 前景服務, 錄製的通知, 喚醒鎖與定位的要求皆在負責畫面的執行緒上處理.
 */
class RecordingService : Service() {
    private val reportUnexpected = CoroutineExceptionHandler { _, e -> logUnexpected(e) }
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main + reportUnexpected)
    private val isScreenOn = MutableStateFlow(true)
    private lateinit var notifier: RecordingNotifier
    private lateinit var work: RecordingServiceWork
    private lateinit var wakeLock: PowerManager.WakeLock

    /** 已送交而尚未處理完成的命令數. */
    private var pending = 0
    private var lastStartId = 0

    /** 最近一次發出的錄製的通知. 不是前景服務時為 null. */
    private var posted: RecordingNotifContent? = null

    private val screenChanged =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                isScreenOn.value = intent.action == Intent.ACTION_SCREEN_ON
            }
        }

    /** 只用於維持尚未成為前景服務的錄製服務, 不提供任何操作. */
    override fun onBind(intent: Intent?): IBinder = Binder()

    override fun onCreate() {
        super.onCreate()
        notifier = RecordingNotifier(this, intent(this, ACTION_RESUME))
        // 上一個行程異常終止時, 常駐通知以外的通知仍留在通知欄.
        RecordingNotif.entries.forEach(notifier::cancel)
        val power = getSystemService(PowerManager::class.java)
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, LOCK_TAG).apply { setReferenceCounted(false) }
        isScreenOn.value = power.isInteractive
        ContextCompat.registerReceiver(
            this,
            screenChanged,
            IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        // 使定位功能的開關在判定異常之前即為目前的值.
        GpsSource.refreshPermissionState(this)
        work = createWork()
        main.launch {
            combine(RecordingStatus.state, RecordingStatus.alerts, isScreenOn) { state, _, screenOn -> state to screenOn }
                .collectLatest { (state, screenOn) -> keepNotification(state, screenOn) }
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        lastStartId = startId
        val command = intent?.let(::commandOf)
        val isStart = command == RecordingServiceCommand.StartNew || command is RecordingServiceCommand.StartContinuation
        // 以 startForegroundService 送出的命令, 不論是否執行皆須在時限內呼叫 startForeground.
        if (isStart && !promote() && RecordingStatus.state.value == RecState.IDLE) {
            RecordingStatus.mutableOutcome.value = RecOutcome.ResumeDenied
            leaveIfIdle()
            return START_NOT_STICKY
        }
        if (command == null) {
            leaveIfIdle()
            return START_NOT_STICKY
        }
        pending++
        val done = work.submit(command)
        main.launch {
            done.join()
            pending--
            leaveIfIdle()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        main.cancel()
        unregisterReceiver(screenChanged)
        GpsSource.release(GpsSource.Holder.RECORDING)
        wakeLock.release()
        RecordingStatus.mutableForeground.value = false
        work.close()
        super.onDestroy()
    }

    private fun createWork(): RecordingServiceWork {
        val dispatcher = Executors.newSingleThreadExecutor { Thread(it, "recording") }.asCoroutineDispatcher()
        val job = SupervisorJob()
        // 停止後仍在寫入的照片複本須先寫完.
        job.invokeOnCompletion { dispatcher.close() }
        val scope = CoroutineScope(job + dispatcher + reportUnexpected)
        val photoStore = PhotoStore(this)
        return RecordingServiceWork(
            scope = scope,
            host = Host(),
            fixes = RecordingServiceFixes(GpsSource.fixes, GpsSource.fix, GpsSource.serviceEnabled),
            newSession = { onWriteFailed ->
                RecordingSession(
                    store = PathStore(),
                    newTotals = { RunningTotals(DemElevation()) },
                    listPhotos = {
                        if (!JiudgeDirs.hasAccess(this)) throw JiudgeException(ErrorCode.NO_ACCESS)
                        photoStore.list(it)
                    },
                    removePhoto = photoStore::remove,
                    onWriteFailed = onWriteFailed,
                )
            },
            newPhotos = { onAdded -> PhotoWatcher(this, scope, onAdded) },
            awaitStartup = ProcessStartup::await,
        )
    }

    private fun commandOf(intent: Intent): RecordingServiceCommand? =
        when (intent.action) {
            ACTION_START -> RecordingServiceCommand.StartNew
            ACTION_CONTINUE -> intent.getStringExtra(EXTRA_FILE)?.let(RecordingServiceCommand::StartContinuation)
            ACTION_PAUSE -> RecordingServiceCommand.Pause
            ACTION_RESUME -> RecordingServiceCommand.Resume
            ACTION_SAVE -> intent.getStringExtra(EXTRA_NAME)?.let(RecordingServiceCommand::Save)
            ACTION_DISCARD -> RecordingServiceCommand.Discard
            ACTION_RECOVER -> RecordingServiceCommand.Recover
            ACTION_SET_GUIDANCE -> targets.poll()?.let(RecordingServiceCommand::SetGuidance)
            ACTION_REVERSE_GUIDANCE -> RecordingServiceCommand.ReverseGuidance
            ACTION_END_GUIDANCE ->
                intent.getStringExtra(EXTRA_REASON)?.let { RecordingServiceCommand.EndGuidance(GuidanceEndReason.valueOf(it)) }
            ACTION_PHOTO_REMOVED -> intent.getStringExtra(EXTRA_FILE)?.let(RecordingServiceCommand::PhotoRemoved)
            ACTION_CHECK_PHOTOS -> RecordingServiceCommand.CheckPhotos
            else -> null
        }

    /** 命令皆處理完而沒有錄製時結束服務. */
    private fun leaveIfIdle() {
        if (pending > 0 || !work.isIdle) return
        posted = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        RecordingStatus.mutableForeground.value = false
        // 之後另有命令送達時, 服務繼續執行.
        stopSelf(lastStartId)
    }

    /** 呼叫 startForeground. 沒有位置權限, 或系統不允許自背景成為前景服務時為 false. */
    private fun promote(): Boolean {
        val content = notifContent()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(content.kind.id, notifier.build(content), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else {
                startForeground(content.kind.id, notifier.build(content))
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "cannot enter foreground", e)
            return false
        } catch (e: IllegalStateException) {
            Log.w(TAG, "cannot enter foreground", e)
            return false
        }
        posted = content
        RecordingStatus.mutableForeground.value = true
        return true
    }

    /**
     * 狀態, 異常或螢幕的開關改變時立即更新錄製的通知, 錄製中另定時更新.
     *
     * 螢幕關閉時看不到秒數, 只以較長的間隔更新, 以減少耗電. 部分手機在關閉的螢幕上仍顯示通知, 因此不完全停止.
     */
    private suspend fun keepNotification(
        state: RecState,
        screenOn: Boolean,
    ) {
        if (state == RecState.IDLE) return
        refreshNotification()
        while (state == RecState.RECORDING) {
            delay(if (screenOn) SCREEN_ON_INTERVAL_MS else SCREEN_OFF_INTERVAL_MS)
            refreshNotification()
        }
    }

    /** 不是前景服務, 或錄製已結束而通知即將移除時, 不發出錄製的通知. */
    private fun refreshNotification() {
        if (posted == null || RecordingStatus.state.value == RecState.IDLE) return
        val content = notifContent()
        if (content == posted) return
        posted = content
        notifier.show(content)
    }

    /** 開始錄製的命令處理完成之前, 狀態仍為未錄製, 這時以錄製中的內容表示. */
    private fun notifContent() =
        recordingNotif(
            isPaused = RecordingStatus.state.value == RecState.PAUSED,
            info = RecordingStatus.info.value,
            alerts = RecordingStatus.alerts.value,
            guidance = RecordingStatus.guidance.value,
            now = System.currentTimeMillis(),
            canResume =
                isGranted(ACCESS_FINE_LOCATION) &&
                    (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || isGranted(ACCESS_BACKGROUND_LOCATION)),
        )

    private fun applyResources(state: RecState) {
        if (state == RecState.RECORDING) {
            wakeLock.acquire()
            GpsSource.refreshPermissionState(this)
            GpsSource.request(GpsSource.Holder.RECORDING)
        } else {
            GpsSource.release(GpsSource.Holder.RECORDING)
            wakeLock.release()
        }
    }

    private fun isGranted(permission: String) = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private inner class Host : RecordingServiceHost {
        override fun hasPreciseLocation() = isGranted(ACCESS_FINE_LOCATION)

        override suspend fun enterForeground(): Boolean =
            withContext(Dispatchers.Main) {
                if (posted == null) {
                    (isGranted(ACCESS_FINE_LOCATION) || isGranted(ACCESS_COARSE_LOCATION)) && promote()
                } else {
                    // 通知權限可能剛授予, 因此內容相同時仍重新發出.
                    notifContent().let {
                        posted = it
                        notifier.show(it)
                    }
                    true
                }
            }

        override fun onStateChanged(state: RecState) {
            main.launch { applyResources(state) }
        }

        override fun show(content: RecordingNotifContent) = notifier.show(content)

        override fun cancel(kind: RecordingNotif) = notifier.cancel(kind)

        override fun report(error: Throwable) = logUnexpected(error)
    }

    companion object {
        private const val TAG = "RecordingService"
        private const val LOCK_TAG = "Jiudge:RecordingService"
        private const val SCREEN_ON_INTERVAL_MS = 1_000L
        private const val SCREEN_OFF_INTERVAL_MS = 60_000L

        private const val ACTION_PREFIX = "io.github.nexgus.jiudge.action."
        private const val ACTION_START = ACTION_PREFIX + "START_RECORDING"
        private const val ACTION_CONTINUE = ACTION_PREFIX + "CONTINUE_TRACK"
        private const val ACTION_PAUSE = ACTION_PREFIX + "PAUSE_RECORDING"
        private const val ACTION_RESUME = ACTION_PREFIX + "RESUME_RECORDING"
        private const val ACTION_SAVE = ACTION_PREFIX + "SAVE_RECORDING"
        private const val ACTION_DISCARD = ACTION_PREFIX + "DISCARD_RECORDING"
        private const val ACTION_RECOVER = ACTION_PREFIX + "RECOVER_RECORDING"
        private const val ACTION_SET_GUIDANCE = ACTION_PREFIX + "SET_GUIDANCE"
        private const val ACTION_REVERSE_GUIDANCE = ACTION_PREFIX + "REVERSE_GUIDANCE"
        private const val ACTION_END_GUIDANCE = ACTION_PREFIX + "END_GUIDANCE"
        private const val ACTION_PHOTO_REMOVED = ACTION_PREFIX + "PHOTO_REMOVED"
        private const val ACTION_CHECK_PHOTOS = ACTION_PREFIX + "CHECK_PHOTOS"
        private const val EXTRA_FILE = "file"
        private const val EXTRA_NAME = "name"
        private const val EXTRA_REASON = "reason"

        /** 導引的對象, 依送出的順序, 每個對應一個 [ACTION_SET_GUIDANCE]. 點的數量可能超過 intent 的上限, 因此不放入 intent. */
        private val targets = ConcurrentLinkedQueue<GuidanceTarget>()

        /** 開始新錄製. 只在主 Activity 位於前景且權限已取得時呼叫. */
        fun startNew(context: Context) {
            sendForeground(context, intent(context, ACTION_START))
        }

        /** 接續路線子資料夾中的 [file]. 只在主 Activity 位於前景且權限已取得時呼叫. */
        fun startContinuation(
            context: Context,
            file: String,
        ) {
            sendForeground(context, intent(context, ACTION_CONTINUE).putExtra(EXTRA_FILE, file))
        }

        fun pause(context: Context) {
            send(context, intent(context, ACTION_PAUSE))
        }

        /** 呼叫前須已取得精確定位與背景定位. */
        fun resume(context: Context) {
            send(context, intent(context, ACTION_RESUME))
        }

        fun save(
            context: Context,
            name: String,
        ) {
            send(context, intent(context, ACTION_SAVE).putExtra(EXTRA_NAME, name))
        }

        fun discard(context: Context) {
            send(context, intent(context, ACTION_DISCARD))
        }

        /** 檢查錄製暫存檔並恢復. 服務尚未成為前景服務時, 重試成為前景服務; 已是前景服務時, 重新發出錄製的通知. */
        fun recover(context: Context) {
            send(context, intent(context, ACTION_RECOVER))
        }

        fun setGuidance(
            context: Context,
            target: GuidanceTarget,
        ) {
            targets += target
            if (!send(context, intent(context, ACTION_SET_GUIDANCE))) targets -= target
        }

        fun reverseGuidance(context: Context) {
            send(context, intent(context, ACTION_REVERSE_GUIDANCE))
        }

        fun endGuidance(
            context: Context,
            reason: GuidanceEndReason,
        ) {
            send(context, intent(context, ACTION_END_GUIDANCE).putExtra(EXTRA_REASON, reason.name))
        }

        /** 照片複本 [file] 已刪除. */
        fun photoRemoved(
            context: Context,
            file: String,
        ) {
            send(context, intent(context, ACTION_PHOTO_REMOVED).putExtra(EXTRA_FILE, file))
        }

        fun checkPhotos(context: Context) {
            send(context, intent(context, ACTION_CHECK_PHOTOS))
        }

        private fun intent(
            context: Context,
            action: String,
        ): Intent = Intent(context, RecordingService::class.java).setAction(action)

        private fun send(
            context: Context,
            intent: Intent,
        ): Boolean = ignoringBackground { context.startService(intent) }

        private fun sendForeground(
            context: Context,
            intent: Intent,
        ): Boolean = ignoringBackground { ContextCompat.startForegroundService(context, intent) }

        /** 主 Activity 在呼叫的同時進入背景時, 系統不允許啟動服務. 該命令不執行, 狀態不變, 回傳 false. */
        private fun ignoringBackground(send: () -> Unit): Boolean =
            try {
                send()
                true
            } catch (e: IllegalStateException) {
                Log.w(TAG, "command ignored in background", e)
                false
            }

        private fun logUnexpected(error: Throwable) {
            Log.e(TAG, "unexpected failure", error)
        }
    }
}
