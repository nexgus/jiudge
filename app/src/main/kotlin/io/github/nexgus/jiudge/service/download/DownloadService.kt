package io.github.nexgus.jiudge.service.download

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.nexgus.jiudge.R
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 首次下載, 補下載與地圖更新的前景服務 (PIS §4.1.1, §7.2). 一次只執行一項工作.
 *
 * 除了檔案與網路的讀寫, 皆在負責畫面的執行緒上執行.
 */
class DownloadService : Service() {
    private enum class Task(
        val title: String,
        val cancelLabel: String,
        /** 下載的進度. 只向網站查詢的工作為 null. */
        val progress: StateFlow<JobState>?,
    ) {
        INSTALL(Messages.Download.NOTIFICATION_TITLE, Messages.Download.CANCEL, DownloadStatus.install),
        UPDATE(Messages.MapUpdate.NOTIFICATION_TITLE, Messages.MapUpdate.CANCEL, DownloadStatus.update),
        MEASURE(Messages.Download.NOTIFICATION_TITLE, Messages.Download.CANCEL, null),
        CHECK(Messages.MapUpdate.NOTIFICATION_TITLE, Messages.MapUpdate.CANCEL, null),
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var task: Task? = null
    private var lastStartId = 0
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        lastStartId = startId
        val items = intent?.getStringArrayListExtra(EXTRA_ITEMS).orEmpty()
        when (intent?.action) {
            ACTION_INSTALL -> begin(Task.INSTALL) { install(items) }
            ACTION_UPDATE -> begin(Task.UPDATE) { update(items) }
            ACTION_MEASURE -> begin(Task.MEASURE) { measure(items) }
            ACTION_CHECK_UPDATE -> begin(Task.CHECK) { checkUpdate() }
            else -> stopWork(CancellationException("cancelled by the user"))
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(
        startId: Int,
        fgsType: Int,
    ) = stopWork(TimeLimitException())

    override fun onDestroy() {
        releaseLocks()
        scope.cancel()
        super.onDestroy()
    }

    /** 下載中忽略其他命令. 查詢中只接受下載, 並停止查詢. */
    private fun begin(
        next: Task,
        work: suspend DownloadWork.() -> Unit,
    ) {
        if (job != null && (task?.progress != null || next.progress == null)) return
        job?.cancel()
        if (!enterForeground(next)) {
            fail(next)
            finish()
            return
        }
        acquireLocks()
        task = next
        lateinit var started: Job
        started =
            scope.launch {
                val notifier =
                    launch {
                        next.progress?.filterIsInstance<JobState.Running>()?.collect { state ->
                            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(next, state))
                            // 更新過於頻繁時系統捨棄通知, 使最後的進度沒有顯示.
                            delay(NOTIFICATION_INTERVAL_MS)
                        }
                    }
                try {
                    ProcessStartup.await()
                    workLock.withLock { DownloadWork().work() }
                } finally {
                    notifier.cancel()
                    if (job === started) finish()
                }
            }
        job = started
    }

    /** 停止目前的工作並立即結束服務. 工作的狀態由工作本身更新. */
    private fun stopWork(cause: CancellationException) {
        job?.cancel(cause)
        finish()
    }

    private fun finish() {
        job = null
        task = null
        releaseLocks()
        stopForeground(STOP_FOREGROUND_REMOVE)
        // 之後另有命令送達時, 服務繼續執行.
        stopSelf(lastStartId)
    }

    /** 系統不允許成為前景服務時為 false, 例如 Android 15 的累計執行時間已達上限. */
    private fun enterForeground(next: Task): Boolean =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification(next, null), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIFICATION_ID, notification(next, null))
            }
            true
        } catch (e: IllegalStateException) {
            Log.w(TAG, "cannot enter foreground", e)
            false
        }

    private fun fail(next: Task) {
        val failed = JobState.Failed(null, ErrorCode.NET_INTERRUPTED, null)
        when (next) {
            Task.INSTALL -> DownloadStatus.setInstall(failed)
            Task.UPDATE -> DownloadStatus.setUpdate(failed)
            Task.MEASURE, Task.CHECK -> DownloadStatus.setCheck(CheckState.Failed(ErrorCode.NET_INTERRUPTED))
        }
    }

    /** [state] 為 null 時尚無進度. 安裝中沒有另外的文字, 因此維持下載 100% 並改為不定的進度. */
    private fun notification(
        current: Task,
        state: JobState.Running?,
    ): Notification {
        val percent = state?.shownPercent ?: 0
        val builder =
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ms_download)
                .setColor(PRIMARY_LIGHT)
                .setContentTitle(current.title)
                .setContentText(state?.let { downloadProgressText(it) })
                .setProgress(100, percent, state == null || state.phase == Phase.INSTALLING)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setForegroundServiceBehavior(
                    // 查詢通常在數秒內結束, 由系統延後顯示, 避免通知一閃即逝.
                    if (current.progress !=
                        null
                    ) {
                        NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
                    } else {
                        NotificationCompat.FOREGROUND_SERVICE_DEFERRED
                    },
                ).setContentIntent(openAppIntent())

        // 查詢在數秒內結束, 且結果由畫面等待, 因此不提供取消.
        if (current.progress != null) builder.addAction(0, current.cancelLabel, cancelIntent())
        return builder.build()
    }

    private fun openAppIntent(): PendingIntent =
        PendingIntent.getActivity(
            this,
            0,
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(this, MAIN_ACTIVITY),
            PendingIntent.FLAG_IMMUTABLE,
        )

    private fun cancelIntent(): PendingIntent = PendingIntent.getService(this, 0, intent(this, ACTION_CANCEL), PendingIntent.FLAG_IMMUTABLE)

    private fun acquireLocks() {
        if (wakeLock == null) {
            wakeLock =
                getSystemService(PowerManager::class.java)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, LOCK_TAG)
                    .apply { setReferenceCounted(false) }
        }
        if (wifiLock == null) {
            @Suppress("DEPRECATION")
            wifiLock =
                applicationContext
                    .getSystemService(WifiManager::class.java)
                    .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, LOCK_TAG)
                    .apply { setReferenceCounted(false) }
        }
        wakeLock?.acquire()
        wifiLock?.acquire()
    }

    private fun releaseLocks() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wifiLock?.takeIf { it.isHeld }?.release()
    }

    companion object {
        private const val TAG = "DownloadService"
        private const val LOCK_TAG = "Jiudge:DownloadService"
        private const val CHANNEL_ID = "map_data_download"
        private const val NOTIFICATION_ID = 1001
        private const val NOTIFICATION_INTERVAL_MS = 500L
        private const val MAIN_ACTIVITY = "io.github.nexgus.jiudge.MainActivity"

        /** 主要色的淺色值 (UX 表 3-1). 通知不隨深淺色改變. */
        private const val PRIMARY_LIGHT = 0xFF326941.toInt()

        private const val ACTION_PREFIX = "io.github.nexgus.jiudge.action."
        private const val ACTION_INSTALL = ACTION_PREFIX + "INSTALL_MAP_DATA"
        private const val ACTION_UPDATE = ACTION_PREFIX + "UPDATE_MAP_DATA"
        private const val ACTION_MEASURE = ACTION_PREFIX + "MEASURE_MAP_DATA"
        private const val ACTION_CHECK_UPDATE = ACTION_PREFIX + "CHECK_MAP_UPDATE"
        private const val ACTION_CANCEL = ACTION_PREFIX + "CANCEL_DOWNLOAD"
        private const val EXTRA_ITEMS = "items"

        /** 取消後的工作可能尚在結束, 新的工作須等它停止寫入檔案與狀態. 由前後的服務實例共用. */
        private val workLock = Mutex()

        /** 下載並安裝 [items], 每項完成即可使用. 只在主 Activity 位於前景時呼叫. */
        fun startInstall(
            context: Context,
            items: List<String>,
        ) = start(context, ACTION_INSTALL, items)

        /** 查詢尚未安裝的 [items] 的下載量. 只在主 Activity 位於前景時呼叫. */
        fun measure(
            context: Context,
            items: List<String>,
        ) = start(context, ACTION_MEASURE, items)

        /** 檢查四項是否有新版. 只在主 Activity 位於前景時呼叫. */
        fun checkUpdate(context: Context) = start(context, ACTION_CHECK_UPDATE, emptyList())

        /** 下載 [items] 的新版, 完成後等待套用. 只在主 Activity 位於前景時呼叫. */
        fun startUpdate(
            context: Context,
            items: List<String>,
        ) = start(context, ACTION_UPDATE, items)

        /** 停止目前的工作, 已下載的部分保留. */
        fun cancel(context: Context) =
            ignoringBackground {
                context.startService(intent(context, ACTION_CANCEL))
            }

        private fun start(
            context: Context,
            action: String,
            items: List<String>,
        ) = ignoringBackground {
            ContextCompat.startForegroundService(context, intent(context, action).putStringArrayListExtra(EXTRA_ITEMS, ArrayList(items)))
        }

        private fun intent(
            context: Context,
            action: String,
        ): Intent = Intent(context, DownloadService::class.java).setAction(action)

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
